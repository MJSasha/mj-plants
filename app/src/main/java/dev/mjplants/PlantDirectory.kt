package dev.mjplants

import android.util.AtomicFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val HUB = "https://treemax.app/api/v2/knowledge/hub"
private const val TAXA = "https://api.inaturalist.org/v1/taxa"
private const val HOUR = 3_600_000L
private const val MAX_BYTES = 512 * 1024L
private val validId = Regex("[\\p{L}\\p{N}_-]{1,120}")
private val client by lazy {
    OkHttpClient.Builder().followRedirects(false).connectTimeout(3, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS).build()
}

private fun download(url: String): String {
    val request = Request.Builder().url(url).header("Accept", "application/json")
        .header("User-Agent", "MJPlants/1.2 (https://github.com/MJSasha/mj-plants)").build()
    client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        val source = checkNotNull(response.body).source()
        if (source.request(MAX_BYTES + 1)) throw IOException("Response too large")
        return source.readUtf8()
    }
}

data class DirectoryResult<T>(val data: T, val stale: Boolean = false)
data class DirectoryPage(val items: List<Species>, val more: Boolean)
private data class Taxon(val latin: String, val local: String)

// Only validated API responses go into the OS-evictable cache. A failed refresh keeps the old file.
class PlantDirectory(
    private val folder: File,
    private val fetch: (String) -> String = ::download,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private fun file(url: String) = File(folder, UUID.nameUUIDFromBytes(url.toByteArray()).toString())

    @Synchronized
    private fun <T> read(url: String, parse: (JSONObject) -> T): Pair<T, Long>? {
        val file = file(url)
        return try {
            val text = AtomicFile(file).openRead().bufferedReader().use { it.readText() }
            parse(JSONObject(text)) to file.lastModified()
        } catch (_: Exception) { null }
    }

    @Synchronized
    private fun write(url: String, text: String) {
        val file = AtomicFile(file(url))
        val stream = file.startWrite()
        try {
            stream.write(text.toByteArray())
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
        var size = 0L
        folder.listFiles()?.sortedByDescending { it.lastModified() }?.forEach {
            size += it.length()
            if (size > 8 * 1024 * 1024) it.delete()
        }
    }

    private suspend fun <T> request(
        url: String, hours: Int, force: Boolean, parse: (JSONObject) -> T,
    ): DirectoryResult<T> {
        val old = read(url, parse)
        if (!force && old != null && clock() - old.second in 0 until hours * HOUR) {
            return DirectoryResult(old.first)
        }
        try {
            currentCoroutineContext().ensureActive()
            val text = fetch(url)
            currentCoroutineContext().ensureActive()
            val parsed = parse(JSONObject(text))
            try { write(url, text) } catch (_: IOException) { /* The live response still works. */ }
            return DirectoryResult(parsed)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            return DirectoryResult(old?.first ?: throw e, stale = true)
        }
    }

    private suspend fun taxa(input: String, force: Boolean): List<Taxon> {
        val url = TAXA.toHttpUrl().newBuilder().addQueryParameter("q", input)
            .addQueryParameter("locale", "ru").addQueryParameter("iconic_taxa", "Plantae")
            .addQueryParameter("per_page", "12").build().toString()
        return request(url, 24, force) { root ->
            root.taxa().sortedByDescending { it.local.equals(input, ignoreCase = true) }
        }.data
    }

    suspend fun localName(latin: String) = withContext(Dispatchers.IO) {
        if (latin.isBlank()) return@withContext null
        taxa(latin.lowercase(), false).find {
            it.latin.equals(latin, true) && it.local.any { ch -> ch in 'А'..'я' || ch == 'Ё' || ch == 'ё' }
        }?.local
    }

    suspend fun search(query: String, page: Int = 0, force: Boolean = false, all: Boolean = false) = withContext(Dispatchers.IO) {
        val input = query.trim().lowercase().ifBlank { if (all) "" else "houseplant" }
        val names = if (input.any { it in 'а'..'я' || it == 'ё' }) taxa(input, force) else emptyList()
        val term = names.firstOrNull()?.latin ?: input
        val url = "$HUB/catalog".toHttpUrl().newBuilder()
            .addQueryParameter("domain", "tree").apply { if (term.isNotBlank()) addQueryParameter("q", term.lowercase()) }
            .addQueryParameter("locale", "en").addQueryParameter("page", page.toString())
            .addQueryParameter("size", "24").build().toString()
        request(url, 6, force) { root ->
            val array = root.getJSONArray("content")
            val items = List(array.length()) { array.getJSONObject(it) }.mapNotNull { item ->
                val id = item.speciesId() ?: return@mapNotNull null
                val title = item.text("title").ifBlank { return@mapNotNull null }
                val local = names.firstOrNull { it.latin.equals(id.replace('_', ' '), true) }?.local.orEmpty()
                Species(id, local.ifBlank { title }, if (local.isBlank()) "" else id.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    aliases = title, tip = item.text("summary"), photoUrl = item.thumbnail())
            }.distinctBy { it.id }.sortedByDescending {
                when {
                    it.id.replace('_', ' ').equals(term, true) -> 5
                    it.name.equals(input, true) -> 4
                    it.id.startsWith(term.lowercase().replace(' ', '_')) && it.photoUrl != null -> 3
                    it.photoUrl != null -> 2
                    it.name.startsWith(term, true) -> 1
                    else -> 0
                }
            }
            require(array.length() == 0 || items.isNotEmpty())
            DirectoryPage(items, page + 1 < root.getInt("totalPages"))
        }
    }

    private fun detailUrl(id: String): String {
        require(validId.matches(id))
        return "$HUB/tree/species_$id?locale=en"
    }

    suspend fun recent(): List<Species> = withContext(Dispatchers.IO) {
        val names = mutableMapOf<String, String>()
        val profiles = mutableListOf<Species>()
        for (file in folder.listFiles().orEmpty().sortedBy { it.lastModified() }) {
            if (file.name.contains('.')) continue
            currentCoroutineContext().ensureActive()
            try {
                val data = JSONObject(file.readText())
                data.speciesId()?.let { profiles.add(data.profile(it)) }
                if (data.has("results")) data.taxa().forEach {
                    if (it.local.any { ch -> ch in 'А'..'я' || ch == 'ё' }) names[it.latin.lowercase()] = it.local
                }
            } catch (_: Exception) { /* Ignore partial or evicted responses. */ }
        }
        profiles.map { species ->
            val local = names[species.latin.lowercase()]
            if (local == null) species else species.copy(name = local)
        }
    }

    suspend fun detail(id: String, force: Boolean = false) = withContext(Dispatchers.IO) {
        request(detailUrl(id), 24, force) { it.profile(id) }
    }
}

private fun JSONObject.text(key: String) = (opt(key) as? String)?.trim()?.take(3500).orEmpty()
private fun JSONObject.taxa(): List<Taxon> {
    val array = getJSONArray("results")
    return List(array.length()) {
        val item = array.getJSONObject(it)
        Taxon(item.getString("name"), item.text("preferred_common_name"))
    }
}
private fun JSONObject.speciesId() = text("id").takeIf { text("domain") == "tree" && it.startsWith("species_") }
    ?.removePrefix("species_")?.takeIf(validId::matches)
private fun JSONObject.thumbnail() = text("thumbnailUrl").takeIf {
    it.matches(Regex("https://treemax\\.app/media/knowledge/[\\p{L}\\p{N}_-]+\\.(webp|jpg|png)"))
}

private fun JSONObject?.range(key: String, allowed: IntRange): IntRange? {
    val bounds = this?.optJSONObject(key) ?: return null
    val low = (bounds.opt("min") as? Number)?.toInt() ?: return null
    val high = (bounds.opt("max") as? Number)?.toInt() ?: return null
    return (low..high).takeIf { low in allowed && high in allowed && low <= high }
}

private fun IntRange.label() = if (first == last) "$first" else "$first–$last"

internal fun JSONObject.profile(id: String): Species {
    require(speciesId() == id && text("title").isNotBlank())
    val attributes = optJSONObject("attributes")
    val env = attributes?.optJSONObject("environmentProfile")
    val water = attributes?.optJSONObject("careProfile").range("wateringIntervalDays", 1..365)
    val lux = env.range("idealLux", 1..200000)
    val light = listOfNotNull(
        lux?.let { "Освещённость ${it.label()} лк" },
        env.range("temperatureC", -60..70)?.let { "Температура ${it.label()} °C" },
        env.range("humidityPercent", 0..100)?.let { "Влажность воздуха ${it.label()} %" },
    ).joinToString("\n")
    val questions = optJSONArray("qaPairs")
    val guidance = (0 until (questions?.length() ?: 0)).firstNotNullOfOrNull { index ->
        val pair = questions?.optJSONObject(index)
        val question = pair?.optJSONObject("q")?.text("en").orEmpty().lowercase()
        if ("care for" in question || "how to grow" in question || "how often should i water" in question) {
            pair?.optJSONObject("a")?.text("en")?.takeIf { it.isNotBlank() }
        } else null
    }
    val summary = guidance ?: text("summary").ifBlank { attributes?.optJSONObject("llmSummary")?.text("en").orEmpty() }
    require(water != null || light.isNotBlank() || summary.isNotBlank())
    return Species(
        id = id, name = text("title"), latin = attributes?.text("scientificName").orEmpty(),
        aliases = optJSONArray("aliases")?.join(" ").orEmpty(),
        lightGroup = when {
            lux == null -> ""
            lux.last < 5000 -> "shade"
            lux.first >= 25000 -> "sun"
            else -> "bright"
        },
        light = light, days = water?.first,
        water = water?.let {
            val interval = if (it.first == it.last) it.first.daysLabel() else "${it.first}–${it.last.daysLabel()}"
            "Ориентир между поливами — $interval. Сначала проверьте грунт. Если он ещё влажный, отложите полив."
        }.orEmpty(),
        tip = summary, photoUrl = thumbnail(), complete = true,
    )
}
