package dev.mjplants

import androidx.compose.foundation.background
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

private fun Plant.lastWaterText() = lastWater?.let { "Полив ${it.display()}" } ?: "Поливов пока нет"

@Composable
fun Details(vm: GardenModel, plant: Plant, species: Species?) {
    Page("Мой сад", vm::back, action = {
        MjIconAction(Icons.Outlined.Edit, "Изменить растение", { vm.open("edit/${plant.id}") })
    }) {
        Portrait(species, plant.photo, Modifier.fillMaxWidth().height(240.dp)
            .background(palette.surfaceContainerHigh, shapes.extraLarge).padding(6.dp))
        Gap(20)
        Heading(plant.name, listOfNotNull(plant.place.takeIf(String::isNotBlank), species?.latin)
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
        Portrait(species, plant.photo, Modifier.align(Alignment.CenterHorizontally)
            .sizeIn(maxWidth = 280.dp).fillMaxWidth().aspectRatio(1f))
        Gap(20)
        Heading(plant.name, listOfNotNull(plant.place.takeIf(String::isNotBlank),
            plant.lastWaterText().takeIf { soil }).joinToString(" · ").ifEmpty { null })
        if (soil) {
            Section("Грунт просох?")
            Text(species?.water?.takeIf { it.isNotBlank() } ?: "Сверьтесь с требованиями вашего растения. Если грунт ещё влажный, перенесите проверку.",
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
            Text("Если влажно, проверим через ${plant.dampDelay.daysLabel()}", Modifier.fillMaxWidth(),
                color = palette.onSurfaceVariant, style = type.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

private val ResultKind.icon: ImageVector get() = when (this) {
    ResultKind.Water -> Icons.Outlined.WaterDrop
    ResultKind.Feed -> Icons.Outlined.FilterVintage
    else -> Icons.Outlined.Schedule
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
