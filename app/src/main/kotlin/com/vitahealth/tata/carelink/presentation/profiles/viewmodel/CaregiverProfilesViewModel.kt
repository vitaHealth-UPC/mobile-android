package com.vitahealth.tata.carelink.presentation.profiles.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vitahealth.tata.carelink.application.commands.GenerateCareLinkCodeCommand
import com.vitahealth.tata.carelink.application.commands.GenerateCareLinkCodeCommandHandler
import com.vitahealth.tata.carelink.application.commands.RegisterOlderAdultCommand
import com.vitahealth.tata.carelink.application.commands.RegisterOlderAdultCommandHandler
import com.vitahealth.tata.carelink.application.inputs.NewAdultProfile
import com.vitahealth.tata.carelink.application.commands.ManageCareRelationshipCommandHandler
import com.vitahealth.tata.carelink.application.readmodels.LinkedAdult
import com.vitahealth.tata.carelink.application.queries.ListCaregiverProfilesQuery
import com.vitahealth.tata.carelink.application.queries.ListCaregiverProfilesQueryHandler
import com.vitahealth.tata.shared.common.result.AppResult
import java.time.LocalDate
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads linked adults and registers each profile once before generating or renewing its code. */
class CaregiverProfilesViewModel(
    private val caregiverId: String,
    private val listProfiles: ListCaregiverProfilesQueryHandler,
    private val registerAdult: RegisterOlderAdultCommandHandler,
    private val generateCode: GenerateCareLinkCodeCommandHandler,
    private val relationships: ManageCareRelationshipCommandHandler? = null,
) : ViewModel() {
    private val mutable = MutableStateFlow(CaregiverProfilesState())
    val state = mutable.asStateFlow()

    init {
        refresh()
    }

    private var hasResumed = false

    /** Returning from consent or treatment rechecks links without discarding an editable form. */
    fun onResume() {
        if (
            hasResumed &&
                !state.value.showForm &&
                !state.value.showJoin &&
                state.value.code == null &&
                state.value.issued == null
        )
            refresh()
        hasResumed = true
    }

    fun refresh() {
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = listProfiles(ListCaregiverProfilesQuery(caregiverId))
            currentCoroutineContext().ensureActive()
            when (result) {
                is AppResult.Success ->
                    mutable.update { it.copy(adults = result.value, busy = false) }
                is AppResult.Failure -> publishFailure(result.code)
            }
        }
    }

    fun form() {
        if (state.value.busy) return
        mutable.update { it.copy(showForm = true, error = null) }
    }

    fun name(value: String) = editDraft { it.copy(name = value.take(120)) }

    fun date(value: LocalDate) = editDraft { it.copy(birthDate = value) }

    fun contact(value: String) = editDraft { it.copy(contactName = value) }

    fun relationship(value: String) = editDraft { it.copy(relationship = value) }

    fun phone(value: String) = editDraft { it.copy(phone = value) }

    private fun editDraft(change: (CaregiverProfilesState) -> CaregiverProfilesState) {
        mutable.update { current ->
            if (current.busy || current.createdAdult != null) current
            else change(current).copy(error = null)
        }
    }

    fun save() {
        val current = state.value
        if (current.busy) return
        val profile =
            if (current.createdAdult == null) validatedProfile(current) ?: return else null
        mutable.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val adult =
                current.createdAdult
                    ?: run {
                        val result =
                            registerAdult(
                                RegisterOlderAdultCommand(caregiverId, requireNotNull(profile))
                            )
                        currentCoroutineContext().ensureActive()
                        when (result) {
                            is AppResult.Success -> result.value
                            is AppResult.Failure -> {
                                publishFailure(result.code)
                                return@launch
                            }
                        }
                    }
            currentCoroutineContext().ensureActive()
            mutable.update { it.copy(createdAdult = adult) }
            val result = generateCode(GenerateCareLinkCodeCommand(caregiverId, adult))
            currentCoroutineContext().ensureActive()
            when (result) {
                is AppResult.Success ->
                    mutable.update { it.copy(busy = false, code = result.value, showForm = false) }
                is AppResult.Failure -> publishFailure(result.code)
            }
        }
    }

    val supportsRelationships: Boolean
        get() = relationships != null

    fun requestEnd(adult: LinkedAdult) {
        if (state.value.busy || relationships == null) return
        mutable.update { it.copy(ending = adult, notice = null, error = null) }
    }

    fun cancelEnd() = mutable.update { it.copy(ending = null) }

    /** The person leaves the list only after the backend ends this caregiver's relationship. */
    fun confirmEnd() {
        val operations = relationships ?: return
        val adult = state.value.ending ?: return
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, ending = null, error = null) }
        viewModelScope.launch {
            val result = operations.end(caregiverId, adult)
            currentCoroutineContext().ensureActive()
            when (result) {
                is AppResult.Success ->
                    mutable.update { current ->
                        current.copy(
                            busy = false,
                            adults = current.adults.filterNot { it.id == adult.id },
                            issued = current.issued?.takeIf { it.code.careLinkId != adult.careLinkId },
                            notice = ProfilesNotice.LinkEnded,
                        )
                    }
                is AppResult.Failure -> publishFailure(result.code)
            }
        }
    }

    fun issueAdultAccessCode(adult: LinkedAdult) = issue(adult, IssuedCodeKind.AdultAccess)

    fun inviteCaregiver(adult: LinkedAdult) = issue(adult, IssuedCodeKind.CaregiverInvitation)

    private fun issue(adult: LinkedAdult, kind: IssuedCodeKind) {
        val operations = relationships ?: return
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, error = null, notice = null) }
        viewModelScope.launch {
            val result =
                when (kind) {
                    IssuedCodeKind.AdultAccess -> operations.adultAccessCode(caregiverId, adult)
                    IssuedCodeKind.CaregiverInvitation ->
                        operations.inviteCaregiver(caregiverId, adult)
                }
            currentCoroutineContext().ensureActive()
            when (result) {
                is AppResult.Success ->
                    mutable.update {
                        it.copy(busy = false, issued = IssuedCareCode(adult.name, kind, result.value))
                    }
                is AppResult.Failure -> publishFailure(result.code)
            }
        }
    }

    fun dismissIssued() = mutable.update { it.copy(issued = null) }

    fun showJoin() {
        if (state.value.busy || relationships == null) return
        mutable.update { it.copy(showJoin = true, joinCode = "", error = null, notice = null) }
    }

    fun cancelJoin() = mutable.update { if (it.busy) it else it.copy(showJoin = false, joinCode = "") }

    fun joinCode(value: String) =
        mutable.update {
            if (it.busy) it
            else it.copy(joinCode = value.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(16), error = null)
        }

    /** Sends the request; the adult decides on their phone before any data is shared. */
    fun submitJoin() {
        val operations = relationships ?: return
        val current = state.value
        if (current.busy) return
        if (current.joinCode.isBlank()) {
            mutable.update { it.copy(error = "JOIN_CODE_REQUIRED") }
            return
        }
        mutable.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = operations.join(caregiverId, current.joinCode)
            currentCoroutineContext().ensureActive()
            when (result) {
                is AppResult.Success ->
                    mutable.update {
                        it.copy(
                            busy = false,
                            showJoin = false,
                            joinCode = "",
                            notice = ProfilesNotice.JoinRequested,
                        )
                    }
                is AppResult.Failure -> publishFailure(result.code)
            }
        }
    }

    /** Clears clinical identities and drafts when the initiating account no longer has access. */
    private fun publishFailure(code: String?) {
        val failure = CaregiverProfilesState(error = code)
        mutable.update { current ->
            if (failure.requiresAccountRecovery) failure
            else current.copy(busy = false, error = code)
        }
    }

    private fun validatedProfile(current: CaregiverProfilesState): NewAdultProfile? {
        val date = current.birthDate
        if (current.name.isBlank() || date == null || date.isAfter(LocalDate.now())) {
            mutable.update { it.copy(error = "VALIDATION_ERROR") }
            return null
        }
        val contact = listOf(current.contactName, current.relationship, current.phone)
        if (contact.any { it.isNotBlank() } && contact.any { it.isBlank() }) {
            mutable.update { it.copy(error = "CONTACT_INCOMPLETE") }
            return null
        }
        return NewAdultProfile(
            current.name,
            date,
            current.contactName,
            current.relationship,
            current.phone,
        )
    }

    /** Supplies the three profile CQRS handlers to this account-scoped ViewModel. */
    class Factory(
        private val caregiverId: String,
        private val listProfiles: ListCaregiverProfilesQueryHandler,
        private val registerAdult: RegisterOlderAdultCommandHandler,
        private val generateCode: GenerateCareLinkCodeCommandHandler,
        private val relationships: ManageCareRelationshipCommandHandler? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CaregiverProfilesViewModel::class.java))
            return CaregiverProfilesViewModel(
                caregiverId = caregiverId,
                listProfiles = listProfiles,
                registerAdult = registerAdult,
                generateCode = generateCode,
                relationships = relationships,
            )
                as T
        }
    }
}
