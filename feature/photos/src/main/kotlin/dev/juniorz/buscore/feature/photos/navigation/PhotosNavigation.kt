package dev.juniorz.buscore.feature.photos.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.juniorz.buscore.feature.photos.presentation.CameraRoute
import dev.juniorz.buscore.feature.photos.presentation.PhotoDetailRoute
import dev.juniorz.buscore.feature.photos.presentation.PhotosRoute
import kotlinx.serialization.Serializable

@Serializable
data object PhotosDestination

@Serializable
data object CameraDestination

@Serializable
data class PhotoDestination(
    val id: String,
)

fun NavGraphBuilder.photosScreens(
    onCamera: () -> Unit,
    onPhoto: (String) -> Unit,
    /** After a capture: open the new photo in place of the camera. */
    onCaptured: (String) -> Unit,
    onBack: () -> Unit,
) {
    composable<PhotosDestination> { PhotosRoute(onCamera = onCamera, onPhoto = onPhoto) }
    composable<CameraDestination> { CameraRoute(onOpenPhoto = onCaptured, onBack = onBack) }
    composable<PhotoDestination> { entry -> PhotoDetailRoute(photoId = entry.toRoute<PhotoDestination>().id, onClose = onBack) }
}
