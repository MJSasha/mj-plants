package dev.mjplants

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.mjbase.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

fun openLink(context: Context, vm: GardenModel, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        vm.notice = Notice("Не удалось открыть ссылку. Установите браузер.")
    }
}

@Composable
internal fun Catalog(vm: GardenModel, choose: Boolean, wide: Boolean, match: PlantLabel? = null) {
    var query by rememberSaveable { mutableStateOf(match?.query.orEmpty()) }
    var tab by rememberSaveable { mutableStateOf("home") }
    var group by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    val focus = LocalFocusManager.current
    val typing = term.isNotEmpty() && WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val recent = tab == "recent"
    var page by remember(term, tab) { mutableIntStateOf(0) }
    var retry by remember(term, tab) { mutableIntStateOf(0) }
    var items by remember(term, tab) { mutableStateOf(emptyList<Species>()) }
    var more by remember(term, tab) { mutableStateOf(false) }
    var loading by remember(term, tab) { mutableStateOf(!recent) }
    var offline by remember(term, tab) { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(term, tab, page, retry) {
        if (page == 0) list.scrollToItem(0)
        if (recent || term.length == 1) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        if (term.isNotEmpty() && term != match?.query && page == 0 && retry == 0) delay(600)
        try {
            val result = vm.directory.search(term, page, retry > 0, tab == "all")
            result.data.items.forEach { entry ->
                if (match != null && entry.id.replace('_', ' ').equals(match.query, true)) {
                    vm.rememberSpecies(entry.copy(name = match.title, latin = match.query))
                } else vm.rememberSpecies(entry)
            }
            items = (if (page == 0) result.data.items else items + result.data.items).distinctBy { it.id }
            more = result.data.more
            offline = result.stale
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            offline = true
            more = false
        }
        loading = false
    }
    val visible = if (recent || (offline && items.isEmpty())) {
        vm.catalog.values.filter { it.complete && it.matches(term, if (recent) group else "") }.sortedBy { it.name }
    } else items
    val pending = loading || (recent && vm.readingCache && visible.isEmpty())
    val active = visible.find { it.id == selected } ?: visible.firstOrNull()
    val context = LocalContext.current
    val art = (context.applicationContext as PlantsApp).botanicalArt
    Row(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxHeight(), state = list, contentPadding = PaddingValues(20.dp)) {
            item("search") {
                if (choose) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MjIconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Назад", vm::back)
                        Text(if (match == null) "Выберите вид" else "Уточните вид", style = type.titleLarge)
                    }
                } else Heading("Справочник")
                Gap(14)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MjField(query, { query = it.take(80); selected = "" }, "Название или вид", Modifier.weight(1f),
                        leadingIcon = Icons.Outlined.Search,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }))
                    if (query.isNotEmpty()) MjIconAction(Icons.Outlined.Close, "Очистить поиск", { query = "" })
                }
                Gap(12)
                if (match == null && !typing) {
                    if (vm.scan.configured == true) {
                        SecondaryAction("Определить по фото", Icons.Outlined.PhotoCamera) { vm.open("identify") }
                        Gap(8)
                    }
                    if (choose) TextButton({ vm.open("new/") }, Modifier.fillMaxWidth()) {
                        Text("Добавить вручную")
                    }
                } else if (match != null && !typing) {
                    ListRow("Добавить без справочника", match.title, { vm.open("new/") }) {
                        Portrait(null, vm.scan.photo, Modifier.size(56.dp), pending = true)
                    }
                    val genus = match.query.substringBefore(' ')
                    if (match.query != genus && (term == match.query || term == genus)) {
                        val expanded = term == genus
                        TextButton({
                            query = if (expanded) match.query else genus
                            selected = ""
                        }, Modifier.fillMaxWidth()) {
                            Text(if (expanded) "Найти ${match.query}" else "Все виды рода $genus")
                        }
                    }
                    Gap(8)
                    Text("Сравните с карточками", style = type.titleMedium)
                }
                if (!choose && !typing) {
                    FilterRow(linkedMapOf("home" to "Комнатные", "all" to "Все виды", "recent" to "Просмотренные"), tab) {
                        tab = it
                        selected = ""
                    }
                    if (recent) {
                        Gap(8)
                        FilterRow(linkedMapOf("" to "Весь свет", "shade" to "Полутень", "bright" to "Рассеянный",
                            "sun" to "Солнце"), group) { group = it }
                    }
                }
                Gap(12)
                if (offline && !loading) {
                    Text(if (visible.isEmpty()) "Не удалось загрузить справочник. Проверьте подключение к интернету."
                         else "Нет свежих данных. Показаны сохранённые результаты.", color = palette.onSurfaceVariant)
                    TextButton({ retry++ }) { Text("Повторить") }
                } else if (!recent && !typing) {
                    Text("Поиск через TreeMax и iNaturalist", style = type.bodySmall, color = palette.onSurfaceVariant)
                }
            }
            if (visible.isEmpty() && !pending && !offline) {
                item {
                    Section(when {
                        !recent && term.length == 1 -> "Введите хотя бы две буквы"
                        recent && term.isEmpty() && group.isEmpty() -> "Здесь появятся открытые карточки"
                        else -> "Такого вида пока нет"
                    })
                    Text(if (recent) "Сохранённые карточки можно читать без сети, пока Android не очистит кэш."
                         else "Попробуйте русское, латинское или английское название.",
                         style = type.bodyLarge, color = palette.onSurfaceVariant)
                    Gap(20)
                    if (!choose) SecondaryAction("Добавить вручную", Icons.Outlined.Add) { vm.open("new/") }
                }
            }
            items(visible, key = { "result/" + it.id }) { item ->
                val entry = vm.catalog[item.id] ?: item
                val subtitle = entry.latin.takeUnless { it.equals(entry.name, true) }.orEmpty()
                ListRow(entry.name, subtitle, {
                    focus.clearFocus()
                    if (wide) selected = item.id else vm.open("article/" + item.id)
                }, tint = if (wide && item == active) palette.primary else palette.onSurfaceVariant,
                    selected = if (wide) item == active else null) {
                    if (entry.photoUrl != null || entry.id in art) Portrait(entry, null, Modifier.size(64.dp))
                }
            }
            if (pending) item("pending") { CatalogSkeleton(if (visible.isEmpty()) 5 else 2) }
            if (more && !loading && !offline) {
                item { TextButton({ page++ }, Modifier.fillMaxWidth()) { Text("Показать ещё") } }
            }
        }
        if (wide && active == null && pending) {
            VerticalDivider(Modifier.padding(vertical = 24.dp))
            Box(Modifier.weight(1.3f).padding(28.dp)) { ArticleSkeleton(header = true) }
        } else if (wide && active != null) {
            VerticalDivider(Modifier.padding(vertical = 24.dp))
            key(active.id) {
                Column(Modifier.weight(1.3f).verticalScroll(rememberScrollState()).padding(28.dp)) {
                    ArticleContent(vm, active.id)
                }
            }
        }
    }
}

