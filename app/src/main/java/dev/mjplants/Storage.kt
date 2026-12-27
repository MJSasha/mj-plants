package dev.mjplants

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.AtomicFile
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

open class PlantsApp : Application() {
    open val store: GardenStore by lazy { GardenStore(this) }
    val catalog by lazy { loadCatalog(this) }
}

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

fun loadCatalog(context: Context): Map<String, Species> {
    val json = context.assets.open("plants.json").bufferedReader().use { it.readText() }
    val pictures = listOf(
        R.drawable.monstera_deliciosa, R.drawable.ficus_elastica, R.drawable.epipremnum_aureum,
        R.drawable.dracaena_trifasciata, R.drawable.zamioculcas_zamiifolia, R.drawable.aloe_vera,
        R.drawable.crassula_ovata, R.drawable.chlorophytum_comosum, R.drawable.spathiphyllum,
        R.drawable.phalaenopsis, R.drawable.pilea_peperomioides, R.drawable.nephrolepis_exaltata,
        R.drawable.ficus_lyrata, R.drawable.maranta_leuconeura, R.drawable.tradescantia_zebrina,
        R.drawable.anthurium_andraeanum,
    ).associateBy(context.resources::getResourceEntryName)
    return JSONArray(json).objects().associate { item ->
        val id = item.getString("id")
        val picture = pictures.getValue(id)
        id to Species(
            id, item.getString("name"), item.getString("latin"), item.getString("aliases"),
            item.getString("lightGroup"), item.getString("light"), item.getString("water"),
            item.getString("tip"), item.getString("source"), item.getInt("days"), picture,
        )
    }
}

internal fun Garden.encode(): String = JSONObject().apply {
    put("schema", 1)
    put("theme", theme.name)
    put("reminders", reminders)
    put("prompted", prompted)
    put("time", time.toString())
    put("sentOn", sentOn?.toString())
    put("plants", JSONArray(plants.map { p ->
        JSONObject().apply {
            put("id", p.id)
            put("species", p.speciesId)
            put("name", p.name)
            put("place", p.place)
            put("photo", p.photo)
            put("days", p.days)
            put("check", p.check.toString())
            put("feedDays", p.feedDays)
            put("feed", p.feed?.toString())
            put("history", JSONArray(p.history.map {
                JSONObject().put("kind", it.kind.name).put("time", it.time.toString())
            }))
        }
    }))
}.toString()

internal fun decodeGarden(json: String): Garden = with(JSONObject(json)) {
    require(getInt("schema") == 1)
    Garden(
        theme = Theme.valueOf(getString("theme")),
        reminders = getBoolean("reminders"),
        prompted = getBoolean("prompted"),
        time = LocalTime.parse(getString("time")),
        sentOn = optString("sentOn").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
        plants = getJSONArray("plants").objects().map { plant ->
            with(plant) {
                Plant(
                    id = getString("id"),
                    speciesId = optString("species").ifBlank { null },
                    name = getString("name"),
                    place = getString("place"),
                    photo = optString("photo").ifBlank { null },
                    days = getInt("days"),
                    check = LocalDate.parse(getString("check")),
                    feedDays = getInt("feedDays"),
                    feed = optString("feed").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
                    history = getJSONArray("history").objects().map {
                        Entry(ResultKind.valueOf(it.getString("kind")), LocalDateTime.parse(it.getString("time")))
                    },
                )
            }
        },
    )
}

// The UI and alarm receiver share one writer. A failed write leaves the old garden intact.
class GardenStore(
    private val context: Context,
    private val file: AtomicFile = AtomicFile(File(context.filesDir, "garden.json")),
    private val schedule: (Context, Garden) -> Unit = ::scheduleCare,
) {
    private var current: Garden? = null

    @Synchronized
    fun open(): Garden = read().also { garden ->
        // A force stop can cancel alarms. Leave a delayed notification alone if it is pending.
        if (garden.reminders && garden.plants.isNotEmpty() && !hasCareAlarm(context)) {
            schedule(context, garden)
        }
    }

    @Synchronized
    fun read(): Garden {
        current?.let { return it }
        val garden = try {
            decodeGarden(file.openRead().bufferedReader().use { it.readText() })
        } catch (e: FileNotFoundException) {
            if (file.baseFile.exists()) throw e
            Garden()
        }
        current = garden
        return garden
    }

    @Synchronized
    fun update(change: (Garden) -> Garden): Garden {
        val before = read()
        val garden = change(before)
        if (garden != before) {
            val bytes = garden.encode().toByteArray()
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
            } catch (e: Exception) {
                file.failWrite(stream)
                throw e
            }
            current = garden
            val retained = garden.plants.mapNotNull { it.photo }.toSet()
            before.plants.mapNotNull { it.photo }.filterNot(retained::contains).forEach {
                File(context.filesDir, it).delete()
            }
        }
        schedule(context, garden)
        return garden
    }
}

suspend fun importPhoto(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    require(uri.scheme == "content")
    val request = ImageRequest.Builder(context).data(uri).size(1280)
        .allowHardware(false).memoryCachePolicy(coil.request.CachePolicy.DISABLED)
        .diskCachePolicy(coil.request.CachePolicy.DISABLED).build()
    val result = context.imageLoader.execute(request) as? SuccessResult ?: error("Image unavailable")
    val image = result.drawable.toBitmap()
    val name = "plant-${UUID.randomUUID()}.jpg"
    // Keep only a resized, oriented copy. The original, location and other EXIF stay with the owner.
    File(context.cacheDir, name).outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
    name
}
