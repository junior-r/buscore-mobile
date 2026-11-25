package dev.juniorz.buscore.core.security

/** Symmetric encryption of small secrets. Production: Android Keystore AES-GCM. */
interface SecretCipher {
    fun encrypt(plain: ByteArray): ByteArray

    fun decrypt(sealed: ByteArray): ByteArray
}
