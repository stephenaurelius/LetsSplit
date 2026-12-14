package com.letssplit.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.letssplit.app.ui.screens.HistoryDetailScreen
import com.letssplit.app.ui.screens.HistoryScreen
import com.letssplit.app.ui.screens.HomeScreen
import com.letssplit.app.ui.screens.ItemsScreen
import com.letssplit.app.ui.screens.ProfileScreen
import com.letssplit.app.ui.screens.SummaryScreen

private object Routes {
    const val HOME = "home"
    const val ITEMS = "items"
    const val SUMMARY = "summary"
    const val PROFILE = "profile"
    const val HISTORY = "history"
    const val HISTORY_DETAIL = "history/{id}"
}

/** Avoids popping the start screen on a fast double back-tap. */
private fun NavController.safePop() {
    if (previousBackStackEntry != null) popBackStack()
}

@Composable
fun LetsSplitApp() {
    val nav = rememberNavController()
    val vm: SplitViewModel = viewModel()

    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 12 } },
        exitTransition = { fadeOut(tween(160)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 12 } },
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                vm = vm,
                onOpenHistory = { nav.navigate(Routes.HISTORY) },
                onOpenProfile = { nav.navigate(Routes.PROFILE) },
                onPeopleConfirmed = { nav.navigate(Routes.ITEMS) { launchSingleTop = true } },
            )
        }
        composable(Routes.ITEMS) {
            ItemsScreen(
                vm = vm,
                onBack = { nav.safePop() },
                onDone = { nav.navigate(Routes.SUMMARY) { launchSingleTop = true } },
            )
        }
        composable(Routes.SUMMARY) {
            SummaryScreen(
                vm = vm,
                onBack = { nav.safePop() },
                onFinished = { nav.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.PROFILE) {
            ProfileScreen(vm = vm, onBack = { nav.safePop() })
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                vm = vm,
                onBack = { nav.safePop() },
                onOpen = { id -> nav.navigate("history/$id") },
            )
        }
        composable(Routes.HISTORY_DETAIL) { entry ->
            HistoryDetailScreen(
                vm = vm,
                billId = entry.arguments?.getString("id").orEmpty(),
                onBack = { nav.safePop() },
            )
        }
    }
}
