package dev.juniorz.buscore.core.upload

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dev.juniorz.buscore.core.domain.UploadScheduler
import java.util.concurrent.TimeUnit

/** One unique work per clientUploadId (KEEP): enqueueing twice never uploads twice. */
class WorkManagerUploadScheduler(
    private val context: Context,
) : UploadScheduler {
    override fun enqueue(clientUploadId: String) {
        val request =
            OneTimeWorkRequestBuilder<UploadWorker>()
                .setInputData(workDataOf(UploadWorker.KEY_ID to clientUploadId))
                .setConstraints(
                    Constraints
                        .Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                ).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .addTag(TAG)
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork("upload-$clientUploadId", ExistingWorkPolicy.KEEP, request)
    }

    companion object {
        const val TAG = "buscore-upload"
    }
}
