package dev.juniorz.buscore.feature.record.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.juniorz.buscore.feature.record.presentation.RecordRoute
import kotlinx.serialization.Serializable

@Serializable
data object RecordDestination

fun NavGraphBuilder.recordScreen(
    sharedUri: () -> String?,
    onSharedConsumed: () -> Unit,
    onOpenSession: (String) -> Unit,
    onPhotos: () -> Unit,
) {
    composable<RecordDestination> { RecordRoute(sharedUri(), onSharedConsumed, onOpenSession, onPhotos) }
}
