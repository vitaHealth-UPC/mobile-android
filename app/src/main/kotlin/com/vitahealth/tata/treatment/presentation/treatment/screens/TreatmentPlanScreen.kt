package com.vitahealth.tata.treatment.presentation.treatment.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vitahealth.tata.R
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
import com.vitahealth.tata.shared.presentation.designsystem.components.TataCard
import com.vitahealth.tata.shared.presentation.designsystem.components.TataFormField
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataLavender
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataMint
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataCardColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTonalColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataBackgroundColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTextColor
import com.vitahealth.tata.treatment.application.workflows.TreatmentPlanRegimen
import com.vitahealth.tata.treatment.domain.model.valueobjects.AdministrationInstructions
import com.vitahealth.tata.treatment.domain.model.valueobjects.Dosage
import com.vitahealth.tata.treatment.domain.model.valueobjects.RegimenCycle
import com.vitahealth.tata.treatment.presentation.treatment.ui.ReviewStepper
import com.vitahealth.tata.treatment.presentation.treatment.ui.TreatmentMealsPicker
import com.vitahealth.tata.treatment.presentation.treatment.ui.TreatmentMedicationPicker
import com.vitahealth.tata.treatment.presentation.treatment.ui.TreatmentDosePicker
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.PlanStep
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.TreatmentPlanViewModel
import java.time.LocalTime

@Composable
internal fun TreatmentPlanScreen(
    factory: TreatmentPlanViewModel.Factory,
    adultName: String,
    onBack: () -> Unit,
    onComplete: () -> Unit,
) {
    val viewModel: TreatmentPlanViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsState()
    val (step, name, delay, regimens) = state
    var choosing by rememberSaveable { mutableStateOf(false) }
    val selected = state.medications.filter { it.id in regimens }
    val locked = state.saving || state.progress.treatmentIds.isNotEmpty()

    fun back() {
        if (state.saving) return
        if (step == PlanStep.DETAILS || locked) onBack()
        else viewModel.setStep(PlanStep.entries[step.ordinal - 1])
    }

    BackHandler { back() }
    if (choosing && !state.loading && !state.catalogFailed) {
        TreatmentMedicationPicker(
            medications = state.medications,
            selectedIds = regimens.keys,
            onDismiss = { choosing = false },
            onConfirm = {
                viewModel.setSelected(it)
                choosing = false
            },
        )
    }
    LaunchedEffect(state.complete) { if (state.complete) onComplete() }
    Column(
        Modifier.fillMaxSize().background(tataBackgroundColor())
            .verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val backLabel = stringResource(R.string.treatment_plan_back)
            TextButton(
                onClick = ::back,
                enabled = !state.saving,
                modifier = Modifier.semantics { contentDescription = backLabel },
            ) { Text("‹", fontSize = 24.sp) }
            Text(
                "Crear tratamiento",
                fontFamily = FontFamily(Font(R.font.tata_serif)),
                fontSize = 29.sp,
                color = tataTextColor(),
            )
        }
        Text("Cuidador · $adultName", color = tataMutedColor())
        ReviewStepper(Modifier, step.ordinal)
        when (step) {
            PlanStep.DETAILS -> {
                TataFormField("Nombre del tratamiento", name, viewModel::setName)
                Text("Medicamentos")
                when {
                    state.loading -> Text("Cargando medicamentos...")
                    state.catalogFailed -> TataButton("Reintentar", viewModel::load)
                    state.medications.isEmpty() -> Text("Agrega un medicamento para crear el tratamiento.")
                    else -> {
                        selected.forEach { medication ->
                            TataCard {
                                Text(medication.name)
                                Text(medication.presentation, color = tataMutedColor())
                                TextButton(
                                    onClick = { viewModel.setSelected(regimens.keys - medication.id) },
                                ) { Text(stringResource(R.string.treatment_plan_remove_medication)) }
                            }
                        }
                        OutlinedButton(onClick = { choosing = true }) {
                            Text(stringResource(R.string.treatment_plan_add_medication))
                        }
                    }
                }
                TataCard { Text(stringResource(R.string.treatment_plan_selection_hint)) }
                TataButton(
                    "Siguiente", { viewModel.setStep(PlanStep.REGIMEN) },
                    enabled = name.isNotBlank() && selected.isNotEmpty() && !state.loading,
                )
            }
            PlanStep.REGIMEN -> {
                selected.forEach { medication ->
                    PlanRegimenCard(
                        medication.name,
                        regimens.getValue(medication.id),
                        reference = LocalTime.parse(state.referenceTimes[medication.id] ?: "08:00"),
                        onReferenceChange = { viewModel.setReferenceTime(medication.id, it.toString()) },
                        onChange = viewModel::setRegimen,
                    )
                }
                TataButton(
                    "Siguiente", { viewModel.setStep(PlanStep.REMINDERS) },
                    enabled = selected.isNotEmpty() && selected.all {
                        val regimen = regimens.getValue(it.id)
                        Dosage.parse(regimen.dose) != null && regimen.scheduledTimes.isNotEmpty() &&
                            AdministrationInstructions.parse(regimen.combinedInstructions) != null
                    },
                )
            }
            PlanStep.REMINDERS -> {
                TataFormField("Avisar después de (min)", delay, viewModel::setDelay, placeholder = "Usar configuración del sistema")
                TataButton(
                    "Revisar", { viewModel.setStep(PlanStep.REVIEW) },
                    enabled = delay.isBlank() || delay.trim().toIntOrNull()?.let { it in 0..1440 } == true,
                )
            }
            PlanStep.REVIEW -> {
                Text(stringResource(R.string.treatment_plan_name), color = tataMutedColor(), fontSize = 11.sp)
                TataCard(Modifier.fillMaxWidth()) { Text(name, color = tataTextColor()) }
                Text(
                    pluralStringResource(R.plurals.treatment_plan_medications, selected.size, selected.size),
                    color = tataMutedColor(),
                    fontSize = 11.sp,
                )
                selected.forEach { medication ->
                    PlanRegimenSummary(
                        medicationName = "${medication.name} ${medication.presentation}",
                        regimen = regimens.getValue(medication.id),
                        active = medication.id in state.progress.activatedMedicationIds,
                        failed = medication.id == state.failedMedicationId,
                    )
                }
                TataCard(Modifier.fillMaxWidth(), containerColor = tataTonalColor(TataLavender)) {
                    Text(stringResource(R.string.treatment_plan_reminders), fontWeight = FontWeight.SemiBold)
                    val minutes = delay.trim().toIntOrNull()
                    Text(
                        if (minutes == null) stringResource(R.string.treatment_plan_default_reminders)
                        else stringResource(R.string.treatment_plan_follow_up_minutes, minutes),
                        color = tataMutedColor(),
                    )
                }
                TataButton(
                    if (state.saving) "Activando..." else if (state.failedMedicationId != null) "Reintentar" else "Activar tratamiento",
                    viewModel::activate,
                    enabled = !state.saving && selected.isNotEmpty(),
                )
                if (!locked) {
                    TextButton(onClick = ::back, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(R.string.treatment_plan_back))
                    }
                }
                val previewTimes = selected.singleOrNull()?.let { regimens.getValue(it.id).scheduledTimes }.orEmpty()
                if (previewTimes.isNotEmpty()) PlanAgendaPreview(previewTimes)
            }
        }
    }
}

