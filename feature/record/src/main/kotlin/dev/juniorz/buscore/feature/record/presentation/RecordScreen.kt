package dev.juniorz.buscore.feature.record.presentation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BcNameSheet
import dev.juniorz.buscore.core.designsystem.BusCore
import dev.juniorz.buscore.core.designsystem.GradientProgress
import dev.juniorz.buscore.core.designsystem.IconBadge
import dev.juniorz.buscore.core.designsystem.MonoStyle
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.SectionHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.designsystem.asString
import dev.juniorz.buscore.core.designsystem.pressScale
import dev.juniorz.buscore.core.model.RecorderState
import dev.juniorz.buscore.core.model.Recording
import dev.juniorz.buscore.core.model.UploadState
import dev.juniorz.buscore.feature.record.R
import org.koin.androidx.compose.koinViewModel

@Composable
fun RecordRoute(
    sharedUri: String?,
    onSharedConsumed: () -> Unit,
    onOpenSession: (String) -> Unit,
    onPhotos: () -> Unit = {},
    viewModel: RecordViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultTitle = stringResource(R.string.record_default_title)
    val permissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            if (granted[Manifest.permission.RECORD_AUDIO] == true) viewModel.onIntent(RecordIntent.Start(defaultTitle))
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
        onPhotos = onPhotos,
    )
}

private fun uploadTone(r: Recording): Pair<Tone, Boolean> =
    when (r.uploadState) {
        UploadState.SYNCED -> Tone.Success to false
        UploadState.FAILED -> Tone.Danger to false
        UploadState.UPLOADED, UploadState.SERVER_PROCESSING ->
            (if (r.serverState == "WAITING_TRANSCRIPTION_API") Tone.Warn else Tone.Info) to true
        else -> Tone.Info to true
    }

