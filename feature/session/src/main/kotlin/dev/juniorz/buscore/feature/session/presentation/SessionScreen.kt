package dev.juniorz.buscore.feature.session.presentation

import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.MonoStyle
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.SectionHeader
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.model.SessionPart
import dev.juniorz.buscore.feature.session.R
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

fun formatClock(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
fun SessionRoute(
    sessionId: String,
    viewModel: SessionViewModel = koinViewModel(key = "session-$sessionId") { parametersOf(sessionId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SessionScreen(state, viewModel::onIntent)
}

@OptIn(UnstableApi::class)
@Composable
fun SessionScreen(
    state: SessionUiState,
    onIntent: (SessionIntent) -> Unit = {},
) {
    val context = LocalContext.current
    val dataSource = koinInject<DataSource.Factory>()
    val player = remember { ExoPlayer.Builder(context).setMediaSourceFactory(ProgressiveMediaSource.Factory(dataSource)).build() }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { player.release() } }
    LaunchedEffect(state.audioUrl) {
        state.audioUrl?.let {
            player.setMediaItem(MediaItem.fromUri(it))
            player.prepare()
        }
    }
    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition
            durationMs = player.duration.coerceAtLeast(0L)
            playing = player.isPlaying
            delay(250)
        }
    }

    val active = activeSegment(state.segments, positionMs)
    val listState = rememberLazyListState()
    LaunchedEffect(active) { if (active >= 0) listState.animateScrollToItem((active - 1).coerceAtLeast(0)) }
    val session = state.session
    // The player stays pinned above the transcript, so auto-follow never scrolls it away.
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = session?.title ?: stringResource(R.string.session_loading), eyebrow = session?.topicName)
        if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.audioUrl != null) {
                PlayerCard(
                    playing = playing,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onToggle = { if (player.isPlaying) player.pause() else player.play() },
                    onSkip = { delta -> player.seekTo((player.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(0L))) },
                    onSeek = { fraction -> if (durationMs > 0) player.seekTo((fraction * durationMs).toLong()) },
                )
            } else if (session != null) {
                Notice(stringResource(R.string.session_audio_processing), tone = Tone.Info)
            }
            val job = state.job
            if (job != null) {
                JobProgressCard(job)
            } else if (session != null && !session.transcriptReady) {
                if (session.jobState == "WAITING_TRANSCRIPTION_API") {
                    Notice(stringResource(R.string.session_waiting_transcription), tone = Tone.Warn)
                } else {
                    Notice(stringResource(R.string.session_transcript_soon), tone = Tone.Info)
                }
            }
        }
        if (state.parts.size > 1) {
            PartsCard(
                parts = state.parts,
                busy = state.partsBusy,
                onIntent = onIntent,
                onSeek = { ms ->
                    player.seekTo(ms)
                    player.play()
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        // Tabs keep diagrams one tap away instead of below a long transcript.
        var tab by rememberSaveable { mutableIntStateOf(0) }
        val seekAndPlay: (Long) -> Unit = { ms ->
            player.seekTo(ms)
            player.play()
        }
        PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
            listOf(R.string.session_tab_transcript, R.string.session_tab_visuals, R.string.session_tab_map).forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(label)) })
            }
        }
        when (tab) {
            1 -> VisualsTab(state.visuals, onIntent, onSeek = seekAndPlay, modifier = Modifier.fillMaxWidth().weight(1f))
            2 -> ConceptMapTab(state.visuals, modifier = Modifier.fillMaxWidth().weight(1f))
            else -> TranscriptList(state, listState, active, seekAndPlay, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun TranscriptList(
    state: SessionUiState,
    listState: LazyListState,
    active: Int,
    onSeek: (Long) -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        if (state.segments.isNotEmpty()) SectionHeader(stringResource(R.string.session_transcript))
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(state.segments, key = { _, s -> s.idx }) { i, seg ->
                val current = i == active
                val bg by animateColorAsState(
                    if (current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    tween(200),
                    label = "segment",
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(bg)
                        .clickable { onSeek(seg.startMs) }
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        formatClock(seg.startMs),
                        style = MonoStyle,
                        color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(52.dp).padding(top = 2.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        seg.speaker?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(seg.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerCard(
    playing: Boolean,
    positionMs: Long,
    durationMs: Long,
    onToggle: () -> Unit,
    onSkip: (Long) -> Unit,
    onSeek: (Float) -> Unit,
) {
    BcCard(Modifier.fillMaxWidth()) {
        Slider(
            value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
            onValueChange = onSeek,
            colors =
                SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                ),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(
                formatClock(positionMs),
                style = MonoStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(formatClock(durationMs), style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onSkip(-SKIP_MS) }, modifier = Modifier.size(52.dp)) {
                Icon(
                    BcIcons.Back10,
                    contentDescription = stringResource(R.string.session_back10),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledIconButton(
                onClick = onToggle,
                modifier = Modifier.size(68.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Crossfade(playing, label = "play") { isPlaying ->
                    Icon(
                        if (isPlaying) BcIcons.Pause else BcIcons.Play,
                        contentDescription = stringResource(if (isPlaying) R.string.session_pause else R.string.session_play),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            IconButton(onClick = { onSkip(SKIP_MS) }, modifier = Modifier.size(52.dp)) {
                Icon(
                    BcIcons.Forward10,
                    contentDescription = stringResource(R.string.session_forward10),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private const val SKIP_MS = 10_000L

/** Parts of a multi-audio class: collapsed by default so the transcript keeps the space. */
@Composable
private fun PartsCard(
    parts: List<SessionPart>,
    busy: Boolean,
    onIntent: (SessionIntent) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<SessionPart?>(null) }
    BcCard(modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(BcIcons.AudioLines, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.session_parts) + " · " + parts.size,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f).padding(start = 10.dp),
            )
            Icon(
                BcIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).rotate(if (expanded) 90f else 0f),
            )
        }
        if (expanded) {
            Text(
                stringResource(R.string.session_part_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            parts.forEachIndexed { i, part ->
                key(part.id) {
                    Row(Modifier.fillMaxWidth().animateContentSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier
                                .weight(
                                    1f,
                                ).clip(MaterialTheme.shapes.small)
                                .clickable { onSeek(part.offsetMs) }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                "${i + 1}. ${part.fileName}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val processing = part.jobState != null && part.jobState != "COMPLETED"
                            Text(
                                formatClock(part.offsetMs) +
                                    (part.durationSec?.let { " · " + formatClock((it * 1000).toLong()) } ?: "") +
                                    (if (processing) " · " + stringResource(R.string.session_part_processing) else ""),
                                style = MonoStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onIntent(SessionIntent.Move(i, i - 1)) }, enabled = !busy && i > 0) {
                            Icon(
                                BcIcons.ArrowUp,
                                contentDescription = stringResource(R.string.session_part_up),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { onIntent(SessionIntent.Move(i, i + 1)) }, enabled = !busy && i < parts.lastIndex) {
                            Icon(
                                BcIcons.ArrowDown,
                                contentDescription = stringResource(R.string.session_part_down),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { confirm = part }, enabled = !busy) {
                            Icon(
                                BcIcons.Trash,
                                contentDescription = stringResource(R.string.session_part_remove),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    confirm?.let { part ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.session_part_remove_title)) },
            text = { Text(stringResource(R.string.session_part_remove_body, part.fileName)) },
            confirmButton = {
                TextButton(onClick = {
                    onIntent(SessionIntent.Remove(part.id))
                    confirm = null
                }) { Text(stringResource(R.string.session_part_remove_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.session_part_cancel)) } },
        )
    }
}
