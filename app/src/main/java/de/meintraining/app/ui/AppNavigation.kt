package de.meintraining.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.meintraining.app.TrainingApp
import de.meintraining.app.data.Repository
import de.meintraining.app.ui.components.ConfirmDialog
import de.meintraining.app.ui.components.WorkoutBar
import de.meintraining.app.ui.screens.CatalogScreen
import de.meintraining.app.ui.screens.CustomExerciseScreen
import de.meintraining.app.ui.screens.ExerciseDetailScreen
import de.meintraining.app.ui.screens.ExercisePickerScreen
import de.meintraining.app.ui.screens.MediaViewerScreen
import de.meintraining.app.ui.screens.MusclesScreen
import de.meintraining.app.ui.screens.PlanEditScreen
import de.meintraining.app.ui.screens.PlansScreen
import de.meintraining.app.ui.screens.SettingsEditScreen
import de.meintraining.app.ui.screens.StretchScreen
import de.meintraining.app.ui.screens.StudioScreen
import de.meintraining.app.ui.screens.StudioStop
import de.meintraining.app.ui.screens.StudioTraining
import de.meintraining.app.ui.screens.WorkoutScreen
import de.meintraining.app.ui.screens.WorkoutTimer
import de.meintraining.app.ui.screens.WorkoutViewModel
import kotlin.math.min

/**
 * The studio map (tab, "Karte" in the workout). Off until the real floor plan is in
 * studio.json; the file itself stays in use, it tells which exercises share a machine.
 */
const val STUDIO_MAP = false

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    TRAINING("training", "Training", Icons.Filled.FitnessCenter),
    EXERCISES("uebungen", "Übungen", Icons.AutoMirrored.Filled.ListAlt),
    MUSCLES("muskeln", "Muskeln", Icons.Filled.AccessibilityNew),
    STUDIO("studio", "Studio", Icons.Filled.Map),
}

private val TABS = Tab.entries.filter { it != Tab.STUDIO || STUDIO_MAP }

private const val WORKOUT = "workout"

/** Full-screen media and the settings editor are part of the workout; no bar there. */
private val WITHOUT_BAR = setOf(WORKOUT, "einstellungen/{id}", "medien/{id}?start={start}")

