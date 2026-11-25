package dev.juniorz.buscore.feature.record.presentation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.model.RecorderState
import dev.juniorz.buscore.core.model.UploadState
import org.koin.androidx.compose.koinViewModel

@Composable
fun RecordRoute(
    sharedUri: String?,
    onSharedConsumed: () -> Unit,
    onOpenSession: (String) -> Unit,
    viewModel: RecordViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            if (granted[Manifest.permission.RECORD_AUDIO] == true) viewModel.onIntent(RecordIntent.Start)
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.onIntent(RecordIntent.Import(it.toString())) }
        }
    RecordScreen(
        state = state,
        sharedUri = sharedUri,
        onIntent = viewModel::onIntent,
        onRecord = {
            val needed =
                buildList {
                    add(Manifest.permission.RECORD_AUDIO)
                    if (Build.VERSION.SDK_INT >=
                        33
                    ) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            permissions.launch(needed.toTypedArray())
        },
        onPick = { picker.launch(arrayOf("audio/*", "video/*")) },
        onImportShared = {
            sharedUri?.let { viewModel.onIntent(RecordIntent.Import(it)) }
            onSharedConsumed()
        },
        onOpenSession = onOpenSession,
    )
}

@Composable
fun RecordScreen(
    state: RecordUiState,
    sharedUri: String?,
    onIntent: (RecordIntent) -> Unit,
    onRecord: () -> Unit,
    onPick: () -> Unit,
    onImportShared: () -> Unit,
    onOpenSession: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var elapsed by remember { mutableStateOf(0L) }
    val recording = state.recorder as? RecorderState.Recording
    LaunchedEffect(recording) {
        while (recording != null) {
            elapsed = System.currentTimeMillis() - recording.startedAtMs
            kotlinx.coroutines.delay(1_000)
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Grabar o importar", style = MaterialTheme.typography.headlineSmall)
        Text("Tema", style = MaterialTheme.typography.labelMedium)
        Row {
            OutlinedButton(onClick = { menu = true }, enabled = recording == null) {
                Text(state.topics.firstOrNull { it.id == state.topicId }?.name ?: "Elige un tema")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                state.topics.forEach { t ->
                    DropdownMenuItem(text = { Text(t.name) }, onClick = {
                        onIntent(RecordIntent.SelectTopic(t.id))
                        menu = false
                    })
                }
            }
        }
        OutlinedTextField(
            value = state.title,
            onValueChange = { onIntent(RecordIntent.TitleChanged(it)) },
            label = { Text("Título de la clase") },
            singleLine = true,
            enabled = recording == null,
            modifier = Modifier.fillMaxWidth(),
        )
        when (state.recorder) {
            is RecorderState.Recording ->
                Button(onClick = { onIntent(RecordIntent.Stop) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Detener (${elapsed / 60000}:${"%02d".format((elapsed / 1000) % 60)})")
                }
            RecorderState.Saving -> Text("Guardando grabación…")
            else ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRecord, enabled = state.topicId != null) { Text("Grabar") }
                    OutlinedButton(onClick = onPick, enabled = state.topicId != null) { Text("Importar archivo") }
                }
        }
        (state.recorder as? RecorderState.Failed)?.let { Text(it.reason, color = MaterialTheme.colorScheme.error) }
        if (sharedUri != null) {
            Row {
                Text("Recibiste un audio compartido.", modifier = Modifier.weight(1f))
                TextButton(onClick = onImportShared, enabled = state.topicId != null) { Text("Importar aquí") }
            }
        }
        state.message?.let {
            Row {
                Text(it, modifier = Modifier.weight(1f))
                TextButton(onClick = { onIntent(RecordIntent.DismissMessage) }) { Text("OK") }
            }
        }
        HorizontalDivider()
        Text("Subidas", style = MaterialTheme.typography.titleMedium)
        if (state.recordings.isEmpty()) Text("Las grabaciones se suben solas cuando hay conexión; si se corta, continúan donde quedaron.")
        LazyColumn {
            items(state.recordings, key = { it.clientUploadId }) { r ->
                ListItem(
                    headlineContent = { Text(r.title) },
                    supportingContent = { Text(uploadLabel(r)) },
                    trailingContent = {
                        when {
                            r.uploadState == UploadState.FAILED && r.lastError !in setOf("DUPLICATE_CONTENT", "FILE_MISSING") ->
                                TextButton(onClick = { onIntent(RecordIntent.Retry(r.clientUploadId)) }) { Text("Reintentar") }
                            r.sessionId != null && r.uploadState == UploadState.SYNCED -> Text("Ver")
                            else -> {}
                        }
                    },
                    modifier = Modifier.clickable(enabled = r.sessionId != null) { r.sessionId?.let(onOpenSession) },
                )
            }
        }
    }
}
