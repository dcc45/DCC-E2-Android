package com.dcc.android

import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private val RemoteNavy = Color(0xFF102A43)
private val RemoteBlue = Color(0xFF246BFD)
private val RemoteMuted = Color(0xFF68788B)
private val RemoteBorder = Color(0xFFE5EBF2)
private val RemoteRed = Color(0xFF9C2F26)

private data class RemoteBouquet(val reference: String, val name: String)
private data class RemoteService(val reference: String, val name: String)

@Composable
fun RemoteBouquetSoftCamCard(receiverIp: String, username: String, password: String) {
    var webPort by remember { mutableStateOf("80") }
    var status by remember { mutableStateOf("Not checked") }
    var busy by remember { mutableStateOf(false) }
    var bouquets by remember { mutableStateOf<List<RemoteBouquet>>(emptyList()) }
    var selectedBouquet by remember { mutableStateOf<RemoteBouquet?>(null) }
    var services by remember { mutableStateOf<List<RemoteService>>(emptyList()) }
    var softCamStatus by remember { mutableStateOf("SoftCam status unknown") }
    var confirmPower by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            status = "Working…"
            try { action() } catch (e: Exception) { status = e.message ?: "Operation failed" }
            finally { busy = false }
        }
    }
    fun sendRemote(command: Int, label: String) = runAction {
        status = withContext(Dispatchers.IO) {
            RemoteReceiverApi.sendKey(receiverIp, webPort.toIntOrNull() ?: 80, username, password, command)
        }.let { "$label sent to receiver" }
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, RemoteBorder)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("On-screen remote", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("Send standard Enigma2 remote keys over the receiver Web Interface.", color = RemoteMuted, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(139, "Menu") }, modifier = Modifier.weight(1f)) {
                    androidx.compose.material3.Icon(Icons.Default.Menu, contentDescription = null); Text("Menu")
                }
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(174, "Exit") }, modifier = Modifier.weight(1f)) {
                    androidx.compose.material3.Icon(Icons.Default.ArrowBack, contentDescription = null); Text("Exit")
                }
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(103, "Home") }, modifier = Modifier.weight(1f)) {
                    androidx.compose.material3.Icon(Icons.Default.Home, contentDescription = null); Text("Home")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(103, "Up") }, modifier = Modifier.size(72.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.ArrowUpward, contentDescription = "Up")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(105, "Left") }, modifier = Modifier.size(72.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.ArrowBack, contentDescription = "Left")
                }
                Button(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(352, "OK") }, modifier = Modifier.padding(horizontal = 10.dp).size(72.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.Check, contentDescription = "OK")
                }
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(106, "Right") }, modifier = Modifier.size(72.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.ArrowForward, contentDescription = "Right")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(108, "Down") }, modifier = Modifier.size(72.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.ArrowDownward, contentDescription = "Down")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(115, "Volume up") }, modifier = Modifier.weight(1f)) {
                    androidx.compose.material3.Icon(Icons.Default.VolumeUp, null); Text("Vol +")
                }
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(114, "Volume down") }, modifier = Modifier.weight(1f)) {
                    androidx.compose.material3.Icon(Icons.Default.VolumeDown, null); Text("Vol −")
                }
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { sendRemote(113, "Mute") }, modifier = Modifier.weight(1f)) {
                    androidx.compose.material3.Icon(Icons.Default.VolumeMute, null); Text("Mute")
                }
            }
            OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = { confirmPower = true }, modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.Icon(Icons.Default.PowerSettingsNew, contentDescription = null); Text("Power / standby")
            }
            Text(status, color = if (status.contains("sent")) RemoteBlue else RemoteMuted, style = MaterialTheme.typography.bodySmall)
        }
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, RemoteBorder)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Remote bouquets & SoftCam", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Text("Browse TV bouquets and check or restart supported SoftCam services.", color = RemoteMuted, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = webPort, onValueChange = { webPort = it.filter(Char::isDigit).take(5) }, modifier = Modifier.fillMaxWidth(), label = { Text("Web / SoftCam API port") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(enabled = !busy && receiverIp.isNotBlank(), onClick = {
                    runAction {
                        val port = webPort.toIntOrNull() ?: 80
                        val result = withContext(Dispatchers.IO) { RemoteReceiverApi.getBouquets(receiverIp, port, username, password) }
                        bouquets = result; selectedBouquet = result.firstOrNull()
                        services = selectedBouquet?.let { withContext(Dispatchers.IO) { RemoteReceiverApi.getServices(receiverIp, port, username, password, it.reference) } } ?: emptyList()
                        status = "Loaded ${result.size} bouquets"
                    }
                }, modifier = Modifier.weight(1f)) { Text("Load bouquets") }
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = {
                    runAction {
                        softCamStatus = withContext(Dispatchers.IO) { RemoteReceiverApi.checkSoftCam(receiverIp, webPort.toIntOrNull() ?: 80, username, password) }
                        status = "SoftCam checked"
                    }
                }, modifier = Modifier.weight(1f)) { Text("Check SoftCam") }
            }
            Text(status, color = RemoteMuted, style = MaterialTheme.typography.bodySmall)
            bouquets.forEach { bouquet ->
                OutlinedButton(enabled = !busy, onClick = {
                    runAction {
                        selectedBouquet = bouquet
                        services = withContext(Dispatchers.IO) { RemoteReceiverApi.getServices(receiverIp, webPort.toIntOrNull() ?: 80, username, password, bouquet.reference) }
                        status = "Loaded ${services.size} services"
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(bouquet.name) }
            }
            selectedBouquet?.let { bouquet ->
                HorizontalDivider(color = RemoteBorder)
                Text("${bouquet.name} · ${services.size} services", color = RemoteNavy, fontWeight = FontWeight.SemiBold)
                services.take(100).forEach { Text(it.name, color = RemoteNavy, modifier = Modifier.fillMaxWidth()) }
            }
            HorizontalDivider(color = RemoteBorder)
            Text(softCamStatus, color = if (softCamStatus.startsWith("Available")) RemoteBlue else RemoteMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = {
                    runAction { softCamStatus = withContext(Dispatchers.IO) { RemoteReceiverApi.restartSoftCam(receiverIp, webPort.toIntOrNull() ?: 80, username, password) }; status = "SoftCam restart request sent" }
                }, modifier = Modifier.weight(1f)) { Text("Restart") }
                OutlinedButton(enabled = !busy && receiverIp.isNotBlank(), onClick = {
                    runAction { softCamStatus = withContext(Dispatchers.IO) { RemoteReceiverApi.reloadSoftCam(receiverIp, webPort.toIntOrNull() ?: 80, username, password) }; status = "SoftCam reload request sent" }
                }, modifier = Modifier.weight(1f)) { Text("Reload") }
            }
            Text("Remote actions require an enabled Web Interface and are intended for your own receiver on a trusted network.", color = RemoteRed, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (confirmPower) AlertDialog(
        onDismissRequest = { confirmPower = false },
        title = { Text("Send power key?") },
        text = { Text("This sends the power/standby key to the configured receiver.") },
        confirmButton = { TextButton(onClick = { confirmPower = false; sendRemote(116, "Power") }) { Text("Send key") } },
        dismissButton = { TextButton(onClick = { confirmPower = false }) { Text("Cancel") } }
    )
}

private object RemoteReceiverApi {
    private const val MAX_RESPONSE_BYTES = 5 * 1024 * 1024

    fun sendKey(host: String, port: Int, username: String, password: String, command: Int): String {
        require(command in setOf(103, 105, 106, 108, 113, 114, 115, 116, 139, 174, 352)) { "Unsupported remote key" }
        request(host, port, username, password, "/web/remotecontrol?command=$command")
        return "OK"
    }
    fun getBouquets(host: String, port: Int, username: String, password: String): List<RemoteBouquet> {
        val xml = request(host, port, username, password, "/web/getbouquets?stype=tv")
        val references = Regex("<e2servicereference(?:\\s[^>]*)?>(.*?)</e2servicereference>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { it.groupValues[1].trim() }.toList()
        val names = Regex("<e2servicename(?:\\s[^>]*)?>(.*?)</e2servicename>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { decodeXml(it.groupValues[1]) }.toList()
        return references.indices.mapNotNull { i -> RemoteBouquet(references[i], names.getOrNull(i)?.trim()?.takeIf(String::isNotBlank) ?: "Bouquet ${i + 1}") }.distinctBy { it.reference }
    }
    fun getServices(host: String, port: Int, username: String, password: String, reference: String): List<RemoteService> {
        val encoded = java.net.URLEncoder.encode(reference, Charsets.UTF_8.name())
        val xml = request(host, port, username, password, "/web/getservices?sRef=$encoded")
        val refs = Regex("<e2servicereference(?:\\s[^>]*)?>(.*?)</e2servicereference>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { it.groupValues[1].trim() }.toList()
        val names = Regex("<e2servicename(?:\\s[^>]*)?>(.*?)</e2servicename>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { decodeXml(it.groupValues[1]) }.toList()
        return refs.indices.mapNotNull { i -> RemoteService(refs[i], names.getOrNull(i)?.let(::decodeXml)?.trim()?.takeIf(String::isNotBlank) ?: refs[i]) }.distinctBy { it.reference }
    }
    fun checkSoftCam(host: String, port: Int, username: String, password: String): String {
        for (endpoint in listOf("/api/softcam/status", "/web/softcamstatus", "/api/status")) {
            val result = runCatching { request(host, port, username, password, endpoint) }.getOrNull()
            if (result != null) return "Available: ${stripTags(result).trim().take(500)}"
        }
        return "SoftCam status is not exposed by this receiver API"
    }
    fun restartSoftCam(host: String, port: Int, username: String, password: String): String = softCamAction(host, port, username, password, listOf("/api/softcam/restart", "/web/softcamrestart"), "restart")
    fun reloadSoftCam(host: String, port: Int, username: String, password: String): String = softCamAction(host, port, username, password, listOf("/api/softcam/reload", "/web/softcamreload"), "reload")
    private fun softCamAction(host: String, port: Int, username: String, password: String, endpoints: List<String>, action: String): String {
        for (endpoint in endpoints) if (runCatching { request(host, port, username, password, endpoint) }.isSuccess) return "Available: SoftCam $action accepted"
        return "SoftCam $action API is not exposed by this receiver"
    }
    private fun request(host: String, port: Int, username: String, password: String, path: String): String {
        require(host.isNotBlank() && port in 1..65535) { "Configure a valid receiver and Web Interface port" }
        val connection = (URL("http://${host.trim()}:$port$path").openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000; readTimeout = 8000; requestMethod = "GET"
            setRequestProperty("Accept", "application/xml, application/json, text/plain, */*")
            if (username.isNotBlank()) setRequestProperty("Authorization", "Basic " + Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw java.io.IOException("Receiver returned HTTP $code")
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192); var total = 0
                while (true) { val count = input.read(buffer); if (count < 0) break; total += count; if (total > MAX_RESPONSE_BYTES) throw java.io.IOException("Receiver response is too large"); output.write(buffer, 0, count) }
            }
            return output.toString(Charsets.UTF_8.name())
        } finally { connection.disconnect() }
    }
    private fun decodeXml(value: String): String = value.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
    private fun stripTags(value: String): String = value.replace(Regex("<[^>]+>"), " ")
}
