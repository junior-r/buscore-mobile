package dev.juniorz.buscore.feature.library.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.juniorz.buscore.feature.library.presentation.LibraryRoute
import dev.juniorz.buscore.feature.library.presentation.SessionListRoute
import kotlinx.serialization.Serializable

@Serializable
data object LibraryDestination

@Serializable
data class SessionListDestination(
    val topicId: String,
    val topicName: String,
)

fun NavGraphBuilder.libraryScreens(
    onTopic: (SessionListDestination) -> Unit,
    onSession: (String) -> Unit,
) {
    composable<LibraryDestination> { LibraryRoute(onTopic = { id, name -> onTopic(SessionListDestination(id, name)) }) }
    composable<SessionListDestination> { entry ->
        val dest = entry.toRoute<SessionListDestination>()
        SessionListRoute(dest.topicId, dest.topicName, onSession)
    }
}
