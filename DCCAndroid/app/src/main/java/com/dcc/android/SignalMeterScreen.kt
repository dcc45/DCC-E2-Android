package com.dcc.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val SupportedSatellites = listOf(
    "Astra 19.2°E", "Astra 23.5°E", "Astra 28.2°E", "Hot Bird 13.0°E",
    "Eutelsat 16.0°E", "Eutelsat 9.0°E", "Thor 0.8°W", "Hispasat 30.0°W",
    "Other / manual"
)

private data class TunerReading(
    val snrPercent: Int?,
    val snrDb: String?,
    val agcPercent: Int?,
    val ber: String?
)

@Composable
fun SignalMeterScreen(receiverIp: String, username: String, password: String, onBack: () -> Unit) {
    var receiverHost by remember(receiverIp) { mutableStateOf(receiverIp) }
    var webPort by remember { mutableStateOf("80") }
    var satellite by remember { mutableStateOf(SupportedSatellites.first()) }
    var satelliteMenu by remember { mutableStateOf(false) }
    var frequency by remember { mutableStateOf("") }
    var polarization by remember { mutableStateOf("Horizontal") }
    var polarizationMenu by remember { mutableStateOf(false) }
    var symbolRate by remember { mutableStateOf("") }
    var fec by remember { mutableStateOf("Auto") }
    var fecMenu by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<TunerReading?>(null) }
    var status by remember { mutableStateOf("Ready to read tuner signal") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("‹  Back to receiver tools") }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Signal meter", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Satellite and transponder details with live tuner readings.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Web interface connection", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = receiverHost,
                    onValueChange = { receiverHost = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Receiver IP or hostname") },
                    placeholder = { Text("192.168.1.10") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = webPort,
                    onValueChange = { webPort = it.filter(Char::isDigit).take(5) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Web interface port") },
                    placeholder = { Text("80") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        }

        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Satellite", fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { satelliteMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(satellite) }
                DropdownMenu(expanded = satelliteMenu, onDismissRequest = { satelliteMenu = false }) {
                    SupportedSatellites.forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { satellite = option; satelliteMenu = false })
                    }
                }
                Text("Transponder", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = frequency,
                    onValueChange = { frequency = it.filter(Char::isDigit).take(6) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Frequency (MHz)") },
                    placeholder = { Text("e.g. 11000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        OutlinedButton(onClick = { polarizationMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(polarization) }
                        DropdownMenu(expanded = polarizationMenu, onDismissRequest = { polarizationMenu = false }) {
                            listOf("Horizontal", "Vertical", "Left", "Right").forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = { polarization = option; polarizationMenu = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = symbolRate,
                        onValueChange = { symbolRate = it.filter(Char::isDigit).take(7) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Symbol rate") },
                        placeholder = { Text("27500") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                OutlinedButton(onClick = { fecMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("FEC: $fec") }
                DropdownMenu(expanded = fecMenu, onDismissRequest = { fecMenu = false }) {
                    listOf("Auto", "1/2", "2/3", "3/4", "5/6", "7/8", "8/9", "3/5", "4/5", "9/10").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { fec = option; fecMenu = false })
                    }
                }
                Text(
                    "These fields identify the target transponder. The standard Enigma2 Web Interface reports signal for the receiver's currently tuned service; it does not provide a portable API to tune arbitrary transponders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Live tuner readings", fontWeight = FontWeight.Bold)
                Button(
                    enabled = !busy && receiverHost.isNotBlank() && webPort.toIntOrNull() in 1..65535,
                    onClick = {
                        busy = true
                        status = "Reading current tuner…"
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { fetchTunerReading(receiverHost, webPort.toInt(), username, password) }
                            reading = result.first
                            status = result.second
                            busy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Reading…" else "Check signal & AGC") }
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                reading?.let { values ->
                    SignalValue("SNR", values.snrPercent?.let { "$it%" } ?: "Unavailable", values.snrPercent)
                    SignalValue("AGC", values.agcPercent?.let { "$it%" } ?: "Unavailable", values.agcPercent)
                    SignalValue("SNR (dB)", values.snrDb ?: "Unavailable", null)
                    SignalValue("BER", values.ber ?: "Unavailable", null)
                }
            }
        }
    }
}

@Composable
private fun SignalValue(label: String, value: String, progress: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.SemiBold)
        }
        if (progress != null) LinearProgressIndicator(progress = { progress.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth())
    }
}

private fun fetchTunerReading(host: String, port: Int, username: String, password: String): Pair<TunerReading?, String> {
    val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
    if (cleanHost.isBlank()) return null to "Configure a receiver IP address"
    val connection = (URL("http://$cleanHost:$port/web/getcurrent").openConnection() as HttpURLConnection).apply {
        connectTimeout = 7000
        readTimeout = 10000
        if (username.isNotBlank()) {
            val token = android.util.Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
            setRequestProperty("Authorization", "Basic $token")
        }
    }
    return try {
        val code = connection.responseCode
        if (code !in 200..299) throw java.io.IOException("Receiver returned HTTP $code")
        val xml = connection.inputStream.bufferedReader().use { it.readText() }
        val snrRaw = xmlTag(xml, "e2snr")
        val snrDb = xmlTag(xml, "e2snrdb")
        val agcRaw = xmlTag(xml, "e2agc")
        val ber = xmlTag(xml, "e2ber")
        val result = TunerReading(
            snrPercent = snrRaw?.toIntOrNull()?.let { it.coerceIn(0, 100) },
            snrDb = snrDb?.takeIf { it.isNotBlank() && it != "0" },
            agcPercent = agcRaw?.toIntOrNull()?.let { raw -> if (raw in 0..100) raw else (raw * 100L / 65535L).toInt().coerceIn(0, 100) },
            ber = ber?.takeIf { it.isNotBlank() }
        )
        if (result.snrPercent == null && result.snrDb == null && result.agcPercent == null && result.ber == null) {
            null to "Connected, but this receiver did not return tuner readings. Check WebInterface support and that a tuner service is active."
        } else {
            result to "Live readings for the receiver's currently tuned service. Target selected: $satelliteDescription"
        }
    } catch (e: Exception) {
        null to "Could not read tuner: ${e.message ?: "receiver unavailable"}"
    } finally {
        connection.disconnect()
    }
}

private const val satelliteDescription = "selected satellite/transponder (reference only)"

private fun xmlTag(xml: String, tag: String): String? =
    Regex("(?is)<$tag(?:\\s[^>]*)?>(.*?)</$tag>").find(xml)?.groupValues?.get(1)?.trim()?.takeIf(String::isNotEmpty)
