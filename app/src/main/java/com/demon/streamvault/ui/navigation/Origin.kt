package com.demon.streamvault.ui.navigation

import androidx.navigation.NavController

enum class Origin {
    HOME,
    FAVORITES,
    HISTORY,
    MOVIES,
    SERIES
}

fun parseOrigin(value: String?): Origin {
    return runCatching { Origin.valueOf(value ?: "") }.getOrDefault(Origin.HOME)
}

fun handleBack(origin: Origin, navController: NavController) {
    when (origin) {
        Origin.FAVORITES -> navController.navigate("favorites") {
            popUpTo("favorites") { inclusive = false }
            launchSingleTop = true
        }
        Origin.HISTORY -> {
            if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
            } else {
                navController.navigate("library") {
                    launchSingleTop = true
                }
            }
        }
        else -> safePopToHome(navController, HOME_ROUTE)
    }
}
