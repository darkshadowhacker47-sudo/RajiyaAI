package com.rajiya.ai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rajiya.ai.ui.components.PlaceholderScreen
import com.rajiya.ai.ui.home.HomeScreen

@Composable
fun RajiyaNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Route.Home.path) {

        composable(Route.Home.path) {
            HomeScreen(
                onVoiceClick = { navController.navigate(Route.Voice.path) },
                onChatClick = { navController.navigate(Route.Chat.path) },
                onSettingsClick = { navController.navigate(Route.Settings.path) },
                onAboutClick = { navController.navigate(Route.About.path) }
            )
        }

        composable(Route.Chat.path) {
            PlaceholderScreen(title = "CHAT", phase = "Phase 3") { navController.popBackStack() }
        }

        composable(Route.Voice.path) {
            PlaceholderScreen(title = "VOICE ASSISTANT", phase = "Phase 4") { navController.popBackStack() }
        }

        composable(Route.Settings.path) {
            PlaceholderScreen(title = "SETTINGS", phase = "Phase 2") { navController.popBackStack() }
        }

        composable(Route.About.path) {
            PlaceholderScreen(title = "ABOUT RAJIYA AI", phase = "a later phase") { navController.popBackStack() }
        }
    }
}
