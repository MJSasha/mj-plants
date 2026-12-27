package dev.mjplants

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class CameraPhotoProvider : FileProvider()

internal class PhotoScan(
    private val context: Context,
    private val saved: SavedStateHandle,
    private val scope: CoroutineScope,
    private val recognize: suspend (Context, String) -> Prediction? = ::recognizePhoto,
) {
    var photo by mutableStateOf(saved.get<String>("scanPhoto"))
        private set
    var prediction by mutableStateOf<Prediction?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var operation: Job? = null
    private val captures get() = File(context.cacheDir, "plant-camera")

    init {
        // After process death, repeat inference from the local copy, never from a stale gallery grant.
        if (!saved.contains("capture") && photo != null) analyze(null)
    }

    fun startCamera(): Uri {
        check(captures.isDirectory || captures.mkdirs())
        val file = File(captures, "${UUID.randomUUID()}.jpg")
        saved["capture"] = file.name
        return cameraUri(file)
    }

    private fun cameraUri(file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.plantphoto", file)

    fun finishCamera(success: Boolean) {
        val file = File(captures, saved.remove<String>("capture") ?: return)
        if (success) {
            analyze(cameraUri(file), file)
        } else {
            discard(file)
            if (photo != null && prediction == null && error == null) analyze(null)
        }
    }

    private fun discard(file: File) {
        scope.launch(Dispatchers.IO) { file.delete() }
    }

    private fun replace(name: String?) {
        photo?.takeUnless { it == name }?.let { discard(File(context.cacheDir, it)) }
        photo = name
        saved["scanPhoto"] = name
        prediction = null
        error = null
    }

    fun clear() {
        operation?.cancel()
        saved.remove<String>("capture")?.let { discard(File(captures, it)) }
        replace(null)
        busy = false
    }

    fun analyze(uri: Uri?, capture: File? = null) {
        if (busy) {
            capture?.let(::discard)
            return
        }
        busy = true
        error = null
        operation = scope.launch {
            try {
                if (uri != null) {
                    val name = try { importPhoto(context, uri) } finally { capture?.let(::discard) }
                    replace(name)
                }
                val source = File(context.cacheDir, checkNotNull(photo))
                if (!withContext(Dispatchers.IO) { source.isFile }) {
                    replace(null)
                    error = "Фото больше недоступно. Выберите его снова."
                    return@launch
                }
                prediction = recognize(context, source.name)
                if (prediction == null) error = "Мало деталей. Снимите листья крупнее при дневном свете."
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = if (photo == null) "Не удалось открыть снимок. Выберите другое фото."
                    else "Распознавание прервалось. Повторите попытку или добавьте растение вручную."
            } catch (_: OutOfMemoryError) {
                error = "Для этого фото не хватает памяти. Выберите снимок меньшего размера."
            } finally {
                if (isActive) busy = false
            }
        }
    }
}
