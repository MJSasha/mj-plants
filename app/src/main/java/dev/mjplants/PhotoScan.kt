package dev.mjplants

import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID

class CameraPhotoProvider : FileProvider()

internal class PhotoScan(
    private val context: PlantsApp,
    private val saved: SavedStateHandle,
    private val scope: CoroutineScope,
) {
    var configured by mutableStateOf<Boolean?>(null)
        private set
    var savingKey by mutableStateOf(false)
        private set
    var keyError by mutableStateOf<String?>(null)
        private set
    var photo by mutableStateOf(saved.get<String>("scanPhoto"))
        private set
    var prediction by mutableStateOf(saved.get<Bundle>("matches")?.let { bundle ->
        val choices = List(bundle.getInt("size")) { i ->
            PlantLabel(bundle.getString("name$i").orEmpty(), bundle.getString("latin$i").orEmpty(),
                bundle.getDouble("score$i"))
        }
        choices.takeIf { it.isNotEmpty() }?.let(::Prediction)
    })
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var issue by mutableStateOf<ScanIssue?>(null)
        private set
    private var operation: Job? = null
    private val captures get() = File(context.cacheDir, "plant-camera")

    init {
        // Restoring a preview or result never sends a photo or consumes a second request.
        scope.launch {
            configured = try {
                withContext(Dispatchers.IO) { context.plantNetKey.read() != null }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                keyError = "Не удалось прочитать ключ. Сохраните его заново."
                false
            }
        }
    }

    fun setKey(value: String?, onSuccess: () -> Unit) {
        if (configured == null || savingKey || busy) return
        savingKey = true
        keyError = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { context.plantNetKey.write(value) }
                configured = value != null
                if (issue == ScanIssue.Key) {
                    issue = null
                    error = null
                }
                onSuccess()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                keyError = "Не удалось изменить ключ на устройстве. Повторите попытку."
            } finally { savingKey = false }
        }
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
        if (success) select(cameraUri(file), file) else discard(file)
    }

    private fun discard(file: File) {
        scope.launch(Dispatchers.IO) { file.delete() }
    }

    private fun replace(name: String?) {
        photo?.takeUnless { it == name }?.let { discard(File(context.cacheDir, it)) }
        photo = name
        saved["scanPhoto"] = name
        prediction = null
        saved.remove<Bundle>("matches")
        issue = null
        error = null
    }

    fun clear() {
        operation?.cancel()
        saved.remove<String>("capture")?.let { discard(File(captures, it)) }
        replace(null)
        busy = false
    }

    fun select(uri: Uri, capture: File? = null) {
        if (busy) {
            capture?.let(::discard)
            return
        }
        runScan {
            try {
                replace(importPhoto(context, uri))
            } finally {
                capture?.let(::discard)
            }
        }
    }

    fun submit() {
        val name = photo ?: return
        if (configured != true || savingKey || busy || prediction != null) return
        runScan {
            val source = File(context.cacheDir, name)
            if (!withContext(Dispatchers.IO) { source.isFile }) {
                replace(null)
                error = "Фото больше недоступно. Выберите его снова."
                return@runScan
            }
            val key = withContext(Dispatchers.IO) {
                try { context.plantNetKey.read() } catch (_: Exception) { null }
            } ?: throw ScanFailure(ScanIssue.Key)
            val result = context.plantNet.identify(source, key)
            saved["matches"] = Bundle().apply {
                putInt("size", result.choices.size)
                result.choices.forEachIndexed { i, match ->
                    putString("name$i", match.title)
                    putString("latin$i", match.query)
                    putDouble("score$i", match.score)
                }
            }
            prediction = result
        }
    }

    private fun runScan(action: suspend () -> Unit) {
        busy = true
        error = null
        issue = null
        operation = scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ScanFailure) {
                issue = e.issue
                error = e.issue.message
            } catch (_: Exception) {
                error = "Не удалось открыть снимок. Выберите другое фото."
            } catch (_: OutOfMemoryError) {
                error = "Для этого фото не хватает памяти. Выберите снимок меньшего размера."
            } finally {
                if (isActive) busy = false
            }
        }
    }
}