/** Displays the configured times for one medication before activation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanAgendaPreview(times: List<String>) {
    TataCard(Modifier.fillMaxWidth(), containerColor = tataTonalColor(TataMint)) {
        Text(
            stringResource(R.string.treatment_plan_agenda_preview),
            color = tataTextColor(),
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            modifier = Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            times.forEach { time ->
                Surface(shape = RoundedCornerShape(12.dp), color = tataCardColor()) {
                    Text(time, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = tataTextColor())
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanRegimenSummary(
    medicationName: String,
    regimen: TreatmentPlanRegimen,
    active: Boolean,
    failed: Boolean,
) {
    val details = buildList {
        add(R.string.treatment_plan_dose to regimen.dose)
        add(R.string.treatment_plan_frequency to regimen.frequency)
        add(R.string.treatment_plan_times to regimen.scheduledTimes.joinToString())
        if (regimen.combinedInstructions.isNotBlank()) {
            add(R.string.treatment_plan_instructions to regimen.combinedInstructions)
        }
    }
    TataCard(Modifier.fillMaxWidth()) {
        Text(medicationName, color = tataTextColor(), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            val width = if (LocalDensity.current.fontScale > 1.28f) maxWidth else (maxWidth - 16.dp) / 2
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                details.forEach { (label, value) ->
                    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(stringResource(label), color = tataMutedColor(), fontSize = 11.sp)
                        Text(value, color = tataTextColor(), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (active) Text(stringResource(R.string.medications_status_active))
        if (failed) Text(stringResource(R.string.treatment_plan_activation_failed))
    }
}

@Composable
private fun PlanRegimenCard(
    medicationName: String,
    regimen: TreatmentPlanRegimen,
    reference: LocalTime,
    onReferenceChange: (LocalTime) -> Unit,
    onChange: (TreatmentPlanRegimen) -> Unit,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val times = regimen.scheduledTimes.map(LocalTime::parse)
    val interval = RegimenCycle.cycleHours(regimen.frequency)
    TataCard {
        Text(medicationName)
        TreatmentDosePicker(regimen.dose) { onChange(regimen.copy(dose = it)) }
        Text("Frecuencia")
        OutlinedButton(onClick = { expanded = true }) { Text(regimen.frequency) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RegimenCycle.options.forEach { frequency ->
                DropdownMenuItem(text = { Text(frequency) }, onClick = {
                    expanded = false
                    val calculated = RegimenCycle.cycleHours(frequency)?.let { RegimenCycle.timesFrom(reference, it) }
                    onChange(regimen.copy(frequency = frequency, scheduledTimes = (calculated ?: times).map(LocalTime::toString)))
                })
            }
        }
        ScheduleTimes(times, removable = interval == null, onRemove = { removed ->
            onChange(regimen.copy(scheduledTimes = (times - removed).map(LocalTime::toString)))
        })
        TextButton(onClick = {
            pickScheduleTime(context, reference) { picked ->
                if (interval != null) onReferenceChange(picked)
                val updated = if (interval == null) (times + picked).distinct().sorted()
                else RegimenCycle.timesFrom(picked, interval)
                onChange(regimen.copy(scheduledTimes = updated.map(LocalTime::toString)))
            }
        }) { Text(if (interval == null) "Agregar horario" else "Hora de referencia: $reference") }
        if (interval != null && interval != 24) {
            TextButton(onClick = { onChange(regimen.copy(frequency = RegimenCycle.PRESCRIBED)) }) {
                Text("Editar horarios según la receta")
            }
        }
        TreatmentMealsPicker(regimen.mealTiming) { onChange(regimen.copy(mealTiming = it)) }
        TataFormField(
            "Indicaciones adicionales (opcional)",
            regimen.instructions,
            { onChange(regimen.copy(instructions = it.take(400))) },
            singleLine = false,
        )
    }
}
