package dev.juniorz.buscore.core.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import dev.juniorz.buscore.core.domain.RecordingRepository
import dev.juniorz.buscore.core.model.RecorderState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.io.File
import java.util.UUID

/**
 * Records in a foreground service (`foregroundServiceType="microphone"`) so the screen can turn
 * off or the user can switch apps. Output: AAC in ADTS, a new segment file about every 15 minutes
 * (`setNextOutputFile` at the size limit), joined on stop and queued for upload.
 */
class RecorderService : Service() {
    private val recordings: RecordingRepository by inject()
    private val holder: RecorderStateHolder by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var dir: File? = null
    private var segment = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_START ->
                start(
                    intent.getStringExtra(EXTRA_TITLE) ?: "Clase",
                    intent.getStringExtra(EXTRA_TOPIC) ?: return START_NOT_STICKY,
                )
            ACTION_STOP -> stop()
        }
        return START_NOT_STICKY
    }

    private fun start(
        title: String,
        topicId: String,
    ) {
        if (recorder != null) return
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(title), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        val folder = File(RecordingFiles.inProgressRoot(this), UUID.randomUUID().toString()).apply { mkdirs() }
        val startedAt = System.currentTimeMillis()
        Segments.writeMeta(folder, title, topicId, startedAt)
        dir = folder
        segment = 1
        try {
            recorder =
                newRecorder().apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioChannels(1)
                    setAudioSamplingRate(44_100)
                    setAudioEncodingBitRate(64_000)
                    setOutputFile(Segments.segmentFile(folder, segment))
                    // Segment by size (MediaRecorder only warns before a size limit, not a duration):
                    // 64 kbps × 15 min ≈ 7.2 MB per segment.
                    setMaxFileSize(SEGMENT_BYTES)
                    setOnInfoListener { mr, what, _ ->
                        // Rotate segments seamlessly: the next file starts where this one ends.
                        if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_APPROACHING) {
                            segment += 1
                            mr.setNextOutputFile(Segments.segmentFile(folder, segment))
                        }
                    }
                    prepare()
                    start()
                }
            holder.set(RecorderState.Recording(startedAt, title))
        } catch (e: Exception) {
            recorder?.release()
            recorder = null
            holder.set(RecorderState.Failed(e.message ?: "No se pudo iniciar la grabación"))
            stopSelf()
        }
    }

    private fun stop() {
        val active = recorder ?: return stopSelf()
        val folder = dir
        recorder = null
        holder.set(RecorderState.Saving)
        runCatching { active.stop() }
        active.release()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        scope.launch {
            val saved = folder != null && RecordingFiles.finalize(this@RecorderService, folder, recordings)
            holder.set(
                if (saved) RecorderState.Idle else RecorderState.Failed("No se captó audio. Revisa el micrófono e inténtalo de nuevo."),
            )
            stopSelf()
        }
    }

    @Suppress("DEPRECATION")
    private fun newRecorder(): MediaRecorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()

    private fun notification(title: String): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Grabación", NotificationManager.IMPORTANCE_LOW))
        }
        return NotificationCompat
            .Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Grabando: $title")
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        recorder?.let { runCatching { it.stop() } }
        recorder?.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "dev.juniorz.buscore.record.START"
        const val ACTION_STOP = "dev.juniorz.buscore.record.STOP"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TOPIC = "topicId"
        private const val CHANNEL = "recording"
        private const val NOTIFICATION_ID = 4101
        private const val SEGMENT_BYTES = 64_000L / 8 * 15 * 60
    }
}
