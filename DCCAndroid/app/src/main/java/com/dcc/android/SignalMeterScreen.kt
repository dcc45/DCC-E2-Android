package com.dcc.android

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private data class TunerReading(
    val snrPercent: Int?,
    val snrDb: String?,
    val agcPercent: Int?,
    val ber: String?
)

@Composable
fun SignalMeterScreen(receiverIp: String, username: String, password: String, onBack: () -> Unit) {
    var reading by remember { mutableStateOf<TunerReading?>(null) }
    var status by remember { mutableStateOf("Ready to read the currently tuned service") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("‹  Back to receiver tools") }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Signal meter", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Read live tuner values from the receiver's Enigma2 signal API.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Receiver", fontWeight = FontWeight.Bold)
                Text(if (receiverIp.isBlank()) "Not configured" else "$receiverIp · Web Interface port 80", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(enabled = !busy && receiverIp.isNotBlank(), onClick = {
                    busy = true
                    status = "Reading current tuner…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { fetchTunerReading(receiverIp, username, password) }
                        reading = result.first
                        status = result.second
                        busy = false
                    }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Reading…" else "Check signal & AGC")
                }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                reading?.let { values ->
                    SignalValue("SNR", values.snrPercent?.let { "$it%" } ?: "Unavailable", values.snrPercent)
                    SignalValue("AGC", values.agcPercent?.let { "$it%" } ?: "Unavailable", values.agcPercent)
                    SignalValue("SNR (dB)", values.snrDb ?: "Unavailable")
                    SignalValue("BER", values.ber ?: "Unavailable")
                }
            }
        }
        Text(
            "The meter reports the service currently tuned on the receiver; it does not tune the transponder from this screen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SignalValue(label: String, value: String, progress: Int? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.SemiBold)
        }
        progress?.let { LinearProgressIndicator(progress = { it.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth()) }
    }
}

private fun fetchTunerReading(host: String, username: String, password: String): Pair<TunerReading?, String> {
    val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
    if (cleanHost.isBlank()) return null to "Configure a receiver IP address"

    // /web/signal is the WebIF endpoint for live tuner metrics; /web/getcurrent
    // only describes the current service and commonly contains no signal tags.
    val connection = (URL("http://$cleanHost:80/web/signal").openConnection() as HttpURLConnection).apply {
        connectTimeout = 7000
        readTimeout = 10000
        requestMethod = "GET"
        setRequestProperty("Accept", "application/xml, text/xml, */*")
        if (username.isNotBlank()) {
            val token = android.util.Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
            setRequestProperty("Authorization", "Basic $token")
        }
    }

    return try {
        val code = connection.responseCode
        if (code !in 200..299) throw java.io.IOException("Receiver returned HTTP $code")
        val xml = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val snrRaw = xmlTag(xml, "e2snr")
        val snrDb = xmlTag(xml, "e2snrdb")
        val agcRaw = xmlTag(xml, "e2agc")
        val ber = xmlTag(xml, "e2ber")
        val result = TunerReading(
            snrPercent = snrRaw?.toIntOrNull()?.toPercent(),
            snrDb = snrDb?.takeIf { it.isNotBlank() && it != "0" },
            agcPercent = agcRaw?.toIntOrNull()?.toPercent(),
            ber = ber?.takeIf(String::isNotBlank)
        )
        if (result.snrPercent == null && result.snrDb == null && result.agcPercent == null && result.ber == null) {
            null to "Connected, but the receiver returned no tuner metrics. Ensure a service is tuned and the Web Interface supports /web/signal."
        } else {
            result to "Live readings for the receiver's currently tuned service."
        }
    } catch (e: Exception) {
        null to "Could not read tuner: ${e.message ?: "receiver unavailable"}"
    } finally {
        connection.disconnect()
    }
}

private fun Int.toPercent(): Int =
    (if (this in 0..100) this else (this.coerceAtLeast(0).toLong() * 100L / 65535L).toInt()).coerceIn(0, 100)

private fun xmlTag(xml: String, tag: String): String? =
    Regex("(?is)<$tag(?:\\s[^>]*)?>(.*?)</$tag>")
        .find(xml)?.groupValues?.get(1)?.trim()?.takeIf(String::isNotEmpty)
