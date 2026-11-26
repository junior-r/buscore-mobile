package dev.juniorz.buscore.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PhotoRulesTest {
    @Test
    fun `names are trimmed and bounded`() {
        assertEquals("VRM placa A", PhotoRules.validName("  VRM placa A ").getOrThrow())
        assertTrue(PhotoRules.validName("   ").isFailure)
        assertTrue(PhotoRules.validName("x".repeat(81)).isFailure)
    }

    @Test
    fun `tags are normalized, deduplicated and capped`() {
        assertEquals(
            listOf("vrm", "mosfet-alto", "corrosión"),
            PhotoRules.normalizeTags(listOf(" VRM", "#mosfet alto", "", "vrm", "Corrosión")),
        )
        assertEquals(12, PhotoRules.normalizeTags((1..20).map { "t$it" }).size)
    }

    @Test
    fun `only connectivity, server and capacity errors are retried`() {
        listOf(null, "NETWORK", "HTTP_503", "AI_UNAVAILABLE", "RATE_LIMITED").forEach { assertTrue(PhotoRules.isRetryable(it), "$it") }
        listOf("UNSUPPORTED_PHOTO", "FILE_TOO_LARGE", "FORBIDDEN", "TOPIC_NOT_FOUND", "UNAUTHENTICATED").forEach {
            assertFalse(PhotoRules.isRetryable(it), "$it")
        }
    }
}
