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
import dev.juniorz.buscore.core.domain.ReviewSyncScheduler
import dev.juniorz.buscore.core.domain.StudyRepository
import dev.juniorz.buscore.core.model.AppException
import java.util.concurrent.TimeUnit

/**
 * Sends reviews recorded offline (idempotent on the server by review id). Network problems retry
 * with backoff; reviews the server refused are dropped by the repository, never retried forever.
 */
class ReviewSyncWorker(
    context: Context,
    params: WorkerParameters,
    private val study: StudyRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        study.syncReviews().fold(
            onSuccess = { Result.success() },
            onFailure = { e ->
                if ((e as? AppException)?.code == "UNAUTHENTICATED" ||
                    runAttemptCount >= 10
                ) {
                    Result.failure()
                } else {
                    Result.retry()
                }
            },
        )
}

/** One sync chain: a review made while a sync runs is sent by the appended run (APPEND_OR_REPLACE). */
class WorkManagerReviewSync(
    private val context: Context,
) : ReviewSyncScheduler {
    override fun schedule() {
        val request =
            OneTimeWorkRequestBuilder<ReviewSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork("review-sync", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}
