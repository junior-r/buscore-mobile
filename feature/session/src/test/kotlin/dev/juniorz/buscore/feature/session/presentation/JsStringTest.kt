package dev.juniorz.buscore.feature.session.presentation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class JsStringTest {
    @Test
    fun `server text cannot close the string or the script element`() {
        assertEquals("\"a\\\"b\\\\c\\nd\"", jsString("a\"b\\c\nd"))
        assertEquals("\"\\u003c/script>\"", jsString("</script>"))
        assertEquals("\"x\\u2028y\\u0001\"", jsString("x\u2028y\u0001"))
    }
}
