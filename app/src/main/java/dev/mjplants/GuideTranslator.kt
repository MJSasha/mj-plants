package dev.mjplants

import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal interface TranslationEngine {
    suspend fun prepare(metered: Boolean)
    suspend fun translate(text: String, toEnglish: Boolean): String
    fun close()
}

private class OnDeviceTranslation : TranslationEngine {
    private fun client(from: String, to: String) = Translation.getClient(
        TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
    )

    private val clients = mutableMapOf<Boolean, Translator>()
    private fun service(toEnglish: Boolean) = clients.getOrPut(toEnglish) {
        val en = TranslateLanguage.ENGLISH
        val ru = TranslateLanguage.RUSSIAN
        if (toEnglish) client(ru, en) else client(en, ru)
    }

    override suspend fun prepare(metered: Boolean) {
        // Both directions use the same Russian language pack.
        val conditions = DownloadConditions.Builder().apply { if (!metered) requireWifi() }.build()
        service(false).downloadModelIfNeeded(conditions).await()
        service(true).downloadModelIfNeeded(conditions).await()
    }

    override suspend fun translate(text: String, toEnglish: Boolean) =
        service(toEnglish).translate(text).await()

    override fun close() = clients.values.forEach { it.close() }
}

internal class GuideTranslator(val enabled: Boolean, private val engine: TranslationEngine = OnDeviceTranslation()) {
    private val translations = LruCache<Pair<Boolean, String>, String>(256)
    var ready by mutableStateOf(false)
        private set

    suspend fun prepare(metered: Boolean) {
        if (!enabled || ready) return
        optional { withTimeoutOrNull(60_000L) { engine.prepare(metered); ready = true } }
    }

    private suspend fun translate(text: String, toEnglish: Boolean): String {
        val key = toEnglish to text
        translations.get(key)?.let { return it }
        currentCoroutineContext().ensureActive()
        val result = engine.translate(text, toEnglish).trim()
        require(result.isNotEmpty())
        translations.put(key, result)
        return result
    }

    suspend fun english(query: String): String? {
        if (!ready || !query.hasRussian()) return null
        return optional {
            translateProse(query, "", true) { translate(it, true) }
                .takeIf { it.any(Char::isLetter) && !it.hasRussian() }
        }
    }

    suspend fun russian(text: String, latin: String): String {
        if (!ready || text.isBlank() || text.hasRussian() || text.equals(latin, true)) return text
        return optional {
            translateProse(text, latin, false) { translate(it, false) }.takeIf { it.hasRussian() }
        } ?: text
    }

    fun close() = engine.close()
}

internal suspend fun <T> optional(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) { throw e }
catch (_: Exception) { null }
