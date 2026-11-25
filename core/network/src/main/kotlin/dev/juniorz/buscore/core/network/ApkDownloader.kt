package dev.juniorz.buscore.core.network

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * Downloads an APK from a signed link (no session needed) into [target], resuming with Range if a
 * partial file exists, then verifies the SHA-256. A mismatch deletes the file.
 */
class ApkDownloader(
    private val http: OkHttpClient,
    private val baseUrl: String,
) {
    fun download(
        path: String,
        target: File,
        expectedSha256: String,
        onProgress: (Float) -> Unit,
    ): File {
        val existing = if (target.exists()) target.length() else 0L
        val request =
            Request
                .Builder()
                .url(baseUrl.trimEnd('/') + path)
                .apply { if (existing > 0) header("Range", "bytes=$existing-") }
                .build()
        http.newCall(request).execute().use { res ->
            val append = res.code == 206
            if (!res.isSuccessful) throw IOException("APK download HTTP ${res.code}")
            val total = (if (append) existing else 0L) + res.body.contentLength()
            RandomAccessFile(target, "rw").use { out ->
                if (append) out.seek(existing) else out.setLength(0)
                var done = if (append) existing else 0L
                val buffer = ByteArray(64 * 1024)
                res.body.byteStream().use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
        }
        val actual = sha256(target)
        if (!actual.equals(expectedSha256, ignoreCase = true)) {
            target.delete()
            throw SecurityException("APK SHA-256 mismatch")
        }
        return target
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
