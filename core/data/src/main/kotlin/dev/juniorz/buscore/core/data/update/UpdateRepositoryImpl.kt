package dev.juniorz.buscore.core.data.update

import dev.juniorz.buscore.core.domain.UpdateRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AppUpdate
import dev.juniorz.buscore.core.network.ApkApi
import dev.juniorz.buscore.core.network.ApkDownloader
import dev.juniorz.buscore.core.network.problemCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/** In-app update from the private portal: check, then a resumable download verified by SHA-256. */
class UpdateRepositoryImpl(
    private val api: ApkApi,
    private val downloader: ApkDownloader,
    private val installedVersionCode: Int,
    private val cacheDir: File,
    private val io: CoroutineDispatcher,
) : UpdateRepository {
    override suspend fun check(): Result<AppUpdate?> =
        withContext(io) {
            try {
                val res = api.latest(channel = "STABLE", versionCode = installedVersionCode)
                val latest = res.latest
                val link = res.download
                Result.success(
                    if (!res.updateAvailable || latest == null || link == null) {
                        null
                    } else {
                        AppUpdate(
                            latest.versionCode,
                            latest.versionName,
                            latest.sizeBytes.toLong(),
                            latest.sha256,
                            latest.releaseNotes,
                            res.mandatory,
                            link.url,
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }

    override suspend fun download(
        update: AppUpdate,
        onProgress: (Float) -> Unit,
    ): Result<String> =
        withContext(io) {
            try {
                val dir = File(cacheDir, "updates").apply { mkdirs() }
                // Old partial downloads of other versions are useless.
                dir.listFiles()?.filter { !it.name.endsWith("-${update.versionCode}.apk") }?.forEach { it.delete() }
                val file =
                    downloader.download(
                        update.downloadPath,
                        File(dir, "buscore-${update.versionCode}.apk"),
                        update.sha256,
                        onProgress,
                    )
                Result.success(file.absolutePath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                Result.failure(AppException("CHECKSUM_MISMATCH"))
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }
}
