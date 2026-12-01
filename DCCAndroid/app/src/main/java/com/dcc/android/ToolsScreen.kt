package com.dcc.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ToolsScreen(language: AppLanguage, receiverIp: String, username: String, password: String) {
    var showSignalMeter by remember { mutableStateOf(false) }
    if (showSignalMeter) {
        SignalMeterScreen(receiverIp, username, password, onBack = { showSignalMeter = false })
        return
    }

    var status by remember(receiverIp) { mutableStateOf(if (receiverIp.isBlank()) "Add receiver address in Settings" else "Ready · $receiverIp") }
    var busy by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }
    var confirmPower by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun sendKey(key: Int, label: String) {
        if (busy) return
        scope.launch {
            busy = true
            status = "Sending $label…"
            try {
                status = withContext(Dispatchers.IO) { EnigmaRemote.sendKey(receiverIp, username, password, key) }
            } catch (e: Exception) {
                status = e.message ?: "Could not reach receiver"
            } finally { busy = false }
        }
    }
    fun sendText() {
        val value = textInput.trim()
        if (value.isBlank() || busy) return
        scope.launch {
            busy = true
            status = "Sending text…"
            try {
                status = withContext(Dispatchers.IO) { EnigmaRemote.sendText(receiverIp, username, password, value) }
                textInput = ""
            } catch (e: Exception) { status = e.message ?: "Could not send text" }
            finally { busy = false }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Receiver tools", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("A redesigned remote and quick access to receiver actions.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Signal meter", fontWeight = FontWeight.Bold)
                Text("Satellite and transponder details with live tuner SNR, AGC, and BER readings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { showSignalMeter = true }, enabled = receiverIp.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Open signal meter") }
            }
        }
        Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("DREAMBOX REMOTE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                RemoteKeyRow(enabled = !busy && receiverIp.isNotBlank(), onKey = ::sendKey, items = listOf(139 to "Menu"))
                RemoteKeyRow(enabled = !busy && receiverIp.isNotBlank(), onKey = ::sendKey, items = listOf(103 to "Up"))
                RemoteKeyRow(enabled = !busy && receiverIp.isNotBlank(), onKey = ::sendKey, items = listOf(105 to "Left", 352 to "OK", 106 to "Right"))
                RemoteKeyRow(enabled = !busy && receiverIp.isNotBlank(), onKey = ::sendKey, items = listOf(108 to "Down"))
                RemoteKeyRow(enabled = !busy && receiverIp.isNotBlank(), onKey = ::sendKey, items = listOf(174 to "Exit", 102 to "Home", 116 to "Power"))
                RemoteKeyRow(enabled = !busy && receiverIp.isNotBlank(), onKey = ::sendKey, items = listOf(115 to "Vol +", 114 to "Vol −", 113 to "Mute"))
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Type on receiver", fontWeight = FontWeight.Bold)
                androidx.compose.material3.OutlinedTextField(value = textInput, onValueChange = { textInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Text input") }, singleLine = true)
                Button(onClick = ::sendText, enabled = !busy && receiverIp.isNotBlank() && textInput.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Send text") }
                Text("Uses the receiver's enabled Enigma2 Web Remote API over your local network.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        TelnetCommandCard(receiverIp, username, password)
        ReceiverMaintenanceCards(receiverIp, username, password)

        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Maintenance", fontWeight = FontWeight.Bold)
                Text("Power actions can interrupt recordings and streaming.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { confirmPower = true }, enabled = !busy && receiverIp.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Restart receiver…") }
            }
        }
        if (confirmPower) AlertDialog(onDismissRequest = { confirmPower = false }, title = { Text("Restart receiver?") }, text = { Text("This interrupts current playback and recordings. Continue?") }, confirmButton = { TextButton(onClick = { confirmPower = false; scope.launch { busy = true; status = withContext(Dispatchers.IO) { EnigmaRemote.restart(receiverIp, username, password) }; busy = false } }) { Text("Restart") } }, dismissButton = { TextButton(onClick = { confirmPower = false }) { Text("Cancel") } })
        Text("Remote control requires the receiver Web Interface to be enabled and reachable. HTTP credentials are sent only to the configured receiver.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RemoteKeyRow(enabled: Boolean, onKey: (Int, String) -> Unit, items: List<Pair<Int, String>>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { (key, label) ->
            val icon = when (key) {
                103 -> Icons.Default.ArrowUpward
                108 -> Icons.Default.ArrowDownward
                105 -> Icons.Default.ArrowBack
                106 -> Icons.Default.ArrowForward
                352 -> Icons.Default.Check
                139 -> Icons.Default.Menu
                102 -> Icons.Default.Home
                116 -> Icons.Default.PowerSettingsNew
                115 -> Icons.Default.VolumeUp
                114 -> Icons.Default.VolumeDown
                174 -> Icons.Default.ExitToApp
                else -> Icons.Default.SettingsInputAntenna
            }
            IconButton(onClick = { onKey(key, label) }, enabled = enabled, modifier = Modifier.weight(1f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, contentDescription = label); Text(label, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

private object EnigmaRemote {
    fun sendKey(host: String, username: String, password: String, key: Int): String {
        require(host.isNotBlank()) { "Configure a receiver IP in Settings" }
        request(host, username, password, "/web/remotecontrol?command=$key")
        return "Remote key sent"
    }

    fun sendText(host: String, username: String, password: String, text: String): String {
        require(host.isNotBlank()) { "Configure a receiver IP in Settings" }
        val encoded = java.net.URLEncoder.encode(text, Charsets.UTF_8.name())
        request(host, username, password, "/web/remotecontrol?command=ထ$encoded")
        return "Text sent to receiver"
    }

    fun restart(host: String, username: String, password: String): String {
        require(host.isNotBlank()) { "Configure a receiver IP in Settings" }
        request(host, username, password, "/web/powerstate?newstate=2")
        return "Restart requested"
    }

    private fun request(host: String, username: String, password: String, path: String) {
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        val url = java.net.URL("http://$cleanHost:80$path")
        val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 5000; readTimeout = 7000; requestMethod = "GET"
            if (username.isNotBlank()) {
                val token = android.util.Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                setRequestProperty("Authorization", "Basic $token")
            }
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw java.io.IOException("Receiver returned HTTP $code")
            connection.inputStream.use { input -> while (input.read() != -1) Unit }
        } finally { connection.disconnect() }
    }
}
