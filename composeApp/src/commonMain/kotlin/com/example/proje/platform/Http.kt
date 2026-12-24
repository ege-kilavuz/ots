package com.example.proje.platform

/** Platformdan bağımsız HTTP yanıtı. */
class HttpResult(
    val code: Int,
    val headers: Map<String, String>,
    val body: ByteArray,
) {
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    val bodyText: String get() = body.decodeToString()
}

/** İstek zaman aşımına uğradı. */
class HttpTimeoutException(message: String) : Exception(message)

/** Ağa bağlanılamadı ya da bağlantı koptu. */
class HttpNetworkException(message: String) : Exception(message)

/**
 * Senkron HTTP istemcisi: JVM/Android'de OkHttp, iOS'ta NSURLSession (Ktor Darwin).
 * Çağıran taraf arka plan dispatcher'ında çalıştırmalıdır.
 */
expect class OtsHttpClient() {
    fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: ByteArray?,
        contentType: String? = null,
    ): HttpResult
}
