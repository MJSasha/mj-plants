package dev.mjplants

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.mjbase.ui.MjAction
import dev.mjbase.ui.MjIconAction

@Composable
internal fun PlantNetSettings(vm: GardenModel) {
    Page("Pl@ntNet", vm::back) {
        if (vm.scan.configured == null) ParagraphSkeleton("Проверяем наличие ключа")
        else KeyForm(vm, settings = true)
    }
}

@Composable
private fun KeyForm(vm: GardenModel, settings: Boolean) {
    val scan = vm.scan
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    // Password input deliberately never enters rememberSaveable or the Activity bundle.
    var input by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val existing = scan.configured == true
    val key = input.trim()
    val invalid = key.any { it.isWhitespace() || it.isISOControl() }
    val saveButton = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboardHeight) {
        if (focused && keyboardHeight > 0) saveButton.bringIntoView()
    }
    fun save() {
        if (key.isEmpty() || invalid || scan.savingKey) return
        focus.clearFocus()
        scan.setKey(key) {
            input = ""
            if (settings && vm.route == "plantnet") vm.back()
            vm.notice = Notice("Ключ Pl@ntNet сохранён")
        }
    }
    Text(if (existing) "Ключ сохранён" else "Подключите Pl@ntNet", style = type.headlineSmall)
    Gap(8)
    Text(if (existing) "Чтобы заменить ключ на этом устройстве, введите новый."
        else "Для определения по фото нужен личный API-ключ. Войдите на сайт Pl@ntNet, создайте бесплатный ключ и скопируйте его сюда.",
        style = type.bodyLarge, color = palette.onSurfaceVariant)
    Gap(16)
    SecondaryAction("Получить ключ Pl@ntNet", Icons.AutoMirrored.Outlined.OpenInNew, !scan.savingKey) {
        openLink(context, vm, PLANTNET_KEY_URL)
    }
    Gap(16)
    OutlinedTextField(input, { input = it.take(512) }, Modifier.fillMaxWidth().testTag("plantnet-key")
        .onFocusChanged { focused = it.isFocused },
        label = { Text(if (existing) "Новый API-ключ" else "API-ключ Pl@ntNet") },
        visualTransformation = PasswordVisualTransformation(), singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false,
            imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { save() }),
        isError = invalid, enabled = !scan.savingKey, shape = shapes.medium)
    val error = if (invalid) "Уберите пробелы внутри ключа." else scan.keyError
    Gap(8)
    Text(error ?: "Ключ хранится на этом устройстве в зашифрованном виде.",
        style = type.bodyMedium, color = if (error == null) palette.onSurfaceVariant else palette.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    Gap(20)
    if (scan.savingKey) ParagraphSkeleton("Сохраняем настройки Pl@ntNet")
    else {
        MjAction(if (existing) "Заменить ключ" else "Сохранить ключ", ::save,
            Modifier.fillMaxWidth().bringIntoViewRequester(saveButton), enabled = key.isNotEmpty() && !invalid)
        if (existing) TextButton({ confirm = true }, Modifier.fillMaxWidth()) {
            Text("Удалить ключ", color = palette.error)
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false }, title = { Text("Удалить ключ?") },
        text = { Text("Для определения по фото потребуется снова ввести ключ. Сад и снимки сохранятся.") },
        confirmButton = { TextButton({
            confirm = false
            scan.setKey(null) {
                input = ""
                vm.notice = Notice("Ключ удалён с устройства")
            }
        }) { Text("Удалить", color = palette.error) } },
        dismissButton = { TextButton({ confirm = false }) { Text("Отмена") } },
    )
}

