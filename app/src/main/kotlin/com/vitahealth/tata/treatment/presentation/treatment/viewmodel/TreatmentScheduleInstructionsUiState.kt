package com.vitahealth.tata.treatment.presentation.treatment.viewmodel

import com.vitahealth.tata.treatment.domain.model.valueobjects.RegimenCycle
import com.vitahealth.tata.treatment.domain.model.valueobjects.ScheduleInstructions
import java.time.LocalTime

/** Entered local times and instructions with their validated values and current error. */
data class TreatmentScheduleInstructionsUiState(
    val caregiverId: String,
    val olderAdultId: String,
    val olderAdultName: String,
    val medicationId: String,
    val medicationLabel: String,
    val treatmentId: String,
    val treatmentName: String,
    val dosage: String,
    val frequency: String,
    val scheduleText: String = "",
    val instructions: String = "",
    val validatedSchedule: ScheduleInstructions? = null,
    val errorMessage: String? = null,
    /** The frequency that will be saved; switching to explicit times changes it on purpose. */
    val effectiveFrequency: String = frequency,
    /** Reference time from which interval doses are derived; null for explicit times. */
    val referenceTime: LocalTime? = null,
) {
    /** Hours between doses (24 for once a day) while times are derived, otherwise null. */
    val cycleHours: Int?
        get() = RegimenCycle.cycleHours(effectiveFrequency)

    /** Sorted distinct times currently in the draft. */
    val times: List<LocalTime>
        get() =
            scheduleText.split(",").mapNotNull { token ->
                runCatching { LocalTime.parse(token.trim()) }.getOrNull()
            }.distinct().sorted()
}
