package dev.juniorz.buscore.feature.home.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.juniorz.buscore.feature.home.presentation.HomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object HomeDestination

fun NavGraphBuilder.homeScreen(appVersion: String) {
    composable<HomeDestination> { HomeRoute(appVersion) }
}