@Composable
internal fun Identify(vm: GardenModel) {
    val scan = vm.scan
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture(), scan::finishCamera)
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scan.select(uri)
    }
    val photo = scan.photo
    val result = scan.prediction
    val error = scan.error
    Page("Определить по фото", vm::back, action = {
        if (scan.configured == true && !scan.busy) {
            MjIconAction(Icons.Outlined.Key, "Ключ Pl@ntNet", { vm.open("plantnet") })
        }
    }) {
        when {
            scan.configured == null -> ParagraphSkeleton("Проверяем наличие ключа")
            scan.configured == false -> {
                if (photo == null) {
                    Viewfinder(144)
                    Gap(20)
                }
                KeyForm(vm, settings = false)
            }
            else -> {
                when {
                    scan.busy && photo == null -> PhotoSkeleton(Modifier.align(Alignment.CenterHorizontally).size(212.dp))
                    photo == null -> Viewfinder(230)
                    else -> Portrait(null, photo, Modifier.align(Alignment.CenterHorizontally).size(212.dp), pending = true, fit = true)
                }
                Gap(20)
                Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                    when {
                        scan.busy -> RecognitionSkeleton()
                        error != null -> {
                            Text(error, color = palette.error, style = type.bodyLarge)
                            Gap(12)
                            if (scan.issue == ScanIssue.Key) {
                                MjAction("Изменить ключ", { vm.open("plantnet") }, Modifier.fillMaxWidth())
                            } else if (photo != null && scan.issue in listOf(ScanIssue.Network, ScanIssue.Limit, ScanIssue.Service)) {
                                MjAction("Повторить распознавание", scan::submit, Modifier.fillMaxWidth())
                            }
                        }
                        result != null -> Matches(vm, result)
                        photo != null -> {
                            Text("Отправить фото в Pl@ntNet?", style = type.headlineSmall)
                            Gap(8)
                            Text("Для распознавания отправим копию снимка без геометки. Проверьте, что в кадре нет личных данных.",
                                style = type.bodyLarge, color = palette.onSurfaceVariant)
                            Gap(18)
                            MjAction("Отправить в Pl@ntNet", scan::submit, Modifier.fillMaxWidth(), icon = Icons.Outlined.Spa)
                        }
                        else -> {
                            Text("Снимите одно растение", style = type.headlineSmall)
                            Gap(8)
                            Text("Снимите листья крупно при дневном свете. Фото отправится в Pl@ntNet только после подтверждения.",
                                style = type.bodyLarge, color = palette.onSurfaceVariant)
                        }
                    }
                }
                if (!scan.busy) {
                    Gap(18)
                    val capture = {
                        try {
                            camera.launch(scan.startCamera())
                        } catch (_: RuntimeException) {
                            scan.finishCamera(false)
                            vm.notice = Notice("Камера недоступна. Выберите готовый снимок.")
                        }
                    }
                    if (photo == null) MjAction("Сделать фото", capture, Modifier.fillMaxWidth(), icon = Icons.Outlined.PhotoCamera)
                    else SecondaryAction("Снять ещё раз", Icons.Outlined.PhotoCamera, onClick = capture)
                    Gap(10)
                    SecondaryAction(if (photo == null) "Выбрать фото" else "Выбрать другое фото", Icons.Outlined.Image) {
                        try {
                            gallery.launch(arrayOf("image/*"))
                        } catch (_: ActivityNotFoundException) {
                            vm.notice = Notice("Не удалось открыть выбор фото. Попробуйте снять растение.")
                        }
                    }
                }
            }
        }
        if (!scan.busy && !scan.savingKey) TextButton({ vm.open("new/") }, Modifier.fillMaxWidth()) {
            Text("Добавить вручную")
        }
    }
}

@Composable
private fun Matches(vm: GardenModel, result: Prediction) {
    Text(if (result.uncertain) "Возможные совпадения" else "На что похоже", style = type.headlineSmall)
    Gap(6)
    Text(if (result.uncertain) "У Pl@ntNet нет уверенного ответа. Сравните варианты или снимите растение с другого ракурса."
        else "Выберите название, чтобы сверить фото и узнать об уходе.",
        style = type.bodyMedium, color = palette.onSurfaceVariant)
    result.choices.forEachIndexed { index, label ->
        ListRow(label.title, label.query.takeUnless { it == label.title }.orEmpty(), { vm.open("match/$index") }) {
            Icon(Icons.Outlined.Spa, null,
                tint = if (index == 0 && !result.uncertain) palette.primary else palette.onSurfaceVariant)
        }
    }
}

@Composable
private fun Viewfinder(height: Int) {
    val focus = palette.primary
    Box(Modifier.fillMaxWidth().height(height.dp).clip(shapes.extraLarge).background(palette.surfaceContainerHigh),
        contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.monstera_deliciosa), null, Modifier.fillMaxSize().padding(12.dp))
        Canvas(Modifier.padding(24.dp).aspectRatio(1f)) {
            val edge = 23.dp.toPx()
            val stroke = 3.dp.toPx()
            repeat(4) { corner ->
                rotate(90f * corner) {
                    drawLine(focus, Offset.Zero, Offset(edge, 0f), stroke, StrokeCap.Round)
                    drawLine(focus, Offset.Zero, Offset(0f, edge), stroke, StrokeCap.Round)
                }
            }
        }
    }
}
