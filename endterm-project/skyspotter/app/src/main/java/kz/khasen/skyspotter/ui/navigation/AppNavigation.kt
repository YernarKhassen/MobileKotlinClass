package kz.khasen.skyspotter.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kz.khasen.skyspotter.data.auth.AuthState
import kz.khasen.skyspotter.ui.AppViewModelProvider
import kz.khasen.skyspotter.ui.SessionViewModel
import kz.khasen.skyspotter.ui.auth.AuthScreen
import kz.khasen.skyspotter.ui.detail.AircraftDetailScreen
import kz.khasen.skyspotter.ui.logbook.EditSightingScreen
import kz.khasen.skyspotter.ui.logbook.LogbookScreen
import kz.khasen.skyspotter.ui.profile.ProfileScreen
import kz.khasen.skyspotter.ui.radar.RadarScreen
import kz.khasen.skyspotter.ui.settings.SettingsScreen
import kz.khasen.skyspotter.ui.watchlist.WatchlistScreen

object Routes {
    const val RADAR = "radar"
    const val LOGBOOK = "logbook"
    const val WATCHLIST = "watchlist"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val AUTH = "auth?mode={mode}"
    const val AIRCRAFT = "aircraft/{icao24}"
    const val EDIT_SIGHTING = "sighting/{sightingId}"

    const val ARG_ICAO24 = "icao24"
    const val ARG_SIGHTING_ID = "sightingId"
    const val ARG_MODE = "mode"

    fun aircraft(icao24: String) = "aircraft/$icao24"
    fun editSighting(id: Long) = "sighting/$id"
    fun auth(signUp: Boolean = false) = "auth?mode=${if (signUp) "signup" else "signin"}"
}

private data class TopLevelDestination(val route: String, val label: String, val icon: ImageVector)

private val topLevel = listOf(
    TopLevelDestination(Routes.RADAR, "Radar", Icons.Default.Place),
    TopLevelDestination(Routes.LOGBOOK, "Logbook", Icons.AutoMirrored.Filled.List),
    TopLevelDestination(Routes.WATCHLIST, "Watchlist", Icons.Default.Notifications),
    TopLevelDestination(Routes.PROFILE, "Profile", Icons.Default.AccountCircle)
)

@Composable
fun AppNavigation(
    initialAircraft: String?,
    navController: NavHostController = rememberNavController(),
    sessionViewModel: SessionViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val authState by sessionViewModel.authState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = topLevel.any { dest -> currentDestination?.hierarchy?.any { it.route == dest.route } == true }
    val isSignedIn = authState is AuthState.SignedIn

    LaunchedEffect(initialAircraft) {
        if (initialAircraft != null) navController.navigate(Routes.aircraft(initialAircraft))
    }

    val goToAuth: () -> Unit = { navController.navigate(Routes.auth()) }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevel.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(if (dest.route == Routes.PROFILE && !isSignedIn) "Sign in" else dest.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(navController = navController, startDestination = Routes.RADAR, modifier = Modifier.padding(innerPadding)) {
            composable(Routes.RADAR) {
                RadarScreen(
                    onAircraftClick = { navController.navigate(Routes.aircraft(it)) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
            composable(Routes.LOGBOOK) {
                LogbookScreen(
                    authState = authState,
                    onSignIn = goToAuth,
                    onEdit = { navController.navigate(Routes.editSighting(it)) },
                    onAircraftClick = { navController.navigate(Routes.aircraft(it)) }
                )
            }
            composable(Routes.WATCHLIST) {
                WatchlistScreen(authState = authState, onSignIn = goToAuth)
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    authState = authState,
                    onSignIn = goToAuth,
                    onSignUp = { navController.navigate(Routes.auth(signUp = true)) },
                    onSignOut = {
                        sessionViewModel.signOut()
                        navController.navigate(Routes.RADAR) { popUpTo(Routes.RADAR) { inclusive = true } }
                    },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = Routes.AUTH,
                arguments = listOf(navArgument(Routes.ARG_MODE) { type = NavType.StringType; defaultValue = "signin" })
            ) {
                AuthScreen(
                    startInSignUp = it.arguments?.getString(Routes.ARG_MODE) == "signup",
                    onBack = { navController.popBackStack() },
                    onAuthenticated = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.AIRCRAFT,
                arguments = listOf(navArgument(Routes.ARG_ICAO24) { type = NavType.StringType })
            ) {
                AircraftDetailScreen(
                    authState = authState,
                    onBack = { navController.popBackStack() },
                    onSignIn = goToAuth
                )
            }
            composable(
                route = Routes.EDIT_SIGHTING,
                arguments = listOf(navArgument(Routes.ARG_SIGHTING_ID) { type = NavType.LongType })
            ) {
                EditSightingScreen(onDone = { navController.popBackStack() })
            }
        }
    }
}
