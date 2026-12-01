package com.dcc.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ListenScreen(
    receiverIp: String,
    url: String,
    onUrlChange: (String) -> Unit,
    activeUrl: String,
    playing: Boolean,
    error: String?,
    onErrorDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggle: () -> Unit,
    onStop: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Listen mode", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Listen to radio and audio services from your Enigma2 receiver.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(if (activeUrl.isBlank()) "Ready to listen" else if (playing) "Listening live" else "Audio paused", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(activeUrl.ifBlank { "Choose an audio service URL below" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Audio source", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = url, onValueChange = onUrlChange, modifier = Modifier.fillMaxWidth(), label = { Text("Full HTTP(S) stream URL") }, placeholder = { Text(if (receiverIp.isBlank()) "http://receiver:8001/<service-reference>" else "http://$receiverIp:8001/<service-reference>") }, singleLine = true)
                Text("Use a service stream address supplied by your receiver. A generic /audio path is not supported on all Enigma2 images.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onPlay, enabled = url.isNotBlank(), modifier = Modifier.weight(1f)) { Text("Start") }
                    OutlinedButton(onClick = onToggle, enabled = activeUrl.isNotBlank(), modifier = Modifier.weight(1f)) { Text(if (playing) "Pause" else "Resume") }
                }
                OutlinedButton(onClick = onStop, enabled = activeUrl.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Stop playback") }
            }
        }
        error?.let {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(it, color = MaterialTheme.colorScheme.onErrorContainer)
                    OutlinedButton(onClick = onErrorDismiss) { Text("Dismiss") }
                }
            }
        }
    }
}
