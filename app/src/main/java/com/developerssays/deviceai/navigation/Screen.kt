package com.developerssays.deviceai.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Summarization : Screen("summarization")
    object Proofreading : Screen("proofreading")
    object Rewriting : Screen("rewriting")
    object ImageDescription : Screen("image_description")
}
