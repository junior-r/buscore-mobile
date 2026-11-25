package dev.juniorz.buscore.core.data.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.juniorz.buscore.core.model.UserProfile
import kotlinx.coroutines.flow.first

/** Last signed-in profile (not secret), so the app opens offline with cached content. */
interface ProfileCache {
    suspend fun save(profile: UserProfile)

    suspend fun load(): UserProfile?

    suspend fun clear()
}

class DataStoreProfileCache(
    private val prefs: DataStore<Preferences>,
) : ProfileCache {
    override suspend fun save(profile: UserProfile) {
        prefs.edit {
            it[ID] = profile.id
            it[EMAIL] = profile.email
            it[NAME] = profile.displayName
            it[ROLES] = profile.roles.joinToString(",")
            it[PERMISSIONS] = profile.permissions.joinToString(",")
        }
    }

    override suspend fun load(): UserProfile? {
        val p = prefs.data.first()
        val id = p[ID] ?: return null
        return UserProfile(
            id,
            p[EMAIL].orEmpty(),
            p[NAME].orEmpty(),
            p[ROLES].orEmpty().split(',').filter(String::isNotEmpty),
            p[PERMISSIONS].orEmpty().split(',').filter(String::isNotEmpty),
        )
    }

    override suspend fun clear() {
        prefs.edit { it.clear() }
    }

    private companion object {
        val ID = stringPreferencesKey("id")
        val EMAIL = stringPreferencesKey("email")
        val NAME = stringPreferencesKey("name")
        val ROLES = stringPreferencesKey("roles")
        val PERMISSIONS = stringPreferencesKey("permissions")
    }
}
