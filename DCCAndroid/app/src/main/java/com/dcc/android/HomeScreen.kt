package com.dcc.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.BorderStroke as MaterialBorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val HomeNavy = Color(0xFF102A43)
private val HomeBlue = Color(0xFF3B82F6)
private val HomeMuted = Color(0xFF68788B)
private val HomeBorder = Color(0xFFE5EBF2)

@Composable
fun HomeScreen(
    receiverIp: String,
    onOpenSettings: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenStream: () -> Unit,
    onOpenTools: () -> Unit
) {
    val configured = receiverIp.isNotBlank()
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("DCC CONTROL CENTER", style = MaterialTheme.typography.labelMedium, color = HomeBlue, fontWeight = FontWeight.Bold)
            Text("Your receiver,\nat a glance.", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold)
            Text("The smarter way to manage your Dreambox.", color = HomeMuted)
        }
        Card(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF10243A))
        ) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Devices, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("YOUR RECEIVER", color = Color.White.copy(alpha = .68f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(if (configured) "Ready to connect" else "Let’s get connected", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (configured) Color(0xFF34D399) else Color(0xFFFBBF24)))
                }
                Text(
                    if (configured) "Dreambox  ·  $receiverIp" else "Add your receiver details to unlock streaming and remote controls.",
                    color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium
                )
                if (!configured) Button(onClick = onOpenSettings, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Set up receiver")
                } else OutlinedButton(onClick = onOpenDevices, shape = RoundedCornerShape(14.dp)) { Text("View device details") }
            }
        }
        Text("QUICK ACCESS", style = MaterialTheme.typography.labelLarge, color = HomeMuted, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionCard("Live TV", "Watch your stream", { Icon(Icons.Default.LiveTv, null, tint = HomeBlue) }, Modifier.weight(1f), onOpenStream)
            QuickActionCard("Remote", "Control your box", { Icon(Icons.Default.Devices, null, tint = HomeBlue) }, Modifier.weight(1f), onOpenTools)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionCard("Listen", "Audio without video", { Icon(Icons.Default.Headphones, null, tint = HomeBlue) }, Modifier.weight(1f), onOpenStream)
            QuickActionCard("Tools", "Manage & diagnose", { Icon(Icons.Default.Terminal, null, tint = HomeBlue) }, Modifier.weight(1f), onOpenTools)
        }
        Card(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, HomeBorder)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Everything in one place", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Text("Stream live TV, browse recordings, use the on-screen remote, and manage receiver settings from a clean, modern dashboard.", color = HomeMuted, style = MaterialTheme.typography.bodyMedium)
                if (configured) OutlinedButton(onClick = onOpenSettings) { Text("Receiver settings") }
            }
        }
    }
}

@Composable
private fun QuickActionCard(title: String, description: String, icon: @Composable () -> Unit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HomeBorder)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEAF1FF)), contentAlignment = Alignment.Center) { icon() }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Text(description, color = HomeMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
