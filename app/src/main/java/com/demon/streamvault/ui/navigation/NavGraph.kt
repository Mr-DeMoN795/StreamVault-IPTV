package com.demon.streamvault.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.compose.BackHandler
import android.app.Activity
import androidx.hilt.navigation.compose.hiltViewModel
import com.demon.streamvault.ui.util.KeepScreenOn
import com.demon.streamvault.ui.viewmodel.IptvViewModel
import com.demon.streamvault.ui.screen.diagnostics.DiagnosticsScreen
import com.demon.streamvault.ui.screen.downloads.DownloadsScreen
import com.demon.streamvault.ui.screen.epg.EpgScreen
import com.demon.streamvault.ui.screen.favorites.FavoritesScreen
import com.demon.streamvault.ui.screen.history.HistoryScreen
import com.demon.streamvault.ui.screen.livedetails.LiveDetailsScreen
import com.demon.streamvault.ui.screen.moviedetails.MovieDetailsScreen
import com.demon.streamvault.ui.screen.player.PlayerScreen
import com.demon.streamvault.ui.screen.safety.CarModeBlockedScreen
import com.demon.streamvault.ui.screen.search.SearchScreen
import com.demon.streamvault.ui.screen.seriesdetails.SeriesDetailsScreen
import com.demon.streamvault.ui.screen.settings.SettingsScreen
import com.demon.streamvault.ui.screen.home.HomeScreen
import com.demon.streamvault.ui.screen.browse.BrowseScreen
import com.demon.streamvault.ui.screen.section.LiveSectionScreen
import com.demon.streamvault.ui.screen.section.MoviesSectionScreen
import com.demon.streamvault.ui.screen.section.SeriesSectionScreen

/**
 * User requirement:
 * - FULL screen (no shrinking top app bar)
 * - No bottom bar / rail navigation
 * - Home -> Live / Movies / Series are separate flows
 */
