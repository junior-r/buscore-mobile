package dev.juniorz.buscore.feature.photos.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.EmptyState
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.model.Photo
import dev.juniorz.buscore.feature.photos.R
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhotosRoute(
    onCamera: () -> Unit,
    onPhoto: (String) -> Unit,
    viewModel: PhotosViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val opened by viewModel.opened.collectAsStateWithLifecycle()
    LaunchedEffect(opened) {
        opened?.let {
            viewModel.openedHandled()
            onPhoto(it)
        }
    }
    val prefix = stringResource(R.string.photos_default_name)
    // System photo picker: no storage permission needed.
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let {
                viewModel.importPicked(
                    it.toString(),
                    "$prefix ${SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())}",
                )
            }
        }
    PhotosScreen(state, onCamera, onPhoto, onImport = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    })
}

/** Grid of BusCore photos, newest first; the camera button stays reachable at the bottom. */
@Composable
fun PhotosScreen(
    state: PhotosUiState,
    onCamera: () -> Unit,
    onPhoto: (String) -> Unit,
    onImport: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(112.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ScreenHeader(
                    title = stringResource(R.string.photos_title),
                    eyebrow = stringResource(R.string.photos_eyebrow),
                    subtitle = stringResource(R.string.photos_subtitle),
                    actions = {
                        IconButton(
                            onClick = onImport,
                        ) { Icon(BcIcons.Image, contentDescription = stringResource(R.string.photos_import)) }
                    },
                )
            }
            if (!state.loading && state.photos.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        icon = BcIcons.Image,
                        title = stringResource(R.string.photos_empty_title),
                        body = stringResource(R.string.photos_empty_body),
                    )
                }
            }
            items(
                state.photos,
                key = { it.id },
            ) { photo -> PhotoTile(photo, onClick = { onPhoto(photo.id) }, modifier = Modifier.animateItem()) }
        }
        ExtendedFloatingActionButton(
            onClick = onCamera,
            icon = { Icon(BcIcons.Camera, contentDescription = null) },
            text = { Text(stringResource(R.string.photos_take)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun PhotoTile(
    photo: Photo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumb by rememberThumbnail(photo.contentUri)
    Column(modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            thumb?.let { Image(it, contentDescription = photo.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                ?: Icon(
                    BcIcons.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )
            analysisLabel(photo)?.let { (text, tone, pulse) ->
                StatusPill(
                    text = stringResource(text),
                    tone = tone,
                    pulse = pulse,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                )
            }
        }
        Text(
            photo.name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
    }
}