@Composable
private fun RecordButton(
    recording: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val danger = BusCore.status.danger
    val ring by rememberInfiniteTransition(label = "rec").animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Restart),
        label = "ring",
    )
    val interaction = remember { MutableInteractionSource() }
    val stopOrRecord = stringResource(if (recording) R.string.record_stop else R.string.record_start)
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        if (recording) {
            Box(
                Modifier
                    .size(96.dp)
                    .scale(ring)
                    .alpha((1.35f - ring) / 0.35f * 0.5f)
                    .clip(CircleShape)
                    .background(danger),
            )
        }
        Box(
            Modifier
                .size(96.dp)
                .pressScale(interaction)
                .clip(CircleShape)
                .background(
                    when {
                        recording -> danger
                        enabled -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                ).clickable(interaction, ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = stopOrRecord },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (recording) BcIcons.Stop else BcIcons.Mic,
                contentDescription = null,
                tint = if (enabled || recording) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
        }
    }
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
    onPhotos: () -> Unit = {},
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            ScreenHeader(
                title = stringResource(R.string.record_title),
                eyebrow = stringResource(R.string.record_eyebrow),
                subtitle = stringResource(R.string.record_subtitle),
                actions = {
                    // Board photos live next to recordings: both are "capture" for a class.
                    IconButton(onClick = onPhotos) { Icon(BcIcons.Camera, contentDescription = stringResource(R.string.record_photos)) }
                },
            )
        }
        item {
            BcCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Box {
                    OutlinedButton(
                        onClick = { menu = true },
                        enabled = recording == null,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Icon(BcIcons.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            state.topics.firstOrNull { it.id == state.topicId }?.name ?: stringResource(R.string.record_choose_topic),
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                            maxLines = 1,
                        )
                        Icon(BcIcons.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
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
                val canAddTopic = state.canWrite && state.categories.isNotEmpty()
                val canAddFirstCategory = state.categories.isEmpty() && state.canCreateRoot
                if (recording == null && (canAddTopic || canAddFirstCategory)) {
                    TextButton(
                        onClick = {
                            onIntent(
                                RecordIntent.OpenSheet(
                                    if (canAddTopic) RecordSheet.NewTopic(state.categories.singleOrNull()?.id) else RecordSheet.NewCategory,
                                ),
                            )
                        },
                    ) {
                        Icon(BcIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(if (canAddTopic) R.string.record_new_topic else R.string.record_new_category),
                            Modifier.padding(start = 6.dp),
                        )
                    }
                } else if (state.topics.isEmpty() && !state.canWrite) {
                    Text(
                        stringResource(R.string.record_no_access),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { onIntent(RecordIntent.TitleChanged(it)) },
                    label = { Text(stringResource(R.string.record_class_title)) },
                    singleLine = true,
                    enabled = recording == null,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when (state.recorder) {
                    RecorderState.Saving -> {
                        CircularProgressIndicator()
                        Text(
                            stringResource(R.string.record_saving),
                            Modifier.padding(top = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    else -> {
                        RecordButton(
                            recording = recording != null,
                            enabled = recording != null || state.topicId != null,
                            onClick = { if (recording != null) onIntent(RecordIntent.Stop) else onRecord() },
                        )
                        Text(
                            if (recording != null) {
                                "${elapsed / 60000}:${"%02d".format((elapsed / 1000) % 60)}"
                            } else if (state.topicId == null) {
                                stringResource(R.string.record_choose_topic_first)
                            } else {
                                stringResource(R.string.record_tap_to_record)
                            },
                            style =
                                if (recording !=
                                    null
                                ) {
                                    MonoStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize)
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                            color = if (recording != null) BusCore.status.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (recording == null) {
                            TextButton(onClick = onPick, enabled = state.topicId != null, modifier = Modifier.padding(top = 4.dp)) {
                                Icon(BcIcons.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(stringResource(R.string.record_import_file), Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
            }
        }
        (state.recorder as? RecorderState.Failed)?.let { item { Notice(it.reason, Modifier.padding(horizontal = 16.dp), Tone.Danger) } }
        if (sharedUri != null) {
            item {
                Notice(stringResource(R.string.record_shared_received), Modifier.padding(horizontal = 16.dp), Tone.Info) {
                    TextButton(onClick = onImportShared, enabled = state.topicId != null) { Text(stringResource(R.string.record_import)) }
                }
            }
        }
        item { SectionHeader(stringResource(R.string.record_uploads)) }
        if (state.recordings.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.record_uploads_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        items(state.recordings, key = { it.clientUploadId }) { r ->
            val (tone, pulse) = uploadTone(r)
            BcCard(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).animateItem(),
                onClick = r.sessionId?.let { id -> { onOpenSession(id) } },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(BcIcons.AudioLines, Tone.Accent, size = 40.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                        StatusPill(uploadText(r).asString(), tone, pulse)
                        if (r.uploadState == UploadState.UPLOADING && r.sizeBytes > 0) {
                            GradientProgress(r.bytesUploaded.toFloat() / r.sizeBytes)
                        }
                    }
                    if (r.uploadState == UploadState.FAILED && r.lastError !in setOf("DUPLICATE_CONTENT", "FILE_MISSING")) {
                        TextButton(
                            onClick = { onIntent(RecordIntent.Retry(r.clientUploadId)) },
                        ) { Text(stringResource(R.string.record_retry)) }
                    }
                }
            }
        }
    }
    state.sheet?.let { sheet -> RecordCatalogSheet(sheet, state, onIntent) }
}

@Composable
private fun RecordCatalogSheet(
    sheet: RecordSheet,
    state: RecordUiState,
    onIntent: (RecordIntent) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    key(sheet is RecordSheet.NewCategory) {
        BcNameSheet(
            title = stringResource(if (sheet is RecordSheet.NewCategory) R.string.record_new_category else R.string.record_new_topic),
            label = stringResource(R.string.record_name),
            confirmLabel = stringResource(R.string.record_create),
            busy = state.saving,
            canConfirm = sheet is RecordSheet.NewCategory || (sheet as RecordSheet.NewTopic).categoryId != null,
            onDismiss = { onIntent(RecordIntent.CloseSheet) },
            onConfirm = { onIntent(RecordIntent.CreateInSheet(it)) },
        ) {
            if (sheet is RecordSheet.NewTopic) {
                Box {
                    OutlinedButton(
                        onClick = { picking = true },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Icon(BcIcons.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            state.categories.firstOrNull { it.id == sheet.categoryId }?.name
                                ?: stringResource(R.string.record_choose_category),
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                            maxLines = 1,
                        )
                    }
                    DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                        state.categories.forEach { c ->
                            DropdownMenuItem(
                                text = { Text("\u00A0".repeat(c.depth * 2) + c.name) },
                                onClick = {
                                    onIntent(RecordIntent.PickSheetCategory(c.id))
                                    picking = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
