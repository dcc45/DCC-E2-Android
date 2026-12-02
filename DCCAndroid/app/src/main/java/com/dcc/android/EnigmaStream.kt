package com.dcc.android

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Resolves the Enigma2 WebIF playlist to its actual media URL for Media3. */
object EnigmaStream {
    private const val MAX_PLAYLIST_BYTES = 64 * 1024

    fun resolve(host: String, port: Int, username: String, password: String): String {
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        require(cleanHost.isNotBlank()) { "Enter the receiver IP address or hostname" }
        require(port in 1..65535) { "Enter a valid receiver port" }

        val currentUrl = "http://$cleanHost:$port/web/getcurrent"
        val currentXml = requestText(currentUrl, username, password, "application/xml, text/xml, */*")
        val reference = Regex("(?is)<e2servicereference[^>]*>(.*?)</e2servicereference>")
            .find(currentXml)?.groupValues?.get(1)?.trim()
            ?.replace("&amp;", "&")
            ?.replace("&lt;", "<")
            ?.replace("&gt;", ">")
            ?.replace("&quot;", "\"")
            ?.replace("&apos;", "'")

        val playlistUrl = if (!reference.isNullOrBlank()) {
            val encoded = URLEncoder.encode(reference, Charsets.UTF_8.name()).replace("+", "%20")
            "http://$cleanHost:$port/web/stream.m3u?ref=$encoded"
        } else {
            "http://$cleanHost:$port/web/streamcurrent.m3u"
        }
        return resolvePlaylist(playlistUrl, username, password)
    }

    private fun requestText(url: String, username: String, password: String, accept: String): String {
        val connection = openConnection(url, username, password, accept)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Receiver returned HTTP $code")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Enigma2's .m3u endpoint is often a playlist, not a media container. Media3 does
     * not play every WebIF M3U dialect, so resolve its first media entry ourselves.
     * If WebIF redirects directly to the media server, keep that final URL instead.
     */
    private fun resolvePlaylist(playlistUrl: String, username: String, password: String): String {
        val connection = openConnection(playlistUrl, username, password, "audio/x-mpegurl, application/vnd.apple.mpegurl, */*")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Receiver stream endpoint returned HTTP $code")

            val input = connection.inputStream
            val first = input.read()
            if (first < 0) throw IOException("Receiver returned an empty stream playlist")

            val contentType = connection.contentType.orEmpty().lowercase()
            if (first.toChar() != '#' && !contentType.contains("mpegurl") && !contentType.startsWith("text/")) {
                // The endpoint redirected to a raw transport stream. Do not consume it.
                return connection.url.toString()
            }

            val bytes = ByteArrayOutputStream()
            bytes.write(first)
            val buffer = ByteArray(4096)
            while (bytes.size() < MAX_PLAYLIST_BYTES) {
                val count = input.read(buffer, 0, minOf(buffer.size, MAX_PLAYLIST_BYTES - bytes.size()))
                if (count < 0) break
                bytes.write(buffer, 0, count)
            }
            val body = bytes.toString(Charsets.UTF_8.name())
            val mediaEntry = body.lineSequence()
                .map(String::trim)
                .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                ?: throw IOException("Receiver returned a playlist with no media URL")
            return URL(connection.url, mediaEntry).toString()
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String, username: String, password: String, accept: String) =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("Accept", accept)
            if (username.isNotBlank()) {
                val credentials = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                setRequestProperty("Authorization", "Basic $credentials")
            }
        }
}
