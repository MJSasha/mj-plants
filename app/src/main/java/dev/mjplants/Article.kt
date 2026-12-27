package dev.mjplants

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.mjbase.ui.MjAction

internal data class ModelState(val waiting: Boolean, val metered: Boolean, val retry: () -> Unit)

@Composable
internal fun translationModel(translator: GuideTranslator, needed: Boolean): ModelState {
    var attempt by remember { mutableIntStateOf(0) }
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(needed, attempt) {
        if (needed && translator.enabled && !translator.ready) {
            waiting = true
            translator.prepare(attempt > 0)
            waiting = false
        }
    }
    return ModelState(waiting, attempt > 0) { attempt++ }
}

@Composable
internal fun ModelNotice(state: ModelState) {
    Gap(12)
    Column(Modifier.fillMaxWidth().background(palette.surfaceContainerHigh, shapes.large).padding(14.dp)) {
        Text(when {
            state.waiting && state.metered -> "Загружаем модель Google Translate…"
            state.waiting -> "Для первого перевода Google Translate скачает по Wi-Fi около 30 МБ."
            else -> "Перевод пока недоступен. Проверьте подключение к сети."
        }, style = type.bodyMedium, color = palette.onSurfaceVariant)
        if (state.waiting && state.metered) {
            Gap(10)
            ParagraphSkeleton("Загрузка модели перевода")
        } else TextButton(state.retry) {
            Icon(Icons.Outlined.Translate, null)
            Spacer(Modifier.width(8.dp))
            Text("Перевести через любую сеть")
        }
    }
}

@Composable
private fun TreeMaxLink(vm: GardenModel) {
    val context = LocalContext.current
    TextButton({ openLink(context, vm, "https://treemax.app/knowledge") }) {
        Text("TreeMax")
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(20.dp))
    }
}

@Composable
fun Article(vm: GardenModel, id: String) {
    Page("Справочник", vm::back, action = { TreeMaxLink(vm) }) {
        key(id) { ArticleContent(vm, id) }
    }
}

