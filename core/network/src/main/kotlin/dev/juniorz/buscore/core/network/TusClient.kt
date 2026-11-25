package dev.juniorz.buscore.core.network

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64

/** Failure of a tus call. `permanent` = 4xx that retrying cannot fix (e.g. 403, 413, 415). */
class TusException(
    val status: Int,
    val code: String?,
    val permanent: Boolean,
    /** For 409 UPLOAD_EXISTS: the existing upload to resume (absolute URL). */
    val uploadUrl: String? = null,
    /** For 409 ALREADY_UPLOADED / DUPLICATE_CONTENT: the server AudioJob id. */
    val audioJobId: String? = null,
) : IOException("tus HTTP $status${code?.let { " $it" } ?: ""}")

/** The server no longer has this upload (purged after 24 h): create a new one. */
class TusUploadGone : IOException("tus upload gone")

/**
 * Minimal tus 1.0 client (creation, HEAD offset, PATCH) on the app's authenticated OkHttp client,
 * so uploads use the same bearer + refresh logic as every other call. The upload URL (tus
 * Location) is the AudioJob id on BusCore.
 */
class TusClient(
    private val http: OkHttpClient,
    private val endpoint: String,
) {
    fun create(
        length: Long,
        metadata: Map<String, String>,
    ): String {
        val meta = metadata.entries.joinToString(",") { (k, v) -> "$k ${Base64.getEncoder().encodeToString(v.toByteArray())}" }
        val request =
            Request
                .Builder()
                .url(endpoint)
                .post(ByteArray(0).toRequestBody())
                .header("Tus-Resumable", TUS)
                .header("Upload-Length", length.toString())
                .header("Upload-Metadata", meta)
                .build()
        http.newCall(request).execute().use { res ->
            if (res.code != 201) throw failure(res.code, res.body.string())
            val location = res.header("Location") ?: throw IOException("tus create: no Location")
            return endpoint.toHttpUrl().resolve(location)?.toString() ?: throw IOException("tus create: bad Location $location")
        }
    }

    fun offset(uploadUrl: String): Long {
        val request =
            Request
                .Builder()
                .url(uploadUrl)
                .head()
                .header("Tus-Resumable", TUS)
                .build()
        http.newCall(request).execute().use { res ->
            if (res.code == 404 || res.code == 410) throw TusUploadGone()
            if (!res.isSuccessful) throw failure(res.code, null)
            return res.header("Upload-Offset")?.toLongOrNull() ?: throw IOException("tus head: no Upload-Offset")
        }
    }

    fun patch(
        uploadUrl: String,
        offset: Long,
        chunk: ByteArray,
        length: Int = chunk.size,
    ): Long {
        val request =
            Request
                .Builder()
                .url(uploadUrl)
                .patch(chunk.toRequestBody(OFFSET_OCTET, 0, length))
                .header("Tus-Resumable", TUS)
                .header("Upload-Offset", offset.toString())
                .build()
        http.newCall(request).execute().use { res ->
            if (res.code == 404 || res.code == 410) throw TusUploadGone()
            if (res.code == 409) return offset(uploadUrl) // our offset was stale: ask the server
            if (res.code != 204) throw failure(res.code, res.body.string())
            return res.header("Upload-Offset")?.toLongOrNull() ?: throw IOException("tus patch: no Upload-Offset")
        }
    }

    private fun failure(
        status: Int,
        body: String?,
    ): TusException {
        fun field(name: String) = body?.let { Regex("\"$name\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
        val code = field("code")
        val permanent = status in 400..499 && status != 401 && status != 408 && status != 423 && status != 429 && code != "UPLOAD_EXISTS"
        val existing = field("uploadUrl")?.let { endpoint.toHttpUrl().resolve(it)?.toString() }
        return TusException(status, code, permanent, uploadUrl = existing, audioJobId = field("audioJobId"))
    }

    private companion object {
        const val TUS = "1.0.0"
        val OFFSET_OCTET = "application/offset+octet-stream".toMediaType()
    }
}
