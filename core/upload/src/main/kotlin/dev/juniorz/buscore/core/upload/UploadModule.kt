package dev.juniorz.buscore.core.upload

import dev.juniorz.buscore.core.domain.PhotoAnalysisScheduler
import dev.juniorz.buscore.core.domain.ReviewSyncScheduler
import dev.juniorz.buscore.core.domain.UploadScheduler
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.dsl.module

val uploadModule =
    module {
        single { UploadEngine(get(), get()) }
        single<UploadScheduler> { WorkManagerUploadScheduler(androidContext()) }
        workerOf(::UploadWorker)
        single<ReviewSyncScheduler> { WorkManagerReviewSync(androidContext()) }
        workerOf(::ReviewSyncWorker)
        single<PhotoAnalysisScheduler> { WorkManagerPhotoAnalysis(androidContext()) }
        workerOf(::PhotoAnalysisWorker)
    }
