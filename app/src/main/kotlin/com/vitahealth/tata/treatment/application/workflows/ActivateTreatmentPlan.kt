package com.vitahealth.tata.treatment.application.workflows

import com.vitahealth.tata.shared.common.result.AppResult
import com.vitahealth.tata.treatment.application.commands.ChangeTreatmentStatusCommand
import com.vitahealth.tata.treatment.application.commands.ChangeTreatmentStatusCommandHandler
import com.vitahealth.tata.treatment.application.commands.ConfigureTreatmentCommand
import com.vitahealth.tata.treatment.application.commands.ConfigureTreatmentCommandHandler
import com.vitahealth.tata.treatment.application.commands.CreateTreatmentCommand
import com.vitahealth.tata.treatment.application.commands.CreateTreatmentCommandHandler
import com.vitahealth.tata.treatment.application.commands.TreatmentLifecycleAction
import com.vitahealth.tata.treatment.application.queries.GetTreatmentDetailQuery
import com.vitahealth.tata.treatment.application.queries.GetTreatmentDetailQueryHandler
import com.vitahealth.tata.treatment.domain.model.valueobjects.TreatmentStatus
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** A medication's regimen in a shared treatment. */
internal data class TreatmentPlanRegimen(
    val medicationId: String,
    val dose: String,
    val frequency: String,
    val scheduledTimes: List<String>,
    val instructions: String,
    val reminderLeadMinutes: Int = 0,
    val followUpDelayMinutes: Int? = null,
    val mealTiming: String = "",
) {
    val combinedInstructions: String
        get() = listOf(mealTiming, instructions.trim()).filter(String::isNotBlank).joinToString("\n")
}

/** Acknowledged server writes that allow a retry to resume the same plan. */
internal data class TreatmentPlanProgress(
    val planId: String? = null,
    val treatmentIds: Map<String, String> = emptyMap(),
    val activatedMedicationIds: Set<String> = emptySet(),
)

internal data class TreatmentPlanFailure(val medicationId: String, val code: String?)

/** Creates, configures and activates each medication under the first draft's plan ID. */
internal class ActivateTreatmentPlan(
    private val create: CreateTreatmentCommandHandler,
    private val read: GetTreatmentDetailQueryHandler,
    private val configure: ConfigureTreatmentCommandHandler,
    private val changeStatus: ChangeTreatmentStatusCommandHandler,
) {
    suspend operator fun invoke(
        caregiverId: String,
        olderAdultId: String,
        treatmentName: String,
        regimens: List<TreatmentPlanRegimen>,
        initialProgress: TreatmentPlanProgress,
        onProgress: (TreatmentPlanProgress) -> Unit,
    ): TreatmentPlanFailure? {
        require(regimens.isNotEmpty() && regimens.distinctBy { it.medicationId }.size == regimens.size)
        var progress = initialProgress
        for (regimen in regimens) {
            currentCoroutineContext().ensureActive()
            val medicationId = regimen.medicationId
            if (medicationId in progress.activatedMedicationIds) continue

            var treatmentId = progress.treatmentIds[medicationId]
            if (treatmentId == null) {
                val command = CreateTreatmentCommand(
                    caregiverId, olderAdultId, treatmentName, progress.planId,
                )
                when (val created = create(command)) {
                    is AppResult.Failure -> return TreatmentPlanFailure(medicationId, created.code)
                    is AppResult.Success -> {
                        val treatment = created.value
                        if (treatment.olderAdultId != olderAdultId ||
                            (progress.planId != null && treatment.planId != progress.planId)
                        ) return TreatmentPlanFailure(medicationId, "INVALID_RESPONSE")
                        treatmentId = treatment.id
                        progress = progress.copy(
                            planId = progress.planId ?: treatment.planId,
                            treatmentIds = progress.treatmentIds + (medicationId to treatment.id),
                        )
                        onProgress(progress)
                    }
                }
            } else {
                when (val latest = read(GetTreatmentDetailQuery(caregiverId, treatmentId))) {
                    is AppResult.Failure -> return TreatmentPlanFailure(medicationId, latest.code)
                    is AppResult.Success -> {
                        val treatment = latest.value
                        if (treatment.olderAdultId != olderAdultId || treatment.planId != progress.planId) {
                            return TreatmentPlanFailure(medicationId, "INVALID_RESPONSE")
                        }
                        if (treatment.status == TreatmentStatus.ACTIVE && treatment.medicationId == medicationId) {
                            progress = progress.copy(
                                activatedMedicationIds = progress.activatedMedicationIds + medicationId,
                            )
                            onProgress(progress)
                            continue
                        }
                        if (treatment.status != TreatmentStatus.DRAFT) {
                            return TreatmentPlanFailure(medicationId, "CONFLICT")
                        }
                    }
                }
            }

            currentCoroutineContext().ensureActive()
            val configured = configure(
                ConfigureTreatmentCommand(
                    caregiverId, requireNotNull(treatmentId), medicationId, regimen.dose,
                    regimen.frequency, regimen.scheduledTimes, regimen.combinedInstructions,
                    regimen.reminderLeadMinutes, regimen.followUpDelayMinutes,
                )
            )
            if (configured is AppResult.Failure) return TreatmentPlanFailure(medicationId, configured.code)

            currentCoroutineContext().ensureActive()
            val activated = changeStatus(
                ChangeTreatmentStatusCommand(caregiverId, treatmentId, TreatmentLifecycleAction.ACTIVATE)
            )
            if (activated is AppResult.Failure) return TreatmentPlanFailure(medicationId, activated.code)
            progress = progress.copy(
                activatedMedicationIds = progress.activatedMedicationIds + medicationId,
            )
            onProgress(progress)
        }
        return null
    }
}
