package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/** Device-local preferences (not synced, survive sign-out). Implemented in core:data. */
interface SettingsRepository {
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)
}
