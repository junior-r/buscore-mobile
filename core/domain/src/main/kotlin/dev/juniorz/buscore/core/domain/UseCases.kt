package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AppUpdate

class SignInUseCase(
    private val auth: AuthRepository,
) {
    suspend operator fun invoke(
        email: String,
        password: String,
    ): Result<Unit> {
        val trimmed = email.trim()
        if (!trimmed.contains('@') || password.isEmpty()) return Result.failure(AppException("INVALID_INPUT"))
        return auth.signIn(trimmed, password)
    }
}

class StartRecordingUseCase(
    private val recorder: RecorderController,
) {
    operator fun invoke(
        title: String,
        topicId: String?,
    ): Result<Unit> {
        if (topicId == null) return Result.failure(AppException("TOPIC_REQUIRED"))
        recorder.start(title.ifBlank { "Clase" }, topicId)
        return Result.success(Unit)
    }
}

class ImportAudioUseCase(
    private val importer: AudioImporter,
) {
    suspend operator fun invoke(
        uri: String,
        topicId: String?,
        title: String?,
    ): Result<String> = if (topicId == null) Result.failure(AppException("TOPIC_REQUIRED")) else importer.import(uri, topicId, title)
}

/** Download + verify + install. The installer only runs on a file whose SHA-256 matched. */
class InstallUpdateUseCase(
    private val updates: UpdateRepository,
    private val installer: ApkInstaller,
) {
    suspend operator fun invoke(
        update: AppUpdate,
        onProgress: (Float) -> Unit,
    ): Result<Unit> {
        if (!installer.canInstall()) return Result.failure(AppException("INSTALL_PERMISSION_REQUIRED"))
        val path = updates.download(update, onProgress).getOrElse { return Result.failure(it) }
        return installer.install(path)
    }
}

class SignOutUseCase(
    private val auth: AuthRepository,
) {
    suspend operator fun invoke() = auth.signOut()
}
