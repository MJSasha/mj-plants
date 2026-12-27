package dev.mjplants

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.mjbase.ui.updates.MjUpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

data class Notice(
    val text: String, val kind: ResultKind? = null, val detail: String = "", val undo: (() -> Unit)? = null,
)

class GardenModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as PlantsApp
    internal val scan = PhotoScan(app, saved, viewModelScope)
    internal val choice: PlantLabel?
        get() = stack.lastOrNull { it.startsWith("match/") }?.substringAfter('/')
            ?.toIntOrNull()?.let { scan.prediction?.choices?.getOrNull(it) }
    val updates = MjUpdateManager(app, viewModelScope)
    val directory get() = app.directory
    val catalog = mutableStateMapOf<String, Species>()
    internal val translator by lazy { app.createTranslator() }

    override fun onCleared() {
        translator.close()
    }

    fun profile(plant: Plant): Species? = plant.speciesId?.let { id ->
        catalog[id] ?: Species(id, plant.name)
    }

    fun rememberSpecies(item: Species) {
        val previous = catalog[item.id]
        val data = if (previous?.complete == true && !item.complete) previous else item
        val title = listOfNotNull(item, previous).filter { it.name.hasRussian() }.minByOrNull { it.autoName }
        catalog[item.id] = data.copy(
            name = title?.name ?: data.name,
            autoName = title?.autoName ?: data.autoName,
            latin = data.latin.ifBlank { item.latin.ifBlank { previous?.latin.orEmpty() } },
        )
    }
    var garden by mutableStateOf<Garden?>(null)
        private set
    var readingCache by mutableStateOf(true)
        private set
    var loadingFailed by mutableStateOf(false)
        private set
    var today by mutableStateOf(LocalDate.now())
    var busy by mutableStateOf(false)
        private set
    var notice by mutableStateOf<Notice?>(null)
    var offerReminder by mutableStateOf(false)
    private var routes by mutableStateOf<List<String>>(saved.get<ArrayList<String>>("routes") ?: arrayListOf("today"))
    var stack: List<String>
        get() = routes
        private set(value) {
            if ("identify" in routes && "identify" !in value) scan.clear()
            routes = value
            saved["routes"] = ArrayList(value)
        }
    val route get() = stack.last()

    init { load() }

    fun load() {
        loadingFailed = false
        viewModelScope.launch {
            try {
                garden = withContext(Dispatchers.IO) { app.store.open() }
            } catch (e: Exception) {
                loadingFailed = true
            }
            try {
                directory.recent().forEach { if (catalog[it.id]?.complete != true) rememberSpecies(it) }
            } finally {
                readingCache = false
            }
        }
    }

    fun root(tab: String) {
        notice = null
        stack = listOf(tab)
    }

    fun open(target: String) {
        if (!busy && target != route) {
            notice = null
            stack = stack + target
        }
    }

    fun back() {
        if (busy) return
        notice = null
        stack = if (stack.size == 1) listOf("today") else stack.dropLast(1)
    }

    fun change(after: () -> Unit = {}, transform: (Garden) -> Garden) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                garden = withContext(Dispatchers.IO) { app.store.update(transform) }
                after()
            } catch (e: Exception) {
                notice = Notice("Не удалось сохранить изменения. Попробуйте ещё раз.")
            } finally {
                busy = false
            }
        }
    }

    fun save(plant: Plant, isNew: Boolean) {
        val first = garden?.prompted == false && isNew
        change(after = {
            if (isNew) stack = listOf("garden", "plant/${plant.id}")
            else stack = stack.dropLast(1)
            offerReminder = first
        }) { state ->
            plant.photo?.let { name ->
                val target = File(app.filesDir, name)
                if (!target.exists()) {
                    val source = File(app.cacheDir, name)
                    if (!source.renameTo(target)) {
                        source.copyTo(target)
                        source.delete()
                    }
                }
            }
            state.save(plant).copy(prompted = state.prompted || first)
        }
    }

    fun delete(plant: Plant) = change(after = {
        root("garden")
        notice = Notice("Растение удалено")
    }) { it.copy(plants = it.plants.filterNot { p -> p.id == plant.id }) }

    fun record(plant: Plant, kind: ResultKind) {
        if (busy || route.substringAfter('/') != plant.id) return
        val now = LocalDateTime.now()
        val result = plant.record(kind, now)
        val message = when (kind) {
            ResultKind.Water -> "Полив сохранён"
            ResultKind.Damp -> "Грунт ещё влажный"
            ResultKind.Feed -> "Подкормка сохранена"
            ResultKind.Later -> "Подкормка отложена"
        }
        change(after = {
            today = now.toLocalDate()
            stack = stack.dropLast(1)
            val detail = when (kind) {
                ResultKind.Water, ResultKind.Damp -> "Следующая проверка ${result.check.display()}"
                ResultKind.Feed -> "${plant.name} · Сегодня"
                ResultKind.Later -> "Напомним завтра"
            }
            notice = Notice(message, kind, detail) {
                change { current ->
                    if (result in current.plants) current.save(plant) else current
                }
            }
        }) { current ->
            check(plant in current.plants)
            current.save(result)
        }
    }
}
