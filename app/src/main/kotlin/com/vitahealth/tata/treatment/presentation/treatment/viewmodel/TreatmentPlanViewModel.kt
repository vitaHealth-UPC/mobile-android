package com.vitahealth.tata.treatment.presentation.treatment.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.treatment.application.workflows.ActivateTreatmentPlan
import com.vitahealth.tata.treatment.application.workflows.TreatmentPlanProgress
import com.vitahealth.tata.treatment.application.workflows.TreatmentPlanRegimen
import com.vitahealth.tata.treatment.application.queries.ListMedicationsQuery
import com.vitahealth.tata.treatment.application.queries.ListMedicationsQueryHandler
import com.vitahealth.tata.treatment.domain.model.entities.Medication
import com.vitahealth.tata.treatment.domain.model.valueobjects.RegimenCycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class PlanStep {
    DETAILS, REGIMEN, REMINDERS, REVIEW,
}

internal data class TreatmentPlanUiState(
    val step: PlanStep = PlanStep.DETAILS,
    val name: String = "",
    val delay: String = "",
    val regimens: Map<String, TreatmentPlanRegimen> = emptyMap(),
    val referenceTimes: Map<String, String> = emptyMap(),
    val medications: List<Medication> = emptyList(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val catalogFailed: Boolean = false,
    val failedMedicationId: String? = null,
    val progress: TreatmentPlanProgress = TreatmentPlanProgress(),
    val complete: Boolean = false,
)

internal class TreatmentPlanViewModel(
    private val caregiverId: String,
    private val adultId: String,
    private val listMedications: ListMedicationsQueryHandler,
    private val activatePlan: ActivateTreatmentPlan,
) : ViewModel() {
    private val mutable = MutableStateFlow(TreatmentPlanUiState())
    val state = mutable.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutable.update { it.copy(loading = true, catalogFailed = false) }
        viewModelScope.launch {
            when (val result = listMedications(ListMedicationsQuery(caregiverId, adultId))) {
                is AppResult.Success -> mutable.update {
                    it.copy(loading = false, medications = result.value.filter(Medication::active))
                }
                is AppResult.Failure -> mutable.update { it.copy(loading = false, catalogFailed = true) }
            }
        }
    }

    fun setStep(step: PlanStep) = mutable.update { it.copy(step = step) }

    fun setName(name: String) = mutable.update { it.copy(name = name.take(160)) }

    fun setDelay(delay: String) = mutable.update { it.copy(delay = delay) }

    fun setSelected(ids: Set<String>) {
        mutable.update { state ->
            val selected = state.medications.map(Medication::id).filter { it in ids }
            state.copy(
                regimens = selected.associateWith { id ->
                    state.regimens[id] ?: TreatmentPlanRegimen(
                        id, "", RegimenCycle.ONCE_DAILY, listOf("08:00"), "",
                    )
                },
                referenceTimes = state.referenceTimes.filterKeys { it in ids },
            )
        }
    }

    fun setReferenceTime(id: String, time: String) {
        mutable.update { it.copy(referenceTimes = it.referenceTimes + (id to time)) }
    }

    fun setRegimen(regimen: TreatmentPlanRegimen) {
        mutable.update { it.copy(regimens = it.regimens + (regimen.medicationId to regimen)) }
    }

    fun activate() {
        val current = state.value
        if (current.saving || current.complete || current.name.isBlank()) return
        val followUp = current.delay.trim().toIntOrNull()
        val regimens = current.medications.mapNotNull { current.regimens[it.id] }
            .map { it.copy(followUpDelayMinutes = followUp) }
        if (regimens.isEmpty()) return
        mutable.update { it.copy(saving = true, failedMedicationId = null) }
        viewModelScope.launch {
            val failure = activatePlan(caregiverId, adultId, current.name.trim(), regimens, current.progress) { progress ->
                mutable.update { it.copy(progress = progress) }
            }
            mutable.update {
                it.copy(saving = false, failedMedicationId = failure?.medicationId, complete = failure == null)
            }
        }
    }

    class Factory(
        private val caregiverId: String,
        private val adultId: String,
        private val listMedications: ListMedicationsQueryHandler,
        private val activatePlan: ActivateTreatmentPlan,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass == TreatmentPlanViewModel::class.java)
            return TreatmentPlanViewModel(caregiverId, adultId, listMedications, activatePlan) as T
        }
    }
}
