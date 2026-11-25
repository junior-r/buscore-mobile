package dev.juniorz.buscore.core.data.recording

import java.security.SecureRandom

/** RFC 9562 UUIDv7 (time-ordered): the `clientUploadId` idempotency key made on the device. */
object Uuid7 {
    private val random = SecureRandom()

    fun next(nowMs: Long = System.currentTimeMillis()): String {
        val b = ByteArray(16).also(random::nextBytes)
        for (i in 0 until 6) b[i] = (nowMs ushr (8 * (5 - i))).toByte()
        b[6] = (0x70 or (b[6].toInt() and 0x0f)).toByte()
        b[8] = (0x80 or (b[8].toInt() and 0x3f)).toByte()
        val hex = b.joinToString("") { "%02x".format(it) }
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}"
    }
}
