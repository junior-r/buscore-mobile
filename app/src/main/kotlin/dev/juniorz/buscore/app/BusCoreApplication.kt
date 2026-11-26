package dev.juniorz.buscore.app

import android.app.Application
import dev.juniorz.buscore.BuildConfig
import dev.juniorz.buscore.app.presentation.appModule
import dev.juniorz.buscore.core.audio.RecordingFiles
import dev.juniorz.buscore.core.audio.audioModule
import dev.juniorz.buscore.core.data.auth.AuthRepositoryImpl
import dev.juniorz.buscore.core.data.dataModule
import dev.juniorz.buscore.core.database.databaseModule
import dev.juniorz.buscore.core.domain.RecordingRepository
import dev.juniorz.buscore.core.domain.UploadScheduler
import dev.juniorz.buscore.core.model.UploadState
import dev.juniorz.buscore.core.network.networkModule
import dev.juniorz.buscore.core.security.securityModule
import dev.juniorz.buscore.core.upload.uploadModule
import dev.juniorz.buscore.feature.auth.di.authFeatureModule
import dev.juniorz.buscore.feature.home.di.homeModule
import dev.juniorz.buscore.feature.knowledge.di.knowledgeFeatureModule
import dev.juniorz.buscore.feature.library.di.libraryFeatureModule
import dev.juniorz.buscore.feature.photos.di.photosFeatureModule
import dev.juniorz.buscore.feature.record.di.recordFeatureModule
import dev.juniorz.buscore.feature.session.di.sessionFeatureModule
import dev.juniorz.buscore.feature.study.di.studyFeatureModule
import dev.juniorz.buscore.feature.update.di.updateFeatureModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin

class BusCoreApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@BusCoreApplication)
            workManagerFactory()
            modules(
                securityModule,
                databaseModule,
                networkModule(BuildConfig.BASE_URL) { appScope.launch { get<AuthRepositoryImpl>().expire() } },
                dataModule(BuildConfig.BASE_URL, BuildConfig.VERSION_CODE),
                uploadModule,
                audioModule,
                appModule,
                authFeatureModule,
                homeModule,
                libraryFeatureModule,
                knowledgeFeatureModule,
                studyFeatureModule,
                photosFeatureModule,
                sessionFeatureModule,
                recordFeatureModule,
                updateFeatureModule,
            )
        }
        appScope.launch {
            get<AuthRepositoryImpl>().restore()
            val recordings = get<RecordingRepository>()
            // Recordings interrupted by a crash/kill become uploads; unfinished uploads are re-queued
            // (unique work KEEP: no duplicates).
            RecordingFiles.recoverInterrupted(this@BusCoreApplication, recordings)
            val pending = setOf(UploadState.PENDING_UPLOAD, UploadState.HASHING, UploadState.CREATING, UploadState.UPLOADING)
            recordings.recordings().first().filter { it.uploadState in pending }.forEach {
                get<UploadScheduler>().enqueue(
                    it.clientUploadId,
                )
            }
        }
    }
}
