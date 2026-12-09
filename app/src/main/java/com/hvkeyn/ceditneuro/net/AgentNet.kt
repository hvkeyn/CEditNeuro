package com.hvkeyn.ceditneuro.net

import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * The agent's internet. The app already holds the install-time INTERNET permission;
 * this client is what the tools and the shell downloader share.
 */
data class RangePage(val code: Int, val total: Long, val body: ByteArray, val contentRange: String)

class AgentNet(
    private val proxy: () -> NetProxy = { NetProxy() },
) {

    private val base = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val rejectedHosts = HashSet<String>()

    private fun refuseHost(url: String) {
        val host = url.toHttpUrlOrNull()?.host?.lowercase() ?: return
        if (host in rejectedHosts) {
            throw IOException("The certificate or proxy for $host was already rejected. Do not retry this host.")
        }
        val key = urlKey(url)
        if (key != null && key in timedOutUrls) {
            throw IOException("This URL already timed out. Do not retry it.")
        }
    }

    private val timedOutUrls = HashSet<String>()

    private fun rememberHost(url: String, error: IOException) {
        val text = buildString {
            var current: Throwable? = error
            var hops = 0
            while (current != null && hops < 6) {
                append(' ')
                append(current.message.orEmpty())
                current = current.cause
                hops++
            }
        }
        when (blockReason(text)) {
            "certificate" -> url.toHttpUrlOrNull()?.host?.lowercase()?.let { rejectedHosts += it }
            "timeout" -> urlKey(url)?.let { timedOutUrls += it }
        }
    }

    private fun urlKey(url: String): String? {
        val parsed = url.toHttpUrlOrNull() ?: return null
        return parsed.scheme + "://" + parsed.host.lowercase() + parsed.encodedPath.trimEnd('/')
    }

    private fun client(): OkHttpClient {
        val chosen = proxy()
        val jump = chosen.javaProxy() ?: return base
        chosen.applyCredentials()
        val builder = base.newBuilder().proxy(jump)
        if (chosen.type == "http" && chosen.username.isNotBlank()) {
            builder.proxyAuthenticator { _, response ->
                response.request.newBuilder()
                    .header("Proxy-Authorization", Credentials.basic(chosen.username, chosen.password))
                    .build()
            }
        }
        return builder.build()
    }

    fun download(url: String, dest: File, maxBytes: Long, timeoutSeconds: Long = 120) {
        refuseHost(url)
        try {
            downloadBody(url, dest, maxBytes, timeoutSeconds)
        } catch (error: IOException) {
            rememberHost(url, error)
            throw error
        }
    }

    private fun downloadBody(url: String, dest: File, maxBytes: Long, timeoutSeconds: Long) {
        val httpUrl = parseUrl(url)
        dest.parentFile?.mkdirs()
        val request = Request.Builder().url(httpUrl).header("User-Agent", USER_AGENT).build()
        val caller = client().newBuilder()
            .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()
        caller.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val extra = if (response.code == 522) " That proxy failed. Do not call it again." else ""
                throw IOException("HTTP ${response.code} for $url.$extra")
            }
            val body = response.body ?: throw IOException("Empty response from $url")
            val length = body.contentLength()
            if (length > maxBytes) throw IOException("Response is $length bytes, limit is $maxBytes.")
            body.byteStream().use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > maxBytes) throw IOException("Download exceeded $maxBytes bytes.")
                        output.write(buffer, 0, read)
                    }
                    if (length >= 0 && total != length) {
                        throw IOException("Download ended at $total of $length bytes.")
                    }
                }
            }
        }
    }

    fun exchange(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
        maxBytes: Long,
        timeoutSeconds: Long = 60,
    ): HttpExchange {
        refuseHost(url)
        try {
            return exchangeBody(url, method, headers, body, maxBytes, timeoutSeconds)
        } catch (error: IOException) {
            rememberHost(url, error)
            throw error
        }
    }

    private fun exchangeBody(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
        maxBytes: Long,
        timeoutSeconds: Long,
    ): HttpExchange {
        val httpUrl = parseUrl(url)
        val verb = method.trim().uppercase().ifBlank { "GET" }
        if (verb !in ALLOWED_METHODS) throw IOException("Unsupported method $verb.")
        val contentType = headers.entries
            .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
            ?.value
            ?.ifBlank { null }
            ?: "text/plain; charset=utf-8"
        val requestBody = when {
            verb == "GET" || verb == "HEAD" -> null
            else -> (body ?: "").toRequestBody(contentType.toMediaType())
        }
        val builder = Request.Builder().url(httpUrl).method(verb, requestBody).header("User-Agent", USER_AGENT)
        headers.forEach { (name, value) ->
            if (!name.equals("Content-Type", ignoreCase = true)) builder.header(name, value)
        }
        val caller = client().newBuilder()
            .connectTimeout(minOf(15L, timeoutSeconds), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()
        caller.newCall(builder.build()).execute().use { response ->
            if (response.code == 522) {
                throw IOException("HTTP 522 for $url. That proxy failed. Do not call it again.")
            }
            val bytes = response.body?.bytes() ?: ByteArray(0)
            if (bytes.size > maxBytes) {
                throw IOException("Response is ${bytes.size} bytes, limit is $maxBytes.")
            }
            return HttpExchange(
                code = response.code,
                contentType = response.body?.contentType()?.toString().orEmpty(),
                body = bytes,
            )
        }
    }

    /** Fetch one byte range. The caller verifies that the server answered 206. */
    fun range(url: String, start: Long, end: Long, timeoutSeconds: Long = 60): RangePage {
        if (start < 0 || end < start) throw IOException("Bad byte range $start-$end.")
        refuseHost(url)
        try {
            val httpUrl = parseUrl(url)
            val request = Request.Builder()
                .url(httpUrl)
                .header("User-Agent", USER_AGENT)
                .header("Range", "bytes=$start-$end")
                .header("Accept-Encoding", "identity")
                .build()
            val caller = client().newBuilder()
                .connectTimeout(minOf(15L, timeoutSeconds), TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .build()
            caller.newCall(request).execute().use { response ->
                if (response.code != 206) {
                    throw IOException("HTTP ${response.code} for $url. The server did not answer a byte range; this archive cannot be read selectively.")
                }
                val header = response.header("Content-Range").orEmpty()
                val total = header.substringAfter('/', "").trim().toLongOrNull() ?: -1L
                val body = response.body?.bytes() ?: ByteArray(0)
                val expected = (end - start + 1).coerceAtMost(8L * 1024L * 1024L)
                if (body.size > expected + 64) throw IOException("Range returned ${body.size} bytes, expected $expected.")
                return RangePage(response.code, total, body, header)
            }
        } catch (error: IOException) {
            rememberHost(url, error)
            throw error
        }
    }

    companion object {
        const val BROWSER_AGENT =
            "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/139.0.0.0 Mobile Safari/537.36"
        const val USER_AGENT = BROWSER_AGENT
        const val MAX_DOWNLOAD_BYTES = 32L * 1024L * 1024L
        /** A GET that is written straight to disk, including `fetch URL DEST`. */
        const val MAX_FILE_BYTES = 96L * 1024L * 1024L
        private val ALLOWED_METHODS = setOf("GET", "HEAD", "POST", "PUT", "DELETE")

        fun parseUrl(raw: String): okhttp3.HttpUrl {
            val trimmed = raw.trim()
            val url = trimmed.toHttpUrlOrNull()
                ?: throw IOException("Not an http(s) URL: $trimmed")
            if (url.scheme != "http" && url.scheme != "https") {
                throw IOException("Only http and https URLs are allowed.")
            }
            return url
        }

        internal fun blockReason(detail: String): String? {
            val line = detail.lowercase()
            return when {
                "chain validation" in line || "certpathvalidator" in line || "http 522" in line ||
                    ("certificate" in line && ("reject" in line || "untrusted" in line || "trust anchor" in line)) ->
                    "certificate"
                "timed out" in line || "sockettimeout" in line || line.trim() == "timeout" ||
                    line.trim().endsWith(": timeout") || " timeout" in line ->
                    "timeout"
                else -> null
            }
        }

        fun parseHeaders(raw: String?): Map<String, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            val headers = linkedMapOf<String, String>()
            raw.lineSequence().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) return@forEach
                val colon = trimmed.indexOf(':')
                if (colon <= 0) throw IOException("Header must look like Name: value.")
                val name = trimmed.substring(0, colon).trim()
                if (name.equals("Host", ignoreCase = true) || name.equals("Content-Length", ignoreCase = true)) {
                    return@forEach
                }
                headers[name] = trimmed.substring(colon + 1).trim()
            }
            return headers
        }
    }
}

data class HttpExchange(
    val code: Int,
    val contentType: String,
    val body: ByteArray,
)
