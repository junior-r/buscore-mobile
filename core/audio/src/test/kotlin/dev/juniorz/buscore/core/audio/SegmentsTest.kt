package dev.juniorz.buscore.core.audio

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class SegmentsTest {
    @Test
    fun `joins segments in order, skips empty ones and removes the folder`(
        @TempDir root: File,
    ) {
        val dir = File(root, "rec").apply { mkdirs() }
        Segments.writeMeta(dir, "Clase VRM", "topic-1", 1_000L)
        Segments.segmentFile(dir, 2).writeBytes(byteArrayOf(3, 4))
        Segments.segmentFile(dir, 1).writeBytes(byteArrayOf(1, 2))
        Segments.segmentFile(dir, 3).writeBytes(byteArrayOf()) // killed right after rotation

        assertEquals(Triple(1_000L, "topic-1", "Clase VRM"), Segments.readMeta(dir))
        val joined = Segments.join(dir, File(root, "out.aac"))!!
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), joined.readBytes())
        assertFalse(dir.exists())
    }

    @Test
    fun `nothing recorded gives no file`(
        @TempDir root: File,
    ) {
        val dir = File(root, "rec").apply { mkdirs() }
        assertNull(Segments.join(dir, File(root, "out.aac")))
    }
}
