package dev.mjplants

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class IntervalHintTest {
    private val start = LocalDate.of(2026, 12, 21)
    private fun day(offset: Int) = start.plusDays(offset.toLong())
    private fun sample(vararg events: Pair<Int, ResultKind>, days: Int = 7) =
        events.fold(Plant(days = days)) { plant, (d, kind) -> plant.record(kind, day(d).atTime(9, 0)) }
    private val water = ResultKind.Water
    private val damp = ResultKind.Damp

    @Test fun wetterAtBothChecks() {
        val p = sample(0 to water, 7 to damp, 9 to water, 11 to ResultKind.Feed, 16 to damp, 18 to water)
        assertEquals(8, p.suggestedInterval(day(18)))
        assertEquals(7, p.days)
        assertEquals(day(25), p.check)
        assertNull(p.copy(days = 8).suggestedInterval(day(18)))
    }

    @Test fun twoShorterCycles() {
        val p = sample(0 to water, 6 to water, 12 to water)
        assertEquals(6, p.suggestedInterval(day(13)))
        assertNull(p.suggestedInterval(day(40)))
        assertNull(p.suggestedInterval(day(10)))
    }

    @Test fun ignoreHolidaysMissingDataAndNoise() {
        assertNull(sample(0 to water, 6 to water).suggestedInterval(day(6)))
        assertNull(sample(0 to water, 9 to water, 18 to water).suggestedInterval(day(18)))
        assertNull(sample(0 to water, 7 to damp, 9 to water, 18 to water).suggestedInterval(day(18)))
        assertNull(sample(0 to water, 7 to damp, 12 to water, 19 to damp, 21 to water).suggestedInterval(day(21)))
        assertNull(sample(0 to water, 6 to water, 13 to water).suggestedInterval(day(13)))
        assertNull(sample(0 to water, 0 to water, 0 to water, days = 1).suggestedInterval(day(0)))
    }
}
