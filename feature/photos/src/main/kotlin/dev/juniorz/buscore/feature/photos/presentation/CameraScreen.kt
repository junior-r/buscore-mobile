package dev.juniorz.buscore.feature.photos.presentation

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.EmptyState
import dev.juniorz.buscore.feature.photos.R
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CameraX preview + shutter. Each shot goes straight to the shared gallery (Pictures/BusCore), so
 * it stays even if BusCore is uninstalled; nothing is uploaded. [onSaved] gets the MediaStore URI.
 */
@Composable
fun CameraRoute(
    onOpenPhoto: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: PhotosViewModel = koinViewModel(),
) {
    val opened by viewModel.opened.collectAsStateWithLifecycle()
    LaunchedEffect(opened) {
        opened?.let {
            viewModel.openedHandled()
            onOpenPhoto(it)
        }
    }
    CameraGate(onSaved = viewModel::captured, onFailed = viewModel::captureFailed, onBack = onBack)
}

@Composable
private fun CameraGate(
    onSaved: (uri: String, defaultName: String) -> Unit,
    onFailed: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var denied by remember { mutableStateOf(false) }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            granted = ok
            denied = !ok
        }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    when {
        granted -> CameraPreview(onSaved, onFailed, onBack)
        denied ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = BcIcons.Camera,
                    title = stringResource(R.string.photos_camera_denied_title),
                    body = stringResource(R.string.photos_camera_denied_body),
                )
            }
        else -> Box(Modifier.fillMaxSize().background(Color.Black))
    }
}

@Composable
private fun CameraPreview(
    onSaved: (uri: String, defaultName: String) -> Unit,
    onFailed: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var busy by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    val namePrefix = stringResource(R.string.photos_default_name)

    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            // No camera, camera in use or a broken HAL: show a state instead of crashing.
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                provider.unbindAll()
                provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            }.onFailure { unavailable = true }
        }, ContextCompat.getMainExecutor(context))
        onDispose { runCatching { future.get().unbindAll() } }
    }

    if (unavailable) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = BcIcons.Camera,
                title = stringResource(R.string.photos_camera_unavailable_title),
                body = stringResource(R.string.photos_camera_unavailable_body),
                action = { TextButton(onClick = onBack) { Text(stringResource(R.string.photos_back)) } },
            )
        }
        return
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ previewView }, Modifier.fillMaxSize())
        IconButton(onClick = onBack, modifier = Modifier.statusBarsPadding().padding(8.dp)) {
            Icon(BcIcons.ArrowBack, contentDescription = stringResource(R.string.photos_back), tint = Color.White)
        }
        FilledIconButton(
            onClick = {
                if (busy) return@FilledIconButton
                busy = true
                val stamp = Date()
                val values =
                    ContentValues().apply {
                        put(
                            MediaStore.Images.Media.DISPLAY_NAME,
                            "BusCore_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(stamp)}.jpg",
                        )
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BusCore")
                    }
                val output =
                    ImageCapture.OutputFileOptions
                        .Builder(
                            context.contentResolver,
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            values,
                        ).build()
                capture.takePicture(
                    output,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                            busy = false
                            val name = "$namePrefix ${SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(stamp)}"
                            result.savedUri?.let { onSaved(it.toString(), name) }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            busy = false
                            onFailed()
                        }
                    },
                )
            },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
                    .size(76.dp)
                    .border(4.dp, Color.White, CircleShape),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp)
            } else {
                Icon(
                    BcIcons.Camera,
                    contentDescription = stringResource(R.string.photos_shutter),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}
