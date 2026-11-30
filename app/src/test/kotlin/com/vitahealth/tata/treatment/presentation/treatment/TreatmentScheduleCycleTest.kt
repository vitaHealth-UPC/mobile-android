package com.vitahealth.tata.treatment.presentation.treatment

import androidx.lifecycle.SavedStateHandle
import com.vitahealth.tata.treatment.application.commands.SetScheduleInstructionsCommandHandler
import com.vitahealth.tata.treatment.domain.model.valueobjects.RegimenCycle
import com.vitahealth.tata.treatment.presentation.treatment.viewmodel.TreatmentScheduleInstructionsViewModel
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TreatmentScheduleCycleTest {
    private fun model(frequency: String, saved: SavedStateHandle = SavedStateHandle()) =
        TreatmentScheduleInstructionsViewModel(
            "caregiver",
            "adult",
            "Rosa",
            "medication",
            "Loratadina",
            "treatment",
            "Alergia",
            "1 tableta",
            frequency,
            SetScheduleInstructionsCommandHandler(),
            saved,
        )

    @Test
    fun anIntervalStartsFromEightAndShowsTheWholeCycle() {
        val model = model("Cada 6 horas")

        assertEquals("02:00, 08:00, 14:00, 20:00", model.state.value.scheduleText)
        assertEquals(LocalTime.of(8, 0), model.state.value.referenceTime)
    }

    @Test
    fun changingTheReferenceRecalculatesEveryDose() {
        val model = model("Cada 8 horas")

        model.onReferenceTimeChange(LocalTime.of(10, 50))

        assertEquals("02:50, 10:50, 18:50", model.state.value.scheduleText)
    }

    @Test
    fun removingTheOvernightDoseRequiresSwitchingToPrescribedTimes() {
        val model = model("Cada 6 horas")

        model.onRemoveTime(LocalTime.of(2, 0))
        assertEquals(4, model.state.value.times.size)

        model.onEditPrescribedTimes()
        model.onRemoveTime(LocalTime.of(2, 0))
        model.continueConfiguration()

        assertEquals(RegimenCycle.PRESCRIBED, model.state.value.effectiveFrequency)
        assertNull(model.state.value.referenceTime)
        assertEquals(
            listOf("08:00", "14:00", "20:00").map(LocalTime::parse),
            model.state.value.validatedSchedule?.schedule?.times,
        )
    }

    @Test
    fun thePrescribedDraftSurvivesRecreation() {
        val saved = SavedStateHandle()
        model("Cada 6 horas", saved).apply {
            onEditPrescribedTimes()
            onRemoveTime(LocalTime.of(2, 0))
        }

        val restored = model("Cada 6 horas", saved)

        assertEquals(RegimenCycle.PRESCRIBED, restored.state.value.effectiveFrequency)
        assertEquals("08:00, 14:00, 20:00", restored.state.value.scheduleText)
    }

    @Test
    fun explicitTimesCanBeAddedForADailyFrequency() {
        val model = model("Diaria")

        model.onAddTime(LocalTime.of(20, 0))
        model.onAddTime(LocalTime.of(8, 0))

        assertEquals("08:00, 20:00", model.state.value.scheduleText)
    }
}