@Composable
internal fun ArticleContent(
    vm: GardenModel, id: String, wide: Boolean = false, modelInSearch: Boolean = false,
) {
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var offline by remember { mutableStateOf(false) }
    LaunchedEffect(id, retry) {
        loading = true
        val result = optional { vm.directory.detail(id, retry > 0) }
        result?.let { vm.rememberSpecies(it.data) }
        offline = result?.stale != false
        loading = false
    }
    val species = vm.catalog[id]
    val translator = vm.translator
    val original = species?.tip.orEmpty()
    val canTranslate = translator.enabled && original.isNotBlank() && !original.hasRussian()
    val needsModel = canTranslate || species?.name?.hasRussian() == false
    val model = translationModel(translator, needsModel && !modelInSearch)
    var translated by remember(original) { mutableStateOf("") }
    var translating by remember(original) { mutableStateOf(false) }
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(id, loading, species?.latin, translator.ready) {
        if (loading || species == null || (species.name.hasRussian() && !species.autoName)) return@LaunchedEffect
        val trusted = optional { vm.directory.localName(species.latin) }
        val name = trusted ?: translator.russian(species.sourceName, species.latin)
        if (name.hasRussian()) vm.rememberSpecies(species.copy(name = name, autoName = trusted == null))
    }
    LaunchedEffect(original, translator.ready, loading, attempt) {
        if (!canTranslate || !translator.ready || loading) return@LaunchedEffect
        translating = true
        translated = translator.russian(original, species?.latin.orEmpty())
        translating = false
    }
    if (loading && species == null) {
        ArticleSkeleton(header = true)
        return
    }
    if (offline && !loading && species?.complete != true) {
        Gap(36)
        Text("Нет данных об уходе", style = type.titleLarge)
        Gap(12)
        Text("Не удалось загрузить карточку. Повторите попытку или найдите растение по другому названию.")
        TextButton({ retry++ }) { Text("Повторить") }
    }
    if (species == null) return
    val hasTranslation = translated.isNotBlank() && translated != original
    val showTranslation = !showOriginal && hasTranslation
    val title = if (showOriginal && species.autoName) species.sourceName else species.name
    val height = if (wide) 210 else if (original.isBlank()) 232 else 178
    Portrait(species, null, Modifier.fillMaxWidth().padding(bottom = 16.dp).height(height.dp),
        use = PortraitUse.Article)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Heading(title, species.latin.takeUnless { it.isBlank() || it.equals(title, true) })
        }
        if (wide) TreeMaxLink(vm)
    }
    if (species.autoName && !showOriginal) GoogleBadge()
    if (loading && !species.complete) {
        Gap(16)
        ArticleSkeleton(header = false)
        return
    }
    if (species.complete) Conditions(species)
    if (offline && species.complete && !loading) {
        Gap(16)
        Row(Modifier.background(palette.surface, shapes.large).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Карточка из кэша. Обновление недоступно.", Modifier.weight(1f), style = type.bodyMedium)
            TextButton({ retry++ }) { Text("Повторить") }
        }
    }
    val addPlant: @Composable () -> Unit = {
        Gap(18)
        MjAction("Добавить в сад", { vm.open("new/" + id) },
            Modifier.widthIn(max = if (wide) 320.dp else 640.dp).fillMaxWidth(), icon = Icons.Outlined.Add)
    }
    if (wide) addPlant()
    if (original.isNotBlank()) {
        Gap(22)
        Text(if (showTranslation) "О растении · автоперевод" else "О растении", style = type.titleMedium)
        Gap(6)
        Text(if (showTranslation) translated else original, style = type.bodyLarge, color = palette.onSurfaceVariant)
        if (showTranslation) {
            GoogleBadge()
            Gap(6)
            Text("В машинном переводе возможны ошибки.", style = type.bodySmall, color = palette.onSurfaceVariant)
        }
        when {
            !translator.ready -> Unit
            translating -> {
                Gap(12)
                ParagraphSkeleton("Переводим описание на русский язык")
            }
            canTranslate && !hasTranslation -> TextButton({ attempt++ }) { Text("Повторить перевод") }
        }
    }
    if (needsModel && !modelInSearch && translator.enabled && !translator.ready) ModelNotice(model)
    if (hasTranslation || species.autoName) {
        TextButton({ showOriginal = !showOriginal }) {
            Icon(Icons.Outlined.Translate, null)
            Spacer(Modifier.width(8.dp))
            Text(if (showOriginal) "Показать перевод" else "Показать оригинал")
        }
    }
    if (!wide) addPlant()
}

@Composable
private fun Conditions(species: Species) {
    val large = LocalDensity.current.fontScale > 1.1f
    if (species.conditions.isNotEmpty()) {
        Gap(22)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (large || maxWidth < 348.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    species.conditions.forEach { (label, value) ->
                        Text(label, style = type.bodyMedium, color = palette.onSurfaceVariant)
                        Text(value, style = type.titleMedium)
                    }
                }
            } else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                species.conditions.forEachIndexed { index, (label, value) ->
                    if (index != 0) VerticalDivider()
                    val weight = when (label) {
                        "Свет" -> 1.14f
                        "Температура" -> 1f
                        else -> .86f
                    }
                    Column(Modifier.weight(weight)) {
                        Text(label, style = type.bodyMedium, color = palette.onSurfaceVariant)
                        Gap(4)
                        Text(value, style = type.titleMedium)
                    }
                }
            }
        }
        Gap(18)
        HorizontalDivider()
    }
    Gap(18)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).background(palette.tertiaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.WaterDrop, null, tint = palette.tertiary)
        }
        Column(Modifier.weight(1f)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Полив", style = type.titleMedium)
                if (species.interval.isNotEmpty()) {
                    Text("Ориентир — ${species.interval}", color = palette.tertiary, style = type.titleSmall)
                }
            }
            Gap(6)
            Text(if (species.interval.isEmpty()) "Интервал не указан. Выберите срок проверки при добавлении."
                else "Сначала проверьте грунт. Если он ещё влажный, отложите полив.",
                color = palette.onSurfaceVariant, style = type.bodyLarge)
        }
    }
}
