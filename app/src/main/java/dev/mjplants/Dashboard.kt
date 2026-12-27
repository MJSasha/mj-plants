package dev.mjplants

import android.animation.ValueAnimator
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.mjbase.ui.MjAction
import dev.mjbase.ui.MjCard
import dev.mjbase.ui.MjChip

@Composable
private fun FirstPlant(canIdentify: Boolean, onAdd: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 680.dp || LocalDensity.current.fontScale > 1.2f
        val available = maxHeight * (if (compact) .25f else .39f)
        val photoHeight = minOf(324.dp, ((maxWidth - 40.dp) / 1.24f).coerceAtLeast(0.dp), available)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Heading("Сегодня")
            Gap(if (compact) 16 else 28)
            Image(painterResource(R.drawable.dew), null, Modifier.fillMaxWidth()
                .height(photoHeight).clip(shapes.extraLarge), contentScale = ContentScale.Crop)
            Gap(if (compact) 20 else 32)
            Text("Добавьте первое растение", style = type.headlineLarge)
            Gap(if (compact) 12 else 16)
            Text(if (canIdentify) "Определите растение по фото, найдите в справочнике или добавьте вручную."
                else "Найдите растение в справочнике или добавьте вручную.",
                style = type.bodyLarge, color = palette.onSurfaceVariant)
            Gap(if (compact) 20 else 28)
            MjAction("Добавить растение", onAdd, Modifier.fillMaxWidth(), icon = Icons.Outlined.Add)
        }
    }
}

@Composable
fun Today(vm: GardenModel, garden: Garden) {
    if (garden.plants.isEmpty()) {
        FirstPlant(canIdentify = vm.scan.configured == true) { vm.open("choose") }
        return
    }
    val today = vm.today
    val (due, future) = remember(garden.plants, today) { garden.plants.schedule().partition { it.date <= today } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        item("overview") {
            Heading("Сегодня", today.display("EEEE, d MMMM").replaceFirstChar { it.titlecase(russian) }) {
                vm.open("choose")
            }
            Gap(20)
            Overview(due, vm.notice?.kind == ResultKind.Water)
        }
        if (due.isNotEmpty()) {
            item("due") { Section("Нужен уход") }
            items(due, key = { "due${it.care}${it.plant.id}" }) { TaskRow(vm, it, true) }
        }
        if (future.isNotEmpty()) {
            item("future") { Section("Дальше") }
            items(future, key = { "next${it.care}${it.plant.id}" }) { TaskRow(vm, it, false) }
        }
    }
}

