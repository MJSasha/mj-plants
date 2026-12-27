package dev.mjplants

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.mjbase.ui.*
import dev.mjbase.ui.updates.MjUpdatesPreferenceLink
import java.time.LocalTime

@Composable
fun Settings(vm: GardenModel, garden: Garden) {
    var chooseTheme by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val picker = pickerContext()
    var permitted by remember { mutableStateOf(notificationsAvailable(ctx)) }
    LifecycleResumeEffect(Unit) {
        permitted = notificationsAvailable(ctx)
        onPauseOrDispose { }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Heading("Настройки")
        Gap(32)
        MjPreferenceCard("Уход", Icons.Outlined.Grass) {
            MjPreferenceToggle("Напоминания", garden.reminders && permitted, {
                if (it && !permitted) vm.offerReminder = true
                else vm.change { state -> state.copy(reminders = it, prompted = true) }
            }, value = if (garden.reminders && !permitted) "Запрещены в Android" else "Одна сводка на день",
                icon = Icons.Outlined.NotificationsNone)
            MjPreferenceDivider()
            MjPreferenceLink("Время", "${garden.time} · местное время", Icons.Outlined.Schedule, {
                TimePickerDialog(picker, { _, hour, minute ->
                    vm.change { it.copy(time = LocalTime.of(hour, minute)) }
                }, garden.time.hour, garden.time.minute, true).show()
            })
        }
        Gap(24)
        MjPreferenceCard("Приложение", Icons.Outlined.Settings) {
            MjPreferenceLink("Тема", garden.theme.title, Icons.Outlined.WbSunny, { chooseTheme = true })
            MjPreferenceDivider()
            MjPreferenceLink("Pl@ntNet", if (vm.scan.configured == true) "Ключ сохранён" else "Определение по фото",
                Icons.Outlined.PhotoCamera, { vm.open("plantnet") })
            MjPreferenceDivider()
            MjUpdatesPreferenceLink(vm.updates, { vm.open("updates") })
            MjPreferenceDivider()
            MjPreferenceLink("О справочнике", "Данные и иллюстрации", Icons.Outlined.Info, { vm.open("sources") })
        }
    }
    if (chooseTheme) AlertDialog(
        onDismissRequest = { chooseTheme = false }, title = { Text("Тема") },
        text = {
            Column {
                Theme.entries.forEach { mode ->
                    val selected = mode == garden.theme
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .selectable(selected, role = Role.RadioButton, onClick = {
                            chooseTheme = false
                            vm.change { it.copy(theme = mode) }
                        }), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected, null)
                        Text(mode.title, Modifier.padding(start = 16.dp))
                    }
                }
            }
        }, confirmButton = { TextButton({ chooseTheme = false }) { Text("Закрыть") } },
    )
}

@Composable
fun ReminderPrompt(vm: GardenModel) {
    val context = LocalContext.current
    var denied by rememberSaveable { mutableStateOf(false) }
    fun enable() {
        vm.change { it.copy(reminders = true, prompted = true) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it && notificationsAvailable(context)) enable() else denied = true
    }
    if (vm.offerReminder) AlertDialog(
        onDismissRequest = { vm.offerReminder = false },
        title = { Text("Напоминать об уходе?") },
        text = { Text("В дни с делами придёт одна сводка около ${vm.garden?.time}. Изменить время можно в настройках.") },
        confirmButton = {
            TextButton({
                vm.offerReminder = false
                if (notificationsAvailable(context)) enable()
                else if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else denied = true
            }) { Text("Включить") }
        },
        dismissButton = { TextButton({ vm.offerReminder = false }) { Text("Позже") } },
    )
    val systemSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (notificationsAvailable(context)) enable()
    }
    if (denied) AlertDialog(
        onDismissRequest = { denied = false }, title = { Text("Уведомления отключены") },
        text = { Text("Разрешите MJ Plants отправлять уведомления в настройках Android. План ухода по-прежнему доступен на экране «Сегодня».") },
        confirmButton = {
            TextButton({
                denied = false
                systemSettings.launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }) { Text("Открыть настройки Android") }
        },
        dismissButton = { TextButton({ denied = false }) { Text("Позже") } },
    )
}
