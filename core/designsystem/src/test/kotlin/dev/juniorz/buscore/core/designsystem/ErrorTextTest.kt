package dev.juniorz.buscore.core.designsystem

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ErrorTextTest {
    @Test
    fun `maps by code with network, server and generic fallbacks`() {
        assertEquals(UiText.Res(R.string.bc_error_network), errorText("NETWORK"))
        assertEquals(UiText.Res(R.string.bc_error_server), errorText("HTTP_503"))
        assertEquals(UiText.Res(R.string.bc_error_rate_limited), errorText("RATE_LIMITED"))
        assertEquals(UiText.Res(R.string.bc_error_generic), errorText("SOMETHING_NEW"))
        assertEquals(UiText.Res(R.string.bc_error_generic), errorText(null))
    }
}
