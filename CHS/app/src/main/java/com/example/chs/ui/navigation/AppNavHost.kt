package com.example.chs.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.chs.di.AppContainer
import com.example.chs.model.Metric
import com.example.chs.model.Source
import com.example.chs.ui.LocalAppContainer
import com.example.chs.ui.activity.ActivityRoute
import com.example.chs.ui.appViewModelFactory
import com.example.chs.ui.device.DeviceScreen
import com.example.chs.ui.history.HistoryRoute
import com.example.chs.ui.history.HistoryViewModel
import com.example.chs.ui.home.HomeRoute
import com.example.chs.ui.live.LiveRoute
import com.example.chs.ui.measure.DeviceMeasurementRoute
import com.example.chs.ui.measure.PhoneOxygenRoute
import com.example.chs.ui.measure.PhonePulseRoute
import com.example.chs.ui.onboarding.OnboardingRoute
import com.example.chs.ui.settings.SettingsRoute
import com.example.chs.ui.temperature.TemperatureRoute
import com.example.chs.ui.water.WaterRoute

const val ARG_SOURCE = "source"

/** Toate rutele aplicatiei, intr-un singur loc. */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LIVE = "live"
    const val SETTINGS = "settings"
    const val DEVICE = "device"
    const val TEMPERATURE = "temperature"
    const val ACTIVITY = "activity"
    const val WATER = "water"
    const val HISTORY = "history/{${HistoryViewModel.ARG_METRIC}}?reminder={reminder}"
    const val MEASURE = "measure/{${HistoryViewModel.ARG_METRIC}}/{$ARG_SOURCE}"

    fun history(metric: Metric) = "history/${metric.name}"
    fun measure(metric: Metric, source: Source) = "measure/${metric.name}/${source.name}"
}

/** Cele trei ecrane principale din bara de jos. */
private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME(Routes.HOME, "Acasă", Icons.Rounded.Home),
    LIVE(Routes.LIVE, "Live", Icons.Rounded.MonitorHeart),
    SETTINGS(Routes.SETTINGS, "Setări", Icons.Rounded.Settings),
}

/**
 * Graful de navigare:
 *
 *   onboarding ──► [ Acasă | Live | Setări ]   (bara de jos)
 *                    │       │
 *                    │       ├──► temperature, activity
 *                    ├──► history/{metric} ──► measure/{metric}/{source}
 *                    └──► device ◄──────────────────────┘ (dispozitiv neconectat)
 *
 * Fiecare destinatie are propriul ViewModel, distrus cand iesi din ecran
 * (ex: senzorul telefonului se opreste automat).
 */
@Composable
fun AppNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier,
    startDestination: String = Routes.HOME,
    navController: NavHostController = rememberNavController(),
    reminder: Metric? = null,
    onReminderOpened: () -> Unit = {},
) {
    val factory = remember(container) { appViewModelFactory(container) }
    val backStack by navController.currentBackStackEntryAsState()
    val currentDestination = backStack?.destination
    val showBottomBar = Tab.entries.any { tab -> currentDestination?.hierarchy?.any { it.route == tab.route } == true }

    // Navigare intre tab-uri: pastram starea fiecarui tab si nu adunam copii in stiva
    fun openTab(route: String) = navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    val back: () -> Unit = {
        // O a doua apăsare în timpul tranziției nu trebuie să închidă și ecranul anterior.
        if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED &&
            navController.previousBackStackEntry != null
        ) navController.popBackStack()
    }
    val openDevice: () -> Unit = { navController.navigate(Routes.DEVICE) }

    LaunchedEffect(reminder, currentDestination) {
        if (reminder != null && currentDestination != null && currentDestination.route != Routes.ONBOARDING) {
            navController.navigate(Routes.history(reminder) + "?reminder=true")
            onReminderOpened()
        }
    }

    CompositionLocalProvider(LocalAppContainer provides container) {
        Scaffold(
            modifier = modifier,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        Tab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true,
                                onClick = { openTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(navController, startDestination = startDestination, modifier = Modifier.padding(padding)) {

                composable(Routes.ONBOARDING) {
                    OnboardingRoute(
                        viewModel = viewModel(factory = factory),
                        onFinished = {
                            navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                        },
                    )
                }

                composable(Routes.HOME) {
                    HomeRoute(
                        viewModel = viewModel(factory = factory),
                        onOpenDevice = openDevice,
                        onOpenMetric = { navController.navigate(Routes.history(it)) },
                        onOpenWater = { navController.navigate(Routes.WATER) },
                        onOpenTemperature = { navController.navigate(Routes.TEMPERATURE) },
                        onOpenActivity = { navController.navigate(Routes.ACTIVITY) },
                    )
                }

                composable(Routes.WATER) {
                    WaterRoute(viewModel(factory = factory), onBack = back)
                }

                composable(Routes.LIVE) {
                    LiveRoute(
                        viewModel = viewModel(factory = factory),
                        onConnect = openDevice,
                        onOpenPulse = { navController.navigate(Routes.history(Metric.PULSE)) },
                        onOpenOxygen = { navController.navigate(Routes.history(Metric.OXYGEN)) },
                        onOpenTemperature = { navController.navigate(Routes.TEMPERATURE) },
                        onOpenActivity = { navController.navigate(Routes.ACTIVITY) },
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsRoute(
                        viewModel = viewModel(factory = factory),
                        onOpenDevice = openDevice,
                        onReplayOnboarding = {
                            navController.navigate(Routes.ONBOARDING) { popUpTo(0) { inclusive = true } }
                        },
                    )
                }

                composable(Routes.DEVICE) {
                    DeviceScreen(onBack = back, viewModel = viewModel(factory = factory), onOpenLive = { openTab(Routes.LIVE) })
                }

                composable(Routes.TEMPERATURE) {
                    TemperatureRoute(viewModel(factory = factory), onBack = back, onConnect = openDevice)
                }

                composable(Routes.ACTIVITY) {
                    ActivityRoute(viewModel(factory = factory), onBack = back, onConnect = openDevice)
                }

                composable(
                    Routes.HISTORY,
                    arguments = listOf(
                        navArgument(HistoryViewModel.ARG_METRIC) { type = NavType.StringType },
                        navArgument("reminder") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entry ->
                    HistoryRoute(
                        viewModel = viewModel(factory = factory),
                        showSources = entry.arguments?.getBoolean("reminder") == true,
                        onBack = back,
                        onMeasure = { metric, source -> navController.navigate(Routes.measure(metric, source)) },
                    )
                }

                composable(
                    Routes.MEASURE,
                    arguments = listOf(
                        navArgument(HistoryViewModel.ARG_METRIC) { type = NavType.StringType },
                        navArgument(ARG_SOURCE) { type = NavType.StringType },
                    ),
                ) { entry ->
                    val metric = Metric.valueOf(checkNotNull(entry.arguments?.getString(HistoryViewModel.ARG_METRIC)))
                    val source = Source.valueOf(checkNotNull(entry.arguments?.getString(ARG_SOURCE)))
                    when {
                        source == Source.DEVICE -> DeviceMeasurementRoute(
                            viewModel = viewModel(factory = factory),
                            onBack = back,
                            onSaved = back,
                            onOpenDevice = openDevice,
                        )
                        metric == Metric.PULSE -> PhonePulseRoute(viewModel(factory = factory), onBack = back, onSaved = back)
                        else -> PhoneOxygenRoute(viewModel(factory = factory), onBack = back, onSaved = back)
                    }
                }
            }
        }
    }
}
