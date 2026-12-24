package dev.juniorz.buscore.feature.update.presentation

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.juniorz.buscore.core.designsystem.BrandMark
import dev.juniorz.buscore.feature.update.R
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Duration.Companion.minutes

/** How often a check repeats while the app stays open (one also runs on every resume). */
private val RECHECK_EVERY = 30.minutes

@StringRes
internal fun failureMessage(code: String): Int =
    when (code) {
        "CHECKSUM_MISMATCH" -> R.string.update_error_checksum
        "NETWORK" -> R.string.update_error_network
        "DOWNLOAD_LINK_EXPIRED" -> R.string.update_error_link_expired
        else -> R.string.update_error_generic
    }

/**
 * Wraps the signed-in app: a mandatory update replaces the content until installed; an optional
 * one opens a dialog with an "Actualizar" button. Checks run on every resume and every
 * [RECHECK_EVERY] while the app is in front.
 */
@Composable
fun UpdateGate(
    viewModel: UpdateViewModel = koinViewModel(),
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.onIntent(UpdateIntent.Check)
                delay(RECHECK_EVERY)
            }
        }
    }
    val context = LocalContext.current
    val openSettings = {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
    }
    if (state.blocking) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            BrandMark(size = 56.dp)
            Text(stringResource(R.string.update_required), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.update_required_body, state.update?.versionName.orEmpty()))
            UpdateActions(state, viewModel::onIntent, openSettings)
        }
        return
    }
    // Owns the status-bar inset for the app below (AppRoot relies on it).
    Column(Modifier.fillMaxSize().statusBarsPadding()) { content() }
    val update = state.update
    if (update != null && (state as? UpdateUiState.Available)?.dismissed != true) {
        AlertDialog(
            onDismissRequest = { viewModel.onIntent(UpdateIntent.Dismiss) },
            icon = { BrandMark(size = 48.dp) },
            title = { Text(stringResource(R.string.update_available, update.versionName)) },
            text = {
                Text(
                    update.releaseNotes?.takeIf { it.isNotBlank() } ?: stringResource(R.string.update_available_body),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 8,
                )
            },
            confirmButton = { UpdateActions(state, viewModel::onIntent, openSettings) },
        )
    }
}

@Composable
private fun UpdateActions(
    state: UpdateUiState,
    onIntent: (UpdateIntent) -> Unit,
    openSettings: () -> Unit,
) {
    when (state) {
        is UpdateUiState.Downloading -> {
            LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.update_downloading), style = MaterialTheme.typography.bodySmall)
        }
        is UpdateUiState.NeedsPermission -> {
            Text(stringResource(R.string.update_permission), style = MaterialTheme.typography.bodySmall)
            Row {
                TextButton(onClick = openSettings) { Text(stringResource(R.string.update_open_settings)) }
                TextButton(onClick = { onIntent(UpdateIntent.Install) }) { Text(stringResource(R.string.update_retry)) }
            }
        }
        is UpdateUiState.Failed -> {
            Text(
                stringResource(failureMessage(state.code), state.code),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = { onIntent(UpdateIntent.Install) }) { Text(stringResource(R.string.update_retry)) }
        }
        else ->
            Row {
                Button(onClick = { onIntent(UpdateIntent.Install) }) { Text(stringResource(R.string.update_install)) }
                if (state.update?.mandatory ==
                    false
                ) {
                    TextButton(onClick = { onIntent(UpdateIntent.Dismiss) }) { Text(stringResource(R.string.update_later)) }
                }
            }
    }
}
