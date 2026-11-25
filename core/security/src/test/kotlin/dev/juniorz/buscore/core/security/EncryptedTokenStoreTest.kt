package dev.juniorz.buscore.core.security

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class EncryptedTokenStoreTest {
    /** Reversible stand-in for the Keystore cipher (XOR), enough to prove nothing is stored in clear. */
    private val cipher =
        object : SecretCipher {
            override fun encrypt(plain: ByteArray) = plain.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()

            override fun decrypt(sealed: ByteArray) = encrypt(sealed)
        }

    @Test
    fun `refresh token is stored encrypted and cleared on sign-out`(
        @TempDir dir: File,
    ) = runTest {
        val file = File(dir, "secure.preferences_pb")
        val store = EncryptedTokenStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file }, cipher)
        store.accessToken = "access"
        store.saveRefreshToken("refresh-secret-123")

        assertEquals("refresh-secret-123", store.refreshToken())
        assertFalse(file.readBytes().toString(Charsets.ISO_8859_1).contains("refresh-secret-123"))

        store.clear()
        assertNull(store.refreshToken())
        assertNull(store.accessToken)
    }
}
