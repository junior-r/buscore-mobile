package dev.juniorz.buscore.feature.knowledge.presentation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.datasource.DataSource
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

private const val CLIP_TYPE = "audio/ogg"

@Composable
fun AskRoute(
    onSession: (String) -> Unit,
    viewModel: AskViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dataSource = koinInject<DataSource.Factory>()

    // Voice language: the app language, with the phone's country when it matches (es → es-MX).
    val appLocale = LocalConfiguration.current.locales[0]
    val speechLocale =
        remember(appLocale) {
            val device = Locale.getDefault()
            if (appLocale.country.isEmpty() && device.language == appLocale.language) device else appLocale
        }
    val currentLocale by rememberUpdatedState(speechLocale)
    // The server voice (Piper) is Spanish: other app languages use the phone's voice.
    val serverVoice = speechLocale.language == "es"

    var level by remember { mutableFloatStateOf(0f) }
    val intent = viewModel::onIntent
    val voice = remember { AnswerVoice(context, dataSource) { currentLocale } }
    val recorder =
        remember {
            ClipRecorder(
                context,
                onLevel = { level = it },
                onClip = { intent(AskIntent.ClipRecorded(it, CLIP_TYPE)) },
                onFailure = { intent(AskIntent.ListenFailed(it)) },
            )
        }
    val recognizer =
        remember {
            DeviceRecognizer(
                context,
                onLevel = { level = it },
                onPartial = { intent(AskIntent.Hearing(it)) },
                onFinal = { intent(AskIntent.Recognized(it)) },
                onFailure = { intent(AskIntent.ListenFailed(it)) },
            )
        }
    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            recognizer.cancel()
            voice.release()
        }
    }
    // Leaving the app ends the conversation: no hidden recording, no voice in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        recorder.cancel()
        recognizer.cancel()
        intent(AskIntent.StopSpeaking)
    }

    val startListening = {
        val started =
            if (state.deviceRecognition) recognizer.start(currentLocale.toLanguageTag()) else recorder.start()
        if (started) {
            intent(AskIntent.ListeningStarted)
        } else if (!state.deviceRecognition) {
            intent(AskIntent.ListenFailed(ListenFailure.MIC_BUSY))
        }
    }
    val micPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) startListening() else intent(AskIntent.ListenFailed(ListenFailure.MIC_DENIED))
        }
    val onMic = {
        when (state.phase) {
            VoicePhase.IDLE ->
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    startListening()
                } else {
                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            VoicePhase.LISTENING -> if (recorder.recording) recorder.stop() else recognizer.stop()
            VoicePhase.SPEAKING -> intent(AskIntent.StopSpeaking)
            VoicePhase.THINKING -> Unit
        }
    }

    // Server recognition is down: listen again right away with the phone's recognizer.
    LaunchedEffect(state.listenOnDevice) {
        if (!state.listenOnDevice) return@LaunchedEffect
        intent(AskIntent.ListenOnDeviceConsumed)
        if (recognizer.start(currentLocale.toLanguageTag())) intent(AskIntent.ListeningStarted)
    }

    // Asked by voice → answered by voice, without a tap.
    val autoSpoken = state.answer?.let { spokenText(it) }?.asString()
    LaunchedEffect(state.speakAnswer) {
        if (!state.speakAnswer) return@LaunchedEffect
        intent(AskIntent.SpeakAnswerConsumed)
        autoSpoken?.let { intent(AskIntent.Listen(it, serverVoice)) }
    }

    // Play the current part once it is ready; the next starts when it ends.
    val plan = state.speech
    val part = plan?.playing
    LaunchedEffect(plan?.id, plan?.current, part?.ready) {
        if (plan == null || part == null) {
            voice.stop()
        } else if (part.ready) {
            val id = plan.id
            val index = plan.current
            voice.play(part) { intent(AskIntent.SpeechPartDone(id, index)) }
        }
    }

    AskScreen(state = state, level = level, serverVoice = serverVoice, onMic = onMic, onIntent = intent, onSession = onSession)
}

