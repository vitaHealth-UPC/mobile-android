package com.vitahealth.tata.treatment.presentation.treatment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TreatmentMealsPicker(value: String, enabled: Boolean = true, onValueChange: (String) -> Unit) {
    val english = LocalConfiguration.current.locales[0].language == "en"
    val moments = if (english) listOf("Before", "With", "After")
        else listOf("Antes", "Durante", "Después")
    val meals = if (english) listOf("Breakfast", "Lunch", "Dinner")
        else listOf("Desayuno", "Almuerzo", "Cena")
    val phrases = if (english) listOf("breakfast", "lunch", "dinner")
        else listOf("el desayuno", "el almuerzo", "la cena")
    val label = if (english) "With meals (optional)" else "Con las comidas (opcional)"
    var open by rememberSaveable { mutableStateOf(false) }
    var moment by rememberSaveable { mutableIntStateOf(1) }
    var chosen by rememberSaveable { mutableIntStateOf(1) }
    val selected = phrases.filterIndexed { index, _ -> chosen and (1 shl index) != 0 }
    val conjunction = if (english) " and " else " y "
    val joined = if (selected.size == 1) selected.first()
        else selected.dropLast(1).joinToString(", ") + conjunction + selected.last()
    val prefix = if (english || moment == 1) moments[moment] else moments[moment] + " de"
    val sentence = "$prefix $joined".replace(" de el ", " del ")

    OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(value.ifBlank { label })
    }
    if (open) {
        TreatmentPickerPanel(onDismiss = { open = false }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(label)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    moments.forEachIndexed { index, option ->
                        FilterChip(
                            selected = moment == index,
                            onClick = { moment = index },
                            label = { Text(option) },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    meals.forEachIndexed { index, meal ->
                        val flag = 1 shl index
                        FilterChip(
                            selected = chosen and flag != 0,
                            onClick = { if (chosen != flag) chosen = chosen xor flag },
                            label = { Text(meal) },
                        )
                    }
                }
                Text(sentence)
                TataButton(if (english) "Apply" else "Aplicar", {
                    onValueChange(sentence)
                    open = false
                })
                TextButton(onClick = {
                    onValueChange("")
                    open = false
                }) { Text(if (english) "Clear" else "Quitar indicación") }
            }
        }
    }
}
