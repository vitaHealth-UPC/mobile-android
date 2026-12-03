package com.vitahealth.tata.treatment

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.pressBack
import com.vitahealth.tata.app.withSpanishAppLocale
import com.vitahealth.tata.shared.presentation.designsystem.accessibility.LocalTataAccessibility
import com.vitahealth.tata.shared.presentation.designsystem.accessibility.TataAccessibility
import com.vitahealth.tata.treatment.domain.model.entities.Medication
import com.vitahealth.tata.treatment.presentation.treatment.ui.TreatmentMedicationPicker
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TreatmentMedicationPickerTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun commitsSelectionOnlyWhenConfirmed() {
        val first = Medication("first", "adult", "Medicamento A", "Tableta", true)
        val second = Medication("second", "adult", "Medicamento B", "Cápsula", true)
        var selected = setOf(first.id)
        compose.setContent {
            val original = LocalContext.current
            val spanish = remember(original) { original.withSpanishAppLocale() }
            CompositionLocalProvider(
                LocalContext provides spanish,
                LocalConfiguration provides spanish.resources.configuration,
                LocalTataAccessibility provides TataAccessibility(reducedMotion = true),
            ) {
                var open by remember { mutableStateOf(false) }
                Button(onClick = { open = true }) { Text("Abrir selección") }
                if (open) {
                    TreatmentMedicationPicker(
                        medications = listOf(first, second),
                        selectedIds = selected,
                        onDismiss = { open = false },
                        onConfirm = {
                            selected = it
                            open = false
                        },
                    )
                }
            }
        }

        compose.onNodeWithText("Abrir selección").performClick()
        compose.onNodeWithText(second.name).performClick()
        pressBack()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.runOnIdle { assertEquals(setOf(first.id), selected) }

        compose.onNodeWithText("Abrir selección").performClick()
        compose.onNodeWithText(second.name).performClick()
        compose.onNodeWithTag("treatment-medication-selection-confirm").performClick()
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.runOnIdle { assertEquals(setOf(first.id, second.id), selected) }
    }
}
