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
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BrandMark
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.feature.update.R
import org.koin.androidx.compose.koinViewModel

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
 * one shows a banner above it.
 */
@Composable
fun UpdateGate(
    viewModel: UpdateViewModel = koinViewModel(),
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
    // Owns the status-bar inset, so the update banner and the app below share it once.
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        val available = state as? UpdateUiState.Available
        if (state.update != null && available?.dismissed != true) {
            BcCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), highlighted = true) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(stringResource(R.string.update_available, state.update?.versionName.orEmpty()), Tone.Accent)
                    state.update?.releaseNotes?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 4,
                        )
                    }
                    UpdateActions(state, viewModel::onIntent, openSettings)
                }
            }
        }
        content()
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
