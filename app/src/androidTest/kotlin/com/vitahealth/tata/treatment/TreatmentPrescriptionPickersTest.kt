package com.vitahealth.tata.treatment

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vitahealth.tata.treatment.presentation.treatment.ui.TreatmentDosePicker
import com.vitahealth.tata.treatment.presentation.treatment.ui.TreatmentMealsPicker
import java.util.Locale
import org.junit.Rule
import org.junit.Test

class TreatmentPrescriptionPickersTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun savesHalfUnitDoseAndMoreThanOneMeal() {
        compose.setContent {
            val spanish = Configuration(LocalConfiguration.current).apply {
                setLocale(Locale.forLanguageTag("es-PE"))
            }
            CompositionLocalProvider(LocalConfiguration provides spanish) {
                var dose by remember { mutableStateOf("") }
                var meals by remember { mutableStateOf("") }
                Column {
                    TreatmentDosePicker(dose) { dose = it }
                    TreatmentMealsPicker(meals) { meals = it }
                }
            }
        }

        compose.onNodeWithText("Seleccionar dosis").performClick()
        compose.onNodeWithText("Dosis personalizada").performScrollTo().performClick()
        compose.onNodeWithText("+").performClick()
        compose.onNodeWithText("Usar 1 ½ tabletas").performScrollTo().performClick()
        compose.onNodeWithText("1 ½ tabletas").assertExists()

        compose.onNodeWithText("Con las comidas (opcional)").performClick()
        compose.onNodeWithText("Almuerzo").performScrollTo().performClick()
        compose.onNodeWithText("Aplicar").performScrollTo().performClick()
        compose.onNodeWithText("Durante el desayuno y el almuerzo").assertExists()
    }
}
