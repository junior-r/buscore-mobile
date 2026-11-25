package dev.juniorz.buscore.feature.session.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.juniorz.buscore.feature.session.presentation.SessionRoute
import kotlinx.serialization.Serializable

@Serializable
data class SessionDestination(
    val sessionId: String,
)

fun NavGraphBuilder.sessionScreen() {
    composable<SessionDestination> { SessionRoute(it.toRoute<SessionDestination>().sessionId) }
}
