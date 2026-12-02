package com.dcc.android

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

/** Receiver connection profile, styled after the Box Profile reference. */
@Composable
fun BoxProfileCard(
    initialName: String = "Box 1",
    onSaved: (BoxProfile) -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dcc_receiver", Context.MODE_PRIVATE) }
    var name by remember { mutableStateOf(prefs.getString("profile_name", initialName) ?: initialName) }
    var host by remember { mutableStateOf(prefs.getString("ip", "") ?: "") }
    var port by remember { mutableStateOf(prefs.getString("profile_port", "80") ?: "80") }
    var username by remember { mutableStateOf(prefs.getString("user", "root") ?: "root") }
    var password by remember { mutableStateOf(prefs.getString("password", "") ?: "") }
    var https by remember { mutableStateOf(prefs.getBoolean("profile_https", false)) }
    var saved by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Box Profile", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it; saved = false }, modifier = Modifier.fillMaxWidth(), label = { Text("Profile name") }, singleLine = true)
                OutlinedTextField(host, { host = it; saved = false }, modifier = Modifier.fillMaxWidth(), label = { Text("IP address or hostname") }, placeholder = { Text("192.168.1.10") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(port, { port = it.filter(Char::isDigit); saved = false }, modifier = Modifier.weight(1f), label = { Text("Port") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(username, { username = it; saved = false }, modifier = Modifier.weight(1f), label = { Text("Username") }, singleLine = true)
                }
                OutlinedTextField(password, { password = it; saved = false }, modifier = Modifier.fillMaxWidth(), label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Use HTTPS", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = https, onCheckedChange = { https = it; saved = false })
                }
                Button(
                    onClick = {
                        val profile = BoxProfile(name.trim().ifBlank { "Box 1" }, host.trim(), port.toIntOrNull()?.coerceIn(1, 65535) ?: 80, username.trim(), password, https)
                        prefs.edit().putString("profile_name", profile.name).putString("ip", profile.host)
                            .putString("profile_port", profile.port.toString()).putString("user", profile.username)
                            .putString("password", profile.password).putBoolean("profile_https", profile.https).apply()
                        onSaved(profile)
                        saved = true
                    }, modifier = Modifier.fillMaxWidth()
                ) { Text(if (saved) "Profile saved" else "Save profile") }
            }
        }
    }
}

data class BoxProfile(
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val password: String,
    val https: Boolean
) {
    val baseUrl: String get() = "${if (https) "https" else "http"}://$host:$port"
}
