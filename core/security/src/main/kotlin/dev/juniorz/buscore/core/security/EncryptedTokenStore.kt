package dev.juniorz.buscore.core.security

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Base64

/** Refresh token encrypted with [cipher] in DataStore; access token in memory only. */
class EncryptedTokenStore(
    private val prefs: DataStore<Preferences>,
    private val cipher: SecretCipher,
) : TokenStore {
    @Volatile
    override var accessToken: String? = null

    override suspend fun refreshToken(): String? {
        val sealed = prefs.data.first()[REFRESH] ?: return null
        return runCatching { String(cipher.decrypt(Base64.getDecoder().decode(sealed)), Charsets.UTF_8) }.getOrNull()
    }

    override fun refreshTokenBlocking(): String? = runBlocking { refreshToken() }

    override suspend fun saveRefreshToken(token: String) {
        val sealed = Base64.getEncoder().encodeToString(cipher.encrypt(token.toByteArray(Charsets.UTF_8)))
        prefs.edit { it[REFRESH] = sealed }
    }

    override fun saveRefreshTokenBlocking(token: String) = runBlocking { saveRefreshToken(token) }

    override suspend fun clear() {
        accessToken = null
        prefs.edit { it.remove(REFRESH) }
    }

    private companion object {
        val REFRESH = stringPreferencesKey("refresh_token_sealed")
    }
}
