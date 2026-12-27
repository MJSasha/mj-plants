package dev.mjplants

import java.time.LocalDate

/**
 * Two complete, recent cycles are needed. Missed reminders alone say nothing about moisture.
 * Offer a one-day adjustment only for consistent observations. Never change a saved plan here.
 */
fun Plant.suggestedInterval(today: LocalDate): Int? {
    val recent = history.asSequence()
        .filter { it.kind == ResultKind.Water }
        .take(3).map { it.time.toLocalDate() }.toList()
    if (recent.size < 3 || recent.first() > today || recent.first() < today.minusDays(days + 2L)) return null
    val intervals = recent.zipWithNext { end, start -> end.toEpochDay() - start.toEpochDay() }
    if (days > 1 && intervals.all { it == days - 1L }) return days - 1
    if (days >= 365 || intervals.any { it !in (days + 1L)..(days + 2L) }) return null

    val bothDamp = recent.drop(1).all { start ->
        val expected = start.plusDays(days.toLong())
        history.any { it.kind == ResultKind.Damp && it.time.toLocalDate() == expected }
    }
    return if (bothDamp) days + 1 else null
}
