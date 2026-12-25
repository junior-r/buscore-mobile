package dev.juniorz.buscore.core.domain

/**
 * When the biometric lock hides the app. Locked at start when enabled; locked again after
 * [relockAfterMs] in the background; never locked by turning the option on (the user just proved
 * it is them) or right after a password sign-in. Times come from a monotonic clock.
 */
class AppLock(
    private val relockAfterMs: Long = RELOCK_AFTER_MS,
) {
    var enabled: Boolean = false
        private set
    var locked: Boolean = false
        private set
    private var backgroundedAt: Long? = null

    /** First value read from the settings at start. */
    fun start(enabled: Boolean) {
        this.enabled = enabled
        locked = enabled
    }

    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        if (!enabled) locked = false
    }

    fun unlock() {
        locked = false
    }

    fun onBackground(now: Long) {
        backgroundedAt = now
    }

    fun onForeground(now: Long) {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        if (enabled && now - since >= relockAfterMs) locked = true
    }

    companion object {
        /** Short trips out (photo picker, a notification) do not lock again. */
        const val RELOCK_AFTER_MS = 30_000L
    }
}
