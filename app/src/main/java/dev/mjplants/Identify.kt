package dev.mjplants

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.mjbase.ui.MjAction

@Composable
internal fun Identify(vm: GardenModel) {
    val scan = vm.scan
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture(), scan::finishCamera)
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scan.analyze(uri)
    }
    val photo = scan.photo
    var reveal by rememberSaveable(photo) { mutableStateOf(false) }
    val result = scan.prediction
    val error = scan.error
    Page("Определить по фото", vm::back) {
        if (scan.busy && photo == null) {
            PhotoSkeleton(Modifier.align(Alignment.CenterHorizontally).size(212.dp))
        } else if (photo == null) {
            Viewfinder()
        } else {
            Portrait(null, photo, Modifier.align(Alignment.CenterHorizontally).size(212.dp), pending = true)
        }
        Gap(22)
        Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
            when {
                scan.busy -> RecognitionSkeleton()
                error != null -> {
                    Text(error, style = type.bodyLarge, color = palette.error)
                    if (photo != null) TextButton({ scan.analyze(null) }) { Text("Повторить распознавание") }
                }
                result == null -> {
                    Text("Снимите одно растение", style = type.headlineSmall)
                    Gap(8)
                    Text("Поместите листья в центр кадра. Лучше всего подойдёт дневной свет и простой фон.",
                        style = type.bodyLarge, color = palette.onSurfaceVariant)
                }
                else -> {
                    Text(if (result.uncertain) "Точно определить не удалось" else "На что похоже",
                        style = type.headlineSmall)
                    Gap(6)
                    Text(if (result.uncertain) "Снимите одно растение с другого ракурса. Поместите листья в центр кадра."
                        else "Выберите название, чтобы сверить фото и узнать об уходе.",
                        style = type.bodyMedium, color = palette.onSurfaceVariant)
                    Gap(4)
                    if (result.uncertain && !reveal) {
                        TextButton({ reveal = true }) { Text("Показать возможные совпадения") }
                    } else result.choices.forEachIndexed { index, id ->
                        val label = plantLabels[id]
                        ListRow(label.title, label.query, { vm.open("match/$id") }) {
                            Icon(Icons.Outlined.Spa, null,
                                tint = if (index == 0 && !result.uncertain) palette.primary else palette.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Gap(24)
        MjAction(if (photo == null) "Сделать фото" else "Снять ещё раз", {
            try {
                camera.launch(scan.startCamera())
            } catch (_: RuntimeException) {
                scan.finishCamera(false)
                vm.notice = Notice("Камера недоступна. Выберите готовый снимок.")
            }
        }, Modifier.fillMaxWidth(), enabled = !scan.busy, icon = Icons.Outlined.PhotoCamera)
        Gap(10)
        SecondaryAction(if (photo == null) "Выбрать фото" else "Выбрать другое фото", Icons.Outlined.Image,
            enabled = !scan.busy) {
            try {
                gallery.launch(arrayOf("image/*"))
            } catch (_: ActivityNotFoundException) {
                vm.notice = Notice("Не удалось открыть выбор фото. Попробуйте снять растение.")
            }
        }
        if (photo != null) TextButton({ vm.open("new/") }, Modifier.fillMaxWidth(), enabled = !scan.busy) {
            Text("Добавить вручную")
        }
        Gap(16)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp), tint = palette.onSurfaceVariant)
            Text("Фото остаётся на устройстве. Модель различает 110 видов и групп растений и может ошибаться.",
                style = type.bodySmall, color = palette.onSurfaceVariant)
        }
    }
}

@Composable
private fun Viewfinder() {
    val focus = palette.primary
    Box(Modifier.fillMaxWidth().height(256.dp).clip(shapes.extraLarge).background(palette.surfaceContainerHigh),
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
