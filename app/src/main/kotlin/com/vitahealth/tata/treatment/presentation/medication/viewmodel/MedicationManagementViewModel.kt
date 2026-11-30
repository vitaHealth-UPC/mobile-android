package com.vitahealth.tata.treatment.presentation.medication.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.treatment.application.commands.DeactivateMedicationCommand
import com.vitahealth.tata.treatment.application.commands.DeactivateMedicationCommandHandler
import com.vitahealth.tata.treatment.application.queries.ListMedicationsQuery
import com.vitahealth.tata.treatment.application.queries.ListMedicationsQueryHandler
import com.vitahealth.tata.treatment.application.commands.UpdateMedicationCommand
import com.vitahealth.tata.treatment.application.commands.UpdateMedicationCommandHandler
import com.vitahealth.tata.treatment.application.ports.MedicationDeletionPort
import com.vitahealth.tata.treatment.application.ports.MedicationReactivationPort
import com.vitahealth.tata.treatment.domain.model.entities.Medication
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Coordinates the medication list and serialized edit, retire, reactivate or delete operations. */
class MedicationManagementViewModel(
    private val caregiverId: String,
    private val olderAdultId: String,
    olderAdultName: String,
    private val listMedications: ListMedicationsQueryHandler,
    private val updateMedication: UpdateMedicationCommandHandler,
    private val deactivateMedication: DeactivateMedicationCommandHandler,
    private val reactivateMedication: MedicationReactivationPort? = null,
    private val deleteMedication: MedicationDeletionPort? = null,
) : ViewModel() {
    private val _state =
        MutableStateFlow(MedicationManagementUiState(olderAdultName = olderAdultName))
    val state: StateFlow<MedicationManagementUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        if (_state.value.isSaving) return
        loadJob?.cancel()
        _state.update {
            it.copy(isLoading = true, loadFailed = false, accessDenied = false, message = null)
        }
        loadJob =
            viewModelScope.launch {
                when (
                    val result = listMedications(ListMedicationsQuery(caregiverId, olderAdultId))
                ) {
                    is AppResult.Success ->
                        _state.update { it.copy(isLoading = false, medications = result.value) }

                    is AppResult.Failure ->
                        _state.update {
                            if (result.code == "CARE_LINK_NOT_AUTHORIZED") {
                                it.copy(isLoading = false, accessDenied = true)
                            } else {
                                it.copy(
                                    isLoading = false,
                                    loadFailed = true,
                                    message = errorMessage(result),
                                )
                            }
                        }
                }
            }
    }

    fun onEdit(medication: Medication) {
        if (_state.value.isSaving) return
        _state.update {
            it.copy(
                draft = MedicationDraft(medication.id, medication.name, medication.presentation),
                message = null,
            )
        }
    }

    fun onDraftNameChange(value: String) =
        _state.update {
            if (it.isSaving) it else it.copy(draft = it.draft?.copy(name = value), message = null)
        }

    fun onDraftPresentationChange(value: String) =
        _state.update {
            if (it.isSaving) it
            else it.copy(draft = it.draft?.copy(presentation = value), message = null)
        }

    fun onCancelEdit() =
        _state.update { if (it.isSaving) it else it.copy(draft = null, message = null) }

    fun onSaveEdit() {
        val current = _state.value
        val draft = current.draft ?: return
        if (current.isSaving) return

        loadJob?.cancel()
        _state.update { it.copy(isSaving = true, isLoading = false, message = null) }
        viewModelScope.launch {
            val command =
                UpdateMedicationCommand(
                    caregiverId,
                    draft.medicationId,
                    draft.name,
                    draft.presentation,
                )
            when (val result = updateMedication(command)) {
                is AppResult.Success ->
                    _state.update { state ->
                        state.copy(
                            isSaving = false,
                            draft = null,
                            medications = state.medications.replacing(result.value),
                            message = MedicationManagementMessage.Updated,
                        )
                    }

                // The draft stays open so the caregiver can correct it.
                is AppResult.Failure ->
                    _state.update { it.copy(isSaving = false, message = errorMessage(result)) }
            }
        }
    }

    fun onDeactivateRequest(medication: Medication) {
        if (!medication.active || _state.value.isSaving) return
        _state.update { it.copy(deactivating = medication, message = null) }
    }

    fun onDeactivateCancel() = _state.update { it.copy(deactivating = null) }

    fun onDeactivateConfirm() {
        val current = _state.value
        val medication = current.deactivating ?: return
        if (current.isSaving) return

        loadJob?.cancel()
        _state.update {
            it.copy(isSaving = true, isLoading = false, deactivating = null, message = null)
        }
        viewModelScope.launch {
            when (
                val result =
                    deactivateMedication(DeactivateMedicationCommand(caregiverId, medication.id))
            ) {
                is AppResult.Success ->
                    _state.update { state ->
                        state.copy(
                            isSaving = false,
                            draft = state.draft?.takeIf { it.medicationId != medication.id },
                            medications = state.medications.replacing(result.value),
                            message = MedicationManagementMessage.Deactivated,
                        )
                    }

                is AppResult.Failure ->
                    _state.update { it.copy(isSaving = false, message = errorMessage(result)) }
            }
        }
    }

    /** Restores a retired medication; its paused treatments stay paused. */
    fun onReactivate(medication: Medication) {
        val operation = reactivateMedication ?: return
        if (medication.active || _state.value.isSaving) return
        loadJob?.cancel()
        _state.update { it.copy(isSaving = true, isLoading = false, message = null) }
        viewModelScope.launch {
            when (val result = operation.reactivate(caregiverId, medication.id)) {
                is AppResult.Success ->
                    _state.update { state ->
                        state.copy(
                            isSaving = false,
                            medications = state.medications.replacing(result.value),
                            message = MedicationManagementMessage.Reactivated,
                        )
                    }

                is AppResult.Failure ->
                    _state.update { it.copy(isSaving = false, message = errorMessage(result)) }
            }
        }
    }

    val canDelete: Boolean
        get() = deleteMedication != null

    val canReactivate: Boolean
        get() = reactivateMedication != null

    fun onDeleteRequest(medication: Medication) {
        if (deleteMedication == null || _state.value.isSaving) return
        _state.update { it.copy(deleting = medication, message = null) }
    }

    fun onDeleteCancel() = _state.update { it.copy(deleting = null) }

    fun onDeleteConfirm() {
        val operation = deleteMedication ?: return
        val current = _state.value
        val medication = current.deleting ?: return
        if (current.isSaving) return

        loadJob?.cancel()
        _state.update {
            it.copy(isSaving = true, isLoading = false, deleting = null, message = null)
        }
        viewModelScope.launch {
            when (val result = operation.delete(caregiverId, medication.id)) {
                is AppResult.Success ->
                    _state.update { state ->
                        state.copy(
                            isSaving = false,
                            draft = state.draft?.takeIf { it.medicationId != medication.id },
                            medications = state.medications.filterNot { it.id == medication.id },
                            message = MedicationManagementMessage.Deleted,
                        )
                    }

                // The catalog stays as it was so nothing disappears without confirmation.
                is AppResult.Failure ->
                    _state.update { it.copy(isSaving = false, message = errorMessage(result)) }
            }
        }
    }

    private fun List<Medication>.replacing(updated: Medication): List<Medication> = map {
        if (it.id == updated.id) updated else it
    }

    private fun errorMessage(failure: AppResult.Failure): MedicationManagementMessage =
        when (failure.code) {
            "REQUIRED_FIELDS_MISSING",
            "REQUEST_VALIDATION_FAILED" -> MedicationManagementMessage.ErrorRequiredFields
            "CONFLICT" -> MedicationManagementMessage.ErrorInactive
            "CARE_LINK_NOT_AUTHORIZED" -> MedicationManagementMessage.ErrorDenied
            "RESOURCE_NOT_FOUND" -> MedicationManagementMessage.ErrorNotFound
            "NETWORK_UNAVAILABLE" -> MedicationManagementMessage.ErrorOffline
            else -> MedicationManagementMessage.ErrorGeneric
        }

    class Factory(
        private val caregiverId: String,
        private val olderAdultId: String,
        private val olderAdultName: String,
        private val listMedications: ListMedicationsQueryHandler,
        private val updateMedication: UpdateMedicationCommandHandler,
        private val deactivateMedication: DeactivateMedicationCommandHandler,
        private val reactivateMedication: MedicationReactivationPort? = null,
        private val deleteMedication: MedicationDeletionPort? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MedicationManagementViewModel(
                caregiverId = caregiverId,
                olderAdultId = olderAdultId,
                olderAdultName = olderAdultName,
                listMedications = listMedications,
                updateMedication = updateMedication,
                deactivateMedication = deactivateMedication,
                reactivateMedication = reactivateMedication,
                deleteMedication = deleteMedication,
            )
                as T
    }
}
