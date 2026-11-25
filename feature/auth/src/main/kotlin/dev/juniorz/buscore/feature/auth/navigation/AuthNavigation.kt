package dev.juniorz.buscore.feature.auth.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.juniorz.buscore.feature.auth.presentation.SignInRoute
import kotlinx.serialization.Serializable

@Serializable
data object SignInDestination

fun NavGraphBuilder.signInScreen() {
    composable<SignInDestination> { SignInRoute() }
}
