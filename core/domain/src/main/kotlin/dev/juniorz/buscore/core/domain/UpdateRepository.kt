package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.AppUpdate

interface UpdateRepository {
    /** Null when the installed version is the latest. */
    suspend fun check(): Result<AppUpdate?>

    /** Downloads (resumable) and verifies the SHA-256; returns the verified file path. */
    suspend fun download(
        update: AppUpdate,
        onProgress: (Float) -> Unit,
    ): Result<String>
}

interface ApkInstaller {
    /** Whether the user allowed this app to install packages (Settings → Install unknown apps). */
    fun canInstall(): Boolean

    /** Hands the verified APK to Android's PackageInstaller (it rejects a different signing key). */
    suspend fun install(path: String): Result<Unit>
}