@Composable
private fun AskScreen(
    state: AskUiState,
    level: Float,
    serverVoice: Boolean,
    onMic: () -> Unit,
    onIntent: (AskIntent) -> Unit,
    onSession: (String) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            ScreenHeader(
                title = stringResource(R.string.ask_title),
                eyebrow = stringResource(R.string.ask_eyebrow),
                subtitle = stringResource(R.string.ask_subtitle),
            )
        }
        item { VoiceCard(state, level, onMic) }
        item {
            BcCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = state.question,
                    onValueChange = { onIntent(AskIntent.Edit(it)) },
                    placeholder = { Text(stringResource(R.string.ask_placeholder)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onIntent(AskIntent.Submit) }),
                    shape = MaterialTheme.shapes.small,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onIntent(AskIntent.Submit) },
                        enabled = !state.asking && state.question.isNotBlank(),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.height(48.dp),
                    ) {
                        if (state.asking && state.phase == VoicePhase.IDLE) {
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
            val speaking = state.speech != null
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
                    FilledTonalButton(
                        onClick = { onIntent(if (speaking) AskIntent.StopSpeaking else AskIntent.Listen(spoken, serverVoice)) },
                        shape = MaterialTheme.shapes.extraLarge,
                    ) {
                        Icon(if (speaking) BcIcons.Stop else BcIcons.Volume, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(if (speaking) R.string.ask_stop else R.string.ask_listen), Modifier.padding(start = 6.dp))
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

/** The conversation control: one big button whose look follows listening / thinking / speaking. */
@Composable
private fun VoiceCard(
    state: AskUiState,
    level: Float,
    onMic: () -> Unit,
) {
    val phase = state.phase
    val pulse by rememberInfiniteTransition(label = "voice").animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse",
    )
    val voiceLevel by animateFloatAsState(level, tween(90), label = "level")
    val ringScale =
        when (phase) {
            VoicePhase.LISTENING -> 1f + 0.45f * voiceLevel
            VoicePhase.SPEAKING -> pulse
            else -> 1f
        }
    val active = phase != VoicePhase.IDLE
    val color = if (phase == VoicePhase.LISTENING) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val action =
        stringResource(
            when (phase) {
                VoicePhase.IDLE -> R.string.ask_talk
                VoicePhase.LISTENING -> R.string.ask_send_voice
                VoicePhase.THINKING -> R.string.ask_thinking
                VoicePhase.SPEAKING -> R.string.ask_stop
            },
        )
    BcCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                if (active) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.18f)),
                    )
                }
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(color)
                        .clickable(enabled = phase != VoicePhase.THINKING, onClick = onMic)
                        .semantics { contentDescription = action },
                    contentAlignment = Alignment.Center,
                ) {
                    when (phase) {
                        VoicePhase.THINKING ->
                            CircularProgressIndicator(Modifier.size(34.dp), strokeWidth = 3.dp, color = MaterialTheme.colorScheme.onPrimary)
                        VoicePhase.IDLE ->
                            Icon(
                                BcIcons.Mic,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp),
                            )
                        VoicePhase.LISTENING ->
                            Icon(
                                BcIcons.Send,
                                null,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(32.dp),
                            )
                        VoicePhase.SPEAKING ->
                            Icon(
                                BcIcons.Stop,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp),
                            )
                    }
                }
            }
            AnimatedContent(phase, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "voiceText") { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(
                            when (p) {
                                VoicePhase.IDLE -> R.string.ask_voice_idle
                                VoicePhase.LISTENING -> R.string.ask_listening
                                VoicePhase.THINKING -> R.string.ask_thinking
                                VoicePhase.SPEAKING -> R.string.ask_speaking
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        when (p) {
                            VoicePhase.LISTENING -> state.heard.ifBlank { stringResource(R.string.ask_listening_hint) }
                            VoicePhase.THINKING -> state.question.ifBlank { stringResource(R.string.ask_thinking_hint) }
                            VoicePhase.SPEAKING -> stringResource(R.string.ask_speaking_hint)
                            VoicePhase.IDLE -> stringResource(R.string.ask_voice_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                    )
                }
            }
        }
    }
}
