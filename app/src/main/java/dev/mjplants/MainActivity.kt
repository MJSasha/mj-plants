package dev.mjplants

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.mjbase.ui.*
import dev.mjbase.ui.updates.MjUpdateHost
import kotlinx.coroutines.delay
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val model by viewModels<GardenModel>()

    // The first edition has one language, including MJ Base strings and Android pickers.
    override fun attachBaseContext(base: Context) {
        val config = Configuration(base.resources.configuration).apply { setLocale(russian) }
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && intent.action == TODAY) model.root("today")
        val cold = mjColdStartupWindow(savedInstanceState != null)
        setContent {
            PlantsTheme(model.garden?.theme ?: Theme.System) {
                var splash by remember { mutableStateOf(cold != null) }
                var darkBackdrop by remember { mutableStateOf(splash) }
                val colors = MaterialTheme.colorScheme
                val light = !darkBackdrop && colors.background.luminance() > .5f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = light
                        isAppearanceLightNavigationBars = light
                    }
                }
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    val garden = model.garden
                    if (garden != null) Plants(model, garden, !splash)
                    else if (model.loadingFailed) Column(Modifier.align(Alignment.Center).padding(24.dp)) {
                        Text("Не удалось открыть сад. Данные остались на устройстве.", color = colors.onBackground)
                        Gap(16)
                        MjAction("Повторить", model::load)
                    } else if (!splash) Box(Modifier.safeDrawingPadding()) { GardenSkeleton() }
                    if (splash) MjStartupBanner(
                        MjStartupArtwork(R.drawable.startup_rear, R.drawable.startup_front, R.drawable.startup_brand,
                            colorResource(R.color.graphite), colorResource(R.color.leaf), colorResource(R.color.sprout)),
                        waiting = false,
                        windowReady = cold?.value ?: true,
                        onDarkBackdropChanged = { darkBackdrop = it },
                        onFinished = { splash = false; darkBackdrop = false },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == TODAY) model.root("today")
    }
}

private val destinations = listOf(
    MjDestination("today", "Сегодня", Icons.Outlined.Today),
    MjDestination("garden", "Мой сад", Icons.Outlined.Grass),
    MjDestination("guide", "Справочник", Icons.AutoMirrored.Outlined.MenuBook),
    MjDestination("settings", "Настройки", Icons.Outlined.Settings),
)

@Composable
private fun Plants(vm: GardenModel, garden: Garden, ready: Boolean) {
    LifecycleResumeEffect(vm) {
        vm.today = LocalDate.now()
        onPauseOrDispose { }
    }
    LaunchedEffect(vm) {
        while (true) {
            delay(30_000)
            vm.today = LocalDate.now()
        }
    }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.notice) {
        val notice = vm.notice ?: return@LaunchedEffect
        val response = snackbar.showSnackbar(
            notice.text, actionLabel = notice.undo?.let { "Отменить" }, duration = SnackbarDuration.Short,
        )
        if (response == SnackbarResult.ActionPerformed) notice.undo?.invoke()
        if (vm.notice === notice) vm.notice = null
    }
    val state = rememberSaveableStateHolder()
    val stack = vm.stack
    // Drop forms and recognition searches that disappeared when a save replaced the entire stack.
    DisposableEffect(stack) {
        onDispose { stack.drop(1).filterNot { it in vm.stack }.forEach(state::removeState) }
    }
    val route = vm.route
    val atRoot = stack.size == 1
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    BackHandler(!atRoot || route != "today") { vm.back() }
    MjUpdateHost(vm.updates, ready && route == "today" && !imeVisible && !vm.busy &&
        !vm.offerReminder && vm.notice == null) { input ->
        MjAppScaffold(
            destinations, stack.first(), { keyboard?.hide(); vm.root(it) }, input,
            navigationVisible = atRoot, swipeEnabled = atRoot && !vm.offerReminder,
        ) { width ->
            val wide = width >= 840.dp && LocalDensity.current.fontScale < 1.5f
            val fullWidth = wide && route in listOf("guide", "garden")
            MjBoundedPane(maxWidth = if (fullWidth) 1340.dp else 640.dp) {
                state.SaveableStateProvider(route) {
                    val tail = route.substringAfter('/', "")
                    val plant = garden.plants.find { it.id == tail }
                    val kind = route.substringBefore('/')
                    val species = if (plant != null) vm.profile(plant) else vm.catalog[tail]
                    val speciesId = plant?.speciesId
                    if (speciesId != null && (kind == "plant" || kind == "soil")) {
                        LaunchedEffect(speciesId) {
                            try {
                                vm.rememberSpecies(vm.directory.detail(speciesId).data)
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (_: Exception) { /* Personal records work even without a profile. */ }
                        }
                    }
                    Box(Modifier.fillMaxSize().then(if (atRoot) Modifier else Modifier.mjScreenEntrance(route))) {
                        when (kind) {
                            "today" -> Today(vm, garden)
                            "garden" -> GardenPage(vm, garden)
                            "guide", "choose" -> Catalog(vm, kind == "choose", fullWidth)
                            "identify" -> Identify(vm)
                            "plantnet" -> PlantNetSettings(vm)
                            "match" -> Catalog(vm, choose = true, wide = false, match = vm.choice)
                            "settings" -> Settings(vm, garden)
                            "updates" -> Updates(vm)
                            "sources" -> Sources(vm)
                            "article" -> Article(vm, tail)
                            "new" -> PlantEditor(vm, null, species ?: tail.takeIf { it.isNotBlank() }?.let { Species(it, "") })
                            else -> if (plant == null) LaunchedEffect(route) { vm.root("garden") }
                            else when (kind) {
                                "edit" -> PlantEditor(vm, plant, species)
                                "plant" -> Details(vm, plant, species)
                                "soil", "food" -> CarePage(vm, plant, species, kind == "soil")
                                "history" -> History(vm, plant)
                            }
                        }
                    }
                }
            }
            if (vm.notice != null) {
                SnackbarHost(snackbar, Modifier.fillMaxSize().wrapContentSize(Alignment.BottomCenter)) { data ->
                    val current = vm.notice
                    if (current?.kind == null) Snackbar(data)
                    else CareConfirmation(current, data)
                }
            }
        }
    }
    ReminderPrompt(vm)
}

@Composable
private fun CareConfirmation(notice: Notice, data: SnackbarData) {
    val kind = checkNotNull(notice.kind)
    val water = kind == ResultKind.Water
    val large = LocalDensity.current.fontScale > 1.3f
    Surface(Modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth(), shape = shapes.large,
        color = palette.inverseSurface, contentColor = palette.inverseOnSurface) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).background(if (water) palette.tertiaryContainer else palette.primaryContainer,
                    CircleShape), contentAlignment = Alignment.Center) {
                    Icon(kind.icon, null, tint = if (water) palette.tertiary else palette.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(notice.text, style = type.titleSmall)
                    Gap(2)
                    Text(notice.detail, style = type.bodySmall)
                }
                if (!large) TextButton(data::performAction) { Text("Отменить", color = palette.inversePrimary) }
            }
            if (large) TextButton(data::performAction, Modifier.align(Alignment.End)) {
                Text("Отменить", color = palette.inversePrimary)
            }
        }
    }
}
