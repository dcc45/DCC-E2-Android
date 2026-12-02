package com.dcc.android

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Resolves Enigma2 WebIF playlist responses to streams Media3 can consume. */
object EnigmaStream {
    private const val MAX_PLAYLIST_BYTES = 64 * 1024

    fun resolve(host: String, port: Int, username: String, password: String, serviceReference: String? = null): String {
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        require(cleanHost.isNotBlank()) { "Enter the receiver IP address or hostname" }
        require(port in 1..65535) { "Enter a valid receiver port" }

        val reference = serviceReference?.trim()?.takeIf(String::isNotEmpty) ?: run {
            val currentXml = requestText("http://$cleanHost:$port/web/getcurrent", username, password)
            Regex("(?is)<e2servicereference[^>]*>(.*?)</e2servicereference>")
                .find(currentXml)?.groupValues?.get(1)?.trim()
                ?.replace("&amp;", "&")?.replace("&lt;", "<")?.replace("&gt;", ">")
                ?.replace("&quot;", "\"")?.replace("&apos;", "'")
        }

        val streamUrl = if (!reference.isNullOrBlank()) {
            val encoded = URLEncoder.encode(reference, Charsets.UTF_8.name()).replace("+", "%20")
            "http://$cleanHost:$port/web/stream.m3u?ref=$encoded"
        } else "http://$cleanHost:$port/web/streamcurrent.m3u"
        return resolvePlaylist(streamUrl, username, password)
    }

    /** Resolve a known WebIF stream playlist URL, including URLs built from a service reference. */
    fun resolveUrl(url: String, username: String, password: String): String = resolvePlaylist(url, username, password)

    private fun requestText(url: String, username: String, password: String): String {
        val connection = openConnection(url, username, password, "application/xml, text/xml, */*")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Receiver returned HTTP $code")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { connection.disconnect() }
    }

    /** Inspect only a short prefix of live endpoints; read the bounded body only when it's a playlist. */
    private fun resolvePlaylist(url: String, username: String, password: String): String {
        val connection = openConnection(url, username, password, "audio/x-mpegurl, application/vnd.apple.mpegurl, */*")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Receiver stream endpoint returned HTTP $code")
            val input = connection.inputStream
            val prefix = ByteArray(16)
            var prefixSize = 0
            while (prefixSize < prefix.size) {
                val next = input.read()
                if (next < 0) break
                prefix[prefixSize++] = next.toByte()
                if (next == '\n'.code) break
            }
            if (prefixSize == 0) throw IOException("Receiver returned an empty stream")

            val prefixText = String(prefix.copyOf(prefixSize), Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            val contentType = connection.contentType.orEmpty().lowercase()
            val isPlaylist = contentType.contains("mpegurl") ||
                prefixText.startsWith("#EXTM3U", true) || prefixText.startsWith("http://", true) ||
                prefixText.startsWith("https://", true) || prefixText.startsWith("rtsp://", true) ||
                prefixText.startsWith("rtmp://", true)
            if (!isPlaylist) return connection.url.toString()

            val bytes = ByteArrayOutputStream()
            bytes.write(prefix, 0, prefixSize)
            val buffer = ByteArray(4096)
            while (bytes.size() < MAX_PLAYLIST_BYTES) {
                val count = input.read(buffer, 0, minOf(buffer.size, MAX_PLAYLIST_BYTES - bytes.size()))
                if (count < 0) break
                bytes.write(buffer, 0, count)
            }
            val playlist = String(bytes.toByteArray(), Charsets.UTF_8).removePrefix("\uFEFF")
            // Keep HLS manifests intact so Media3 can follow their segments and live updates.
            if (playlist.lineSequence().any { it.trim().startsWith("#EXT-X-", true) }) return connection.url.toString()
            val entry = playlist.lineSequence().map(String::trim).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                ?: throw IOException("Receiver returned a playlist with no media URL")
            return URL(connection.url, entry).toString()
        } finally { connection.disconnect() }
    }

    private fun openConnection(url: String, username: String, password: String, accept: String) =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "DCC-Android/1.2 (Media3)")
            if (username.isNotBlank()) {
                val token = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                setRequestProperty("Authorization", "Basic $token")
            }
        }
}
