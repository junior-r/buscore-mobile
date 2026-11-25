package dev.juniorz.buscore.feature.session.presentation

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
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
    LaunchedEffect(active) { if (active >= 0) listState.animateScrollToItem(active) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val session = state.session
        Text(session?.topicName ?: "", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 12.dp))
        Text(session?.title ?: "Cargando…", style = MaterialTheme.typography.headlineSmall)
        if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.audioUrl != null) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Button(
                    onClick = { if (player.isPlaying) player.pause() else player.play() },
                ) { Text(if (playing) "Pausa" else "Reproducir") }
                Text("  ${formatClock(positionMs)} / ${formatClock(durationMs)}")
            }
            Slider(
                value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                onValueChange = { if (durationMs > 0) player.seekTo((it * durationMs).toLong()) },
            )
        } else if (session != null) {
            Text("El audio todavía se está procesando.", modifier = Modifier.padding(vertical = 8.dp))
        }
        if (session != null && !session.transcriptReady) {
            Text(
                if (session.jobState ==
                    "WAITING_TRANSCRIPTION_API"
                ) {
                    "Esperando al servicio de transcripción. Se reanudará automáticamente."
                } else {
                    "La transcripción aparecerá aquí cuando esté lista."
                },
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(state.segments, key = { _, s -> s.idx }) { i, seg ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(if (i == active) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
                        .clickable {
                            player.seekTo(seg.startMs)
                            player.play()
                        }.padding(vertical = 6.dp, horizontal = 4.dp),
                ) {
                    Text(formatClock(seg.startMs), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                    Column {
                        seg.speaker?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                        Text(seg.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
