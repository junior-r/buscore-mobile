package dev.juniorz.buscore.core.audio

import android.content.Context
import dev.juniorz.buscore.core.domain.RecordingRepository
import java.io.File

/** App-private audio storage (never shared storage): in-progress folders and finished files. */
object RecordingFiles {
    fun inProgressRoot(context: Context) = File(context.filesDir, "recording-in-progress").apply { mkdirs() }

    fun finishedRoot(context: Context) = File(context.filesDir, "recordings").apply { mkdirs() }

    /**
     * Joins the segments of [folder] and registers the result (recording + upload task, queued).
     * Returns false when nothing was recorded (e.g. the microphone gave no data).
     */
    suspend fun finalize(
        context: Context,
        folder: File,
        recordings: RecordingRepository,
        titleSuffix: String = "",
    ): Boolean {
        val meta = Segments.readMeta(folder)
        val target = File(finishedRoot(context), "${folder.name}.aac")
        val joined = Segments.join(folder, target) ?: return false
        val (startedAt, topicId, title) = meta ?: Triple(joined.lastModified(), "", "Grabación recuperada")
        if (topicId.isEmpty()) return false
        recordings.register(joined.absolutePath, title + titleSuffix, topicId, System.currentTimeMillis() - startedAt)
        return true
    }

    /**
     * After a crash or a killed process: every leftover in-progress folder becomes a recording
     * (call at app start, when no recording is active).
     */
    suspend fun recoverInterrupted(
        context: Context,
        recordings: RecordingRepository,
    ) {
        inProgressRoot(context).listFiles()?.filter { it.isDirectory }?.forEach { finalize(context, it, recordings, " (recuperada)") }
    }
}
