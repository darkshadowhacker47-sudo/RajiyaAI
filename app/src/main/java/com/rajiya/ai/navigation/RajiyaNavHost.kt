package com.rajiya.ai.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rajiya.ai.R
import com.rajiya.ai.ui.RajiyaViewModel
import com.rajiya.ai.ui.about.AboutScreen
import com.rajiya.ai.ui.chat.ChatScreen
import com.rajiya.ai.ui.home.HomeScreen
import com.rajiya.ai.ui.placeholder.NotBuiltYetScreen
import com.rajiya.ai.ui.settings.SettingsScreen

private fun NavHostController.openScreen(route: String) {
    navigate(route) { launchSingleTop = true }
}

/** [viewModel] is the single activity-scoped ViewModel shared by every screen. */
@Composable
fun RajiyaNavHost(
    viewModel: RajiyaViewModel,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn(tween(300)) },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(300)) },
        popExitTransition = { fadeOut(tween(200)) }
    ) {
        composable(Routes.HOME) {
            val key by viewModel.key.collectAsStateWithLifecycle()
            HomeScreen(
                onOpenChat = { navController.openScreen(Routes.CHAT) },
                onOpenVoice = { navController.openScreen(Routes.VOICE) },
                onOpenSettings = { navController.openScreen(Routes.SETTINGS) },
                onOpenAbout = { navController.openScreen(Routes.ABOUT) },
                connection = key.status
            )
        }
        composable(Routes.CHAT) {
            ChatScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.openScreen(Routes.SETTINGS) }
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
            SettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
