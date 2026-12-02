package com.dcc.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout

private val PlaybackInk = androidx.compose.ui.graphics.Color(0xFF14233B)
private val PlaybackMuted = androidx.compose.ui.graphics.Color(0xFF69758C)

@Composable
fun HomeDashboard(receiverIp: String, onVideo: () -> Unit, onAudio: () -> Unit, onTools: () -> Unit, onSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = PlaybackInk), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("YOUR RECEIVER,\nIN YOUR HAND.", color = androidx.compose.ui.graphics.Color.White.copy(.76f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(if (receiverIp.isBlank()) "Connect your Dreambox" else "Dreambox is ready", color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text(if (receiverIp.isBlank()) "Add your receiver address in settings to start." else "Enigma2 Web Interface · $receiverIp:80", color = androidx.compose.ui.graphics.Color.White.copy(.75f))
                Button(onClick = if (receiverIp.isBlank()) onSettings else onVideo) { Text(if (receiverIp.isBlank()) "Set up receiver" else "Watch live TV") }
            }
        }
        Text("Quick access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            HomeTile("Live TV", "Watch your service", Icons.Default.LiveTv, onVideo, Modifier.weight(1f))
            HomeTile("Listen", "Radio and audio", Icons.Default.Headphones, onAudio, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            HomeTile("Remote & tools", "Control receiver", Icons.Default.Build, onTools, Modifier.weight(1f))
            HomeTile("Settings", "One receiver profile", Icons.Default.Settings, onSettings, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HomeTile(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit, modifier: Modifier) {
    Card(onClick = action, modifier = modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = PlaybackMuted)
        }
    }
}

@Composable
fun VideoPage(
    player: ExoPlayer,
    receiverIp: String,
    onReceiverIp: (String) -> Unit,
    port: String,
    onPort: (String) -> Unit,
    url: String,
    onUrl: (String) -> Unit,
    activeUrl: String,
    playing: Boolean,
    error: String?,
    dismissError: () -> Unit,
    play: (String) -> Unit,
    toggle: () -> Unit,
    stop: () -> Unit,
    fullscreen: () -> Unit,
    shortScreen: () -> Unit
) {
    var serviceRef by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Live video", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (activeUrl.isNotBlank()) {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DccPlayerSurface(player, Modifier.fillMaxWidth().aspectRatio(16f / 9f), AspectRatioFrameLayout.RESIZE_MODE_FIT)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = toggle, modifier = Modifier.weight(1f)) { Text(if (playing) "Pause" else "Resume") }
                        OutlinedButton(onClick = stop, modifier = Modifier.weight(1f)) { Text("Stop") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = shortScreen, modifier = Modifier.weight(1f)) { Text("Short screen") }
                        OutlinedButton(onClick = fullscreen, modifier = Modifier.weight(1f)) { Text("Full screen") }
                    }
                }
            }
        }
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Receiver stream source", fontWeight = FontWeight.Bold)
                OutlinedTextField(receiverIp, onReceiverIp, modifier = Modifier.fillMaxWidth(), label = { Text("Receiver IP or hostname") }, placeholder = { Text("192.168.1.10") }, singleLine = true)
                OutlinedTextField(port, onPort, modifier = Modifier.fillMaxWidth(), label = { Text("Enigma2 Web Interface port") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(serviceRef, { serviceRef = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Service reference (optional)") }, placeholder = { Text("1:0:1:...") }, singleLine = true)
                OutlinedButton(onClick = {
                    val ref = serviceRef.trim()
                    onUrl(if (ref.isBlank()) "http://${receiverIp.trim()}:$port/web/streamcurrent.m3u" else "http://${receiverIp.trim()}:$port/web/stream.m3u?ref=" + java.net.URLEncoder.encode(ref, Charsets.UTF_8.name()).replace("+", "%20"))
                }, modifier = Modifier.fillMaxWidth(), enabled = receiverIp.isNotBlank()) { Text("Build Enigma2 stream") }
                OutlinedTextField(url, onUrl, modifier = Modifier.fillMaxWidth(), label = { Text("Full stream URL") }, placeholder = { Text("http://receiver:80/web/streamcurrent.m3u") }, singleLine = true)
                Text("The live service carries its own audio track. Check the receiver service and device media volume if silent.", style = MaterialTheme.typography.bodySmall, color = PlaybackMuted)
                Button(onClick = { play(url) }, modifier = Modifier.fillMaxWidth(), enabled = url.isNotBlank()) { Text("Watch live TV") }
            }
        }
        PlaybackError(error, dismissError)
    }
}

@Composable
fun ListenScreen(receiverIp: String, url: String, onUrl: (String) -> Unit, activeUrl: String, playing: Boolean, error: String?, dismissError: () -> Unit, play: () -> Unit, toggle: () -> Unit, stop: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Listen mode", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = PlaybackInk), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(26.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.Icon(Icons.Default.Headphones, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(44.dp))
                Text(if (activeUrl.isBlank()) "Audio stream ready" else if (playing) "Listening live" else "Audio paused", color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Audio source", fontWeight = FontWeight.Bold)
                OutlinedTextField(url, onUrl, modifier = Modifier.fillMaxWidth(), label = { Text("Enigma2 radio/audio stream URL") }, placeholder = { Text(if (receiverIp.isBlank()) "http://receiver:80/web/streamcurrent.m3u" else "http://$receiverIp:80/web/streamcurrent.m3u") }, singleLine = true)
                Text("Choose a radio/audio service on the receiver, or enter its service-reference stream URL.", style = MaterialTheme.typography.bodySmall, color = PlaybackMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = play, modifier = Modifier.weight(1f), enabled = url.isNotBlank()) { Text("Start listening") }
                    OutlinedButton(onClick = toggle, modifier = Modifier.weight(1f), enabled = activeUrl.isNotBlank()) { Text(if (playing) "Pause" else "Resume") }
                }
                OutlinedButton(onClick = stop, modifier = Modifier.fillMaxWidth(), enabled = activeUrl.isNotBlank()) { Text("Stop") }
            }
        }
        PlaybackError(error, dismissError)
    }
}

@Composable
private fun PlaybackError(message: String?, dismiss: () -> Unit) {
    if (message != null) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
            OutlinedButton(onClick = dismiss) { Text("Dismiss") }
        }
    }
}