@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController(),
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val uiModeType = configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK
    val isTv = uiModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
    val isCar = uiModeType == android.content.res.Configuration.UI_MODE_TYPE_CAR
    val isDebuggable = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0

    val iptvViewModel: IptvViewModel = hiltViewModel()
    val syncInProgress by iptvViewModel.syncInProgress.collectAsState()
    KeepScreenOn(enabled = syncInProgress.isNotEmpty())

    BackHandler {
        val popped = navController.popBackStack()
        if (!popped) {
            (context as? Activity)?.finish()
        }
    }

    NavHost(
        navController = navController,
        startDestination = "home",
        modifier = modifier
    ) {
        composable("home") { HomeScreen(navController = navController) }
        composable("browse") { BrowseScreen(navController = navController) }
        composable("favorites") { FavoritesScreen(navController = navController) }
        composable("library") { HistoryScreen(navController = navController) }
        composable("live") { LiveSectionScreen(navController = navController) }
        composable("movies") { MoviesSectionScreen(navController = navController) }
        composable("series") { SeriesSectionScreen(navController = navController) }
        composable(
            route = "downloads?pickDir={pickDir}",
            arguments = listOf(navArgument("pickDir") {
                type = NavType.BoolType
                defaultValue = false
            })
        ) { backStackEntry ->
            val pickDir = backStackEntry.arguments?.getBoolean("pickDir") ?: false
            DownloadsScreen(navController = navController, pickDir = pickDir)
        }

        // Backwards compatible route
        composable(
            route = "search?query={query}",
            arguments = listOf(navArgument("query") {
                type = NavType.StringType
                defaultValue = ""
            })
        ) { backStackEntry ->
            val query = backStackEntry.arguments?.getString("query") ?: ""
            SearchScreen(navController = navController, scope = "all", initialQuery = query)
        }

        composable(
            route = "search/{scope}?query={query}",
            arguments = listOf(navArgument("query") {
                type = NavType.StringType
                defaultValue = ""
            })
        ) { backStackEntry ->
            val scope = backStackEntry.arguments?.getString("scope") ?: "all"
            val query = backStackEntry.arguments?.getString("query") ?: ""
            SearchScreen(navController = navController, scope = scope, initialQuery = query)
        }
        composable("epg") { EpgScreen(navController = navController) }

        // Settings with optional deep-link section
        composable(
            route = "settings?section={section}",
            arguments = listOf(navArgument("section") {
                type = NavType.StringType
                defaultValue = "all"
            })
        ) { backStackEntry ->
            val section = backStackEntry.arguments?.getString("section") ?: "all"
            SettingsScreen(navController = navController, initialSection = section)
        }

        if (isDebuggable) {
            composable("diagnostics") { DiagnosticsScreen(navController = navController) }
        }

        composable(
            route = "live_details?categoryId={categoryId}&streamId={streamId}&origin={origin}",
            arguments = listOf(
                navArgument("categoryId") {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument("streamId") {
                    type = NavType.LongType
                    defaultValue = -1L
                },
                navArgument("origin") {
                    type = NavType.StringType
                    defaultValue = Origin.HOME.name
                }
            )
        ) { backStackEntry ->
            val mediaItemId = backStackEntry.arguments?.getLong("streamId") ?: -1L
            val categoryId = backStackEntry.arguments?.getLong("categoryId") ?: -1L
            val origin = parseOrigin(backStackEntry.arguments?.getString("origin"))
            LiveDetailsScreen(
                mediaItemId = mediaItemId,
                categoryId = categoryId.takeIf { it > 0 },
                navController = navController,
                origin = origin
            )
        }

        composable(
            route = "movie_details/{streamId}?origin={origin}",
            arguments = listOf(
                navArgument("streamId") { type = NavType.LongType },
                navArgument("origin") {
                    type = NavType.StringType
                    defaultValue = Origin.HOME.name
                }
            )
        ) { backStackEntry ->
            val mediaItemId = backStackEntry.arguments?.getLong("streamId") ?: 0L
            val origin = parseOrigin(backStackEntry.arguments?.getString("origin"))
            MovieDetailsScreen(mediaItemId = mediaItemId, navController = navController, origin = origin)
        }
        composable(
            route = "series_details/{seriesId}?origin={origin}",
            arguments = listOf(
                navArgument("seriesId") { type = NavType.LongType },
                navArgument("origin") {
                    type = NavType.StringType
                    defaultValue = Origin.HOME.name
                }
            )
        ) { backStackEntry ->
            val mediaItemId = backStackEntry.arguments?.getLong("seriesId") ?: 0L
            val origin = parseOrigin(backStackEntry.arguments?.getString("origin"))
            SeriesDetailsScreen(mediaItemId = mediaItemId, navController = navController, origin = origin)
        }
        composable(
            route = "player/{itemId}?origin={origin}&startPositionMs={startPositionMs}",
            arguments = listOf(
                navArgument("itemId") {
                    type = NavType.LongType
                },
                navArgument("origin") {
                    type = NavType.StringType
                    defaultValue = Origin.HOME.name
                },
                navArgument("startPositionMs") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getLong("itemId") ?: 0L
            val origin = parseOrigin(backStackEntry.arguments?.getString("origin"))
            val startPositionArg = backStackEntry.arguments?.getLong("startPositionMs") ?: -1L
            val startPositionMs = startPositionArg.takeIf { it >= 0L }
            if (isCar) {
                CarModeBlockedScreen(navController = navController)
            } else {
                PlayerScreen(
                    itemId = itemId,
                    origin = origin,
                    startPositionMs = startPositionMs,
                    onBack = { handleBack(origin, navController) },
                    onNavigateToPlayer = { targetId, nextStartPositionMs ->
                        val route = "player/$targetId?origin=${origin.name}&startPositionMs=${nextStartPositionMs ?: -1L}"
                        navController.navigate(route) {
                            popUpTo("player/{itemId}?origin={origin}&startPositionMs={startPositionMs}") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    }
}
