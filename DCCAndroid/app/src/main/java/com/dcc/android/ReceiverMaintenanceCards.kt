package com.dcc.android

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTPClient
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReceiverMaintenanceCards(receiverIp: String, username: String, password: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var ftpPort by remember { mutableStateOf("21") }
    var ftpStatus by remember { mutableStateOf("FTP not tested") }
    var ftpBusy by remember { mutableStateOf(false) }
    var signalStatus by remember { mutableStateOf("Signal meter not queried") }
    var signalBusy by remember { mutableStateOf(false) }
    var screenshotStatus by remember { mutableStateOf("No screenshot captured") }
    var screenshotBusy by remember { mutableStateOf(false) }
    var screenshotBitmap by remember { mutableStateOf<Bitmap?>(null) }

    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("FTP connection", fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = ftpPort,
                onValueChange = { ftpPort = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("FTP port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Button(enabled = !ftpBusy && receiverIp.isNotBlank(), onClick = {
                ftpBusy = true
                ftpStatus = "Connecting…"
                scope.launch {
                    ftpStatus = withContext(Dispatchers.IO) { testFtp(receiverIp, ftpPort.toIntOrNull() ?: 21, username, password) }
                    ftpBusy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (ftpBusy) "Testing…" else "Test FTP connection") }
            Text(ftpStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Screenshot", fontWeight = FontWeight.Bold)
            Button(enabled = !screenshotBusy && receiverIp.isNotBlank(), onClick = {
                screenshotBusy = true
                screenshotStatus = "Capturing…"
                scope.launch {
                    val capture = withContext(Dispatchers.IO) { captureScreenshot(context, receiverIp, username, password) }
                    screenshotStatus = capture.status
                    screenshotBitmap = capture.bitmap
                    screenshotBusy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (screenshotBusy) "Capturing…" else "Capture receiver screen") }
            Text(screenshotStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            screenshotBitmap?.let { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Captured receiver screen",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }

    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Signal meter", fontWeight = FontWeight.Bold)
            OutlinedButton(enabled = !signalBusy && receiverIp.isNotBlank(), onClick = {
                signalBusy = true
                signalStatus = "Reading tuner…"
                scope.launch {
                    signalStatus = withContext(Dispatchers.IO) { readSignal(receiverIp, username, password) }
                    signalBusy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (signalBusy) "Reading…" else "Read signal") }
            Text(signalStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    // This card is included in ToolsScreen through ReceiverMaintenanceCards.
    FtpFileManagerCard(receiverIp, username, password)
}

private fun cleanHost(host: String): String = host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')

private fun testFtp(host: String, port: Int, username: String, password: String): String {
    if (host.isBlank()) return "Configure a receiver in Settings"
    val ftp = FTPClient()
    return try {
        ftp.connectTimeout = 5000
        ftp.soTimeout = 7000
        ftp.connect(cleanHost(host), port)
        if (!ftp.login(if (username.isBlank()) "root" else username, password)) {
            "FTP login failed"
        } else {
            ftp.enterLocalPassiveMode()
            val names = ftp.listNames("/tmp")?.filterNotNull()?.take(20).orEmpty()
            "FTP connected · ${names.size} item(s) in /tmp" + if (names.isEmpty()) "" else "\n" + names.joinToString("\n")
        }
    } catch (e: Exception) {
        "FTP failed: ${e.message ?: "cannot connect"}"
    } finally {
        try { ftp.logout() } catch (_: Exception) {}
        try { ftp.disconnect() } catch (_: Exception) {}
    }
}

private data class ScreenshotCapture(val status: String, val bitmap: Bitmap?)

private fun captureScreenshot(context: android.content.Context, host: String, username: String, password: String): ScreenshotCapture {
    if (host.isBlank()) return ScreenshotCapture("Configure a receiver in Settings", null)
    val url = URL("http://${cleanHost(host)}:80/grab?format=jpg")
    val connection = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 10000
        readTimeout = 15000
        if (username.isNotBlank()) {
            val token = android.util.Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
            setRequestProperty("Authorization", "Basic $token")
        }
    }
    return try {
        val code = connection.responseCode
        if (code !in 200..299) throw java.io.IOException("Receiver returned HTTP $code")
        val bytes = connection.inputStream.use { it.readBytes() }
        if (bytes.isEmpty()) throw java.io.IOException("Receiver returned an empty screenshot")
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw java.io.IOException("Receiver response is not a supported image")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "dreambox_$stamp.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/DCC")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw java.io.IOException("Could not create image file")
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw java.io.IOException("Could not write image file")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        }
        ScreenshotCapture("Saved to Pictures/DCC/dreambox_$stamp.jpg", bitmap)
    } catch (e: Exception) {
        ScreenshotCapture("Screenshot failed: ${e.message ?: "cannot capture screen"}", null)
    } finally {
        connection.disconnect()
    }
}

private fun readSignal(host: String, username: String, password: String): String {
    if (host.isBlank()) return "Configure a receiver in Settings"
    val connection = (URL("http://${cleanHost(host)}:80/web/signal").openConnection() as HttpURLConnection).apply {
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
        val snr = Regex("(?i)<snr[^>]*>([^<]+)</snr>").find(xml)?.groupValues?.get(1)
        val agc = Regex("(?i)<agc[^>]*>([^<]+)</agc>").find(xml)?.groupValues?.get(1)
        val ber = Regex("(?i)<ber[^>]*>([^<]+)</ber>").find(xml)?.groupValues?.get(1)
        if (snr == null && agc == null && ber == null) {
            if (xml.isBlank()) "Signal API returned no data" else "Signal response received; tuner values unavailable"
        } else {
            listOfNotNull(snr?.let { "SNR: $it" }, agc?.let { "AGC: $it" }, ber?.let { "BER: $it" }).joinToString(" · ")
        }
    } catch (e: Exception) {
        "Signal failed: ${e.message ?: "cannot read tuner"}"
    } finally {
        connection.disconnect()
    }
}
