package dev.juniorz.buscore.core.upload

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf

/** WorkManager wrapper around [UploadEngine]: retries with exponential backoff, foreground when long. */
class UploadWorker(
    context: Context,
    params: WorkerParameters,
    private val engine: UploadEngine,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        runCatching { setForeground(getForegroundInfo()) } // best effort (may be refused in background)
        return when (engine.run(id) { sent, total -> setProgress(workDataOf(KEY_SENT to sent, KEY_TOTAL to total)) }) {
            UploadOutcome.DONE -> Result.success()
            UploadOutcome.RETRY -> Result.retry()
            UploadOutcome.FAILED -> Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Subidas", NotificationManager.IMPORTANCE_LOW))
        }
        val notification =
            NotificationCompat
                .Builder(applicationContext, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentTitle("Subiendo clase a BusCore")
                .setOngoing(true)
                .build()
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_ID = "clientUploadId"
        const val KEY_SENT = "sent"
        const val KEY_TOTAL = "total"
        private const val CHANNEL = "uploads"
        private const val NOTIFICATION_ID = 4201
    }
}
