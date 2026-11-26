package dev.juniorz.buscore.core.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class UserMessagesTest {
    @Test
    fun `duration scales with the text between 4 and 10 seconds`() {
        assertEquals(4_000L, messageDurationMs("Hecho", MessageKind.SUCCESS, hasAction = false))
        assertEquals(4_500L, messageDurationMs("x".repeat(50), MessageKind.INFO, hasAction = false))
        assertEquals(10_000L, messageDurationMs("x".repeat(500), MessageKind.INFO, hasAction = false))
    }

    @Test
    fun `errors stay at least 6 seconds and actions never auto-dismiss`() {
        assertEquals(6_000L, messageDurationMs("Error", MessageKind.ERROR, hasAction = false))
        assertEquals(7_500L, messageDurationMs("x".repeat(100), MessageKind.ERROR, hasAction = false))
        assertNull(messageDurationMs("Retry?", MessageKind.ERROR, hasAction = true))
    }

    @Test
    fun `keeps at most three messages and never stacks the same one twice`() {
        val messages = UserMessages()
        listOf("a", "b", "c", "d").forEach { messages.show(UiMessage(UiText.Raw(it), MessageKind.INFO)) }
        assertEquals(listOf("b", "c", "d"), messages.shown.value.map { (it.message.text as UiText.Raw).value })

        val first = messages.error(UiText.Raw("offline"))
        val second = messages.error(UiText.Raw("offline"))
        assertEquals(first, second)
        messages.dismiss(first)
        assertEquals(listOf("c", "d"), messages.shown.value.map { (it.message.text as UiText.Raw).value })
    }
}
