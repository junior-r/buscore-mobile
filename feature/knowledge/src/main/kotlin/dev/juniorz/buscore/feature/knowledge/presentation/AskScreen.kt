package dev.juniorz.buscore.feature.knowledge.presentation

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.designsystem.asString
import dev.juniorz.buscore.feature.knowledge.R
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

    val listen = {
        val intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        runCatching { recognizer.launch(intent) }
        Unit
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ScreenHeader(
                title = stringResource(R.string.ask_title),
                eyebrow = stringResource(R.string.ask_eyebrow),
                subtitle = stringResource(R.string.ask_subtitle),
            )
        }
        item {
            BcCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = state.question,
                    onValueChange = { viewModel.onIntent(AskIntent.Edit(it)) },
                    placeholder = { Text(stringResource(R.string.ask_placeholder)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { viewModel.onIntent(AskIntent.Submit) }),
                    shape = MaterialTheme.shapes.small,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = listen,
                        enabled = !state.asking,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(BcIcons.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.ask_talk), Modifier.padding(start = 8.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { viewModel.onIntent(AskIntent.Submit) },
                        enabled = !state.asking && state.question.isNotBlank(),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.height(48.dp),
                    ) {
                        if (state.asking) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(BcIcons.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Text(stringResource(R.string.ask_submit), Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        val a = state.answer ?: return@LazyColumn
        item {
            val spoken = spokenText(a)?.asString().orEmpty()
            BcCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).animateItem(), highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        BcIcons.Sparkles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(R.string.ask_answer),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                    FilledTonalButton(onClick = { viewModel.onIntent(AskIntent.Listen(spoken)) }, shape = MaterialTheme.shapes.extraLarge) {
                        Icon(BcIcons.Volume, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.ask_listen), Modifier.padding(start = 6.dp))
                    }
                }
                when (a.mode) {
                    "ANSWER" -> Text(a.answer.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    "NOT_COVERED" -> Text(stringResource(R.string.ask_not_covered), style = MaterialTheme.typography.bodyLarge)
                    else ->
                        Notice(
                            stringResource(R.string.ask_excerpts_intro, a.degradedReason ?: stringResource(R.string.ask_no_answer)),
                            tone = Tone.Warn,
                        )
                }
            }
        }
        items(if (a.mode == "ANSWER") a.citations else a.excerpts, key = { "${it.n}-${it.sessionId}-${it.startMs}" }) { c ->
            BcCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).animateItem(), onClick = { onSession(c.sessionId) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${c.n}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${c.sessionTitle}${c.startMs?.let { " · ${formatClock(it)}" } ?: ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(c.snippet, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                    }
                }
            }
        }
    }
}
