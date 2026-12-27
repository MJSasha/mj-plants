package dev.mjplants

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val PLANTNET_KEY_URL = "https://my.plantnet.org/settings/api-key"

internal data class PlantLabel(val title: String, val query: String, val score: Double)
internal data class Prediction(val choices: List<PlantLabel>) {
    val uncertain get() = choices.first().score < 0.4 ||
        (choices.getOrNull(1)?.score ?: 0.0) > choices.first().score * 0.8
}

internal enum class ScanIssue(val message: String) {
    Key("Pl@ntNet не принял ключ. Проверьте его в личном кабинете или укажите новый."),
    Limit("Достигнут лимит Pl@ntNet. Повторите позже или добавьте растение вручную."),
    NoMatch("Pl@ntNet не нашёл растение. Снимите листья крупнее при дневном свете."),
    Image("Pl@ntNet не смог обработать снимок. Выберите другое фото."),
    Network("Нет связи с Pl@ntNet. Проверьте интернет и повторите попытку."),
    Service("Pl@ntNet временно недоступен. Повторите попытку позже."),
}
internal class ScanFailure(val issue: ScanIssue) : IOException()

internal fun issueForStatus(code: Int): ScanIssue? = when (code) {
    200 -> null
    401, 403 -> ScanIssue.Key
    404 -> ScanIssue.NoMatch
    400, 413, 415, 422 -> ScanIssue.Image
    429 -> ScanIssue.Limit
    else -> ScanIssue.Service
}

internal fun parseMatches(text: String): Prediction {
    val results = JSONObject(text).getJSONArray("results")
    val matches = buildList {
        for (i in 0 until results.length()) {
            val result = results.optJSONObject(i) ?: continue
            val species = result.optJSONObject("species") ?: continue
            val latin = (species.opt("scientificNameWithoutAuthor") as? String)?.trim()
                ?.takeIf { it.length in 2..120 && it.any(Char::isLetter) } ?: continue
            val score = result.optDouble("score")
            if (score !in 0.0..1.0) continue
            val names = species.optJSONArray("commonNames")
            val russian = (0 until (names?.length() ?: 0)).firstNotNullOfOrNull { j ->
                (names?.opt(j) as? String)?.trim()?.takeIf { name ->
                    name.length in 2..80 && name.any { it in 'А'..'я' || it == 'ё' || it == 'Ё' }
                }
            }
            add(PlantLabel(russian ?: latin, latin, score))
        }
    }.sortedByDescending { it.score }.distinctBy { it.query.lowercase() }.take(3)
    if (matches.isEmpty()) throw ScanFailure(if (results.length() == 0) ScanIssue.NoMatch else ScanIssue.Service)
    return Prediction(matches)
}

internal class PlantNet(private val client: OkHttpClient = OkHttpClient.Builder()
    .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
    .callTimeout(35, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()) {

    suspend fun identify(photo: File, key: String): Prediction = suspendCancellableCoroutine { continuation ->
        // Pl@ntNet requires the key in the URL. Never forward redirects, expose URLs or log exceptions.
        val url = "https://my-api.plantnet.org/v2/identify/all".toHttpUrl().newBuilder()
            .addQueryParameter("api-key", key)
            .addQueryParameter("lang", "ru")
            .addQueryParameter("nb-results", "3").build()
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("images", "plant.jpg", photo.asRequestBody("image/jpeg".toMediaType()))
            .addFormDataPart("organs", "auto").build()
        val request = Request.Builder().url(url).header("Accept", "application/json").post(body).build()
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(ScanFailure(ScanIssue.Network))
            }

            override fun onResponse(call: Call, response: Response) {
                val result = try {
                    response.use {
                        issueForStatus(it.code)?.let { issue -> throw ScanFailure(issue) }
                        val bodySource = checkNotNull(it.body).source()
                        check(!bodySource.request(512L * 1024 + 1))
                        parseMatches(bodySource.readUtf8())
                    }
                } catch (e: Exception) {
                    val issue = when (e) {
                        is ScanFailure -> e.issue
                        is IOException -> ScanIssue.Network
                        else -> ScanIssue.Service
                    }
                    continuation.resumeWithException(ScanFailure(issue))
                    return
                }
                continuation.resume(result)
            }
        })
    }
}
