package dev.juniorz.buscore.core.upload

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.juniorz.buscore.core.domain.PhotoAnalysisScheduler
import dev.juniorz.buscore.core.domain.PhotoRepository
import dev.juniorz.buscore.core.domain.PhotoRules
import dev.juniorz.buscore.core.model.AppException
import java.util.concurrent.TimeUnit

/**
 * Sends one requested photo analysis when there is network. No network, server errors or no AI
 * capacity (503 AI_UNAVAILABLE) retry with backoff; refused photos are final (state FAILED).
 */
class PhotoAnalysisWorker(
    context: Context,
    params: WorkerParameters,
    private val photos: PhotoRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        val lastAttempt = runAttemptCount >= MAX_ATTEMPTS
        return photos.runAnalysis(id, lastAttempt).fold(
            onSuccess = { Result.success() },
            onFailure = { e ->
                val code = (e as? AppException)?.code
                if (PhotoRules.isRetryable(code) && !lastAttempt) Result.retry() else Result.failure()
            },
        )
    }

    companion object {
        const val KEY_ID = "photoId"
        private const val MAX_ATTEMPTS = 8
    }
}

/** One unique chain per photo: asking again replaces a queued request (new depth wins). */
class WorkManagerPhotoAnalysis(
    private val context: Context,
) : PhotoAnalysisScheduler {
    override fun schedule(photoId: String) {
        val request =
            OneTimeWorkRequestBuilder<PhotoAnalysisWorker>()
                .setInputData(workDataOf(PhotoAnalysisWorker.KEY_ID to photoId))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork("photo-analysis-$photoId", ExistingWorkPolicy.REPLACE, request)
    }
}
