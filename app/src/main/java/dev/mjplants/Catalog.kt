package dev.mjplants

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.mjbase.ui.*

fun openLink(context: Context, vm: GardenModel, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        vm.notice = Notice("Не удалось открыть ссылку. Установите браузер.")
    }
}

@Composable
fun Catalog(vm: GardenModel, choose: Boolean, wide: Boolean) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf("") }
    val matches = remember(query, group) { vm.catalog.values.filter { it.matches(query, group) } }
    val context = LocalContext.current
    val active = matches.find { it.id == selected } ?: matches.firstOrNull()
    val list = rememberLazyListState()
    Row(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = list, contentPadding = PaddingValues(20.dp)) {
            item {
                if (choose) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MjIconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Назад", vm::back)
                        Text("Выберите вид", style = type.titleLarge)
                    }
                } else Heading("Справочник")
                Gap(14)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MjField(query, { query = it.take(120) }, "Название или вид", Modifier.weight(1f),
                        leadingIcon = Icons.Outlined.Search)
                    if (query.isNotEmpty()) {
                        MjIconAction(Icons.Outlined.Close, "Очистить поиск", { query = "" })
                    }
                }
                Gap(16)
                if (choose) {
                    SecondaryAction("Добавить вручную", Icons.Outlined.Add) { vm.open("new/") }
                } else {
                    FilterRow(linkedMapOf("" to "Все", "shade" to "Полутень", "bright" to "Рассеянный",
                        "sun" to "Солнце"), group) { group = it }
                }
                Gap(16)
            }
            if (matches.isEmpty()) {
                item {
                    Section("Такого вида пока нет")
                    Text("Попробуйте другое название или добавьте растение со своим графиком.",
                        style = type.bodyLarge, color = palette.onSurfaceVariant)
                    Gap(20)
                    if (!choose) SecondaryAction("Добавить вручную", Icons.Outlined.Add) { vm.open("new/") }
                }
            }
            items(matches, key = { it.id }) { item ->
                ListRow(item.name, item.latin, {
                    when {
                        choose -> vm.open("new/${item.id}")
                        wide -> selected = item.id
                        else -> vm.open("article/${item.id}")
                    }
                }, tint = if (wide && item == active) palette.primary else palette.onSurfaceVariant) {
                    Portrait(item, null, Modifier.size(64.dp))
                }
            }
        }
        if (wide && active != null) {
            VerticalDivider(Modifier.padding(vertical = 24.dp))
            key(active.id) {
                Column(Modifier.weight(1.3f).verticalScroll(rememberScrollState()).padding(28.dp)) {
                    ArticleContent(vm, active)
                    TextButton({ openLink(context, vm, active.source) }) {
                        Text("Источник · NC State Extension")
                    }
                }
            }
        }
    }
}

@Composable
fun Article(vm: GardenModel, species: Species) {
    val context = LocalContext.current
    Page("Справочник", vm::back, action = {
        MjIconAction(Icons.AutoMirrored.Outlined.OpenInNew, "Источник · NC State Extension",
            { openLink(context, vm, species.source) })
    }) { ArticleContent(vm, species) }
}

@Composable
private fun ArticleContent(vm: GardenModel, species: Species) {
    Portrait(species, null, Modifier.fillMaxWidth().height(240.dp).background(palette.surfaceContainerHigh,
        shapes.extraLarge).padding(6.dp))
    Gap(20)
    Heading(species.name, species.latin)
    TextBlock(Icons.Outlined.WaterDrop, "Когда поливать", species.water)
    TextBlock(Icons.Outlined.WbSunny, "Свет", species.light)
    TextBlock(Icons.Outlined.Grass, "Совет по уходу", species.tip)
    Gap(28)
    MjAction("Добавить в сад", { vm.open("new/${species.id}") }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Add)
}

@Composable
fun Sources(vm: GardenModel) {
    val context = LocalContext.current
    Page("О справочнике", vm::back) {
        Gap(20)
        Heading(vm.catalog.size.countText("растение", "растения", "растений"))
        Gap(16)
        Text("Карточки хранятся на устройстве. Ссылки на подробные описания открываются в браузере.")
        Gap(16)
        ListRow("NC State Extension", "Справочник растений", {
            openLink(context, vm, "https://plants.ces.ncsu.edu/")
        }, Icons.AutoMirrored.Outlined.OpenInNew) { Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = palette.primary) }
        ListRow("University of Minnesota", "Как проверять грунт", {
            openLink(context, vm, "https://extension.umn.edu/garden-and-home/yard-and-garden/gardening-in-minnesota/watering-houseplants")
        }, Icons.AutoMirrored.Outlined.OpenInNew) { Icon(Icons.Outlined.WaterDrop, null, tint = palette.primary) }
        Section("О напоминаниях")
        Text("Интервалы задают время проверки. На скорость высыхания влияют свет, грунт и горшок. Сверяйтесь с растением.")
        Gap(20)
        Text("Ботанические иллюстрации созданы с помощью ИИ. Они помогают различать карточки в приложении.",
            style = type.bodyMedium, color = palette.onSurfaceVariant)
        Gap(20)
        Text("Ваши фото, расписание и история хранятся на устройстве. При удалении приложения они будут потеряны.",
            style = type.bodyMedium, color = palette.onSurfaceVariant)
    }
}
