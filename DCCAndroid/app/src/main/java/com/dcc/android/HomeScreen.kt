package com.dcc.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(receiverIp: String, onOpenSettings: () -> Unit, onOpenDevices: () -> Unit, onOpenStream: () -> Unit, onOpenTools: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF14233B)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("DREAMBOX CONTROL CENTER", color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(if (receiverIp.isBlank()) "Welcome home" else "Your receiver, at a glance", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text(if (receiverIp.isBlank()) "Connect your receiver to get started." else "Connected receiver · $receiverIp", color = Color.White.copy(alpha = .78f))
                Button(onClick = if (receiverIp.isBlank()) onOpenSettings else onOpenStream) { Text(if (receiverIp.isBlank()) "Set up receiver" else "Open Live TV") }
            }
        }
        Text("Explore DCC", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            HomeAction("Live TV", "Stream your service", Icons.Default.LiveTv, onOpenStream, Modifier.weight(1f))
            HomeAction("Devices", "Find receiver", Icons.Default.Settings, onOpenDevices, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            HomeAction("Tools & remote", "Control receiver", Icons.Default.Build, onOpenTools, Modifier.weight(1f))
            HomeAction("Settings", "Connection and theme", Icons.Default.Settings, onOpenSettings, Modifier.weight(1f))
        }
        Text("For radio streams, open Listen from the navigation bar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HomeAction(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit, modifier: Modifier) {
    Card(onClick = action, modifier = modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
