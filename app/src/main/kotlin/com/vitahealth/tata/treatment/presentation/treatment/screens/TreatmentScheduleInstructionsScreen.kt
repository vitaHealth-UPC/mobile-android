package com.vitahealth.tata.treatment.presentation.treatment.screens

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButtonStyle
import com.vitahealth.tata.shared.presentation.designsystem.components.TataCard
import com.vitahealth.tata.shared.presentation.designsystem.components.TataFormField
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataAccentColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataBorder
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataError
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataErrorSurface
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataMuted
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataNavy
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataText
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataBackgroundColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataCardColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTextColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTonalColor
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.TreatmentScheduleInstructionsUiState
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun TreatmentScheduleInstructionsScreen(
    state: TreatmentScheduleInstructionsUiState,
    onScheduleChange: (String) -> Unit,
    onInstructionsChange: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    onReferenceTimeChange: (LocalTime) -> Unit = {},
    onEditPrescribedTimes: () -> Unit = {},
    onAddTime: (LocalTime) -> Unit = {},
    onRemoveTime: (LocalTime) -> Unit = {},
) {
    val context = LocalContext.current
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(tataBackgroundColor())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Crear tratamiento",
            style = MaterialTheme.typography.headlineMedium,
            color = tataTextColor(),
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Para " + state.olderAdultName,
            style = MaterialTheme.typography.bodySmall,
            color = tataMutedColor(),
            modifier = Modifier.padding(top = 4.dp),
        )

        ScheduleProgress(modifier = Modifier.padding(top = 20.dp))

        TataCard(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Text(text = state.treatmentName, color = tataTextColor(), fontWeight = FontWeight.SemiBold)
            Text(
                text = state.medicationLabel,
                color = tataMutedColor(),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = "Dosis: " + state.dosage + ". Frecuencia: " + state.effectiveFrequency,
                color = tataMutedColor(),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        val hours = state.cycleHours
        if (hours != null) {
            val reference = state.referenceTime ?: LocalTime.of(8, 0)
            Text(
                text = "Hora de referencia",
                color = tataTextColor(),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 18.dp),
            )
            TataButton(
                text = reference.format(HourMinute),
                onClick = {
                    pickScheduleTime(context, reference) { onReferenceTimeChange(it) }
                },
                style = TataButtonStyle.Secondary,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                text =
                    if (hours == 24) "La toma diaria será a esta hora."
                    else
                        "Elige una hora de referencia. El intervalo calcula las demás tomas, incluso de madrugada.",
                color = tataMutedColor(),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
            )
            ScheduleTimes(state.times, removable = false, onRemove = {})
            if (hours != 24) {
                TextButton(
                    onClick = onEditPrescribedTimes,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "Editar horarios según la receta",
                        color = tataAccentColor(TataNavy),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        } else {
            Text(
                text = "Horarios",
                color = tataTextColor(),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 18.dp),
            )
            Text(
                text = "Agrega cada horario indicado en la receta. Necesitas al menos uno.",
                color = tataMutedColor(),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            ScheduleTimes(state.times, removable = true, onRemove = onRemoveTime)
            TataButton(
                text = "Agregar horario",
                onClick = {
                    pickScheduleTime(context, state.times.lastOrNull() ?: LocalTime.of(8, 0)) {
                        onAddTime(it)
                    }
                },
                style = TataButtonStyle.Secondary,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        TataFormField(
            label = "Indicaciones",
            value = state.instructions,
            onValueChange = onInstructionsChange,
            placeholder = "Ej. Con agua",
            modifier = Modifier.padding(top = 14.dp),
        )

        state.validatedSchedule?.let { validated ->
            TataCard(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Text(
                    text = "Vista previa de pauta",
                    color = tataTextColor(),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text =
                        validated.schedule.times.joinToString(", ") {
                            it.format(DateTimeFormatter.ofPattern("HH:mm"))
                        },
                    color = tataMutedColor(),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 5.dp),
                )
                if (validated.instructions.value.isNotBlank()) {
                    Text(
                        text = validated.instructions.value,
                        color = tataMutedColor(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }

        state.errorMessage?.let { message ->
            TataCard(
                containerColor = tataTonalColor(TataErrorSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            ) {
                Text(text = message, color = TataError, fontWeight = FontWeight.SemiBold)
            }
        }

        TataButton(
            text = if (state.validatedSchedule == null) "Siguiente" else "Pauta lista",
            enabled = state.validatedSchedule == null,
            onClick = onContinue,
            modifier = Modifier.padding(top = 20.dp),
        )

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun ScheduleProgress(modifier: Modifier = Modifier) {
    val steps = listOf("Datos", "Pauta", "Recordatorios", "Revisar")
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(tataCardColor(), RoundedCornerShape(18.dp))
                .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        steps.forEachIndexed { index, label ->
            val reached = index <= 1
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier =
                        Modifier.size(20.dp)
                            .background(
                                color = if (reached) tataAccentColor(TataNavy) else tataTonalColor(TataBorder),
                                shape = CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (index + 1).toString(),
                        color = if (reached) MaterialTheme.colorScheme.onPrimary else tataMutedColor(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = label,
                    color = if (index == 1) tataTextColor() else tataMutedColor(),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

private val HourMinute: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleTimes(
    times: List<LocalTime>,
    removable: Boolean,
    onRemove: (LocalTime) -> Unit,
    enabled: Boolean = true,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
    ) {
        times.forEach { time ->
            val label = time.format(HourMinute)
            InputChip(
                selected = false,
                onClick = { if (removable) onRemove(time) },
                enabled = enabled,
                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                trailingIcon =
                    if (removable) {
                        {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Quitar hora $label",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else null,
                modifier = Modifier.heightIn(min = 40.dp),
            )
        }
    }
}

internal fun pickScheduleTime(context: Context, initial: LocalTime, onPicked: (LocalTime) -> Unit) {
    TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        )
        .show()
}
