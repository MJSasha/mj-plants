package dev.mjplants

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.mjbase.ui.*
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun PlantEditor(vm: GardenModel, original: Plant?, species: Species?) {
    val creating = original == null
    var name by rememberSaveable { mutableStateOf((original?.name ?: species?.name ?: vm.choice?.title).orEmpty().take(80)) }
    var place by rememberSaveable { mutableStateOf(original?.place.orEmpty()) }
    var photo by rememberSaveable { mutableStateOf(if (creating) vm.scan.photo else original.photo) }
    var days by rememberSaveable { mutableStateOf((original?.days ?: species?.days ?: 7).toString()) }
    var check by rememberSaveable { mutableStateOf(original?.check ?: vm.today) }
    var feedEnabled by rememberSaveable { mutableStateOf(original?.feed != null) }
    var feedDays by rememberSaveable { mutableStateOf((original?.feedDays ?: 30).toString()) }
    var feed by rememberSaveable { mutableStateOf(original?.feed ?: vm.today.plusDays(30)) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var validate by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val invalidName = remember { BringIntoViewRequester() }
    val invalidDays = remember { BringIntoViewRequester() }
    val invalidFood = remember { BringIntoViewRequester() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            picking = true
            try {
                photo = importPhoto(context.applicationContext, uri)
            } catch (_: Exception) {
                vm.notice = Notice("Не удалось открыть фото. Выберите другой файл.")
            } finally {
                picking = false
            }
        }
    }
    fun choosePhoto() = picker.launch(arrayOf("image/*"))
    Page(if (creating) "Новое растение" else "Изменить растение", vm::back, action = {
        if (!creating) MjIconAction(Icons.Outlined.DeleteOutline, "Удалить растение", { confirmDelete = true })
    }) {
        if (picking) {
            PhotoSkeleton(Modifier.align(Alignment.CenterHorizontally).size(144.dp))
        } else if (species == null && photo == null) {
            SecondaryAction("Выбрать фото", Icons.Outlined.AddAPhoto, !picking, ::choosePhoto)
        } else {
            Box(Modifier.align(Alignment.CenterHorizontally), contentAlignment = Alignment.BottomEnd) {
                Portrait(species, photo, Modifier.size(144.dp), pending = photo != original?.photo)
                FilledTonalIconButton(::choosePhoto, Modifier.size(48.dp), enabled = !picking) {
                    Icon(Icons.Outlined.AddAPhoto, "Выбрать фото")
                }
            }
            if (photo != null) TextButton({ photo = null }, Modifier.align(Alignment.CenterHorizontally)) {
                Text("Убрать фото")
            }
        }
        Gap(18)
        MjField(name, { name = it.take(80) }, "Название", Modifier.fillMaxWidth().testTag("name").bringIntoViewRequester(invalidName),
            error = if (validate && name.isBlank()) "Введите название растения" else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
        Gap(12)
        MjField(place, { place = it.take(60) }, "Место", Modifier.fillMaxWidth().testTag("place"))
        Section("Проверка грунта")
        ScheduleFields(days, { days = it }, check, { check = it }, validate, "soil", vm.today, invalidDays)
        Gap(12)
        val hint = remember(original, vm.today) { original?.suggestedInterval(vm.today) }
        if (original != null && hint != null && days.toIntOrNull() == original.days) {
            val reason = if (hint > original.days) {
                "Дважды через ${original.days.daysLabel()} после полива грунт ещё был влажным."
            } else {
                "Два последних интервала между поливами — по ${hint.daysLabel()}."
            }
            Text(reason, style = type.bodyMedium, color = palette.onSurfaceVariant)
            Gap(8)
            SecondaryAction("Проверять через ${hint.daysLabel()}", Icons.Outlined.Schedule) {
                days = hint.toString()
            }
        } else {
            val changed = original != null && days.validInterval()?.let { it != original.days } == true
            Text(if (changed) "Новый интервал начнёт действовать после следующего полива."
                else "Срок можно менять. Перед поливом всегда проверяйте грунт.",
                style = type.bodyMedium, color = palette.onSurfaceVariant)
        }
        Gap(24)
        MjSettingsGroup {
            MjToggle("Подкормка", feedEnabled, { feedEnabled = it },
                description = if (feedEnabled) "По вашему графику" else "Выключена", icon = Icons.Outlined.FilterVintage)
        }
        if (feedEnabled) {
            Gap(12)
            ScheduleFields(feedDays, { feedDays = it }, feed, { feed = it }, validate, "feed", vm.today, invalidFood)
        }
        Gap(28)
        if (vm.busy) ActionSkeleton("Сохраняем растение")
        else MjAction(if (creating) "Добавить в сад" else "Сохранить", {
            validate = true
            val waterInterval = days.validInterval()
            val foodInterval = feedDays.validInterval()
            if (name.isNotBlank() && waterInterval != null && (!feedEnabled || foodInterval != null)) {
                val plant = (original ?: Plant(speciesId = species?.id)).copy(
                    name = name.trim(), place = place.trim(), photo = photo, days = waterInterval, check = check,
                    feedDays = foodInterval ?: 30, feed = feed.takeIf { feedEnabled },
                )
                vm.save(plant, creating)
            } else {
                keyboard?.hide()
                val target = when {
                    name.isBlank() -> invalidName
                    waterInterval == null -> invalidDays
                    else -> invalidFood
                }
                scope.launch {
                    withFrameNanos { }
                    target.bringIntoView()
                }
            }
        }, Modifier.fillMaxWidth().testTag("save"), enabled = !picking)
    }
    if (confirmDelete && original != null) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить «${original.name}»?") },
            text = { Text("История ухода, фото и напоминания для этого растения тоже будут удалены.") },
            confirmButton = {
                TextButton({ confirmDelete = false; vm.delete(original) }) { Text("Удалить", color = palette.error) }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Отмена") } })
    }
}

private fun String.validInterval() = toIntOrNull()?.takeIf { it in 1..365 }

@Composable
private fun ScheduleFields(
    days: String, onDays: (String) -> Unit, date: LocalDate, onDate: (LocalDate) -> Unit,
    validate: Boolean, key: String, today: LocalDate, invalid: BringIntoViewRequester,
) {
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    if (showCalendar) {
        CareCalendar(
            title = if (key == "soil") "Проверка грунта" else "Подкормка",
            date = date,
            today = today,
            dismiss = { showCalendar = false },
            confirm = {
                showCalendar = false
                onDate(it)
            },
        )
    }
    val interval: @Composable (Modifier) -> Unit = { modifier ->
        MjField(days, { onDays(it.filter(Char::isDigit).take(3)) }, "Интервал, дней", modifier.testTag("$key-days").bringIntoViewRequester(invalid),
            error = if (validate && days.validInterval() == null) "От 1 до 365 дней" else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
    }
    val calendar: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton({
            focus.clearFocus()
            keyboard?.hide()
            showCalendar = true
        }, modifier.heightIn(min = 56.dp).testTag("$key-date"), shape = shapes.small,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
            Column {
                Text(if (key == "soil") "Проверка" else "Подкормка", style = type.bodySmall)
                Text(date.relative(today), style = type.bodyLarge)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 348.dp || LocalDensity.current.fontScale > 1.2f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                interval(Modifier.fillMaxWidth())
                calendar(Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                interval(Modifier.weight(1f))
                calendar(Modifier.weight(1f).padding(top = 8.dp))
            }
        }
    }
}
