package com.dcc.android

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

object EnigmaStream {
    fun resolve(host: String, port: Int, username: String, password: String): String {
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        require(cleanHost.isNotBlank()) { "Enter the receiver IP address or hostname" }
        require(port in 1..65535) { "Enter a valid receiver port" }

        val connection = (URL("http://$cleanHost:$port/web/getcurrent").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/xml, text/xml, */*")
            if (username.isNotBlank()) {
                val credentials = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                setRequestProperty("Authorization", "Basic $credentials")
            }
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) throw java.io.IOException("Receiver returned HTTP $code")
            val xml = connection.inputStream.bufferedReader().use { it.readText() }
            val reference = Regex("(?is)<e2servicereference[^>]*>(.*?)</e2servicereference>")
                .find(xml)?.groupValues?.get(1)?.trim()
                ?.replace("&amp;", "&")
                ?.replace("&lt;", "<")
                ?.replace("&gt;", ">")
                ?.replace("&quot;", "\"")
                ?.replace("&apos;", "'")

            if (!reference.isNullOrBlank()) {
                val encoded = URLEncoder.encode(reference, Charsets.UTF_8.name()).replace("+", "%20")
                return "http://$cleanHost:$port/web/stream.m3u?ref=$encoded"
            }
        } finally {
            connection.disconnect()
        }

        return "http://$cleanHost:$port/web/streamcurrent.m3u"
    }
}
