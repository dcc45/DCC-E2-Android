package com.dcc.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer

private val ListenNavy = Color(0xFF10243A)
private val ListenMuted = Color(0xFF68788B)
private val ListenBorder = Color(0xFFE5EBF2)

@Composable
fun ListenScreen(
    player: ExoPlayer,
    listenUrl: String,
    urlInput: String,
    playing: Boolean,
    error: String?,
    onUrlChange: (String) -> Unit,
    onPlay: () -> Unit,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onErrorDismiss: () -> Unit
) {
    var protocol by remember { mutableStateOf(if (urlInput.startsWith("https://", true)) "HTTPS" else "HTTP") }
    var address by remember { mutableStateOf(urlInput.removePrefix("http://").removePrefix("https://")) }

    fun updateAddress(value: String, scheme: String = protocol) {
        address = value.removePrefix("http://").removePrefix("https://").trim()
        protocol = scheme
        onUrlChange(if (address.isBlank()) "" else "${scheme.lowercase()}://$address")
    }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("AUDIO PLAYER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text("Listen mode", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold)
            Text("Listen to radio and receiver audio streams.", color = ListenMuted)
        }
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = ListenNavy)) {
            Column(Modifier.fillMaxWidth().height(210.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                Box(Modifier.size(78.dp).clip(CircleShape).background(Color.White.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Headphones, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
                Text(if (playing) "On air" else if (listenUrl.isNotBlank()) "Ready when you are" else "Tune in", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(if (listenUrl.isBlank()) "Enter a full audio service URL below" else listenUrl, color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onToggle, modifier = Modifier.weight(1f), enabled = listenUrl.isNotBlank()) {
                Icon(Icons.Default.PlayArrow, contentDescription = null); Text(if (playing) "Pause" else "Play")
            }
            OutlinedButton(onClick = onStop, modifier = Modifier.weight(1f), enabled = listenUrl.isNotBlank()) {
                Icon(Icons.Default.Stop, contentDescription = null); Text("Stop")
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, ListenBorder)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Text("Audio service URL", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Use the complete receiver service URL, including the service reference. A bare host, port, or /audio path often is not a valid Enigma2 stream.", color = ListenMuted, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(selected = protocol == "HTTP", onClick = { updateAddress(address, "HTTP") }, label = { Text("HTTP") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = protocol == "HTTPS", onClick = { updateAddress(address, "HTTPS") }, label = { Text("HTTPS") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = address, onValueChange = { updateAddress(it) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Host:port/service-reference") },
                    placeholder = { Text("192.168.1.104:8001/1:0:1:...") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    shape = RoundedCornerShape(14.dp)
                )
                Button(onClick = onPlay, modifier = Modifier.fillMaxWidth().height(52.dp), enabled = urlInput.isNotBlank(), shape = RoundedCornerShape(15.dp)) {
                    Text(if (listenUrl.isBlank()) "Start listening" else "Play this audio stream")
                }
            }
        }
        error?.let {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1F0)), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, color = Color(0xFF9C2F26), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onErrorDismiss) { Text("Dismiss") }
                }
            }
        }
    }
}
