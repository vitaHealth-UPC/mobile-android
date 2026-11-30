package com.vitahealth.tata.treatment.presentation.treatment.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vitahealth.tata.treatment.domain.model.valueobjects.RegimenCycle
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton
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
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.TreatmentDoseFrequencyUiState

@Composable
fun TreatmentDoseFrequencyScreen(
    state: TreatmentDoseFrequencyUiState,
    onDosageChange: (String) -> Unit,
    onFrequencyChange: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

        DoseFrequencyProgress(modifier = Modifier.padding(top = 20.dp))

        TataCard(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Text(text = state.treatmentName, color = tataTextColor(), fontWeight = FontWeight.SemiBold)
            Text(
                text = state.medicationLabel,
                color = tataMutedColor(),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        TataFormField(
            label = "Dosis",
            value = state.dosage,
            onValueChange = onDosageChange,
            placeholder = "Ej. 1 comprimido",
            modifier = Modifier.padding(top = 18.dp),
        )
        FrequencyPicker(
            selected = state.frequency,
            onSelected = onFrequencyChange,
            modifier = Modifier.padding(top = 14.dp),
        )

        state.errorMessage?.let { message ->
            TataCard(
                containerColor = tataTonalColor(TataErrorSurface),
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            ) {
                Text(text = message, color = TataError, fontWeight = FontWeight.SemiBold)
            }
        }

        TataButton(
            text = "Siguiente",
            onClick = onContinue,
            modifier = Modifier.padding(top = 20.dp),
        )

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun DoseFrequencyProgress(modifier: Modifier = Modifier) {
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

/** Only backend-supported frequencies can be chosen, so no free-text label is rejected later. */
@Composable
private fun FrequencyPicker(
    selected: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Text(
            text = "Frecuencia",
            color = tataTextColor(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(14.dp),
                color = tataCardColor(),
                border = BorderStroke(1.dp, tataTonalColor(TataBorder)),
                modifier =
                    Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 52.dp).semantics {
                        contentDescription = "Frecuencia: " + selected.ifBlank { "sin elegir" }
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = selected.ifBlank { "Selecciona la frecuencia" },
                        color = if (selected.isBlank()) tataMutedColor() else tataTextColor(),
                        modifier = Modifier.weight(1f),
                    )
                    Text(text = "\u25BE", color = tataMutedColor())
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                RegimenCycle.options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        },
                    )
                }
            }
        }
        Text(
            text =
                when {
                    RegimenCycle.cycleHours(selected) != null ->
                        "En el siguiente paso eliges la hora de referencia y se calculan las tomas."
                    selected.isNotBlank() -> "En el siguiente paso agregas los horarios de la receta."
                    else -> ""
                },
            color = tataMutedColor(),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
