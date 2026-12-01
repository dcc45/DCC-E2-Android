package com.dcc.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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

@Composable
fun DevicesScreen(receiverIp: String) {
    var status by remember { mutableStateOf("Ready to check receiver") }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Devices", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Receiver address saved in Settings: ${receiverIp.ifBlank { "not configured" }}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.LiveTv, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Dreambox receiver", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(enabled = receiverIp.isNotBlank() && !checking, onClick = {
                    checking = true; status = "Checking local connection…"
                    scope.launch {
                        status = withContext(Dispatchers.IO) { receiverIp.trim().let { host ->
                            try {
                                val connection = URL("http://$host:80/web/about").openConnection() as HttpURLConnection
                                connection.connectTimeout = 3500; connection.readTimeout = 3500
                                try { "Receiver responded with HTTP ${connection.responseCode}" } finally { connection.disconnect() }
                            } catch (e: Exception) { "Could not reach receiver: ${e.message ?: "check address and Wi-Fi"}" }
                        } }
                        checking = false
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (checking) "Checking…" else "Check receiver") }
            }
        }
    }
}

@Composable
fun PvrScreen(receiverIp: String, username: String, password: String) {
    var result by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf("Load timers or recordings from your receiver") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("PVR & recordings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(enabled = receiverIp.isNotBlank() && !busy, onClick = { loadPvr(receiverIp, username, password, "/web/timerlist", "e2name", { result = it }, { status = it }, { busy = it }, scope) }, modifier = Modifier.weight(1f)) { Text("Timers") }
                    Button(enabled = receiverIp.isNotBlank() && !busy, onClick = { loadPvr(receiverIp, username, password, "/web/movielist", "e2title", { result = it }, { status = it }, { busy = it }, scope) }, modifier = Modifier.weight(1f)) { Text("Recordings") }
                }
                Text(if (busy) "Loading…" else status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                result.take(100).forEach { Text(it, color = MaterialTheme.colorScheme.onSurface) }
            }
        }
    }
}

private fun loadPvr(host: String, username: String, password: String, path: String, tag: String, onItems: (List<String>) -> Unit, onStatus: (String) -> Unit, onBusy: (Boolean) -> Unit, scope: kotlinx.coroutines.CoroutineScope) {
    onBusy(true)
    scope.launch {
        try {
            val items = withContext(Dispatchers.IO) {
                val connection = URL("http://${host.trim()}:80$path").openConnection() as HttpURLConnection
                connection.connectTimeout = 5000; connection.readTimeout = 8000
                if (username.isNotBlank()) {
                    val token = android.util.Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                    connection.setRequestProperty("Authorization", "Basic $token")
                }
                try {
                    if (connection.responseCode !in 200..299) throw java.io.IOException("Receiver returned HTTP ${connection.responseCode}")
                    val xml = connection.inputStream.bufferedReader().use { it.readText() }
                    Regex("<$tag(?:\\s[^>]*)?>(.*?)</$tag>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).findAll(xml).map { it.groupValues[1].replace(Regex("<[^>]+>"), "").trim() }.filter(String::isNotBlank).toList()
                } finally { connection.disconnect() }
            }
            onItems(items); onStatus("Loaded ${items.size} items")
        } catch (e: Exception) { onStatus(e.message ?: "Unable to load receiver list") }
        finally { onBusy(false) }
    }
}
