package dev.mjplants

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.runner.AndroidJUnitRunner
import dev.mjbase.ui.MjDefaults
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class TestApplication : PlantsApp() {
    // A test run must never replace a personal collection or cancel the user's real alarm.
    override val store by lazy { GardenStore(this, AtomicFile(File(cacheDir, "test-garden.json"))) { _, _ -> } }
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
    }

    @After fun close() {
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

    @Test fun catalogAndPersistence() {
        val catalog = app.catalog
        assertEquals(16, catalog.size)
        assertTrue(catalog.values.all { it.picture > 0 && it.source.startsWith("https://") })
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

    @Test fun firstPlantDampUndoWaterAndHistory() {
        launch()
        click("Добавить растение")
        click("Монстера")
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

    @Test fun guideSearchSettingsAndUpdates() {
        launch()
        icon("Справочник")
        compose.onNode(hasSetTextAction()).performTextInput("nothing")
        await(hasText("Такого вида пока нет"))
        compose.onNode(hasSetTextAction()).performTextReplacement("aloe vera")
        click("Алоэ вера")
        await(hasText("Когда поливать"))
        icon("Назад")
        icon("Настройки")
        click("Тема")
        click("Тёмная")
        await(hasText("Тёмная"))
        assertEquals(Theme.Dark, app.store.read().theme)
        compose.onNodeWithText("Обновления").performScrollTo().performClick()
        await(hasContentDescription("К настройкам"))
        icon("К настройкам")
        click("О справочнике")
        await(hasText("NC State Extension"))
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
}
