package com.dcc.android

import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPFile
import java.io.IOException
import java.net.URI

private data class RemoteFile(val name: String, val directory: Boolean, val size: Long)

@Composable
fun FtpFileManagerCard(receiverIp: String, username: String, password: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var host by remember(receiverIp) { mutableStateOf(receiverIp) }
    var ftpPort by remember { mutableStateOf("21") }
    var remotePath by remember { mutableStateOf("/") }
    var entries by remember { mutableStateOf<List<RemoteFile>>(emptyList()) }
    var status by remember { mutableStateOf("Connect to browse receiver files") }
    var busy by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }

    fun runFtp(action: suspend () -> String) {
        if (busy) return
        busy = true
        scope.launch {
            status = try { withContext(Dispatchers.IO) { action() } }
            catch (e: Exception) { "FTP error: ${e.message ?: "connection failed"}" }
            finally { busy = false }
        }
    }

    fun refresh(path: String = remotePath) = runFtp {
        val listing = ftpSession(host, ftpPort, username, password) { ftp ->
            val canonical = normalizeRemotePath(path)
            val files = ftp.listFiles(canonical).filter { it.name != "." && it.name != ".." }
                .map { RemoteFile(it.name, it.isDirectory, it.size) }
                .sortedWith(compareByDescending<RemoteFile> { it.directory }.thenBy { it.name.lowercase() })
            canonical to files
        }
        remotePath = listing.first
        entries = listing.second
        "${listing.second.size} item(s) in ${listing.first}"
    }

    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                ?: uri.lastPathSegment?.substringAfterLast('/') ?: "upload.bin"
            runFtp {
                val success = ftpSession(host, ftpPort, username, password) { ftp ->
                    ftp.changeWorkingDirectory(normalizeRemotePath(remotePath))
                    context.contentResolver.openInputStream(uri)?.use { ftp.storeFile(name, it) }
                        ?: throw IOException("Could not read the selected file")
                }
                if (!success) throw IOException("Receiver rejected the upload")
                entries = ftpSession(host, ftpPort, username, password) { ftp ->
                    ftp.listFiles(normalizeRemotePath(remotePath)).filter { it.name != "." && it.name != ".." }
                        .map { RemoteFile(it.name, it.isDirectory, it.size) }
                        .sortedWith(compareByDescending<RemoteFile> { it.directory }.thenBy { it.name.lowercase() })
                }
                "Uploaded $name to $remotePath"
            }
        }
    }

    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("FTP file manager", fontWeight = FontWeight.Bold)
            Text("Browse, download, and upload files on your receiver over FTP.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(host, { host = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Receiver IP or hostname") }, singleLine = true)
            OutlinedTextField(ftpPort, { ftpPort = it.filter(Char::isDigit).take(5) }, modifier = Modifier.fillMaxWidth(), label = { Text("FTP port") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(remotePath, { remotePath = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Remote directory") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(enabled = !busy && host.isNotBlank() && ftpPort.toIntOrNull() in 1..65535, onClick = { refresh() }, modifier = Modifier.weight(1f)) { Text(if (busy) "Working…" else "Browse") }
                OutlinedButton(enabled = !busy, onClick = { uploadPicker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) { Text("Upload file") }
            }
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(entries, key = { "${it.directory}:${it.name}" }) { entry ->
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text((if (entry.directory) "📁 " else "📄 ") + entry.name, fontWeight = FontWeight.Medium)
                            if (!entry.directory) Text(formatFileSize(entry.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (entry.directory) {
                                    OutlinedButton(enabled = !busy, onClick = { refresh(joinRemotePath(remotePath, entry.name)) }) { Text("Open") }
                                } else {
                                    OutlinedButton(enabled = !busy, onClick = {
                                        val sourcePath = joinRemotePath(remotePath, entry.name)
                                        runFtp {
                                            val saved = downloadFtpFile(context, host, ftpPort, username, password, sourcePath, entry.name)
                                            "Downloaded ${entry.name} to Downloads/$saved"
                                        }
                                    }) { Text("Download") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun normalizeRemotePath(path: String): String {
    val segments = path.replace('\\', '/').split('/').filter { it.isNotBlank() && it != "." }
    val normalized = ArrayDeque<String>()
    segments.forEach { segment -> if (segment == "..") { if (normalized.isNotEmpty()) normalized.removeLast() } else normalized.addLast(segment) }
    return "/" + normalized.joinToString("/")
}

private fun joinRemotePath(parent: String, child: String): String =
    normalizeRemotePath("${parent.trimEnd('/')}/$child")

private fun <T> ftpSession(host: String, portText: String, username: String, password: String, block: (FTPClient) -> T): T {
    val cleanHost = host.trim().removePrefix("ftp://").removePrefix("http://").removePrefix("https://").substringBefore('/').substringBefore(':')
    val port = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: throw IOException("Enter a valid FTP port")
    if (cleanHost.isBlank()) throw IOException("Enter the receiver address")
    val ftp = FTPClient()
    try {
        ftp.connectTimeout = 7000
        ftp.defaultTimeout = 10000
        ftp.dataTimeout = java.time.Duration.ofSeconds(15)
        ftp.connect(cleanHost, port)
        if (!ftp.login(username.ifBlank { "root" }, password)) throw IOException("FTP login failed: ${ftp.replyString.trim()}")
        ftp.enterLocalPassiveMode()
        ftp.setFileType(FTP.BINARY_FILE_TYPE)
        return block(ftp)
    } finally {
        try { if (ftp.isConnected) ftp.logout() } catch (_: Exception) {}
        try { if (ftp.isConnected) ftp.disconnect() } catch (_: Exception) {}
    }
}

private fun downloadFtpFile(context: android.content.Context, host: String, port: String, username: String, password: String, remotePath: String, fileName: String): String {
    val safeName = fileName.substringAfterLast('/').ifBlank { "download.bin" }
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
        put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DCC")
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: throw IOException("Could not create a file in Downloads/DCC")
    try {
        val output = context.contentResolver.openOutputStream(uri) ?: throw IOException("Could not open the download file")
        val received = ftpSession(host, port, username, password) { ftp ->
            output.use { stream ->
                val ok = ftp.retrieveFile(remotePath, stream)
                if (!ok) throw IOException("Receiver could not read $remotePath: ${ftp.replyString.trim()}")
            }
            ftp.positiveCompletion
        }
        if (!received) throw IOException("FTP transfer did not complete successfully")
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        return safeName
    } catch (e: Exception) {
        context.contentResolver.delete(uri, null, null)
        throw e
    }
}

private fun formatFileSize(size: Long): String = when {
    size < 1024 -> "$size B"
    size < 1024 * 1024 -> "%.1f KB".format(size / 1024.0)
    else -> "%.1f MB".format(size / (1024.0 * 1024.0))
}
