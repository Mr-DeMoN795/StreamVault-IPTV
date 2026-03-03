package com.demon.streamvault.ui.navigation

import androidx.navigation.NavController

const val HOME_ROUTE = "home"

fun safePopToHome(navController: NavController, homeRoute: String = HOME_ROUTE) {
    if (navController.previousBackStackEntry != null) {
        navController.popBackStack()
    } else {
        navController.navigate(homeRoute) {
            launchSingleTop = true
            popUpTo(homeRoute) { inclusive = false }
        }
    }
}

fun navigateToSection(navController: NavController, route: String, startRoute: String = HOME_ROUTE) {
    navController.navigate(route) {
        launchSingleTop = true
        restoreState = true
        popUpTo(startRoute) { saveState = true }
    }
}
