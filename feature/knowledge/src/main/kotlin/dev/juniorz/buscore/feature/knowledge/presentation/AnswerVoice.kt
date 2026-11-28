package dev.juniorz.buscore.feature.knowledge.presentation

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import java.util.Locale

/**
 * Plays one [SpeechPart] at a time: the server voice (WAV over the authed data source) or, when
 * there is none or it fails, the phone's TextToSpeech with its most natural voice for [locale].
 */
@OptIn(UnstableApi::class)
internal class AnswerVoice(
    context: Context,
    dataSource: DataSource.Factory,
    private val locale: () -> Locale,
) {
    private val main = Handler(Looper.getMainLooper())
    private val player = ExoPlayer.Builder(context).setMediaSourceFactory(ProgressiveMediaSource.Factory(dataSource)).build()
    private var ttsReady = false
    private var pendingText: Pair<String, () -> Unit>? = null
    private var onDone: (() -> Unit)? = null
    private var utterance = 0

    private val tts: TextToSpeech =
        TextToSpeech(context.applicationContext) { status ->
            main.post {
                ttsReady = status == TextToSpeech.SUCCESS
                pendingText?.let { (text, done) ->
                    pendingText = null
                    speakOnDevice(text, done)
                }
            }
        }

    init {
        player.addListener(
            object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) finish()
                }

                override fun onPlayerError(error: PlaybackException) {
                    // Server audio failed mid-way: say the same text with the device voice.
                    val text = currentText ?: return finish()
                    val done = onDone ?: return
                    onDone = null
                    speakOnDevice(text, done)
                }
            },
        )
        tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    main.post { if (utteranceId == "part-$utterance") finish() }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    main.post { if (utteranceId == "part-$utterance") finish() }
                }

                override fun onError(
                    utteranceId: String?,
                    errorCode: Int,
                ) {
                    main.post { if (utteranceId == "part-$utterance") finish() }
                }
            },
        )
    }

    private var currentText: String? = null

    /** Plays [part]; [done] runs once when it ends (not after [stop]). */
    fun play(
        part: SpeechPart,
        done: () -> Unit,
    ) {
        stop()
        currentText = part.text
        val url = part.audioUrl
        if (url == null) {
            speakOnDevice(part.text, done)
        } else {
            onDone = done
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.play()
        }
    }

    fun stop() {
        onDone = null
        pendingText = null
        currentText = null
        player.stop()
        player.clearMediaItems()
        if (ttsReady) tts.stop()
    }

    fun release() {
        stop()
        player.release()
        tts.shutdown()
    }

    private fun finish() {
        val done = onDone ?: return
        onDone = null
        currentText = null
        done()
    }

    private fun speakOnDevice(
        text: String,
        done: () -> Unit,
    ) {
        if (!ttsReady) {
            pendingText = text to done
            return
        }
        onDone = done
        val loc = locale()
        bestVoice(loc)?.let { tts.voice = it } ?: tts.setLanguage(loc)
        tts.setSpeechRate(1.0f)
        tts.setPitch(1.0f)
        utterance++
        val chunk = text.take(TextToSpeech.getMaxSpeechInputLength())
        if (tts.speak(chunk, TextToSpeech.QUEUE_FLUSH, null, "part-$utterance") != TextToSpeech.SUCCESS) finish()
    }

    /**
     * Most natural installed voice for the language: highest quality first, the user's country
     * next (es-MX for a Mexican phone), offline voices before network ones, no "legacy" voices.
     */
    private fun bestVoice(loc: Locale): Voice? =
        runCatching { tts.voices }
            .getOrNull()
            .orEmpty()
            .filter { it.locale.language == loc.language && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .maxWithOrNull(
                compareBy<Voice> { it.quality }
                    .thenBy { loc.country.isNotEmpty() && it.locale.country == loc.country }
                    .thenBy { !it.isNetworkConnectionRequired },
            )
}
