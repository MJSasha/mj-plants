package dev.mjplants

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class CareTest {
    private val now = LocalDate.of(2026, 12, 31).atTime(23, 59)
    private val today = now.toLocalDate()
    private val plant = Plant(name = "Алоэ", check = today.minusDays(20), feed = today.plusDays(1), days = 10)

    @Test fun waterSchedulesFromActualDateAndPreservesFood() {
        val watered = plant.record(ResultKind.Water, now)
        assertEquals(today.plusDays(10), watered.check)
        assertEquals(today, watered.lastWater)
        assertEquals(plant.feed, watered.feed)
        assertTrue(plant.history.isEmpty())
    }

    @Test fun dampDoesNotInventWater() {
        val damp = plant.record(ResultKind.Damp, now)
        assertNull(damp.lastWater)
        assertEquals(today.plusDays(2), damp.check)
        val fast = plant.copy(days = 1).record(ResultKind.Water, now.minusDays(2)).record(ResultKind.Damp, now)
        assertEquals(today.minusDays(2), fast.lastWater)
        assertEquals(today.plusDays(1), fast.check)
        assertEquals(ResultKind.Damp, fast.history.first().kind)
    }

    @Test fun foodIsIndependentAndOptional() {
        assertEquals(today.plusDays(1), plant.record(ResultKind.Later, now).feed)
        assertEquals(today.plusDays(30), plant.record(ResultKind.Feed, now).feed)
        assertEquals(plant.check, plant.record(ResultKind.Feed, now).check)
        assertNull(plant.copy(feed = null).record(ResultKind.Feed, now).feed)
    }

    @Test fun missedTasksAreNotMultiplied() {
        val other = Plant(name = "Алоэ", check = today, feed = today)
        val garden = Garden().save(plant).save(other)
        assertEquals(2, garden.plants.size)
        val tasks = garden.plants.schedule()
        assertEquals(3, tasks.count { it.date <= today })
        assertEquals(plant, tasks.first().plant)
        assertEquals(1, garden.save(other.record(ResultKind.Water, now)).plants.schedule().count { it.date > today && it.care == Care.Soil })
    }

    @Test fun lookupHandlesAliasesAndRussianSpelling() {
        val item = Species("id", "Алоэ", "Aloe vera", "столетник, пёстрое", "sun", "", "", "", "", 10, 1)
        assertTrue(item.matches("  VERA aloe ", "sun"))
        assertTrue(item.matches("пестрое", ""))
        assertTrue(item.matches("столет", ""))
        assertFalse(item.matches("Aloe", "shade"))
        assertFalse(item.matches("Монстера", ""))
    }

    @Test fun russianCounts() {
        assertEquals(listOf("0 дел", "1 дело", "2 дела", "11 дел", "14 дел", "21 дело", "112 дел"),
            listOf(0, 1, 2, 11, 14, 21, 112).map { it.tasksLabel() })
    }

    @Test fun nextSummaryDoesNotRepeatOrWakeWithoutTasks() {
        val morning = now.withHour(8).atZone(ZoneId.of("Europe/Paris"))
        val garden = Garden(listOf(plant), reminders = true)
        assertEquals(today, garden.nextReminder(morning)?.toLocalDate())
        assertEquals(today.plusDays(1), garden.copy(sentOn = today).nextReminder(morning)?.toLocalDate())
        assertEquals(today.plusDays(1), garden.nextReminder(morning.plusHours(2))?.toLocalDate())
        assertNull(garden.copy(reminders = false).nextReminder(morning))
        assertNull(garden.copy(plants = emptyList()).nextReminder(morning))
        val scheduled = garden.copy(plants = listOf(plant.copy(check = today.plusDays(6))))
        assertEquals(today.plusDays(1), scheduled.nextReminder(morning)?.toLocalDate())
    }

    @Test fun dstAndMovingToAnotherZoneKeepLocalDayAndTime() {
        val paris = ZonedDateTime.parse("2026-03-28T14:05:00+01:00[Europe/Paris]")
        val garden = Garden(listOf(plant.copy(check = paris.toLocalDate())), reminders = true, time = LocalTime.of(2, 30))
        assertEquals(3, garden.nextReminder(paris)?.hour)
        val tokyo = paris.withZoneSameInstant(ZoneId.of("Asia/Tokyo"))
        assertEquals(2, garden.nextReminder(tokyo)?.hour)
        assertEquals(30, garden.nextReminder(tokyo)?.minute)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidIntervalRejected() { plant.copy(days = 0) }
}
