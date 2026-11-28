package dev.juniorz.buscore.feature.knowledge.presentation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeechTextTest {
    @Test
    fun `citation markers and markdown are not spoken`() {
        assertEquals("El VCORE sale del VRM.", speakableText("El **VCORE** sale [1, 2] del VRM [3]."))
    }

    @Test
    fun `short first part, sentence-aligned parts, nothing dropped`() {
        val text = (1..20).joinToString(" ") { "Oración número $it sobre el riel de 3,3 voltios en espera." }
        val parts = speechParts(text)
        assertTrue(parts.first().length <= FIRST_PART_CHARS)
        assertTrue(parts.all { it.length <= PART_CHARS })
        assertTrue(parts.all { it.endsWith(".") })
        assertEquals(text, parts.joinToString(" "))
    }

    @Test
    fun `a very long sentence is cut at word boundaries`() {
        val text = (1..120).joinToString(" ") { "palabra$it" }
        val parts = speechParts(text)
        assertTrue(parts.size > 1)
        assertTrue(parts.all { it.length <= PART_CHARS })
        assertEquals(text, parts.joinToString(" "))
    }

    @Test
    fun `empty text has no parts`() {
        assertEquals(emptyList<String>(), speechParts(" [1] ** "))
    }
}
