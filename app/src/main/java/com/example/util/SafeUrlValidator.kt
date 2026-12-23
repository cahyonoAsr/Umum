package com.example.util

import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.util.Locale

/**
 * Security guard for external network fetches and local file storage paths:
 * - Enforces HTTPS-only connections (blocks cleartext HTTP and non-HTTP schemes).
 * - Blocks private, loopback, link-local, metadata, and multicast destinations.
 * - Re-validates every HTTP redirect hop and caps downloaded payloads to prevent OOM.
 * - Confines generated cache/download files strictly inside their intended base directory.
 */
object SafeUrlValidator {

    private const val MAX_REDIRECTS = 3

    fun isSafeHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return false
        return try {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
            if (host.isEmpty()) return false
            if (uri.port != -1 && uri.port != 443) return false
            if (isDisallowedHostName(host)) return false

            val addresses = InetAddress.getAllByName(host)
            if (addresses.isEmpty()) return false
            addresses.none { isRestrictedAddress(it) }
        } catch (_: Exception) {
            false
        }
    }

    private fun isDisallowedHostName(host: String): Boolean {
        return host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            host == "metadata.google.internal" ||
            host == "169.254.169.254" ||
            host == "0.0.0.0" ||
            host == "::1"
    }

    private fun isRestrictedAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }
        val bytes = address.address
        if (address is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // Block 0.0.0.0/8, 100.64.0.0/10 (CGNAT), 169.254.0.0/16 (link-local/metadata), 192.0.0.0/24
            if (b0 == 0) return true
            if (b0 == 100 && (b1 and 0xC0) == 64) return true
            if (b0 == 169 && b1 == 254) return true
            if (b0 == 192 && b1 == 0 && (bytes[2].toInt() and 0xFF) == 0) return true
        } else if (address is Inet6Address && bytes.size == 16) {
            val first = bytes[0].toInt() and 0xFF
            // Block IPv6 Unique Local fc00::/7 and link-local fe80::/10
            if ((first and 0xFE) == 0xFC) return true
            if (first == 0xFE && ((bytes[1].toInt() and 0xC0) == 0x80)) return true
        }
        return false
    }

    fun downloadSafeHttpsBytes(
        rawUrl: String,
        maxBytes: Int = 25_000_000,
        connectTimeoutMs: Int = 12_000,
        readTimeoutMs: Int = 18_000
    ): Result<ByteArray> {
        var currentUrl = rawUrl.trim()
        repeat(MAX_REDIRECTS + 1) { attempt ->
            if (!isSafeHttpsUrl(currentUrl)) {
                return Result.failure(
                    IllegalStateException(
                        "Tautan ditolak demi keamanan. Gunakan tautan HTTPS publik yang valid."
                    )
                )
            }
            var connection: HttpURLConnection? = null
            try {
                val url = URL(currentUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = connectTimeoutMs
                    readTimeout = readTimeoutMs
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("Accept", "*/*")
                }
                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location")
                        ?: return Result.failure(IllegalStateException("Tautan pengalihan tidak valid."))
                    if (attempt >= MAX_REDIRECTS) {
                        return Result.failure(IllegalStateException("Terlalu banyak pengalihan tautan."))
                    }
                    currentUrl = URL(url, location).toString()
                    return@repeat
                }
                if (code !in 200..299) {
                    return Result.failure(IllegalStateException("Gagal mengunduh file dari server (kode $code)."))
                }
                val declaredLength = connection.contentLengthLong
                if (declaredLength > maxBytes) {
                    return Result.failure(
                        IllegalStateException("Ukuran file melebihi batas maksimum ${maxBytes / (1024 * 1024)} MB.")
                    )
                }
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var totalRead = 0
                connection.inputStream.use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalRead += read
                        if (totalRead > maxBytes) {
                            return Result.failure(
                                IllegalStateException("Ukuran file melebihi batas maksimum ${maxBytes / (1024 * 1024)} MB.")
                            )
                        }
                        out.write(buffer, 0, read)
                    }
                }
                return Result.success(out.toByteArray())
            } catch (e: Exception) {
                return Result.failure(
                    IllegalStateException("Gagal mengunduh tautan HTTPS: ${e.localizedMessage ?: "kesalahan jaringan"}")
                )
            } finally {
                connection?.disconnect()
            }
        }
        return Result.failure(IllegalStateException("Gagal mengunduh tautan HTTPS."))
    }

    /**
     * Resolves a filename strictly within [baseDir], throwing [SecurityException] if any path
     * traversal segment could escape [baseDir].
     */
    fun resolveConfinedFile(baseDir: File, fileName: String): File {
        val baseCanonical = baseDir.canonicalFile
        val leafName = File(fileName).name
            .replace(Regex("[\\\\/:*?\"<>|\\u0000]"), "_")
            .trim()
            .ifBlank { "file.bin" }
        val candidate = File(baseCanonical, leafName).canonicalFile
        val basePathWithSep = baseCanonical.path.let { path ->
            if (path.endsWith(File.separator)) path else path + File.separator
        }
        if (!candidate.path.startsWith(basePathWithSep)) {
            throw SecurityException("Nama file tidak diizinkan.")
        }
        return candidate
    }
}
