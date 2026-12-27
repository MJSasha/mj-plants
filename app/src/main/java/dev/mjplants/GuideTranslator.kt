package dev.mjplants

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class GuideTranslator(val enabled: Boolean) {
    private var translator: Translator? = null
    private val translations = android.util.LruCache<String, String>(200)

    suspend fun prepare(metered: Boolean): Boolean {
        if (!enabled) return false
        val service = translator ?: Translation.getClient(TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH).setTargetLanguage(TranslateLanguage.RUSSIAN)
            .build()).also { translator = it }
        val conditions = DownloadConditions.Builder().apply { if (!metered) requireWifi() }.build()
        return withTimeoutOrNull(60_000L) { service.downloadModelIfNeeded(conditions).await(); true } ?: false
    }

    suspend fun russian(text: String): String {
        if (text.isBlank() || text.any { it in 'А'..'я' }) return text
        translations.get(text)?.let { return it }
        val result = checkNotNull(translator).translate(text).await().ifBlank { text }
        translations.put(text, result)
        return result
    }

    fun close() { translator?.close() }
}
