package com.dcc.android

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private data class TunerReading(val snrPercent: Int?, val snrDb: String?, val agcPercent: Int?, val ber: String?)

@Composable
fun SignalMeterScreen(receiverIp: String, username: String, password: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("dcc_receiver", Context.MODE_PRIVATE) }
    var reading by remember { mutableStateOf<TunerReading?>(null) }
    var status by remember { mutableStateOf("Ready to read the currently tuned service") }
    var busy by remember { mutableStateOf(false) }
    var autoRefresh by remember { mutableStateOf(preferences.getBoolean("signal_auto_refresh", true)) }
    var beepEnabled by remember { mutableStateOf(preferences.getBoolean("signal_beep", false)) }
    var sampleCount by remember { mutableIntStateOf(0) }
    var bestSnr by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    fun refresh(playFinderTone: Boolean = false) {
        if (busy || receiverIp.isBlank()) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { fetchTunerReading(receiverIp, username, password) }
            reading = result.first
            status = result.second
            busy = false
            result.first?.snrPercent?.let { snr ->
                sampleCount++
                bestSnr = maxOf(bestSnr, snr)
                if (playFinderTone && beepEnabled) withContext(Dispatchers.IO) { playSignalTone(snr) }
            }
        }
    }

    LaunchedEffect(autoRefresh, receiverIp, username, password) {
        if (autoRefresh && receiverIp.isNotBlank()) {
            while (isActive) {
                refresh(playFinderTone = true)
                delay(3000)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("‹  Back to receiver tools") }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Signal meter", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Live readings from the receiver's currently tuned service.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Receiver profile", fontWeight = FontWeight.Bold)
                Text(if (receiverIp.isBlank()) "Configure receiver once in Settings." else "$receiverIp · Web Interface port 80", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(enabled = !busy && receiverIp.isNotBlank(), onClick = { refresh(playFinderTone = true) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Reading…" else "Refresh now")
                }
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$sampleCount readings since reset · Best SNR ${if (sampleCount == 0) "—" else "$bestSnr%"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        reading?.let { values ->
            MetricCard(
                title = "SNR",
                value = values.snrDb?.let { "$it dB" } ?: values.snrPercent?.let { "$it%" } ?: "Unavailable",
                progress = values.snrPercent,
                detail = buildString {
                    append(signalQuality(values.snrPercent, values.snrDb))
                    if (values.snrPercent != null && values.snrDb != null) append(" · ${values.snrPercent}%")
                },
                color = Color(0xFF4385E8), detailColor = qualityColor(values.snrPercent)
            )
            MetricCard(
                title = "AGC",
                value = values.agcPercent?.let { "$it%" } ?: "Unavailable",
                progress = values.agcPercent,
                detail = if (values.agcPercent == null) "Receiver did not report AGC" else "Automatic gain control",
                color = Color(0xFF19B887), detailColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MetricCard(title = "BER", value = values.ber ?: "Unavailable", detail = "Bit error rate", color = Color(0xFFE7A11B), detailColor = Color(0xFFE7A11B))
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
                PreferenceRow("Beep Audio (Finder)", "Higher pitch follows stronger SNR", beepEnabled) {
                    beepEnabled = it; preferences.edit().putBoolean("signal_beep", it).apply()
                }
            }
        }
        OutlinedButton(onClick = { sampleCount = 0; bestSnr = 0; status = "Statistics reset" }, modifier = Modifier.fillMaxWidth()) { Text("Reset statistics") }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
                PreferenceRow("Auto refresh", "Update signal every 3 seconds", autoRefresh) {
                    autoRefresh = it; preferences.edit().putBoolean("signal_auto_refresh", it).apply()
                }
            }
        }
        Text("Signal data depends on the receiver's Web Interface and tuner.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PreferenceRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MetricCard(title: String, value: String, progress: Int? = null, detail: String, color: Color, detailColor: Color) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium, color = color)
            }
            if (progress != null) LinearProgressIndicator(progress = { progress.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth(), color = color, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            Text(detail, style = MaterialTheme.typography.titleMedium, color = detailColor)
        }
    }
}

private fun signalQuality(snr: Int?, db: String?): String = when {
    db != null && snr == null -> "Signal measured"
    snr == null -> "SNR unavailable"
    snr >= 80 -> "Excellent"
    snr >= 65 -> "Good"
    snr >= 45 -> "Fair"
    else -> "Weak"
}

private fun qualityColor(snr: Int?): Color = when {
    snr == null -> Color.Gray
    snr >= 65 -> Color(0xFF19A77A)
    snr >= 45 -> Color(0xFFE7A11B)
    else -> Color(0xFFD94B4B)
}

private fun playSignalTone(snrPercent: Int) {
    val sampleRate = 22050
    val durationMs = 110
    val count = sampleRate * durationMs / 1000
    val frequency = 450 + snrPercent.coerceIn(0, 100) * 12
    val samples = ShortArray(count) { index ->
        val envelope = minOf(1f, index / 300f, (count - index) / 300f).coerceAtLeast(0f)
        (sin(2.0 * PI * frequency * index / sampleRate) * Short.MAX_VALUE * 0.18 * envelope).toInt().toShort()
    }
    val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(samples.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
    try {
        track.write(samples, 0, samples.size); track.play(); Thread.sleep(durationMs.toLong() + 30)
    } catch (_: Exception) {
        // Optional sound must not interfere with tuner refresh.
    } finally { track.release() }
}

private fun fetchTunerReading(host: String, username: String, password: String): Pair<TunerReading?, String> {
    val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
    if (cleanHost.isBlank()) return null to "Configure a receiver IP address"

    val responses = mutableListOf<String>()
    val failures = mutableListOf<String>()
    listOf("/web/signal", "/web/status", "/web/getcurrent", "/api/statusinfo").forEach { path ->
        val connection = (URL("http://$cleanHost:80$path").openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000; readTimeout = 10000; requestMethod = "GET"
            setRequestProperty("Accept", "application/xml, text/xml, application/json, */*")
            if (username.isNotBlank()) {
                val token = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                setRequestProperty("Authorization", "Basic $token")
            }
        }
        try {
            val code = connection.responseCode
            if (code in 200..299) responses += connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            else failures += "$path returned HTTP $code"
        } catch (e: Exception) {
            failures += e.message ?: "$path failed"
        } finally { connection.disconnect() }
    }
    if (responses.isEmpty()) return null to "Could not read tuner: ${failures.firstOrNull() ?: "receiver unavailable"}"

    val xml = responses.joinToString("\n")
    val json = responses.firstNotNullOfOrNull { runCatching { JSONObject(it) }.getOrNull() }
    fun field(vararg names: String): String? = names.firstNotNullOfOrNull { name -> xmlTag(xml, name) ?: jsonValue(json, name) }

    // OpenWebif images often return fields exactly as e2snrdb=8.50 dB,
    // e2snr=53 %, e2agc=0 %. Preserve these percentage values (including zero).
    val snrValue = field("e2snr", "snr")
    val snrPercent = field("e2snrrel", "snrrel", "snr_percent", "snrPercent", "e2snrpercent")?.toSignalPercent()
        ?: snrValue?.takeIf { it.contains('%') }?.toSignalPercent()
    val snrDbField = field("e2snrdb", "snrdb", "snr_db", "snrDb")
    val snrDb = snrDbField?.let(::parseDb)
        ?: snrValue?.takeUnless { it.contains('%') }?.let(::parseDb)
    val agc = field("e2agc", "e2agcrel", "e2agcpercent", "agc", "agcrel", "agc_percent", "agcPercent")?.toSignalPercent()
    val ber = field("e2ber", "ber")?.takeIf(String::isNotBlank)
    val result = TunerReading(snrPercent, snrDb, agc, ber)

    return if (snrPercent == null && snrDb == null && agc == null && ber == null) {
        null to "Receiver responded, but returned no SNR/AGC/BER fields. Verify a tuner service is active and WebIF signal support is enabled."
    } else result to "Live readings for the receiver's currently tuned service."
}

private fun jsonValue(value: Any?, name: String): String? {
    val target = normalizeKey(name)
    return when (value) {
        is JSONObject -> {
            val keys = value.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val child = value.opt(key)
                if (normalizeKey(key) == target && child != null && child != JSONObject.NULL) return child.toString()
                jsonValue(child, name)?.let { return it }
            }
            null
        }
        is JSONArray -> (0 until value.length()).firstNotNullOfOrNull { jsonValue(value.opt(it), name) }
        else -> null
    }
}

private fun normalizeKey(value: String) = value.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)

private fun String.toSignalPercent(): Int? {
    val number = trim().replace("%", "").toDoubleOrNull() ?: return null
    return when {
        number in 0.0..100.0 -> number.toInt()
        number in 101.0..65535.0 -> (number * 100.0 / 65535.0).toInt().coerceIn(0, 100)
        else -> null
    }
}

private fun parseDb(value: String): String? {
    val number = Regex("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)").find(value)?.value?.toDoubleOrNull() ?: return null
    if (number == 0.0) return null
    val db = if (number > 100) number / 100.0 else number
    return String.format(Locale.US, "%.2f", db)
}

/** Match a named element directly; unlike a generic tag scan this finds children inside wrapper elements. */
private fun xmlTag(xml: String, tag: String): String? {
    val escapedTag = Regex.escape(tag)
    return Regex("(?is)<\\s*$escapedTag(?:\\s[^>]*)?\\s*>(.*?)</\\s*$escapedTag\\s*>")
        .find(xml)?.groupValues?.get(1)?.trim()?.replace("&amp;", "&")?.replace("&lt;", "<")
        ?.replace("&gt;", ">")?.replace("&quot;", "\"")?.replace("&apos;", "'")
        ?.takeIf(String::isNotEmpty)
}
