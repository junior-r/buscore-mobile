package dev.juniorz.buscore.core.data

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.preferencesDataStore
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import dev.juniorz.buscore.core.data.auth.AuthRepositoryImpl
import dev.juniorz.buscore.core.data.auth.DataStoreProfileCache
import dev.juniorz.buscore.core.data.knowledge.KnowledgeRepositoryImpl
import dev.juniorz.buscore.core.data.library.LibraryRepositoryImpl
import dev.juniorz.buscore.core.data.photos.MediaStorePhotoImporter
import dev.juniorz.buscore.core.data.photos.PhotoEncoder
import dev.juniorz.buscore.core.data.photos.PhotoRepositoryImpl
import dev.juniorz.buscore.core.data.recording.RecordingRepositoryImpl
import dev.juniorz.buscore.core.data.settings.DataStoreSettingsRepository
import dev.juniorz.buscore.core.data.study.AskRepositoryImpl
import dev.juniorz.buscore.core.data.study.StudyRepositoryImpl
import dev.juniorz.buscore.core.data.update.PackageInstallerApkInstaller
import dev.juniorz.buscore.core.data.update.UpdateRepositoryImpl
import dev.juniorz.buscore.core.data.visuals.VisualsRepositoryImpl
import dev.juniorz.buscore.core.database.BusCoreDatabase
import dev.juniorz.buscore.core.domain.ApkInstaller
import dev.juniorz.buscore.core.domain.AskRepository
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.KnowledgeRepository
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.domain.PhotoImporter
import dev.juniorz.buscore.core.domain.PhotoRepository
import dev.juniorz.buscore.core.domain.RecordingRepository
import dev.juniorz.buscore.core.domain.SettingsRepository
import dev.juniorz.buscore.core.domain.StudyRepository
import dev.juniorz.buscore.core.domain.SystemRepository
import dev.juniorz.buscore.core.domain.UpdateRepository
import dev.juniorz.buscore.core.domain.VisualsRepository
import dev.juniorz.buscore.core.network.AuthApi
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module

private val Context.profilePrefs by preferencesDataStore(name = "profile")
private val Context.settingsPrefs by preferencesDataStore(name = "settings")

@androidx.annotation.OptIn(UnstableApi::class)
fun dataModule(
    baseUrl: String,
    installedVersionCode: Int,
) = module {
    single<SystemRepository> { SystemRepositoryImpl(api = get(), io = Dispatchers.IO) }
    single<SettingsRepository> { DataStoreSettingsRepository(androidContext().settingsPrefs) }
    single {
        AuthRepositoryImpl(
            api = get(),
            meApi = { get<retrofit2.Retrofit>().create(AuthApi::class.java) },
            tokens = get(),
            profiles = DataStoreProfileCache(androidContext().profilePrefs),
            io = Dispatchers.IO,
            deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}",
            onSignedOut = { get<BusCoreDatabase>().clearContentCache() },
        )
    } bind AuthRepository::class
    single<LibraryRepository> { LibraryRepositoryImpl(get(), get(), get(), get(), baseUrl, Dispatchers.IO) }
    single<KnowledgeRepository> { KnowledgeRepositoryImpl(get(), get(), Dispatchers.IO) }
    single<VisualsRepository> { VisualsRepositoryImpl(get(), Dispatchers.IO) }
    single<StudyRepository> { StudyRepositoryImpl(get(), get(), get(), Dispatchers.IO) }
    single<PhotoImporter> { MediaStorePhotoImporter(androidContext().contentResolver, Dispatchers.IO) }
    single<PhotoRepository> {
        PhotoRepositoryImpl(
            get(),
            get(),
            PhotoEncoder(androidContext().contentResolver),
            get(),
            get(),
            Dispatchers.IO,
        )
    }
    single<AskRepository> { AskRepositoryImpl(get(), baseUrl, Dispatchers.IO) }
    single<RecordingRepository> { RecordingRepositoryImpl(get(), get(), get(), Dispatchers.IO) }
    single<UpdateRepository> { UpdateRepositoryImpl(get(), get(), installedVersionCode, androidContext().cacheDir, Dispatchers.IO) }
    single<ApkInstaller> { PackageInstallerApkInstaller(androidContext(), Dispatchers.IO) }
    // Player data source: same authenticated client (bearer + refresh) as the API calls.
    single<DataSource.Factory> { OkHttpDataSource.Factory(get<OkHttpClient>()) }
}
