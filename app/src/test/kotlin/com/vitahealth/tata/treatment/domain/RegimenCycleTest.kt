package com.vitahealth.tata.treatment.domain

import com.vitahealth.tata.treatment.domain.model.valueobjects.RegimenCycle
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegimenCycleTest {
    @Test
    fun everySixHoursFromEightIncludesTheOvernightDose() {
        assertEquals(
            listOf("02:00", "08:00", "14:00", "20:00").map(LocalTime::parse),
            RegimenCycle.timesFrom(LocalTime.of(8, 0), 6),
        )
    }

    @Test
    fun everyEightHoursCrossesMidnight() {
        assertEquals(
            listOf("06:50", "14:50", "22:50").map(LocalTime::parse),
            RegimenCycle.timesFrom(LocalTime.of(22, 50), 8),
        )
    }

    @Test
    fun labelsMatchTheBackendCycles() {
        assertEquals(24, RegimenCycle.cycleHours("Una vez al día"))
        assertEquals(6, RegimenCycle.cycleHours("cada 6 horas"))
        assertEquals(12, RegimenCycle.cycleHours("Cada 12 horas"))
        assertNull(RegimenCycle.cycleHours("Cada 5 horas"))
        assertNull(RegimenCycle.cycleHours("Diaria"))
        assertTrue(RegimenCycle.isPrescribed("Segun indicacion medica"))
    }
}
