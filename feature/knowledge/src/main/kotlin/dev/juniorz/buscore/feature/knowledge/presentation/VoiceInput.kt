package dev.juniorz.buscore.feature.knowledge.presentation

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.io.File

/** Push-to-talk limits (PROJECT_PROPOSAL §5.10): ≤ 15 s Opus, far below the 2 MB server limit. */
private const val MAX_CLIP_MS = 15_000
private const val LEVEL_POLL_MS = 80L

/** Amplitude (0–32767) above which the user is speaking, and the pause that ends the question. */
private const val SPEECH_LEVEL = 2_200
private const val END_SILENCE_MS = 1_700L
private const val NO_SPEECH_MS = 6_000L

/** Recognizer errors caused by the user or the mic, not by the engine (no retry on another engine). */
private val USER_ERRORS =
    setOf(
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
        SpeechRecognizer.ERROR_CLIENT,
        SpeechRecognizer.ERROR_AUDIO,
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
    )

/**
 * Records one spoken question as OGG/Opus 16 kHz mono (what Avra live STT takes). Stops by
 * itself after a pause once the user has spoken, or at 15 s; [onLevel] feeds the mic animation.
 */
internal class ClipRecorder(
    private val context: Context,
    private val onLevel: (Float) -> Unit,
    private val onClip: (ByteArray) -> Unit,
    private val onFailure: (ListenFailure?) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L
    private var lastVoiceAt = 0L
    private var heardVoice = false

    val recording: Boolean get() = recorder != null

    private val poll =
        object : Runnable {
            override fun run() {
                val r = recorder ?: return
                val amp = runCatching { r.maxAmplitude }.getOrDefault(0)
                val now = System.currentTimeMillis()
                onLevel((amp / 12_000f).coerceIn(0f, 1f))
                if (amp > SPEECH_LEVEL) {
                    heardVoice = true
                    lastVoiceAt = now
                }
                when {
                    heardVoice && now - lastVoiceAt > END_SILENCE_MS -> stop()
                    !heardVoice && now - startedAt > NO_SPEECH_MS -> finish(send = false, ListenFailure.NOTHING_HEARD)
                    else -> main.postDelayed(this, LEVEL_POLL_MS)
                }
            }
        }

    fun start(): Boolean {
        val out = File(context.cacheDir, "voice-question.ogg").also { it.delete() }
        val r =
            if (Build.VERSION.SDK_INT >= 31) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            r.setOutputFormat(MediaRecorder.OutputFormat.OGG)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(16_000)
            r.setAudioEncodingBitRate(24_000)
            r.setMaxDuration(MAX_CLIP_MS)
            r.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) main.post { stop() } }
            r.setOutputFile(out.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            file = out
            startedAt = System.currentTimeMillis()
            lastVoiceAt = startedAt
            heardVoice = false
            main.postDelayed(poll, LEVEL_POLL_MS)
            true
        } catch (_: Exception) {
            r.release()
            false
        }
    }

    /** Ends the question and sends what was recorded. */
    fun stop() = finish(send = true, null)

    /** Drops the recording (screen left, or the user cancelled). */
    fun cancel() = finish(send = false, null)

    private fun finish(
        send: Boolean,
        failure: ListenFailure?,
    ) {
        val r = recorder ?: return
        recorder = null
        main.removeCallbacks(poll)
        onLevel(0f)
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        val bytes = file?.takeIf { ok && send }?.readBytes()
        file?.delete()
        when {
            bytes != null && bytes.size > 1_024 -> onClip(bytes)
            send -> onFailure(ListenFailure.NOTHING_HEARD)
            else -> onFailure(failure)
        }
    }
}

/**
 * The phone's own speech recognizer (fallback when server recognition is down): on-device when
 * the phone has it (Android 12+), else the default service. Shows partial words while listening.
 */
internal class DeviceRecognizer(
    private val context: Context,
    private val onLevel: (Float) -> Unit,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onFailure: (ListenFailure?) -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null

    val listening: Boolean get() = recognizer != null

    private var language = ""
    private var usingOnDevice = false

    /** [preferOnDevice] false after the on-device engine lacked the language: use the default service. */
    fun start(
        languageTag: String,
        preferOnDevice: Boolean = true,
    ): Boolean {
        language = languageTag
        val onDevice = preferOnDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        usingOnDevice = onDevice
        if (!onDevice && !SpeechRecognizer.isRecognitionAvailable(context)) {
            onFailure(ListenFailure.NO_RECOGNIZER)
            return false
        }
        val r =
            if (onDevice && Build.VERSION.SDK_INT >= 31) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        r.setRecognitionListener(listener)
        recognizer = r
        val intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        r.startListening(intent)
        return true
    }

    /** Stop listening and recognize what was said so far. */
    fun stop() {
        recognizer?.stopListening()
    }

    fun cancel() {
        recognizer?.let {
            recognizer = null
            it.cancel()
            it.destroy()
            onLevel(0f)
        }
    }

    private fun done(block: () -> Unit) {
        recognizer?.destroy()
        recognizer = null
        onLevel(0f)
        block()
    }

    private val listener =
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit

            override fun onBeginningOfSpeech() = Unit

            // rms is about -2..10 dB.
            override fun onRmsChanged(rmsdB: Float) = onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (recognizer == null) return
                // The on-device engine may not have the language pack: retry with the default service.
                if (usingOnDevice && error !in USER_ERRORS && SpeechRecognizer.isRecognitionAvailable(context)) {
                    recognizer?.destroy()
                    recognizer = null
                    start(language, preferOnDevice = false)
                    return
                }
                val reason =
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> ListenFailure.NOTHING_HEARD
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ListenFailure.MIC_DENIED
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_AUDIO -> ListenFailure.MIC_BUSY
                        SpeechRecognizer.ERROR_CLIENT -> null
                        else -> ListenFailure.NO_RECOGNIZER
                    }
                done { onFailure(reason) }
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                done { if (text.isNullOrBlank()) onFailure(ListenFailure.NOTHING_HEARD) else onFinal(text) }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let(onPartial)
            }

            override fun onEvent(
                eventType: Int,
                params: Bundle?,
            ) = Unit
        }
}
