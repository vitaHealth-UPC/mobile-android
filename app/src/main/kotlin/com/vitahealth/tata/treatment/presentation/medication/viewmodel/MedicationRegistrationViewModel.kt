package com.vitahealth.tata.treatment.presentation.medication.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.treatment.application.commands.RegisterMedicationCommand
import com.vitahealth.tata.treatment.application.commands.RegisterMedicationCommandHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Keeps the editable draft across process recreation; registration remains an explicit action. */
class MedicationRegistrationViewModel(
    caregiverId: String,
    olderAdultId: String,
    olderAdultName: String,
    private val registerMedicationHandler: RegisterMedicationCommandHandler,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val registerInitialStock: (suspend (String, Int, Int) -> Boolean)? = null,
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            MedicationRegistrationUiState(
                caregiverId = caregiverId,
                olderAdultId = olderAdultId,
                olderAdultName = olderAdultName,
                name = savedStateHandle["name"] ?: "",
                presentation = savedStateHandle["presentation"] ?: "",
                frequency = savedStateHandle["frequency"] ?: "",
                timing = savedStateHandle["timing"] ?: "",
                notes = savedStateHandle["notes"] ?: "",
                allowsInitialStock = registerInitialStock != null,
                initialQuantity = savedStateHandle["initialQuantity"] ?: "",
                initialThreshold = savedStateHandle["initialThreshold"] ?: "",
            )
        )
    val state: StateFlow<MedicationRegistrationUiState> = _state.asStateFlow()

    fun onNameChange(value: String) = updateField { copy(name = value) }

    fun onPresentationChange(value: String) = updateField { copy(presentation = value) }

    fun onFrequencyChange(value: String) = updateField { copy(frequency = value) }

    fun onTimingChange(value: String) = updateField { copy(timing = value) }

    fun onNotesChange(value: String) = updateField { copy(notes = value) }

    fun onInitialQuantityChange(value: String) = updateField { copy(initialQuantity = value) }

    fun onInitialThresholdChange(value: String) = updateField { copy(initialThreshold = value) }

    fun registerMedication() {
        val current = _state.value
        if (current.isLoading || current.registeredMedication != null) return

        if (current.name.isBlank() || current.presentation.isBlank()) {
            _state.update {
                it.copy(
                    errorMessage = "Completa el nombre y la dosis/presentación antes de continuar."
                )
            }
            return
        }

        val quantity = current.initialQuantity.trim().toIntOrNull()
        val threshold = current.initialThreshold.trim().ifBlank { "0" }.toIntOrNull()
        if (current.allowsInitialStock &&
            ((current.initialQuantity.isNotBlank() && (quantity == null || quantity <= 0)) ||
                (current.initialThreshold.isNotBlank() && (quantity == null || threshold == null || threshold < 0)))
        ) {
            _state.update { it.copy(errorMessage = "Ingresa una cantidad positiva y un umbral de cero o más.") }
            return
        }

        _state.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            when (
                val result =
                    registerMedicationHandler(
                        RegisterMedicationCommand(
                            caregiverId = current.caregiverId,
                            olderAdultId = current.olderAdultId,
                            name = current.name,
                            presentation = current.presentation,
                        )
                    )
            ) {
                is AppResult.Success -> {
                    val stock = if (quantity != null && threshold != null) {
                        registerInitialStock?.invoke(result.value.id, quantity, threshold)
                    } else null
                    _state.update {
                        it.copy(
                            isLoading = false,
                            registeredMedication = result.value,
                            initialStockSaved = stock,
                            errorMessage = null,
                        )
                    }

                }
                is AppResult.Failure ->
                    _state.update {
                        it.copy(isLoading = false, errorMessage = medicationMessage(result))
                    }
            }
        }
    }

    private fun updateField(
        transform: MedicationRegistrationUiState.() -> MedicationRegistrationUiState
    ) {
        _state.update { state ->
            if (state.isLoading || state.registeredMedication != null) state
            else state.transform().copy(errorMessage = null)
        }
        val draft = _state.value
        savedStateHandle["name"] = draft.name
        savedStateHandle["presentation"] = draft.presentation
        savedStateHandle["frequency"] = draft.frequency
        savedStateHandle["timing"] = draft.timing
        savedStateHandle["notes"] = draft.notes
        savedStateHandle["initialQuantity"] = draft.initialQuantity
        savedStateHandle["initialThreshold"] = draft.initialThreshold
    }

    private fun medicationMessage(failure: AppResult.Failure): String =
        when (failure.code) {
            "REQUIRED_FIELDS_MISSING",
            "REQUEST_VALIDATION_FAILED" ->
                "Completa el nombre y la dosis/presentación antes de continuar."
            "CARE_LINK_NOT_AUTHORIZED" ->
                "El vínculo de cuidado ya no está activo. Vuelve a vincular al adulto mayor."
            "OLDER_ADULT_NOT_FOUND" -> "No encontramos el perfil del adulto mayor."
            "NETWORK_UNAVAILABLE" -> "No hay conexión. Inténtalo nuevamente."
            else -> failure.message
        }

    class Factory(
        private val caregiverId: String,
        private val olderAdultId: String,
        private val olderAdultName: String,
        private val registerMedicationHandler: RegisterMedicationCommandHandler,
        private val registerInitialStock: (suspend (String, Int, Int) -> Boolean)? = null,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
            create(modelClass, extras.createSavedStateHandle())

        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            create(modelClass, SavedStateHandle())

        @Suppress("UNCHECKED_CAST")
        private fun <T : ViewModel> create(modelClass: Class<T>, handle: SavedStateHandle): T {
            require(modelClass.isAssignableFrom(MedicationRegistrationViewModel::class.java))
            return MedicationRegistrationViewModel(
                caregiverId = caregiverId,
                olderAdultId = olderAdultId,
                olderAdultName = olderAdultName,
                registerMedicationHandler = registerMedicationHandler,
                savedStateHandle = handle,
                registerInitialStock = registerInitialStock,
            )
                as T
        }
    }
}
