package dev.juniorz.buscore.feature.session.presentation

import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
    SessionScreen(state)
}

@OptIn(UnstableApi::class)
@Composable
fun SessionScreen(state: SessionUiState) {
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
            if (session != null && !session.transcriptReady) {
                if (session.jobState == "WAITING_TRANSCRIPTION_API") {
                    Notice(stringResource(R.string.session_waiting_transcription), tone = Tone.Warn)
                } else {
                    Notice(stringResource(R.string.session_transcript_soon), tone = Tone.Info)
                }
            }
        }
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
                        .clickable {
                            player.seekTo(seg.startMs)
                            player.play()
                        }.padding(vertical = 10.dp, horizontal = 12.dp),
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
