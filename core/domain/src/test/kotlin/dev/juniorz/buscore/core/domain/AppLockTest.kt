package dev.juniorz.buscore.core.domain

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppLockTest {
    @Test
    fun `locks at start only when enabled`() {
        assertTrue(AppLock().apply { start(true) }.locked)
        assertFalse(AppLock().apply { start(false) }.locked)
    }

    @Test
    fun `turning it on does not lock at once, turning it off unlocks`() {
        val lock = AppLock().apply { start(false) }
        lock.setEnabled(true)
        assertFalse(lock.locked)
        lock.onBackground(0)
        lock.onForeground(AppLock.RELOCK_AFTER_MS)
        assertTrue(lock.locked)
        lock.setEnabled(false)
        assertFalse(lock.locked)
    }

    @Test
    fun `short trips to the background do not lock again`() {
        val lock = AppLock().apply { start(true) }
        lock.unlock()
        lock.onBackground(1_000)
        lock.onForeground(1_000 + AppLock.RELOCK_AFTER_MS - 1)
        assertFalse(lock.locked)
        lock.onForeground(1_000 + 10 * AppLock.RELOCK_AFTER_MS)
        assertFalse(lock.locked, "a foreground without a background in between changes nothing")
    }
}
