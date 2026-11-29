package com.example.myapplication.ui

import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.myapplication.ui.home.HomeScreen
import com.example.myapplication.ui.player.PlayerScreen

object Routes {
    const val HOME = "home"
    const val PLAYER = "player"
}

@Composable
fun AppNavGraph() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(onOpenPlayer = { navController.navigate(Routes.PLAYER) })
        }
        composable(
            route = Routes.PLAYER,
            enterTransition = { slideInVertically { it } },     // naik dari bawah
            popExitTransition = { slideOutVertically { it } }   // turun saat ditutup
        ) {
            PlayerScreen(onBack = { navController.popBackStack() })
        }
    }
}