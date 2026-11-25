package dev.juniorz.buscore.core.audio

import java.io.File

/**
 * A recording in progress lives in its own folder as numbered AAC-ADTS segments plus `meta.txt`
 * (title, topic, start time), so a crash or a killed process never loses more than the last
 * frames: ADTS frames are self-contained (no trailing index like MP4), and segments can be joined
 * by byte concatenation.
 */
object Segments {
    const val META = "meta.txt"

    fun segmentFile(
        dir: File,
        index: Int,
    ) = File(dir, "seg-%04d.aac".format(index))

    fun list(dir: File): List<File> =
        dir
            .listFiles { f -> f.name.startsWith("seg-") && f.name.endsWith(".aac") }
            ?.sortedBy {
                it.name
            }.orEmpty()

    /** Joins the non-empty segments into [target] and deletes the folder. Returns null if nothing was recorded. */
    fun join(
        dir: File,
        target: File,
    ): File? {
        val parts = list(dir).filter { it.length() > 0 }
        if (parts.isEmpty()) {
            dir.deleteRecursively()
            return null
        }
        target.outputStream().use { out -> parts.forEach { part -> part.inputStream().use { it.copyTo(out) } } }
        dir.deleteRecursively()
        return target
    }

    fun writeMeta(
        dir: File,
        title: String,
        topicId: String,
        startedAtMs: Long,
    ) = File(dir, META).writeText("$startedAtMs\n$topicId\n${title.replace('\n', ' ')}\n")

    fun readMeta(dir: File): Triple<Long, String, String>? =
        runCatching {
            val lines = File(dir, META).readLines()
            Triple(lines[0].toLong(), lines[1], lines[2])
        }.getOrNull()
}
