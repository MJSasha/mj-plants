package dev.mjplants

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import java.nio.channels.FileChannel
import kotlin.math.exp

internal data class Prediction(val choices: List<Int>, val uncertain: Boolean)

// Preserve only plausible alternatives. A classifier always produces a winner, even outside its domain.
internal fun rankPlants(logits: FloatArray): Prediction {
    require(logits.size == plantLabels.size && logits.all { it.isFinite() })
    val max = logits.max()
    val weights = logits.map { exp((it - max).toDouble()) }
    val total = weights.sum()
    val ranked = weights.indices.sortedByDescending { weights[it] }.distinctBy { plantLabels[it].query }
    val choices = ranked.take(3).filter { it == ranked.first() || weights[it] / total >= 0.03 }
    val uncertain = 1 / total < 0.4 || weights[ranked[1]] > 0.8
    return Prediction(choices, uncertain)
}

private const val SIDE = 224
private const val AREA = SIDE * SIDE
private val inferenceLock = Mutex()

// The input is an oriented, size-limited copy made by importPhoto. Crop the same central
// square as resizing the short edge to 256 and taking 224 pixels, without an extra resize.
private fun input(bitmap: Bitmap): FloatBuffer? {
    val edge = minOf(bitmap.width, bitmap.height) * SIDE / 256
    if (edge < 80) return null
    val crop = Bitmap.createBitmap(bitmap, (bitmap.width - edge) / 2, (bitmap.height - edge) / 2, edge, edge)
    val scaled = crop.scale(SIDE, SIDE)
    val pixels = IntArray(AREA)
    scaled.getPixels(pixels, 0, SIDE, 0, 0, SIDE, SIDE)
    if (scaled !== crop) scaled.recycle()
    if (crop !== bitmap) crop.recycle()
    val values = FloatArray(3 * AREA)
    var sum = 0.0
    var squares = 0.0
    for ((i, color) in pixels.withIndex()) {
        val r = color shr 16 and 255
        val g = color shr 8 and 255
        val b = color and 255
        val light = (r + 2 * g + b) / 4.0
        sum += light
        squares += light * light
        values[i] = (r / 255f - .485f) / .229f
        values[i + AREA] = (g / 255f - .456f) / .224f
        values[i + AREA * 2] = (b / 255f - .406f) / .225f
    }
    // A nearly uniform or badly exposed frame should prompt a retake.
    val mean = sum / AREA
    if (mean !in 12.0..246.0 || squares / AREA - mean * mean < 64.0) return null
    return FloatBuffer.wrap(values)
}

internal suspend fun identifyPlant(context: Context, photo: File): Prediction? = withContext(Dispatchers.Default) {
    inferenceLock.withLock {
        val bitmap = checkNotNull(BitmapFactory.decodeFile(photo.path))
        val pixels = try { input(bitmap) } finally { bitmap.recycle() }
        if (pixels == null) return@withLock null
        val model = context.assets.openFd("models/verdant-110.onnx").use { asset ->
            asset.createInputStream().use {
                it.channel.map(FileChannel.MapMode.READ_ONLY, asset.startOffset, asset.length)
            }
        }
        val env = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            options.setInterOpNumThreads(1)
            env.createSession(model, options).use { session ->
                OnnxTensor.createTensor(env, pixels, longArrayOf(1, 3, 224, 224)).use { tensor ->
                    session.run(mapOf("pixel_values" to tensor)).use { result ->
                        rankPlants((result[0].value as Array<*>).single() as FloatArray)
                    }
                }
            }
        }
    }
}
