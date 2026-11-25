package dev.juniorz.buscore.feature.knowledge.presentation

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun AskRoute(
    onSession: (String) -> Unit,
    viewModel: AskViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dataSource = koinInject<DataSource.Factory>()
    val player = remember { ExoPlayer.Builder(context).setMediaSourceFactory(ProgressiveMediaSource.Factory(dataSource)).build() }
    // Device TTS: fallback when the server has no audio or playback fails (works offline).
    val tts = remember { TextToSpeech(context) { } }
    DisposableEffect(Unit) {
        onDispose {
            player.release()
            tts.shutdown()
        }
    }

    // System speech recognizer (on-device when available): text then goes to /qa/ask.
    val recognizer =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) {
                viewModel.onIntent(AskIntent.Edit(heard))
                viewModel.onIntent(AskIntent.Submit)
            }
        }

    LaunchedEffect(state.speech) {
        val speech = state.speech ?: return@LaunchedEffect
        val speakLocally = {
            tts.language = Locale.forLanguageTag("es")
            tts.speak(speech.text, TextToSpeech.QUEUE_FLUSH, null, "answer")
        }
        if (speech.audioUrl == null) {
            speakLocally()
        } else {
            player.addListener(
                object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        player.removeListener(this)
                        speakLocally()
                    }
                },
            )
            player.setMediaItem(MediaItem.fromUri(speech.audioUrl))
            player.prepare()
            player.play()
        }
        viewModel.onIntent(AskIntent.SpeechDone)
    }

    Column(Modifier.fillMaxSize()) {
        Text("Preguntar", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp))
        OutlinedTextField(
            value = state.question,
            onValueChange = { viewModel.onIntent(AskIntent.Edit(it)) },
            label = { Text("Pregunta sobre tus clases") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { viewModel.onIntent(AskIntent.Submit) }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Row(Modifier.padding(16.dp)) {
            Button(onClick = { viewModel.onIntent(AskIntent.Submit) }, enabled = !state.asking) { Text("Preguntar") }
            OutlinedButton(
                onClick = {
                    val intent =
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es")
                            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    runCatching { recognizer.launch(intent) }
                },
                enabled = !state.asking,
                modifier = Modifier.padding(start = 8.dp),
            ) { Text("Hablar") }
        }
        if (state.asking) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.error?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error) }
        val a = state.answer ?: return@Column
        LazyColumn(Modifier.padding(horizontal = 16.dp)) {
            item {
                when (a.mode) {
                    "ANSWER" -> Text(a.answer.orEmpty())
                    "NOT_COVERED" -> Text("No encontré eso en tus clases.")
                    else ->
                        Text(
                            "${a.degradedReason ?: "Sin respuesta generada."} Momentos más relevantes:",
                            color = MaterialTheme.colorScheme.secondary,
                        )
                }
                TextButton(onClick = { viewModel.onIntent(AskIntent.Listen) }) { Text("Escuchar") }
            }
            items(if (a.mode == "ANSWER") a.citations else a.excerpts, key = { "${it.n}-${it.sessionId}-${it.startMs}" }) { c ->
                ListItem(
                    overlineContent = { Text("[${c.n}] ${c.sessionTitle}${c.startMs?.let { " · ${formatClock(it)}" } ?: ""}") },
                    headlineContent = { Text(c.snippet, maxLines = 3) },
                    modifier = Modifier.clickable { onSession(c.sessionId) },
                )
            }
        }
    }
}
