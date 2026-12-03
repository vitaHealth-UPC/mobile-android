package com.vitahealth.tata.treatment.presentation.treatment.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.vitahealth.tata.shared.presentation.designsystem.components.TataButton

private enum class DoseUnit(val es: String, val en: String, val splits: Boolean = false) {
    TABLET("tableta", "tablet", true),
    CAPSULE("cápsula", "capsule"),
    DROP("gota", "drop"),
    MILLILITER("ml", "ml"),
    SACHET("sobre", "sachet", true),
    PUFF("inhalación", "puff");

    fun label(english: Boolean, plural: Boolean): String {
        val singular = if (english) en else es
        return when {
            !plural || this == MILLILITER -> singular
            !english && this == PUFF -> "inhalaciones"
            else -> singular + "s"
        }
    }
}

@Composable
internal fun TreatmentDosePicker(value: String, enabled: Boolean = true, onValueChange: (String) -> Unit) {
    val english = LocalConfiguration.current.locales[0].language == "en"
    var open by rememberSaveable { mutableStateOf(false) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var halves by rememberSaveable { mutableStateOf(2) }
    var unit by rememberSaveable { mutableStateOf(DoseUnit.TABLET) }
    fun select(dose: String) {
        onValueChange(dose)
        open = false
    }
    OutlinedButton(
        onClick = { open = true; custom = false },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(value.ifBlank { if (english) "Select dose" else "Seleccionar dosis" }) }

    if (open) {
        TreatmentPickerPanel(onDismiss = { open = false }) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(if (english) "Dose" else "Dosis")
                if (!custom) {
                    val tablet = DoseUnit.TABLET.label(english, false)
                    val capsule = DoseUnit.CAPSULE.label(english, false)
                    val common = listOf("½ $tablet", "1 $tablet", "2 ${DoseUnit.TABLET.label(english, true)}", "1 $capsule")
                    common.forEach { option ->
                        TextButton(onClick = { select(option) }, modifier = Modifier.fillMaxWidth()) { Text(option) }
                    }
                    TextButton(onClick = { custom = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (english) "Custom dose" else "Dosis personalizada")
                    }
                } else {
                    val increment = if (unit.splits) 1 else 2
                    val amount = when {
                        halves == 1 -> "½"
                        halves % 2 != 0 -> "${halves / 2} ½"
                        else -> (halves / 2).toString()
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { halves -= increment }, enabled = halves > increment) { Text("−") }
                        Text(amount)
                        TextButton(onClick = { halves += increment }, enabled = halves + increment <= 40) { Text("+") }
                    }
                    DoseUnit.entries.forEach { option ->
                        FilterChip(
                            selected = unit == option,
                            onClick = {
                                unit = option
                                if (!option.splits && halves % 2 != 0) halves++
                            },
                            label = { Text(option.label(english, false)) },
                        )
                    }
                    val dose = "$amount ${unit.label(english, halves > 2)}"
                    TataButton(if (english) "Use $dose" else "Usar $dose", { select(dose) })
                }
            }
        }
    }
}
