package dev.juniorz.buscore.feature.study.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.juniorz.buscore.feature.study.presentation.StudyRoute
import kotlinx.serialization.Serializable

@Serializable
data object StudyDestination

fun NavGraphBuilder.studyScreen(onSession: (String) -> Unit) {
    composable<StudyDestination> { StudyRoute(onSession = onSession) }
}
