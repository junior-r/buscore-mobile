package dev.juniorz.buscore.core.security

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

private val Context.securePrefs by preferencesDataStore(name = "secure_session")

val securityModule =
    module {
        single<SecretCipher> { KeystoreCipher() }
        single<TokenStore> { EncryptedTokenStore(androidContext().securePrefs, get()) }
    }
