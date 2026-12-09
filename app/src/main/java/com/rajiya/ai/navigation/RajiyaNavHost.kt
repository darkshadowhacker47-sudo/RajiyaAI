package com.rajiya.ai.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rajiya.ai.R
import com.rajiya.ai.ui.about.AboutScreen
import com.rajiya.ai.ui.home.HomeScreen
import com.rajiya.ai.ui.placeholder.NotBuiltYetScreen

private fun NavHostController.openScreen(route: String) {
    navigate(route) { launchSingleTop = true }
}

@Composable
fun RajiyaNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn(tween(300)) },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(300)) },
        popExitTransition = { fadeOut(tween(200)) }
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenChat = { navController.openScreen(Routes.CHAT) },
                onOpenVoice = { navController.openScreen(Routes.VOICE) },
                onOpenSettings = { navController.openScreen(Routes.SETTINGS) },
                onOpenAbout = { navController.openScreen(Routes.ABOUT) }
            )
        }
        composable(Routes.CHAT) {
            NotBuiltYetScreen(
                title = stringResource(R.string.nav_chat),
                description = stringResource(R.string.phase_chat),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.VOICE) {
            NotBuiltYetScreen(
                title = stringResource(R.string.nav_voice),
                description = stringResource(R.string.phase_voice),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            NotBuiltYetScreen(
                title = stringResource(R.string.nav_settings),
                description = stringResource(R.string.phase_settings),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
