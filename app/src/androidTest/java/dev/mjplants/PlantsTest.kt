package dev.mjplants

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.runner.AndroidJUnitRunner
import dev.mjbase.ui.MjDefaults
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

private const val EXAMPLE_RESULT = """{"results":[
    {"score":0.33,"species":{"scientificNameWithoutAuthor":"Monstera deliciosa","commonNames":["Swiss cheese plant","Монстера деликатесная"]}},
    {"score":0.28,"species":{"scientificNameWithoutAuthor":"Monstera adansonii","commonNames":[]}},
    {"score":0.04,"species":{"scientificNameWithoutAuthor":"Monstera deliciosa"}}
]}"""

class TestApplication : PlantsApp() {
    // A test run must never replace a personal collection or cancel the user's real alarm.
    override val store by lazy { GardenStore(this, AtomicFile(File(cacheDir, "test-garden.json"))) { _, _ -> } }
    internal var engine: TranslationEngine? = null
    override fun createTranslator() = engine?.let { GuideTranslator(true, it) } ?: GuideTranslator(false)
    override val plantNetKey by lazy { PlantNetKey(this, "mjplants.test.plantnet") }
    val requests = java.util.concurrent.atomic.AtomicInteger()
    @Volatile var status = 200
    @Volatile var validRequest = false
    @Volatile var uploadGate: java.util.concurrent.CountDownLatch? = null
    override val plantNet by lazy {
        PlantNet(okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests.incrementAndGet()
            val data = okio.Buffer()
            request.body!!.writeTo(data)
            val body = data.readUtf8()
            validRequest = request.method == "POST" && request.url.isHttps &&
                request.url.host == "my-api.plantnet.org" && request.url.encodedPath == "/v2/identify/all" &&
                request.url.queryParameter("lang") == "ru" && request.url.queryParameter("nb-results") == "3" &&
                request.url.queryParameter("api-key") == "example+key" && "example+key" !in body &&
                "name=\"images\"; filename=\"plant.jpg\"" in body && "image/jpeg" in body && "name=\"organs\"" in body
            uploadGate?.await(10, java.util.concurrent.TimeUnit.SECONDS)
            if (status == 0) throw java.io.IOException("simulated offline")
            okhttp3.Response.Builder().request(request).protocol(okhttp3.Protocol.HTTP_1_1).code(status)
                .message("test").body((if (status == 200) EXAMPLE_RESULT else "do not expose").toResponseBody()).build()
        }.build())
    }
    @Volatile var lookupGate: java.util.concurrent.CountDownLatch? = null
    override val directory by lazy { PlantDirectory(File(cacheDir, "test-directory"), { url ->
        if ("q=loading" in url) lookupGate?.await(15, java.util.concurrent.TimeUnit.SECONDS)
        exampleResponse(url)
    }) }
}

internal const val ANTHURIUM = """{"id":"species_anthurium_andraeanum","domain":"tree","title":"Антуриум Андре",
    "summary":"Поливайте, когда верхний слой почвы подсохнет. Держите растение при ярком рассеянном свете.",
    "attributes":{"scientificName":"Anthurium andraeanum","careProfile":{"wateringIntervalDays":{"min":5,"max":7}},
        "environmentProfile":{"idealLux":{"min":10000,"max":20000},"temperatureC":{"min":18,"max":27},
        "humidityPercent":{"min":60,"max":80}}}}"""

private fun exampleResponse(url: String): String {
    if ("/species_anthurium_andraeanum?" in url) return ANTHURIUM
    if ("q=rose" in url || "/species_rosa_canina?" in url) {
        val rose = """{"id":"species_rosa_canina","domain":"tree","title":"Dog rose","summary":"Water regularly",
            "attributes":{"scientificName":"Rosa canina"}}"""
        return if ("/catalog?" in url) """{"content":[$rose],"totalPages":1}""" else rose
    }
    if ("q=nothing" in url) return """{"content":[],"totalPages":0}"""
    if ("inaturalist.org" in url) return """{"results":[{"name":"Aloe vera","preferred_common_name":"Алоэ вера"}]}"""
    val aloe = "aloe" in url
    val id = if (aloe) "aloe_vera" else "monstera_deliciosa"
    val name = if (aloe) "Алоэ вера" else "Монстера"
    val item = """{"id":"species_$id","domain":"tree","title":"$name","summary":"Example",
        "attributes":{"careProfile":{"wateringIntervalDays":{"min":7,"max":12}},
        "environmentProfile":{"idealLux":{"min":7000,"max":14500}}}}"""
    return if ("/catalog?" in url) """{"content":[$item],"totalPages":1}""" else item
}

class TestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, name: String, context: Context): Application =
        super.newApplication(cl, TestApplication::class.java.name, context)
}

class PlantsTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<TestApplication>()
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before fun prepare() {
        app.store.update { Garden() }
        app.plantNetKey.write(null)
        app.requests.set(0)
        app.status = 200
        app.uploadGate = null
    }

    @After fun close() {
        app.engine = null
        app.uploadGate?.countDown()
        if (::activity.isInitialized) activity.close()
    }

    private fun launch(garden: Garden = Garden()) {
        app.store.update { garden }
        activity = ActivityScenario.launch(MainActivity::class.java)
        await(hasContentDescription("Справочник"))
        compose.waitForIdle()
    }

    private fun await(matcher: SemanticsMatcher) {
        compose.waitUntil(12_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun click(text: String) {
        await(hasText(text))
        compose.onNodeWithText(text).performClick()
    }

    private fun icon(label: String) {
        await(hasContentDescription(label))
        compose.onNodeWithContentDescription(label).performClick()
    }

    private fun save() {
        compose.onNodeWithTag("save").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
    }

    @Test fun plantColorsStayDistinctAndLegibleInBothThemes() {
        fun contrast(front: Color, back: Color, minimum: Float = 4.5f) {
            val a = front.luminance() + .05f
            val b = back.luminance() + .05f
            assertTrue("Low contrast between $front and $back", maxOf(a, b) / minOf(a, b) >= minimum)
        }
        val sprout = Color(app.getColor(R.color.sprout))
        val olive = Color(app.getColor(R.color.olive))
        for (dark in listOf(true, false)) {
            val colors = plantsColors(dark, sprout, olive)
            val base = if (dark) MjDefaults.darkColorScheme else MjDefaults.lightColorScheme
            assertNotEquals(base.primary, colors.primary)
            with(colors) {
                contrast(onPrimary, primary)
                contrast(onPrimaryContainer, primaryContainer)
                contrast(inversePrimary, inverseSurface)
                for (surfaceColor in listOf(background, surface, surfaceContainerHigh)) {
                    for (ink in listOf(onSurface, onSurfaceVariant, primary, tertiary, error)) {
                        contrast(ink, surfaceColor)
                    }
                    contrast(outline, surfaceColor, 3f)
                }
            }
        }
    }

    private fun startScan() {
        app.plantNetKey.write("example+key")
        launch(Garden(prompted = true))
        click("Добавить растение")
        click("Определить по фото")
        await(hasText("Снимите одно растение"))
    }

    private fun preview(): PhotoScan {
        startScan()
        lateinit var scan: PhotoScan
        activity.onActivity {
            scan = androidx.lifecycle.ViewModelProvider(it)[GardenModel::class.java].scan
            val uri = scan.startCamera()
            app.contentResolver.openOutputStream(uri)!!.use { output ->
                app.resources.openRawResource(R.drawable.monstera_deliciosa).use { input -> input.copyTo(output) }
            }
            scan.finishCamera(true)
        }
        await(hasText("Отправить в Pl@ntNet"))
        assertEquals(0, app.requests.get())
        return scan
    }

    @Test fun matchesWithNoNameAreSkippedAndNoResultsSuggestRetaking() {
        val species = parseMatches("""{"results":[{},{"score":0.8,"species":{"scientificNameWithoutAuthor":"Haworthia cymbiformis"}}]}""")
        assertEquals("Haworthia cymbiformis", species.choices.single().title)
        assertFalse(species.uncertain)
        val failure = runCatching { parseMatches("""{"results":[]}""") }.exceptionOrNull()
        assertEquals(ScanIssue.NoMatch, (failure as ScanFailure).issue)
    }

    @Test fun recognitionIsVisibleOnlyWithSavedKey() {
        launch()
        val identify = compose.onNodeWithText("Определить по фото")
        await(hasText("Найдите растение в справочнике или добавьте вручную."))
        click("Добавить растение")
        await(hasText("Добавить вручную"))
        identify.assertDoesNotExist()
        icon("Назад")
        icon("Справочник")
        await(hasSetTextAction())
        identify.assertDoesNotExist()
        icon("Настройки")
        compose.onNodeWithText("Pl@ntNet").performScrollTo().performClick()
        await(hasText("Получить ключ Pl@ntNet"))
        compose.onNodeWithText("Сделать фото").assertDoesNotExist()
        compose.onNodeWithText("Сохранить ключ").assertIsNotEnabled()
        compose.onNodeWithTag("plantnet-key").performTextInput("  example+key  ")
        compose.onNodeWithTag("plantnet-key").performImeAction()
        await(hasText("Ключ сохранён"))
        assertEquals("example+key", app.plantNetKey.read())
        assertFalse(File(app.noBackupFilesDir, "mjplants.test.plantnet").readText().contains("example+key"))
        assertFalse(app.store.read().encode().contains("example+key"))
        icon("Сегодня")
        await(hasText("Определите растение по фото", substring = true))
        click("Добавить растение")
        await(hasText("Определить по фото"))
        icon("Назад")
        icon("Справочник")
        click("Определить по фото")
        await(hasText("Сделать фото"))
        icon("Ключ Pl@ntNet")
        click("Удалить ключ")
        click("Удалить")
        await(hasText("Подключите Pl@ntNet"))
        assertNull(app.plantNetKey.read())
        icon("Назад")
        await(hasSetTextAction())
        identify.assertDoesNotExist()
        compose.onNodeWithText("Сделать фото").assertDoesNotExist()
        icon("Сегодня")
        click("Добавить растение")
        await(hasText("Добавить вручную"))
        identify.assertDoesNotExist()
        compose.onNodeWithText("Добавить вручную").performScrollTo().performClick()
        await(hasTestTag("name"))
        compose.onNodeWithText("Выбрать фото").assertExists()
        assertEquals(0, app.requests.get())
    }

    @Test fun apiErrorKeepsThePhotoAndCanBeRetried() {
        val scan = preview()
        val file = scan.photo
        app.status = 401
        click("Отправить в Pl@ntNet")
        click("Изменить ключ")
        compose.onNodeWithTag("plantnet-key").performTextInput("replacement")
        compose.onNodeWithText("Заменить ключ").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        await(hasText("Отправить в Pl@ntNet"))
        assertEquals("replacement", app.plantNetKey.read())
        assertEquals(1, app.requests.get())
        app.status = 429
        click("Отправить в Pl@ntNet")
        await(hasText("Достигнут лимит", substring = true))
        app.status = 0
        click("Повторить распознавание")
        await(hasText("Нет связи", substring = true))
        app.status = 200
        click("Повторить распознавание")
        await(hasText("Возможные совпадения"))
        assertEquals(4, app.requests.get())
        assertEquals(file, scan.photo)
    }

    @Test fun restorationAndCancellationDoNotSendAnotherRequest() {
        val scan = preview()
        val name = checkNotNull(scan.photo)
        val saved = androidx.lifecycle.SavedStateHandle(mapOf("scanPhoto" to name))
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        val restored = PhotoScan(app, saved, scope)
        compose.waitUntil(5000) { restored.configured == true }
        assertFalse(restored.busy)
        assertEquals(0, app.requests.get())
        app.uploadGate = java.util.concurrent.CountDownLatch(1)
        click("Отправить в Pl@ntNet")
        await(hasContentDescription("Определяем растение по фото"))
        compose.waitUntil(5000) { app.requests.get() == 1 }
        activity.recreate()
        icon("Назад")
        app.uploadGate?.countDown()
        compose.waitUntil(5000) { !File(app.cacheDir, name).exists() }
        assertNull(scan.prediction)
        assertNull(scan.photo)
        assertEquals(1, app.requests.get())
    }

    @Test fun lastCareIsVisibleInHistoryAndGardenExplainsNextDate() {
        val plant = Plant(name = "Алоэ").record(ResultKind.Damp, LocalDateTime.now())
        launch(Garden(plants = listOf(plant), prompted = true))
        icon("Мой сад")
        await(hasText("Грунт · ", substring = true))
        click("Алоэ")
        await(hasText("Грунт ещё влажный · ", substring = true))
    }

    @Test fun cameraResultAfterRecreationUsesTheNewCapture() {
        startScan()
        lateinit var scan: PhotoScan
        lateinit var uri: android.net.Uri
        activity.onActivity {
            scan = androidx.lifecycle.ViewModelProvider(it)[GardenModel::class.java].scan
            uri = scan.startCamera()
        }
        val image = android.graphics.Bitmap.createBitmap(4096, 3072, android.graphics.Bitmap.Config.ARGB_8888)
        image.eraseColor(android.graphics.Color.BLACK)
        app.contentResolver.openOutputStream(uri)!!.use {
            image.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)
        }
        image.recycle()
        activity.recreate()
        activity.onActivity { scan.finishCamera(true) }
        await(hasText("Отправить в Pl@ntNet"))
        assertEquals(0, app.requests.get())
        val copy = File(app.cacheDir, checkNotNull(scan.photo))
        val info = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(copy.path, info)
        assertTrue(info.outWidth in 1..1280 && info.outHeight in 1..1280)
        app.status = 404
        click("Отправить в Pl@ntNet")
        await(hasText("Pl@ntNet не нашёл", substring = true))
        assertEquals(1, app.requests.get())
        icon("Назад")
        compose.waitUntil(5000) { !copy.exists() }
    }

    @Test fun searchCanWidenToWholeGenusAndReturnToOriginalSpecies() {
        preview()
        click("Отправить в Pl@ntNet")
        click("Монстера деликатесная")
        click("Все виды рода Monstera")
        compose.onNode(hasSetTextAction()).assertTextContains("Monstera")
        click("Найти Monstera deliciosa")
        compose.onNode(hasSetTextAction()).assertTextContains("Monstera deliciosa")
        icon("Назад")
        await(hasText("Возможные совпадения"))
        assertTrue(app.store.read().plants.isEmpty())
    }

    @Test fun plantNetMatchesRequireConfirmationBeforeSaving() {
        val scan = preview()
        click("Отправить в Pl@ntNet")
        await(hasText("Возможные совпадения"))
        assertTrue(app.validRequest)
        val result = checkNotNull(scan.prediction)
        assertEquals(2, result.choices.size)
        assertEquals("Monstera adansonii", result.choices[1].title)
        val first = result.choices.first()
        val file = checkNotNull(scan.photo)
        activity.recreate()
        assertEquals(1, app.requests.get())
        click(first.title)
        await(hasText("Добавить без справочника"))
        compose.onNode(hasSetTextAction()).assertTextContains(first.query)
        click("Добавить без справочника")
        compose.onNodeWithTag("name").assertTextContains(first.title)
        assertTrue(app.store.read().plants.isEmpty())
        save()
        await(hasContentDescription("Изменить растение"))
        val plant = app.store.read().plants.single()
        assertEquals(first.title, plant.name)
        assertNull(plant.speciesId)
        assertEquals(file, plant.photo)
        assertTrue(File(app.filesDir, file).isFile)
        assertFalse(File(app.cacheDir, file).exists())
        assertNull(scan.photo)
        app.store.update { Garden() }
    }

    @Test fun catalogAndPersistence() {
        assertFalse(app.assets.list("").orEmpty().contains("plants.json"))
        val plant = Plant(name = "Фикус", speciesId = "ficus_elastica", place = "Кухня",
            feed = LocalDate.now()).record(ResultKind.Water, LocalDateTime.now())
        val state = Garden(listOf(plant), Theme.Dark, reminders = true, prompted = true)
        assertEquals(state, decodeGarden(state.encode()))
        app.store.update { state }
        var scheduled: Garden? = null
        val second = GardenStore(app, AtomicFile(File(app.cacheDir, "test-garden.json"))) { _, garden ->
            scheduled = garden
        }
        assertEquals(state, second.open())
        assertEquals(state, scheduled)
    }

    @Test fun exactBotanicalIdComesBeforeAnAmbiguousTitle() = runBlocking {
        val folder = File(app.cacheDir, "exact-" + System.nanoTime())
        val api = PlantDirectory(folder, {
            """{"content":[
                {"id":"species_aloe","domain":"tree","title":"Aloe Vera"},
                {"id":"species_aloe_vera","domain":"tree","title":"True Aloe"}
            ],"totalPages":1}"""
        })
        assertEquals("aloe_vera", api.search("Aloe vera").data.items.first().id)
    }

    @Test fun russianSearchUsesScientificNameAndCachesResults() = runBlocking {
        val folder = File(app.cacheDir, "queries-" + System.nanoTime())
        val urls = mutableListOf<String>()
        val api = PlantDirectory(folder, { urls.add(it); exampleResponse(it) })
        val page = api.search("Алоэ").data
        assertEquals("aloe_vera", page.items.single().id)
        assertEquals("Алоэ вера", page.items.single().name)
        assertTrue(urls.first().startsWith("https://api.inaturalist.org/v1/taxa?"))
        assertTrue(urls.last().contains("q=aloe%20vera"))
        assertEquals(page, api.search(" алоэ ").data)
        assertEquals(2, urls.size)
        api.search("aloe vera", page = 1)
        assertTrue(urls.last().contains("page=1"))
    }

    @Test fun expiredDetailSurvivesErrorsAndRefreshNeverChangesGarden() = runBlocking {
        val folder = File(app.cacheDir, "profiles-" + System.nanoTime())
        val id = "monstera_deliciosa"
        val plant = Plant(name = "Личная", speciesId = id, days = 4)
        app.store.update { it.save(plant) }
        var response = exampleResponse(id)
        val api = PlantDirectory(folder, { response })
        val first = api.detail(id).data
        assertEquals(7, first.days)
        assertTrue(first.conditions.single().second.contains("7000–14500"))
        assertEquals(first, api.recent().single())
        response = exampleResponse("aloe")
        val expired = PlantDirectory(folder, { response }, { System.currentTimeMillis() + 25 * 3600000L })
        assertEquals(DirectoryResult(first, true), expired.detail(id))
        response = "<html>503</html>"
        assertEquals(DirectoryResult(first, true), expired.detail(id))
        val offline = PlantDirectory(folder, { throw java.io.IOException("offline") })
        assertEquals(DirectoryResult(first, true), offline.detail(id, force = true))
        response = exampleResponse(id).replace("\"min\":7,", "\"min\":9,")
        assertEquals(9, expired.detail(id).data.days)
        assertEquals(plant, app.store.read().plants.single())
    }

    @Test fun articleUsesOnlyValidStructuredValues() {
        val data = org.json.JSONObject(ANTHURIUM)
        val profile = data.profile("anthurium_andraeanum")
        assertEquals("5–7 дней", profile.interval)
        assertEquals(listOf("10–20 тыс. лк", "18–27 °C", "60–80 %"), profile.conditions.map { it.second })
        data.getJSONObject("attributes").getJSONObject("environmentProfile")
            .getJSONObject("humidityPercent").put("max", 101)
        assertEquals(2, data.profile(profile.id).conditions.size)
    }

    @Test fun invalidIntervalsAndUntrustedImagesAreIgnored() {
        val entry = org.json.JSONObject(exampleResponse("aloe"))
        entry.put("thumbnailUrl", "https://example.org/private.webp")
        entry.getJSONObject("attributes").getJSONObject("careProfile")
            .getJSONObject("wateringIntervalDays").put("min", 25)
        val plant = entry.profile("aloe_vera")
        assertNull(plant.days)
        assertNull(plant.photoUrl)
        assertTrue(plant.interval.isEmpty())
    }

    @Test fun russianTitleIsRestoredFromCachedApiResponses() = runBlocking {
        val folder = File(app.cacheDir, "names-" + System.nanoTime())
        val api = PlantDirectory(folder, { url ->
            if ("inaturalist.org" in url) exampleResponse(url)
            else """{"id":"species_aloe_vera","domain":"tree","title":"True Aloe",
                "attributes":{"scientificName":"Aloe vera"},"summary":"Example"}"""
        })
        api.detail("aloe_vera")
        assertEquals("Алоэ вера", api.localName("Aloe vera"))
        val offline = PlantDirectory(folder, { error("Unexpected network request") })
        assertEquals("Алоэ вера", offline.recent().single().name)
    }

    @Test fun firstPlantDampUndoWaterAndHistory() {
        launch()
        click("Добавить растение")
        click("Монстера")
        await(hasText("Добавить в сад"))
        compose.onNodeWithText("Добавить в сад").performScrollTo().performClick()
        compose.onNodeWithTag("place").performTextInput("Гостиная")
        save()
        click("Позже")
        icon("Назад")
        icon("Сегодня")
        click("Монстера")
        compose.onNodeWithText("Ещё влажно").performScrollTo().performClick()
        click("Отменить")
        await(hasText("Нужен уход"))
        assertTrue(app.store.read().plants.single().history.isEmpty())
        click("Монстера")
        compose.onNodeWithText("Полив выполнен").performScrollTo().performClick()
        await(hasText("Дальше"))
        val saved = app.store.read().plants.single()
        assertEquals("Гостиная", saved.place)
        assertEquals(LocalDate.now().plusDays(7), saved.check)
        assertEquals(ResultKind.Water, saved.history.single().kind)
        click("Монстера")
        compose.onNodeWithText("История").performScrollTo().performClick()
        await(hasText("Полив"))
        activity.recreate()
        await(hasText("Полив"))
    }

    @Test fun manualValidationRotationEditingAndRemoval() {
        launch(Garden(prompted = true))
        click("Добавить растение")
        click("Добавить вручную")
        compose.onNodeWithTag("soil-days").performTextReplacement("0")
        save()
        compose.onNodeWithText("Введите название растения", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("От 1 до 365 дней", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("name").performTextInput("Растение у окна")
        activity.recreate()
        await(hasText("Растение у окна"))
        compose.onNodeWithTag("soil-days").performTextReplacement("5")
        compose.onNodeWithText("Подкормка").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("feed-days").assertExists()
        save()
        icon("Изменить растение")
        compose.onNodeWithTag("place").performTextReplacement("Балкон")
        save()
        await(hasText("Балкон"))
        assertEquals(5, app.store.read().plants.single().days)
        assertNotNull(app.store.read().plants.single().feed)
        icon("Изменить растение")
        icon("Удалить растение")
        click("Отмена")
        icon("Удалить растение")
        click("Удалить")
        await(hasText("Здесь появятся ваши растения"))
        assertTrue(app.store.read().plants.isEmpty())
    }

    @Test fun adaptiveIntervalNeedsConfirmationAndKeepsTheScheduledDate() {
        val now = LocalDate.now().atTime(9, 0)
        val plant = Plant(name = "Монстера", speciesId = "monstera_deliciosa", days = 7)
            .record(ResultKind.Water, now.minusDays(18))
            .record(ResultKind.Damp, now.minusDays(11))
            .record(ResultKind.Water, now.minusDays(9))
            .record(ResultKind.Damp, now.minusDays(2))
            .record(ResultKind.Water, now)
        launch(Garden(plants = listOf(plant), prompted = true))
        click("Монстера")
        icon("Изменить растение")
        compose.onNodeWithText("Проверять через 8 дней").performScrollTo().performClick()
        compose.onNodeWithTag("soil-days").assertTextContains("8")
        assertEquals(plant, app.store.read().plants.single())
        save()
        await(hasContentDescription("Изменить растение"))
        assertEquals(plant.copy(days = 8), app.store.read().plants.single())
    }

    @Test fun catalogKeepsTitlesAlignedWhenThumbnailsAreMissingOrBroken() {
        launch()
        icon("Справочник")
        await(hasText("Монстера"))
        activity.onActivity {
            val vm = androidx.lifecycle.ViewModelProvider(it)[GardenModel::class.java]
            val broken = File(app.cacheDir, "missing-thumbnail.webp").toURI().toString()
            vm.rememberSpecies(Species("aloe_vera", "Алоэ вера", "Aloe vera", complete = true))
            vm.rememberSpecies(Species("aloe_arborescens", "Алоэ древовидное", "Aloe arborescens", complete = true))
            vm.rememberSpecies(Species("aloe_ferox", "Алоэ устрашающее", "Aloe ferox", photoUrl = broken, complete = true))
        }
        click("Просмотренные")
        // Other cached profiles may also lack a thumbnail on a subsequent run.
        fun placeholder(name: String) = hasTestTag("catalog-placeholder") and
            hasAnyAncestor(hasClickAction() and hasAnyDescendant(hasText(name)))
        for (name in listOf("Алоэ древовидное", "Алоэ устрашающее")) {
            val matcher = placeholder(name)
            compose.waitUntil(10_000) { compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(matcher, useUnmergedTree = true).assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
        }
        compose.onNode(placeholder("Алоэ вера"), useUnmergedTree = true).assertDoesNotExist()
        fun titleLeft(name: String) = compose.onNode(hasText(name) and hasAnyAncestor(hasClickAction()),
            useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left
        val left = titleLeft("Алоэ вера")
        assertEquals(left, titleLeft("Алоэ древовидное"), 1f)
        assertEquals(left, titleLeft("Алоэ устрашающее"), 1f)
    }

    @Test fun catalogSkeletonIsAccessibleUntilResultsReplaceIt() {
        launch()
        click("Добавить растение")
        await(hasText("Монстера"))
        val gate = java.util.concurrent.CountDownLatch(1)
        app.lookupGate = gate
        try {
            compose.onNode(hasSetTextAction()).performTextInput("loading${System.nanoTime()}")
            val status = hasContentDescription("Загружаем растения")
            await(status)
            compose.onNode(status).assertHasNoClickAction()
            compose.onNodeWithText("Такого вида пока нет").assertDoesNotExist()
        } finally {
            gate.countDown()
            app.lookupGate = null
        }
        await(hasText("Монстера"))
        compose.onNodeWithContentDescription("Загружаем растения").assertDoesNotExist()
    }

    @Test fun guideSearchSettingsAndUpdates() {
        launch()
        icon("Справочник")
        compose.onNode(hasSetTextAction()).performTextInput("nothing")
        await(hasText("Такого вида пока нет"))
        compose.onNode(hasSetTextAction()).performTextReplacement("aloe vera")
        val result = hasText("Алоэ вера") and hasClickAction()
        await(result)
        compose.onNode(result).performClick()
        await(hasText("Полив"))
        // The expanded layout keeps the article next to the list.
        if (compose.onAllNodesWithContentDescription("Настройки").fetchSemanticsNodes().isEmpty()) icon("Назад")
        icon("Настройки")
        click("Тема")
        click("Тёмная")
        await(hasText("Тёмная"))
        assertEquals(Theme.Dark, app.store.read().theme)
        compose.onNodeWithText("Обновления").performScrollTo().performClick()
        await(hasContentDescription("К настройкам"))
        icon("К настройкам")
        click("О справочнике")
        await(hasText("TreeMax"))
    }

    @Test fun foodPostponementDoesNotChangeWatering() {
        val plant = Plant(name = "Фаленопсис", speciesId = "phalaenopsis", check = LocalDate.now().plusDays(5),
            feed = LocalDate.now())
        launch(Garden(plants = listOf(plant)))
        compose.onNode(hasText("Фаленопсис") and hasText("Подкормка")).performClick()
        compose.onNodeWithText("Напомнить завтра").performScrollTo().performClick()
        await(hasText("На сегодня\nвсё"))
        val changed = app.store.read().plants.single()
        assertEquals(plant.check, changed.check)
        assertEquals(LocalDate.now().plusDays(1), changed.feed)
    }

    @Test fun calendarConfirmsEachScheduleSeparatelyAndRestoresSelection() {
        val today = LocalDate.now()
        val plant = Plant(name = "Пилея", check = today, feed = today)
        val nextMonth = today.withDayOfMonth(1).plusMonths(1)
        val check = nextMonth.plusDays(12)
        val feed = nextMonth.plusDays(16)
        fun openCalendar(tag: String) {
            compose.onNodeWithTag(tag).performScrollTo().performClick()
            await(hasTestTag("care-calendar"))
        }
        launch(Garden(plants = listOf(plant), prompted = true))
        icon("Мой сад")
        click("Пилея")
        icon("Изменить растение")
        openCalendar("soil-date")
        compose.onNodeWithContentDescription("Предыдущий месяц").assertIsNotEnabled()
        if (today.dayOfMonth > 1) {
            compose.onNodeWithContentDescription(today.minusDays(1).display("d MMMM yyyy")).assertIsNotEnabled()
        }
        icon("Следующий месяц")
        icon(check.display("d MMMM yyyy"))
        activity.recreate()
        await(hasTestTag("care-calendar"))
        compose.onNodeWithContentDescription(check.display("d MMMM yyyy")).assertIsSelected()
        click("Отмена")
        openCalendar("soil-date")
        compose.onNodeWithContentDescription(today.display("d MMMM yyyy") + ", сегодня").assertIsSelected()
        icon("Следующий месяц")
        icon(check.display("d MMMM yyyy"))
        click("Готово")
        openCalendar("feed-date")
        icon("Следующий месяц")
        icon(feed.display("d MMMM yyyy"))
        click("Готово")
        assertEquals(plant, app.store.read().plants.single())
        save()
        await(hasContentDescription("Изменить растение"))
        assertEquals(plant.copy(check = check, feed = feed), app.store.read().plants.single())
    }

    @Test fun calendarJumpsToMonthAndYear() {
        val today = LocalDate.now()
        val target = today.withDayOfMonth(1).plusYears(1)
        launch(Garden(prompted = true))
        click("Добавить растение")
        click("Добавить вручную")
        compose.onNodeWithTag("name").performTextInput("Каланхоэ")
        compose.onNodeWithTag("soil-date").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        icon("Выбрать месяц и год")
        click("Год")
        click(target.year.toString())
        icon("Выбрать месяц и год")
        click(target.display("LLLL").replaceFirstChar { it.titlecase(russian) })
        icon(target.display("d MMMM yyyy"))
        click("Готово")
        save()
        await(hasContentDescription("Изменить растение"))
        assertEquals(target, app.store.read().plants.single().check)
    }

    private class TestTranslation : TranslationEngine {
        val networks = mutableListOf<Boolean>()
        val inputs = mutableListOf<String>()
        var wifiUnavailable = false
        override suspend fun prepare(metered: Boolean) {
            networks += metered
            if (!metered && wifiUnavailable) throw java.io.IOException()
        }

        override suspend fun translate(text: String, toEnglish: Boolean): String {
            inputs += text
            return when {
                toEnglish && text == "Шиповник" -> "Rose"
                !toEnglish && text == "Dog rose" -> "Шиповник собачий"
                !toEnglish && text == "Water regularly" -> "Поливайте регулярно"
                else -> throw java.io.IOException()
            }
        }
        override fun close() = Unit
    }

    @Test fun russianSearchKeepsInputAndTranslatesResultsOnDevice() {
        val engine = TestTranslation()
        app.engine = engine
        launch()
        click("Добавить растение")
        compose.onNode(hasSetTextAction()).performTextInput("Шиповник")
        await(hasText("Шиповник собачий"))
        compose.onNode(hasSetTextAction()).assertTextContains("Шиповник")
        compose.onNode(hasSetTextAction()).performTextReplacement("Ш")
        await(hasText("Введите хотя бы две буквы"))
        compose.onNodeWithText("Не удалось перевести запрос", substring = true).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextReplacement("Шиповник")
        await(hasText("Шиповник собачий"))
        compose.onNode(hasText("Шиповник собачий") and hasText("Rosa canina")).performClick()
        await(hasText("Поливайте регулярно"))
        compose.onNodeWithText("Показать оригинал").performScrollTo().performClick()
        await(hasText("Water regularly"))
        compose.onNodeWithText("Dog rose").assertExists()
        assertEquals(listOf(false), engine.networks)
        assertFalse("Rosa canina" in engine.inputs)
    }

    @Test fun noModelDoesNotBlockSearchAndMobileDownloadNeedsTap() {
        val engine = TestTranslation().apply { wifiUnavailable = true }
        app.engine = engine
        launch()
        icon("Справочник")
        compose.onNode(hasSetTextAction()).performTextInput("Шиповник")
        compose.onNode(hasSetTextAction()).performImeAction()
        await(hasText("Монстера"))
        await(hasText("Перевести через любую сеть"))
        assertTrue(engine.networks.isNotEmpty() && engine.networks.none { it })
        click("Перевести через любую сеть")
        await(hasText("Шиповник собачий"))
        assertEquals(true, engine.networks.last())
    }

    @Test fun modelFailureRetainsOriginalAndCachesBothDirections() = runBlocking {
        val engine = TestTranslation()
        val service = GuideTranslator(true, engine)
        assertNull(service.english("Шиповник"))
        service.prepare(false)
        repeat(2) {
            assertEquals("Rose", service.english("Шиповник"))
            assertEquals("Шиповник собачий", service.russian("Dog rose", "Rosa canina"))
        }
        assertNull(service.english("Rosa canina"))
        assertEquals("Rosa canina", service.russian("Rosa canina", "Rosa canina"))
        assertEquals(listOf("Шиповник", "Dog rose"), engine.inputs)
        assertEquals("Unavailable", service.russian("Unavailable", ""))
        assertNull(service.english("Ошибка"))
        service.close()
    }

    @Test fun translatedQuerySurvivesTaxonFailureAndNeverRelabelsAnotherSpecies() = runBlocking {
        val calls = mutableListOf<String>()
        val api = PlantDirectory(File(app.cacheDir, "translated-" + System.nanoTime()), { url ->
            calls.add(url)
            when {
                "inaturalist.org" in url -> throw java.io.IOException()
                "q=rose" in url -> exampleResponse(url)
                else -> error("Unexpected query")
            }
        })
        val species = api.search("Шиповник", english = "The rose").data.items.single()
        assertEquals("rosa_canina", species.id)
        assertEquals("Dog rose", species.name)
        assertEquals(2, calls.size)
        val uncertain = PlantDirectory(File(app.cacheDir, "ambiguous-" + System.nanoTime()), { url ->
            if ("inaturalist.org" in url) exampleResponse(url) else """{"content":[],"totalPages":0}"""
        })
        assertTrue(uncertain.search("Неизвестный вид", english = "Unknown").data.items.isEmpty())
    }

    @Test fun cancellingSearchStopsThePreviousRequest() = runBlocking {
        val pending = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Unit>()
        val api = PlantDirectory(File(app.cacheDir, "cancel-" + System.nanoTime()), { url ->
            if ("/catalog?" in url && "q=old" in url) {
                pending.complete(Unit)
                try { awaitCancellation() } finally { stopped.complete(Unit) }
            }
            exampleResponse(url)
        })
        val old = async { api.search("old") }
        pending.await()
        old.cancelAndJoin()
        assertTrue(stopped.isCompleted)
        assertEquals("aloe_vera", api.search("aloe").data.items.single().id)
    }

    @Test fun knownBotanicalMatchIsRetainedWhenEnglishTranslationMisses() = runBlocking {
        val api = PlantDirectory(File(app.cacheDir, "fallback-" + System.nanoTime()), { url ->
            if ("q=nothing" in url) """{"content":[],"totalPages":0}""" else exampleResponse(url)
        })
        val species = api.search("Алоэ", english = "nothing").data.items.single()
        assertEquals("aloe_vera", species.id)
        assertEquals("Алоэ вера", species.name)
        assertEquals("Aloe vera", species.latin)
    }

    @Test fun undoingSecondCarePreservesFirstInEitherOrder() {
        val today = LocalDate.now()
        val original = Plant(name = "Пилея", feed = today)
        launch(Garden(plants = listOf(original), prompted = true))
        fun care(label: String, action: String) {
            compose.onNode(hasText("Пилея") and hasText(label)).performClick()
            compose.onNodeWithText(action).performScrollTo().performClick()
            await(hasText("Отменить"))
        }
        care("Подкормка", "Напомнить завтра")
        val afterFood = app.store.read().plants.single()
        assertEquals(today, afterFood.check)
        care("Проверить грунт", "Ещё влажно")
        assertNull(app.store.read().plants.single().lastWater)
        click("Отменить")
        await(hasText("Нужен уход"))
        assertEquals(afterFood, app.store.read().plants.single())

        activity.close()
        launch(Garden(plants = listOf(original), prompted = true))
        care("Проверить грунт", "Полив выполнен")
        val afterWater = app.store.read().plants.single()
        assertEquals(today, afterWater.feed)
        care("Подкормка", "Подкормка выполнена")
        click("Отменить")
        await(hasText("Нужен уход"))
        assertEquals(afterWater, app.store.read().plants.single())
    }
}
