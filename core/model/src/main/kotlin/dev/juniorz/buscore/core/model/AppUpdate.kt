package dev.juniorz.buscore.core.model

data class AppUpdate(
    val versionCode: Int,
    val versionName: String,
    val sizeBytes: Long,
    /** Hex SHA-256 the downloaded file must match before installing. */
    val sha256: String,
    val releaseNotes: String,
    /** Installed version is below minSupportedVersionCode: block the app until updated. */
    val mandatory: Boolean,
    /** Short-lived signed path on the backend ("/api/v1/apk/download/…"). */
    val downloadPath: String,
)
