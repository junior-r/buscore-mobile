package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/** Device-local preferences (not synced, survive sign-out). Implemented in core:data. */
interface SettingsRepository {
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** True once the first-run permissions screen was answered (granted or skipped). */
    val permissionsIntroDone: Flow<Boolean>

    suspend fun setPermissionsIntroDone()

    /** Ask for fingerprint/face (or the device PIN) when the app opens or returns after a while. */
    val biometricLock: Flow<Boolean>

    suspend fun setBiometricLock(enabled: Boolean)
}
