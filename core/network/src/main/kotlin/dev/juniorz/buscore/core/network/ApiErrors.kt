package dev.juniorz.buscore.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

private val lenient = Json { ignoreUnknownKeys = true }

/** Stable error `code` from an RFC 9457 body (`NETWORK` for connectivity, `HTTP_<status>` otherwise). */
fun Throwable.problemCode(): String =
    when (this) {
        is HttpException ->
            runCatching {
                lenient
                    .parseToJsonElement(response()?.errorBody()?.string().orEmpty())
                    .jsonObject["code"]
                    ?.jsonPrimitive
                    ?.content
            }.getOrNull() ?: "HTTP_${code()}"
        is IOException -> "NETWORK"
        else -> "UNKNOWN"
    }
