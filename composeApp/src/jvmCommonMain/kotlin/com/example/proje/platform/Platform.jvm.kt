package com.example.proje.platform

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

actual class OtsHttpClient actual constructor() {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    actual suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: ByteArray?,
        contentType: String?,
    ): HttpResult {
        try {
            val builder = Request.Builder().url(url)
            for ((k, v) in headers) builder.header(k, v)
            val mediaType = (contentType ?: "application/octet-stream").toMediaType()
            when (method.uppercase()) {
                "GET" -> builder.get()
                "DELETE" -> builder.delete()
                "HEAD" -> builder.head()
                "POST" -> builder.post((body ?: ByteArray(0)).toRequestBody(mediaType))
                "PATCH" -> builder.patch((body ?: ByteArray(0)).toRequestBody(mediaType))
                "PUT" -> builder.put((body ?: ByteArray(0)).toRequestBody(mediaType))
                else -> builder.method(method.uppercase(), body?.toRequestBody(mediaType))
            }
            client.newCall(builder.build()).execute().use { resp ->
                val headerMap = LinkedHashMap<String, String>()
                for (i in 0 until resp.headers.size) {
                    headerMap[resp.headers.name(i)] = resp.headers.value(i)
                }
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                return HttpResult(resp.code, headerMap, bytes)
            }
        } catch (e: SocketTimeoutException) {
            throw HttpTimeoutException(e.message ?: "timeout")
        } catch (e: IOException) {
            throw HttpNetworkException(e.message ?: "io")
        }
    }
}

actual fun otsIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

actual fun platformDefaultDataRootPath(): String {
    val home = System.getProperty("user.home") ?: "."
    return "$home/Documents/ots_data"
}

actual fun secureRandomInt(bound: Int): Int {
    if (bound <= 1) return 0
    return SecureRandom().nextInt(bound)
}
