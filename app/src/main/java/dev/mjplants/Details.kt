package dev.mjplants

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.mjbase.ui.MjAction
import dev.mjbase.ui.MjIconAction

@Composable
private fun WaterHistory(plant: Plant, today: LocalDate) {
    val last = plant.lastWater
    val ink = palette.tertiary
    val large = LocalDensity.current.fontScale > 1.3f
    Column(Modifier.fillMaxWidth().background(palette.tertiaryContainer, shapes.large)
        .padding(16.dp).semantics(mergeDescendants = true) {}) {
        if (last == null) {
            Text("Поливов пока нет", color = ink, style = type.titleMedium)
            return@Column
        }
        val days = ChronoUnit.DAYS.between(last, today).coerceAtLeast(0)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).background(ink, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.WaterDrop, null, Modifier.size(20.dp), tint = palette.onTertiary)
            }
            val bg = palette.tertiaryContainer
            Canvas(Modifier.weight(1f).height(32.dp)) {
                val mid = size.height / 2
                drawLine(ink.copy(alpha = .45f), Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
                if (days in 2..(size.width / 14.dp.toPx()).toLong()) {
                    for (i in 1 until days) {
                        val point = Offset(size.width * i / days, mid)
                        drawCircle(bg, 6.dp.toPx(), point)
                        drawCircle(ink, 4.dp.toPx(), point)
                    }
                }
            }
            Box(Modifier.size(32.dp).background(palette.surface, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Today, null, Modifier.size(20.dp), tint = ink)
            }
        }
        Gap(10)
        val date = last.display(if (last.year == today.year) "d MMMM" else "d MMMM yyyy")
        val start = "Полив $date"
        val end = "Сегодня, ${today.display()}"
        if (large) {
            Text(start, color = ink, style = type.bodyMedium)
            Text(end, color = ink, style = type.bodyMedium)
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(start, Modifier.weight(1f), color = ink, style = type.bodyMedium)
            Text(end, Modifier.weight(1f), color = ink, style = type.bodyMedium, textAlign = TextAlign.End)
        }
        if (days > 0) {
            Gap(4)
            Text("После полива прошло ${days.toInt().daysLabel()}", color = ink, style = type.bodySmall)
        }
    }
}

@Composable
fun Details(vm: GardenModel, plant: Plant, species: Species?) {
    Page("Мой сад", vm::back, action = {
        MjIconAction(Icons.Outlined.Edit, "Изменить растение", { vm.open("edit/${plant.id}") })
    }) {
        Portrait(species, plant.photo, Modifier.fillMaxWidth().height(240.dp))
        Gap(20)
        Heading(plant.name, listOfNotNull(plant.place.takeIf(String::isNotBlank), species?.latin?.takeIf { it.isNotBlank() })
            .joinToString(" · ").ifEmpty { null })
        Gap(16)
        Text("Проверка грунта · ${plant.check.relative(vm.today)}", style = type.bodyMedium, color = palette.tertiary)
        Gap(12)
        MjAction("Проверить грунт", { vm.open("soil/${plant.id}") }, Modifier.fillMaxWidth(), icon = Icons.Outlined.WaterDrop)
        Gap(12)
        if (plant.speciesId != null) {
            ListRow("Как ухаживать", "Свет, полив и совет", { vm.open("article/${plant.speciesId}") }) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = palette.primary)
            }
        }
        val lastEvent = plant.history.firstOrNull()?.let { "${it.kind.label} · ${it.time.toLocalDate().display()}" }
        ListRow("История", lastEvent ?: "Записей пока нет", { vm.open("history/${plant.id}") }) {
            Icon(Icons.Outlined.History, null, tint = palette.primary)
        }
        ListRow("Подкормка", plant.feed?.relative(vm.today) ?: "Напоминания выключены", { vm.open("food/${plant.id}") }) {
            Icon(Icons.Outlined.FilterVintage, null, tint = palette.primary)
        }
    }
}

@Composable
fun CarePage(vm: GardenModel, plant: Plant, species: Species?, soil: Boolean) {
    Page(if (soil) "Проверка грунта" else "Подкормка", vm::back) {
        Portrait(species, plant.photo, Modifier.fillMaxWidth().height(if (soil) 218.dp else 360.dp),
            use = if (soil) PortraitUse.Soil else PortraitUse.Garden)
        Gap(20)
        Heading(plant.name, plant.place.ifBlank { null })
        if (soil) {
            Gap(18)
            WaterHistory(plant, vm.today)
            Section("Грунт просох?")
            Text("Потрогайте землю в горшке. Отметьте полив, только если уже полили растение.",
                color = palette.onSurfaceVariant)
        } else {
            Gap(24)
            Text("Учитывайте фазу роста и инструкцию на упаковке удобрения. Если растение отдыхает, подкормку можно отложить.",
                color = palette.onSurfaceVariant)
        }
        Gap(32)
        MjAction(if (soil) "Полив выполнен" else "Подкормка выполнена",
            { vm.record(plant, if (soil) ResultKind.Water else ResultKind.Feed) },
            Modifier.fillMaxWidth(), enabled = !vm.busy, icon = if (soil) Icons.Outlined.WaterDrop else Icons.Outlined.Done)
        Gap(12)
        SecondaryAction(if (soil) "Ещё влажно" else "Напомнить завтра", Icons.Outlined.Schedule,
            enabled = !vm.busy) { vm.record(plant, if (soil) ResultKind.Damp else ResultKind.Later) }
        if (soil) {
            Gap(8)
            Text("Если влажно, проверим снова ${vm.today.plusDays(plant.dampDelay.toLong()).display()}", Modifier.fillMaxWidth(),
                color = palette.onSurfaceVariant, style = type.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

internal val ResultKind.icon: ImageVector get() = when (this) {
    ResultKind.Water -> Icons.Outlined.WaterDrop
    ResultKind.Feed -> Icons.Outlined.FilterVintage
    ResultKind.Later -> Icons.Outlined.Today
    ResultKind.Damp -> Icons.Outlined.Schedule
}

@Composable
fun History(vm: GardenModel, plant: Plant) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MjIconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Назад", vm::back)
                Text("История", style = type.titleLarge)
            }
            Gap(18)
            ListRow(plant.name, plant.place) {
                Portrait(vm.profile(plant), plant.photo, Modifier.size(80.dp))
            }
            if (plant.history.isEmpty()) {
                Section("Записей пока нет")
                Text("Здесь появятся отметки о проверках, поливе и подкормке.")
            }
        }
        plant.history.groupBy { it.time.toLocalDate().withDayOfMonth(1) }.forEach { (month, events) ->
            item { Section(month.display("LLLL yyyy").replaceFirstChar { it.titlecase(russian) }) }
            items(events) { event ->
                val date = event.time.toLocalDate().display()
                val time = event.time.toLocalTime().withSecond(0).withNano(0)
                ListRow(event.kind.label, "$date · $time") { Icon(event.kind.icon, null, tint = palette.primary) }
            }
        }
    }
}
