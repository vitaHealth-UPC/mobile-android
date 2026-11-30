package com.vitahealth.tata.treatment.domain.model.valueobjects

import java.text.Normalizer
import java.time.LocalTime
import java.util.Locale

/**
 * Frequency labels accepted by the backend and the daily cycle they imply. An interval or a single
 * daily dose is derived from one reference time; other frequencies keep explicit, editable times.
 */
object RegimenCycle {
    const val ONCE_DAILY = "Una vez al día"
    const val DAILY = "Diaria"
    const val PRESCRIBED = "Según indicación médica"

    /** Whole-hour intervals whose doses repeat at the same local times every day. */
    val supportedIntervals = listOf(2, 3, 4, 6, 8, 12)

    /** Choices offered to the caregiver, most common first. */
    val options: List<String> =
        listOf(ONCE_DAILY) + listOf(12, 8, 6, 4, 3, 2).map(::intervalLabel) + listOf(DAILY, PRESCRIBED)

    fun intervalLabel(hours: Int): String = "Cada $hours horas"

    /** Hours between doses, 24 for a single daily dose, or null when times are set explicitly. */
    fun cycleHours(frequency: String): Int? {
        val normalized = normalize(frequency)
        if (normalized == "una vez al dia" || normalized == "cada 24 horas") return 24
        val match = Regex("cada (\\d{1,2}) horas").matchEntire(normalized) ?: return null
        return match.groupValues[1].toInt().takeIf { it in supportedIntervals }
    }

    fun isPrescribed(frequency: String): Boolean = normalize(frequency) == normalize(PRESCRIBED)

    /** Every dose of the day from [reference], sorted: 08:00 every 6 h gives 02, 08, 14, 20. */
    fun timesFrom(reference: LocalTime, hours: Int): List<LocalTime> {
        require(hours == 24 || hours in supportedIntervals)
        val start = reference.withSecond(0).withNano(0)
        return (0 until 24 / hours).map { start.plusHours((it * hours).toLong()) }.distinct().sorted()
    }

    private fun normalize(label: String): String =
        Normalizer.normalize(label.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
}