@Composable
private fun Overview(due: List<Task>, watered: Boolean) {
    val title = when {
        due.isEmpty() -> ""
        due.all { it.care == Care.Soil } -> "Проверка грунта"
        due.all { it.care == Care.Food } -> "Подкормка"
        else -> "Проверка грунта\nи подкормка"
    }
    Box(Modifier.fillMaxWidth().clip(shapes.extraLarge)) {
        Crossfade(watered, Modifier.matchParentSize(), animationSpec = tween(
            if (ValueAnimator.areAnimatorsEnabled()) 220 else 0, easing = LinearOutSlowInEasing,
        ), label = "Полив") { saved ->
            Image(painterResource(if (saved) R.drawable.water_banner else R.drawable.dew), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Color(0xE0111C09), .52f to Color(0x900D1806), 1f to Color(0x140D1607),
        )))
        Crossfade(due.size to title, animationSpec = tween(if (ValueAnimator.areAnimatorsEnabled()) 220 else 0,
            easing = LinearOutSlowInEasing), label = "План на сегодня") { (count, summary) ->
            Column(Modifier.heightIn(min = if (count > 1) 160.dp else 138.dp).padding(horizontal = 22.dp, vertical = 16.dp), verticalArrangement = Arrangement.Center) {
                if (count == 0) {
                    Icon(Icons.Outlined.Done, null, Modifier.size(28.dp), tint = colorResource(R.color.sprout))
                    Gap(4)
                    Text("На сегодня\nвсё", style = type.headlineLarge, color = Color.White)
                } else {
                    Text(count.tasksLabel(), fontSize = 40.sp, lineHeight = 48.sp,
                        fontWeight = FontWeight.Bold, color = Color.White)
                    Gap(20)
                    Text(summary, style = type.bodyLarge, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun TaskRow(vm: GardenModel, task: Task, due: Boolean) {
    val plant = task.plant
    val soil = task.care == Care.Soil
    val subtitle = listOfNotNull(
        if (task.date != vm.today) task.date.relative(vm.today) else null,
        task.care.label, plant.place.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")
    val destination = when {
        !due -> "plant"
        soil -> "soil"
        else -> "food"
    }
    ListRow(plant.name, subtitle, { vm.open("$destination/${plant.id}") },
        trailing = when {
            !due -> Icons.Outlined.Schedule
            soil -> Icons.Outlined.WaterDrop
            else -> Icons.Outlined.FilterVintage
        },
        tint = if (!due) palette.onSurfaceVariant else if (soil) palette.tertiary else palette.primary,
    ) { Portrait(vm.profile(plant), plant.photo, Modifier.size(64.dp)) }
}

@Composable
fun FilterRow(options: Map<String, String>, active: String, select: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) -> MjChip(label, active == id, { select(id) }) }
    }
}

@Composable
fun GardenPage(vm: GardenModel, garden: Garden) {
    val plants = garden.plants
    var place by rememberSaveable { mutableStateOf("") }
    val places = remember(plants) {
        mapOf("" to "Все") + plants.map { it.place }.filter(String::isNotEmpty).distinct().associateWith { it }
    }
    val active = place.takeIf { it in places }.orEmpty()
    val list = plants.filter { active.isEmpty() || it.place == active }
    val large = LocalDensity.current.fontScale > 1.35f
    val columns = GridCells.Adaptive(if (large) 264.dp else 146.dp)
    LazyVerticalGrid(columns, Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Heading("Мой сад", plants.size.countText("растение", "растения", "растений")) { vm.open("choose") }
                if (places.size > 1) {
                    Gap(18)
                    FilterRow(places, active) { place = it }
                }
                if (list.isEmpty()) {
                    Gap(36)
                    Text("Здесь появятся ваши растения", style = type.titleLarge)
                    Gap(12)
                    Text("Добавьте растение и укажите, где оно стоит.", color = palette.onSurfaceVariant)
                    Gap(24)
                    MjAction("Добавить растение", { vm.open("choose") }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Add)
                }
            }
        }
        items(list, key = { it.id }) { plant ->
            MjCard({ vm.open("plant/${plant.id}") }, Modifier.fillMaxWidth()) {
                Portrait(vm.profile(plant), plant.photo, Modifier.fillMaxWidth().aspectRatio(180f / 174f),
                    use = PortraitUse.Card)
                Column(Modifier.padding(12.dp)) {
                    Text(plant.name, style = type.titleMedium)
                    if (plant.place.isNotBlank()) Text(plant.place, style = type.bodyMedium, color = palette.onSurfaceVariant)
                    Gap(4)
                    val next = listOf(plant).schedule().first()
                    val label = if (next.date <= vm.today) {
                        if (next.care == Care.Soil) "Проверить грунт" else "Подкормка"
                    } else {
                        val task = if (next.care == Care.Soil) "Грунт" else "Подкормка"
                        "$task · ${next.date.relative(vm.today)}"
                    }
                    val due = next.date <= vm.today
                    val tint = when {
                        !due -> palette.onSurfaceVariant
                        next.care == Care.Soil -> palette.tertiary
                        else -> palette.primary
                    }
                    val icon = when {
                        !due -> Icons.Outlined.Schedule
                        next.care == Care.Soil -> Icons.Outlined.WaterDrop
                        else -> Icons.Outlined.FilterVintage
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(icon, null, Modifier.size(16.dp), tint = tint)
                        Text(label, style = type.bodyMedium, color = tint,
                            fontWeight = if (due) FontWeight.Medium else FontWeight.Normal)
                    }
                    Gap(4)
                }
            }
        }
    }
}
