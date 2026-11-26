package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.AppLanguage

/**
 * Per-app UI language, stored per device by the platform (Android 13+ per-app language settings,
 * AppCompat before that). Implemented in the app module.
 */
interface LanguageRepository {
    fun current(): AppLanguage

    /** Applies the language; Android recreates the activity in it. */
    fun set(language: AppLanguage)
}