@Composable
fun rememberRepository(): Repository = (LocalContext.current.applicationContext as TrainingApp).repository

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showTabs = TABS.any { it.route == route }

    // Created here, not in the workout screen: the workout belongs to the whole app.
    val vm: WorkoutViewModel = viewModel(factory = WorkoutViewModel.factory)
    val session by vm.session.collectAsStateWithLifecycle()
    val workout by vm.workout.collectAsStateWithLifecycle()
    val timer by vm.timer.collectAsStateWithLifecycle()
    val running = workout?.takeUnless { it.finished }
    var replaceWith by rememberSaveable { mutableStateOf<Long?>(null) }

    val openWorkout = { nav.navigate(WORKOUT) { launchSingleTop = true } }
    val leaveWorkout = { if (nav.currentDestination?.route == WORKOUT) nav.popBackStack() }

    LifecycleResumeEffect(vm) {
        vm.dropIfStale()
        onPauseOrDispose {}
    }
    // The phone must not lock itself between two sets, on the way to the next machine or
    // while a timer runs: asleep it could not buzz at the end.
    val counting = timer?.let { it !is WorkoutTimer.Cardio || it.running } == true
    KeepScreenOn(running != null && (route == WORKOUT || route == Tab.STUDIO.route || counting))

    val barFor = running?.takeIf { route !in WITHOUT_BAR }
    // Counts her taps on "Karte", so the map shows the way instead of what she last looked at.
    var mapRequests by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            // Not even an empty Column otherwise: the Scaffold would take it for a bar and
            // no longer keep the content clear of the system navigation bar.
            if (barFor != null || showTabs) Column {
                // Above the tabs, or alone at the very bottom of the screen.
                if (barFor != null) WorkoutBar(barFor, timer, onOpen = openWorkout, inset = !showTabs)
                if (showTabs) TabBar(nav, route)
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.TRAINING.route,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            composable(Tab.TRAINING.route) {
                PlansScreen(
                    runningPlanId = session?.planId,
                    onStart = { id ->
                        val current = session?.planId
                        if (current != null && current != id) {
                            replaceWith = id
                        } else {
                            if (current == null) vm.start(id)
                            openWorkout()
                        }
                    },
                    onEdit = { nav.navigate("plan/$it") },
                )
            }
            composable(Tab.EXERCISES.route) {
                CatalogScreen(
                    onOpen = { nav.navigate("uebung/$it") },
                    onCreateOwn = { nav.navigate("eigene") },
                )
            }
            composable(Tab.MUSCLES.route) {
                MusclesScreen(
                    onOpenExercise = { nav.navigate("uebung/$it") },
                    onOpenStretch = { nav.navigate("dehnen/$it") },
                )
            }
            composable("dehnen/{id}") {
                StretchScreen(stretchId = it.arguments!!.getString("id")!!, onBack = { nav.popBackStack() })
            }
            if (STUDIO_MAP) composable(Tab.STUDIO.route) {
                StudioScreen(
                    training = running?.let { w ->
                        StudioTraining(w.items.map { StudioStop(it.exercise, w.isComplete(it)) }, w.index)
                    },
                    request = mapRequests,
                    onOpenExercise = { nav.navigate("uebung/$it") },
                    onResume = openWorkout,
                    onStartNext = { index ->
                        vm.goTo(index)
                        openWorkout()
                    },
                )
            }
            composable("plan/{planId}", listOf(navArgument("planId") { type = NavType.LongType })) {
                val planId = it.arguments!!.getLong("planId")
                PlanEditScreen(
                    planId = planId,
                    onBack = { nav.popBackStack() },
                    onAddExercises = { nav.navigate("plan/$planId/hinzufuegen") },
                    onOpenExercise = { id -> nav.navigate("uebung/$id") },
                )
            }
            composable("plan/{planId}/hinzufuegen", listOf(navArgument("planId") { type = NavType.LongType })) {
                val planId = it.arguments!!.getLong("planId")
                ExercisePickerScreen(
                    planId = planId,
                    onDone = { nav.popBackStack() },
                    onCreateOwn = { nav.navigate("eigene?planId=$planId") },
                )
            }
            composable(
                "eigene?planId={planId}",
                listOf(navArgument("planId") { type = NavType.LongType; defaultValue = -1L }),
            ) {
                val planId = it.arguments!!.getLong("planId").takeIf { id -> id >= 0 }
                CustomExerciseScreen(
                    planId = planId,
                    onBack = { nav.popBackStack() },
                    onCreated = { exerciseId ->
                        if (planId != null) {
                            // Added to the plan straight away: back to the plan, past the picker.
                            nav.popBackStack("plan/{planId}", inclusive = false)
                        } else {
                            nav.navigate("uebung/$exerciseId") { popUpTo("eigene?planId={planId}") { inclusive = true } }
                        }
                    },
                )
            }
            composable("uebung/{id}") {
                val id = it.arguments!!.getString("id")!!
                ExerciseDetailScreen(
                    exerciseId = id,
                    onBack = { nav.popBackStack() },
                    onEditSettings = { nav.navigate("einstellungen/$id") },
                    onShowMedia = { nav.navigate("medien/$id?start=$it") },
                )
            }
            composable("einstellungen/{id}") {
                val id = it.arguments!!.getString("id")!!
                SettingsEditScreen(
                    exerciseId = id,
                    onBack = { nav.popBackStack() },
                    onShowMedia = { nav.navigate("medien/$id?start=$it") },
                )
            }
            composable(
                "medien/{id}?start={start}",
                listOf(navArgument("start") { type = NavType.IntType; defaultValue = 0 }),
            ) {
                MediaViewerScreen(
                    exerciseId = it.arguments!!.getString("id")!!,
                    start = it.arguments!!.getInt("start"),
                    onBack = { nav.popBackStack() },
                )
            }
            composable(WORKOUT) {
                WorkoutScreen(
                    vm = vm,
                    onLeave = { leaveWorkout() },
                    onShowMap = if (!STUDIO_MAP) null else {
                        {
                            mapRequests++
                            leaveWorkout()
                            // She may have come from an exercise opened on the map: go back past it.
                            if (!nav.popBackStack(Tab.STUDIO.route, inclusive = false)) openTab(nav, Tab.STUDIO)
                        }
                    },
                    onEditSettings = { id -> nav.navigate("einstellungen/$id") },
                    onShowMedia = { id, index -> nav.navigate("medien/$id?start=$index") },
                )
            }
        }
    }

    replaceWith?.let { id ->
        ConfirmDialog(
            title = "Es läuft noch ein Training",
            text = "„${workout?.planName.orEmpty()}“ ist noch nicht beendet. Möchtest du es beenden und das neue Training starten?",
            confirm = "Neu starten",
            onConfirm = {
                replaceWith = null
                vm.start(id)
                openWorkout()
            },
            onDismiss = { replaceWith = null },
        )
    }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

private fun openTab(nav: NavHostController, tab: Tab) {
    nav.navigate(tab.route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun TabBar(nav: NavHostController, route: String?) {
    // The labels have to fit side by side, so they follow a large system font only a little.
    val scale = LocalDensity.current.fontScale
    val labelSize = (16f * min(scale, 1.2f) / scale).sp
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
        for (tab in TABS) {
            NavigationBarItem(
                selected = route == tab.route,
                onClick = { openTab(nav, tab) },
                icon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(30.dp)) },
                label = {
                    Text(tab.label, style = MaterialTheme.typography.labelLarge, fontSize = labelSize, maxLines = 1, softWrap = false)
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

/** Screens below the tab level draw their own top bar, so the outer Scaffold must not pad again. */
val NoInsets = WindowInsets(0, 0, 0, 0)
