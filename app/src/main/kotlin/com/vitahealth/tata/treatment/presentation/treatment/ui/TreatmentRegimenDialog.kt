package com.vitahealth.tata.treatment.presentation.treatment.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vitahealth.tata.R
import com.vitahealth.tata.treatment.domain.model.valueobjects.RegimenCycle
import com.vitahealth.tata.treatment.presentation.treatment.screens.ScheduleTimes
import com.vitahealth.tata.treatment.presentation.treatment.screens.pickScheduleTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.TreatmentLifecycleUiState

/** Native editor seeded from the current regimen, retaining typed input after server failure. */
@Composable
internal fun TreatmentRegimenDialog(
    state: TreatmentLifecycleUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String) -> Unit,
) {
    var dose by rememberSaveable(state.treatmentId) { mutableStateOf(state.dosage) }
    var frequency by rememberSaveable(state.treatmentId) { mutableStateOf(state.frequency) }
    var schedule by rememberSaveable(state.treatmentId) { mutableStateOf(state.scheduleText) }
    var frequencyMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    val times = schedule.split(',').mapNotNull { runCatching { LocalTime.parse(it.trim()) }.getOrNull() }
    var reference by rememberSaveable(state.treatmentId) {
        mutableStateOf((times.firstOrNull() ?: LocalTime.of(8, 0)).format(timeFormat))
    }
    val hours = RegimenCycle.cycleHours(frequency)
    fun setTimes(updated: List<LocalTime>) {
        schedule = updated.distinct().sorted().joinToString(", ") { it.format(timeFormat) }
    }
    var instructions by rememberSaveable(state.treatmentId) { mutableStateOf(state.instructions) }
    var delay by
        rememberSaveable(state.treatmentId) {
            mutableStateOf(
                if (state.usesDefaultFollowUp) "" else state.reminderDelayMinutes.toString()
            )
        }
    var submitted by remember { mutableStateOf(false) }
    var lead by rememberSaveable(state.treatmentId) {
        mutableStateOf(state.reminderLeadMinutes.toString())
    }
    LaunchedEffect(submitted, state.isLoading, state.errorMessage) {
        if (submitted && !state.isLoading) {
            if (state.errorMessage == null) onDismiss()
            submitted = false
        }
    }
    AlertDialog(
        onDismissRequest = { if (!state.isLoading) onDismiss() },
        title = { Text("Editar pauta") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    dose,
                    { dose = it },
                    label = { Text("Dosis") },
                    enabled = !state.isLoading,
                )
                Text("Frecuencia", style = MaterialTheme.typography.labelLarge)
                Box {
                    OutlinedButton(
                        onClick = { frequencyMenu = true },
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(frequency) }
                    DropdownMenu(
                        expanded = frequencyMenu,
                        onDismissRequest = { frequencyMenu = false },
                    ) {
                        RegimenCycle.options.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    frequency = option
                                    frequencyMenu = false
                                    RegimenCycle.cycleHours(option)?.let {
                                        setTimes(RegimenCycle.timesFrom(LocalTime.parse(reference), it))
                                    }
                                },
                            )
                        }
                    }
                }
                if (hours != null) {
                    Text("Hora de referencia", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        enabled = !state.isLoading,
                        onClick = {
                            pickScheduleTime(context, LocalTime.parse(reference)) { time ->
                                reference = time.format(timeFormat)
                                setTimes(RegimenCycle.timesFrom(time, hours))
                            }
                        },
                    ) { Text(reference) }
                    Text(
                        if (hours == 24) "La toma diaria será a esta hora."
                        else "El intervalo calcula las demás tomas, incluso de madrugada.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    ScheduleTimes(times, removable = false, onRemove = {})
                    if (hours != 24) {
                        TextButton(
                            enabled = !state.isLoading,
                            onClick = { frequency = RegimenCycle.PRESCRIBED },
                        ) { Text("Editar horarios según la receta") }
                    }
                } else {
                    Text("Horarios", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Agrega cada horario indicado en la receta. Necesitas al menos uno.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    ScheduleTimes(
                        times,
                        removable = true,
                        onRemove = { setTimes(times - it) },
                        enabled = !state.isLoading,
                    )
                    OutlinedButton(
                        enabled = !state.isLoading,
                        onClick = {
                            pickScheduleTime(context, times.lastOrNull() ?: LocalTime.of(8, 0)) {
                                setTimes(times + it)
                            }
                        },
                    ) { Text("Agregar horario") }
                }
                OutlinedTextField(
                    instructions,
                    { instructions = it },
                    label = { Text("Indicaciones") },
                    enabled = !state.isLoading,
                )
                OutlinedTextField(
                    delay,
                    { delay = it },
                    label = { Text("Avisar después de (min)") },
                    supportingText = { Text("Vacío: usar la configuración del sistema.") },
                    enabled = !state.isLoading,
                )
                OutlinedTextField(
                    lead,
                    { lead = it },
                    label = { Text(stringResource(R.string.treatment_reminder_lead_label)) },
                    supportingText = { Text(stringResource(R.string.treatment_reminder_lead_help)) },
                    enabled = !state.isLoading,
                )
                state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !state.isLoading && times.isNotEmpty(),
                onClick = {
                    submitted = true
                    onSave(dose, frequency, schedule, instructions, delay, lead)
                },
            ) {
                Text(if (state.isLoading) "Guardando..." else "Guardar")
            }
        },
        dismissButton = {
            TextButton(enabled = !state.isLoading, onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
