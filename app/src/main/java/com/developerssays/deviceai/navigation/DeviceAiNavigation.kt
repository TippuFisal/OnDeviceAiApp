package com.developerssays.deviceai.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.developerssays.deviceai.screens.*

@Composable
fun DeviceAiNavigation(
    navController: NavHostController
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                onNavigateToFeature = { route ->
                    navController.navigate(route)
                }
            )
        }

        composable(Screen.Summarization.route) {
            SummarizerScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Proofreading.route) {
            ProofreadingScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Rewriting.route) {
            RewritingScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.ImageDescription.route) {
            ImageDescriptionScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
