package dev.juniorz.buscore.core.data.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import dev.juniorz.buscore.core.domain.ApkInstaller
import dev.juniorz.buscore.core.model.AppException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Installs a verified APK with a PackageInstaller session. Android shows its own confirmation and
 * refuses an APK signed with a different key than the installed app.
 */
class PackageInstallerApkInstaller(
    private val context: Context,
    private val io: CoroutineDispatcher,
) : ApkInstaller {
    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    override suspend fun install(path: String): Result<Unit> =
        withContext(io) {
            runCatching {
                val installer = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                params.setAppPackageName(context.packageName)
                val sessionId = installer.createSession(params)
                installer.openSession(sessionId).use { session ->
                    val file = File(path)
                    file.inputStream().use { input ->
                        session.openWrite("buscore.apk", 0, file.length()).use { out ->
                            input.copyTo(out)
                            session.fsync(out)
                        }
                    }
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    val callback = PendingIntent.getBroadcast(context, sessionId, Intent(context, InstallResultReceiver::class.java), flags)
                    session.commit(callback.intentSender)
                }
            }.recoverCatching { throw AppException("INSTALL_FAILED", it.message ?: "install failed") }
        }
}

/** PackageInstaller callback: shows the system confirmation when it asks for user action. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm =
                (
                    if (Build.VERSION.SDK_INT >=
                        33
                    ) {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    } else {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    }
                )
                    ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