@Composable
private fun GoogleBadge() {
    Gap(8)
    Image(painterResource(R.drawable.google_translate), "Машинный перевод Google Translate", Modifier.height(16.dp))
}

@Composable
fun Article(vm: GardenModel, id: String) {
    Page("Справочник", vm::back) { key(id) { ArticleContent(vm, id) } }
}

@Composable
private fun ArticleContent(vm: GardenModel, id: String) {
    val context = LocalContext.current
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var offline by remember { mutableStateOf(false) }
    LaunchedEffect(id, retry) {
        loading = true
        try {
            val result = vm.directory.detail(id, retry > 0)
            vm.rememberSpecies(result.data)
            offline = result.stale
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { offline = true }
        loading = false
    }
    val species = vm.catalog[id]
    LaunchedEffect(id, species?.latin, loading) {
        if (!loading && species != null && species.name.none { it in 'А'..'я' }) {
            try {
                vm.directory.localName(species.latin)?.let { vm.rememberSpecies(species.copy(name = it)) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* The botanical name is still valid without localization. */ }
        }
    }
    val original = species?.tip.orEmpty()
    var translated by remember(original) { mutableStateOf("") }
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    var translateAttempt by remember { mutableIntStateOf(0) }
    var translating by remember { mutableStateOf(false) }
    LaunchedEffect(original, translateAttempt, loading) {
        if (loading || original.isEmpty() || !vm.translator.enabled) return@LaunchedEffect
        translating = true
        try {
            if (vm.translator.prepare(translateAttempt > 0)) {
                translated = vm.translator.russian(original)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Original text and numeric care information remain available. */ }
        translating = false
    }
    if (loading && species == null) {
        ArticleSkeleton(header = true)
        return
    }
    if (offline && !loading) {
        Text(if (species?.complete == true) "Карточка из кэша. Обновление недоступно."
             else "Не удалось загрузить условия ухода. Попробуйте ещё раз или найдите растение по другому названию.")
        TextButton({ retry++ }) { Text("Повторить") }
    }
    if (species == null) return
    val showTranslation = !showOriginal && translated.isNotBlank() && translated != original
    if (species.photoUrl != null || species.id in (context.applicationContext as PlantsApp).botanicalArt) {
        Portrait(species, null, Modifier.fillMaxWidth().height(210.dp)
            .background(palette.surfaceContainerHigh, shapes.extraLarge).padding(6.dp))
        Gap(20)
    }
    Heading(species.name, species.latin.takeUnless { it.isBlank() || it.equals(species.name, true) })
    if (loading && !species.complete) {
        Gap(16)
        ArticleSkeleton(header = false)
        return
    }
    if (species.complete) {
        TextBlock(Icons.Outlined.WaterDrop, "Когда поливать",
            species.water.ifBlank { "У этого вида нет указанного интервала. Выберите срок проверки при добавлении." })
        if (species.light.isNotBlank()) TextBlock(Icons.Outlined.WbSunny, "Условия", species.light)
    }
    Gap(20)
    MjAction("Добавить в сад", { vm.open("new/" + id) }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Add)
    if (original.isNotBlank()) {
        TextBlock(Icons.Outlined.Grass, if (showTranslation) "О растении · автоперевод" else "О растении",
            if (showTranslation) translated else original)
        if (showTranslation) {
            GoogleBadge()
            Gap(6)
            Text("В машинном переводе возможны ошибки.", style = type.bodySmall, color = palette.onSurfaceVariant)
        }
        when {
            translated.isNotEmpty() && translated != original -> TextButton({ showOriginal = !showOriginal }) {
                Text(if (showOriginal) "Показать перевод" else "Показать оригинал")
            }
            vm.translator.enabled && translated.isEmpty() && !loading -> {
                Gap(8)
                if (translating) ParagraphSkeleton("Переводим описание на русский язык")
                if (!translating || translateAttempt == 0) {
                    Gap(8)
                    Text("Для первого перевода Google Translate загрузит модель по Wi-Fi (около 30 МБ).",
                        color = palette.onSurfaceVariant, style = type.bodySmall)
                }
                TextButton({ translateAttempt++ }, enabled = !translating || translateAttempt == 0) {
                    Text("Перевести с Google через любую сеть")
                }
            }
        }
    }
    TextButton({ openLink(context, vm, "https://treemax.app/knowledge") }) {
        Text("Источник · TreeMax")
    }
}

@Composable
fun Sources(vm: GardenModel) {
    val context = LocalContext.current
    Page("О справочнике", vm::back) {
        Gap(20)
        Text("Для поиска приложение обращается к TreeMax. Русские и научные названия сверяются с iNaturalist. " +
            "Расписание и журнал остаются на устройстве.")
        Gap(12)
        Text("Результаты поиска обновляются через 6 часов, карточки — через сутки при следующем открытии. " +
            "Копии в кэше доступны без сети, пока Android их не удалит.")
        Gap(12)
        Text("Google Translate переводит английский текст на устройстве. Перевод и сведения об уходе могут содержать ошибки.")
        Gap(12)
        Text("После подтверждения Pl@ntNet получает копию снимка без геометки. " +
            "После выбора варианта в справочник уходит название. Результат стоит перепроверить.")
        listOf("Pl@ntNet" to "https://my.plantnet.org/",
            "TreeMax" to "https://treemax.app/knowledge", "iNaturalist" to "https://www.inaturalist.org/",
            "Google Translate" to "https://cloud.google.com/translate").forEach { (name, link) ->
            ListRow(name, link.substringAfter("https://").substringBefore('/'), {
                openLink(context, vm, link)
            }, Icons.AutoMirrored.Outlined.OpenInNew) { Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = palette.primary) }
        }
        Section("О напоминаниях")
        Text("Интервал задаёт срок проверки грунта. Учитывайте горшок, свет и сезон. Сохранённый график меняется только по вашему выбору.")
        Gap(16)
        Text("Фотографии из TreeMax дополняют иллюстрации MJ Plants, созданные с помощью ИИ. При удалении приложения личный сад и его фотографии будут потеряны.",
            style = type.bodyMedium, color = palette.onSurfaceVariant)
    }
}
