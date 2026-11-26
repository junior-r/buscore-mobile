package dev.juniorz.buscore.app.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import dev.juniorz.buscore.core.domain.LanguageRepository
import dev.juniorz.buscore.core.model.AppLanguage

/**
 * AppCompat's per-app locales: on Android 13+ they go through the system LocaleManager (and show in
 * the system's app-language settings); before that AppCompat stores them itself
 * (`autoStoreLocales` in the manifest). An empty list = follow the phone.
 */
class AppCompatLanguageRepository : LanguageRepository {
    override fun current(): AppLanguage = AppLanguage.fromTag(AppCompatDelegate.getApplicationLocales()[0]?.language)

    override fun set(language: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(
            language.tag?.let(LocaleListCompat::forLanguageTags) ?: LocaleListCompat.getEmptyLocaleList(),
        )
    }
}
