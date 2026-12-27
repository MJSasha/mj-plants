package dev.mjplants

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class Species(
    val id: String,
    val name: String,
    val latin: String = "",
    val aliases: String = "",
    val lightGroup: String = "",
    val tip: String = "",
    val days: Int? = null,
    val photoUrl: String? = null,
    val complete: Boolean = false,
    val sourceName: String = name,
    val autoName: Boolean = false,
    val conditions: List<Pair<String, String>> = emptyList(),
    val interval: String = "",
) {
    private val keywords = "$name $sourceName $latin $aliases".normalize()
    fun matches(query: String, group: String = "") =
        (group.isEmpty() || group == lightGroup) && query.trim().normalize().split(" ").all(keywords::contains)
}

private fun String.normalize() = lowercase().replace('ё', 'е')

enum class Care(val label: String) {
    Soil("Проверить грунт"), Food("Подкормка")
}

enum class ResultKind(val care: Care, val label: String) {
    Water(Care.Soil, "Полив"), Damp(Care.Soil, "Грунт ещё влажный"),
    Feed(Care.Food, "Подкормка"), Later(Care.Food, "Подкормка отложена"),
}

data class Entry(val kind: ResultKind, val time: LocalDateTime)

data class Plant(
    val id: String = UUID.randomUUID().toString(),
    val speciesId: String? = null,
    val name: String = "",
    val place: String = "",
    val photo: String? = null,
    val days: Int = 7,
    val check: LocalDate = LocalDate.now(),
    val feedDays: Int = 30,
    val feed: LocalDate? = null,
    val history: List<Entry> = emptyList(),
) {
    init { require(days in 1..365 && feedDays in 1..365) }

    val lastWater get() = history.firstOrNull { it.kind == ResultKind.Water }?.time?.toLocalDate()
    val dampDelay get() = minOf(2, days)
    fun record(kind: ResultKind, at: LocalDateTime): Plant {
        val today = at.toLocalDate()
        val updated = when (kind) {
            ResultKind.Water -> copy(check = today.plusDays(days.toLong()))
            ResultKind.Damp -> copy(check = today.plusDays(dampDelay.toLong()))
            ResultKind.Feed -> copy(feed = feed?.let { today.plusDays(feedDays.toLong()) })
            ResultKind.Later -> copy(feed = today.plusDays(1))
        }
        return updated.copy(history = listOf(Entry(kind, at)) + history)
    }
}

data class Task(val plant: Plant, val care: Care, val date: LocalDate)

fun List<Plant>.schedule(): List<Task> = flatMap { plant ->
    listOfNotNull(Task(plant, Care.Soil, plant.check), plant.feed?.let { Task(plant, Care.Food, it) })
}.sortedBy { it.date }

enum class Theme(val title: String) {
    System("Как в системе"), Dark("Тёмная"), Light("Светлая")
}

data class Garden(
    val plants: List<Plant> = emptyList(),
    val theme: Theme = Theme.System,
    val reminders: Boolean = false,
    val prompted: Boolean = false,
    val time: LocalTime = LocalTime.of(9, 0),
    val sentOn: LocalDate? = null,
) {
    fun save(plant: Plant): Garden {
        val existing = plants.indexOfFirst { it.id == plant.id }
        return copy(plants = if (existing < 0) plants + plant else plants.toMutableList().apply { set(existing, plant) })
    }

    // Resolve in the local zone on every run, including a DST gap or a repeated hour.
    fun nextReminder(now: ZonedDateTime): ZonedDateTime? {
        if (!reminders) return null
        val earliest = plants.minOfOrNull { minOf(it.check, it.feed ?: it.check) } ?: return null
        val today = now.toLocalDate()
        val date = maxOf(earliest, today)
        val candidate = date.atTime(time).atZone(now.zone)
        return if (candidate.isAfter(now) && date != sentOn) candidate
        else date.plusDays(1).atTime(time).atZone(now.zone)
    }
}

val russian = Locale.forLanguageTag("ru")
fun LocalDate.display(pattern: String = "d MMMM") = format(DateTimeFormatter.ofPattern(pattern, russian))
fun LocalDate.relative(today: LocalDate) = when (this) {
    today -> "Сегодня"
    today.plusDays(1) -> "Завтра"
    today.minusDays(1) -> "Вчера"
    else -> display(if (year != today.year) "d MMMM yyyy" else "d MMMM")
}

fun Int.countText(one: String, few: String, many: String): String {
    val word = when {
        this % 100 in 11..14 -> many
        this % 10 == 1 -> one
        this % 10 in 2..4 -> few
        else -> many
    }
    return "$this $word"
}

fun Int.tasksLabel() = countText("дело", "дела", "дел")
fun Int.daysLabel() = countText("день", "дня", "дней")
