package dev.juniorz.buscore.core.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.juniorz.buscore.core.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DataStoreSettingsRepositoryTest {
    @TempDir
    lateinit var dir: File

    @Test
    fun `defaults to system and keeps the chosen theme`() =
        runTest {
            val prefs = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "settings.preferences_pb") }
            val repo = DataStoreSettingsRepository(prefs)
            assertEquals(ThemeMode.SYSTEM, repo.themeMode.first())
            repo.setThemeMode(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, repo.themeMode.first())
        }

    @Test
    fun `permissions intro is pending until answered`() =
        runTest {
            val prefs = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(dir, "settings.preferences_pb") }
            val repo = DataStoreSettingsRepository(prefs)
            assertEquals(false, repo.permissionsIntroDone.first())
            repo.setPermissionsIntroDone()
            assertEquals(true, repo.permissionsIntroDone.first())
        }
}
