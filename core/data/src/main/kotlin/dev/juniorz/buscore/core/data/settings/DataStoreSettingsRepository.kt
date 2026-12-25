package dev.juniorz.buscore.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juniorz.buscore.core.domain.SettingsRepository
import dev.juniorz.buscore.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(
    private val prefs: DataStore<Preferences>,
) : SettingsRepository {
    override val themeMode: Flow<ThemeMode> =
        prefs.data
            .map { p -> p[THEME]?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } } ?: ThemeMode.SYSTEM }
            .distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        prefs.edit { it[THEME] = mode.name }
    }

    override val permissionsIntroDone: Flow<Boolean> =
        prefs.data.map { it[PERMISSIONS_INTRO] == true }.distinctUntilChanged()

    override suspend fun setPermissionsIntroDone() {
        prefs.edit { it[PERMISSIONS_INTRO] = true }
    }

    override val biometricLock: Flow<Boolean> =
        prefs.data.map { it[BIOMETRIC_LOCK] == true }.distinctUntilChanged()

    override suspend fun setBiometricLock(enabled: Boolean) {
        prefs.edit { it[BIOMETRIC_LOCK] = enabled }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme_mode")
        val PERMISSIONS_INTRO = booleanPreferencesKey("permissions_intro_done")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
    }
}
