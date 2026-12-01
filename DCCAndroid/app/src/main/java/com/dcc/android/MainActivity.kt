package com.dcc.android

import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DccInk = Color(0xFF14233B)
private val DccAccent = Color(0xFF5B5CE2)
private val DccSubtle = Color(0xFF69758C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DccTheme { DccApp() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DccApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dcc_receiver", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(0) }
    var receiverIp by remember { mutableStateOf(prefs.getString("ip", "") ?: "") }
    var username by remember { mutableStateOf(prefs.getString("user", "root") ?: "root") }
    var password by remember { mutableStateOf(prefs.getString("password", "") ?: "") }
    var videoPort by remember { mutableStateOf(prefs.getString("video_port", "80") ?: "80") }
    var videoUrl by remember(receiverIp) { mutableStateOf(if (receiverIp.isBlank()) "" else "http://$receiverIp:80/web/streamcurrent.m3u") }
    var audioUrl by remember(receiverIp) { mutableStateOf(if (receiverIp.isBlank()) "" else "http://$receiverIp:80/web/streamcurrent.m3u") }
    var activeKind by remember { mutableStateOf("") }
    var activeUrl by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    val dataSourceFactory = remember(username, password) {
        DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent("DCC-Android/1.2 (Media3)")
            .apply {
                if (username.isNotBlank()) {
                    val token = Base64.encodeToString("$username:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    setDefaultRequestProperties(mapOf("Authorization" to "Basic $token"))
                }
            }
    }
    val player = remember(context, dataSourceFactory) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context).setDataSourceFactory(dataSourceFactory))
            .build()
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayerError(playbackError: PlaybackException) {
                val cause = playbackError.cause?.message ?: playbackError.localizedMessage ?: "Unknown playback error"
                error = "Playback failed (${playbackError.errorCodeName}): $cause. Check the receiver address, Web Interface, and credentials."
                playing = false
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    fun startPlayback(kind: String, raw: String) {
        scope.launch {
            val candidate = try {
                if (receiverIp.isBlank()) throw IllegalArgumentException("Configure the receiver IP address in Settings")
                val entered = raw.trim()
                if (entered.isBlank() || entered == "http://$receiverIp:80/web/streamcurrent.m3u") {
                    withContext(Dispatchers.IO) { EnigmaStream.resolve(receiverIp, 80, username, password) }
                } else entered
            } catch (e: Exception) {
                error = e.message ?: "Could not resolve the Enigma2 stream"
                return@launch
            }
            val uri = runCatching { Uri.parse(candidate) }.getOrNull()
            if (uri == null || (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) || uri.host.isNullOrBlank()) {
                error = "Enter a complete HTTP or HTTPS stream URL"
                return@launch
            }
            error = null
            activeKind = kind
            activeUrl = candidate
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = true
        }
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }
    if (fullscreen) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            PlayerSurface(player, Modifier.fillMaxSize(), AspectRatioFrameLayout.RESIZE_MODE_FIT)
            Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.TopEnd) {
                OutlinedButton(onClick = { fullscreen = false }) { Text("Short screen", color = Color.White) }
            }
        }
    } else {
        val labels = listOf("Home", "Devices", "Video", "Tools", "Settings", "PVR", "Listen")
        val icons = listOf(Icons.Default.Home, Icons.Default.Devices, Icons.Default.LiveTv, Icons.Default.Build, Icons.Default.Settings, Icons.Default.LiveTv, Icons.Default.Headphones)
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Column { Text("DCC", fontWeight = FontWeight.ExtraBold); Text("Dreambox Control Center", style = MaterialTheme.typography.labelSmall, color = DccSubtle) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    labels.forEachIndexed { index, label ->
                        NavigationBarItem(selected = page == index, onClick = { page = index }, icon = { Icon(icons[index], contentDescription = label) }, label = { Text(label, maxLines = 1) })
                    }
                }
            }
        ) { inset ->
            Column(Modifier.fillMaxSize().padding(inset).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (activeUrl.isNotBlank() && page != 2 && page != 6) {
                    Card(colors = CardDefaults.cardColors(containerColor = DccInk), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(if (playing) "●" else "Ⅱ", color = Color.White)
                            Column(Modifier.weight(1f)) { Text("${if (activeKind == "audio") "Listening" else "Live stream"} · ${if (playing) "Playing" else "Paused"}", color = Color.White) }
                            OutlinedButton(onClick = { page = if (activeKind == "audio") 6 else 2 }) { Text("Open") }
                        }
                    }
                }
                when (page) {
                    0 -> HomeDashboard(receiverIp, onVideo = { page = 2 }, onAudio = { page = 6 }, onTools = { page = 3 }, onSettings = { page = 4 })
                    1 -> DevicesScreen(receiverIp)
                    2 -> VideoPage(receiverIp, { receiverIp = it }, videoPort, { videoPort = it; prefs.edit().putString("video_port", it).apply() }, videoUrl, { videoUrl = it }, activeUrl.takeIf { activeKind == "video" } ?: "", playing, error, { error = null }, { startPlayback("video", it) }, { if (playing) player.pause() else player.play() }, { player.stop(); activeUrl = "" }, { fullscreen = true }, { fullscreen = false })
                    3 -> ToolsScreen(AppLanguage.ENGLISH, receiverIp, username, password)
                    4 -> SettingsPage(receiverIp, { receiverIp = it }, username, { username = it }, password, { password = it }, savedMessage, {
                        receiverIp = receiverIp.trim(); username = username.trim()
                        prefs.edit().putString("ip", receiverIp).putString("user", username).putString("password", password).putString("video_port", "80").apply()
                        videoPort = "80"
                        videoUrl = if (receiverIp.isBlank()) "" else "http://$receiverIp:80/web/streamcurrent.m3u"
                        audioUrl = if (receiverIp.isBlank()) "" else "http://$receiverIp:80/web/streamcurrent.m3u"
                        savedMessage = "Receiver settings saved. Enigma2 Web Interface will use port 80."
                    }, context, prefs)
                    5 -> PvrScreen(receiverIp, username, password)
                    6 -> ListenScreen(receiverIp, audioUrl, { audioUrl = it }, activeUrl.takeIf { activeKind == "audio" } ?: "", playing, error, { error = null }, { startPlayback("audio", audioUrl) }, { if (playing) player.pause() else player.play() }, { player.stop(); activeUrl = "" })
                }
            }
        }
    }
}

@Composable
private fun HomeDashboard(receiverIp: String, onVideo: () -> Unit, onAudio: () -> Unit, onTools: () -> Unit, onSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = DccInk), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("YOUR RECEIVER,\nIN YOUR HAND.", color = Color.White.copy(.76f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(if (receiverIp.isBlank()) "Connect your Dreambox" else "Dreambox is ready", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Text(if (receiverIp.isBlank()) "Add your receiver address in settings to start." else "Enigma2 Web Interface · $receiverIp:80", color = Color.White.copy(.75f))
                Button(onClick = if (receiverIp.isBlank()) onSettings else onVideo) { Text(if (receiverIp.isBlank()) "Set up receiver" else "Watch live TV") }
            }
        }
        Text("Quick access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { DashboardTile("Live TV", "WebIF stream", onVideo, Modifier.weight(1f), Icons.Default.LiveTv); DashboardTile("Listen", "Audio stream", onAudio, Modifier.weight(1f), Icons.Default.Headphones) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { DashboardTile("Remote & tools", "Control receiver", onTools, Modifier.weight(1f), Icons.Default.Build); DashboardTile("Settings", "Connection & theme", onSettings, Modifier.weight(1f), Icons.Default.Settings) }
    }
}

@Composable
private fun DashboardTile(title: String, subtitle: String, action: () -> Unit, modifier: Modifier, icon: ImageVector) {
    Card(onClick = action, modifier = modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(DccAccent.copy(alpha = .13f)), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = DccAccent) }
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = DccSubtle)
        }
    }
}

@Composable
private fun VideoPage(receiverIp: String, onReceiverIp: (String) -> Unit, port: String, onPort: (String) -> Unit, url: String, onUrl: (String) -> Unit, activeUrl: String, playing: Boolean, error: String?, dismissError: () -> Unit, play: (String) -> Unit, toggle: () -> Unit, stop: () -> Unit, fullscreen: () -> Unit, shortScreen: () -> Unit) {
    var serviceRef by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Live video", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (activeUrl.isNotBlank()) {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlayerSurfacePlaceholder(activeUrl)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) { Button(onClick = toggle, modifier = Modifier.weight(1f)) { Text(if (playing) "Pause" else "Resume") }; OutlinedButton(onClick = stop, modifier = Modifier.weight(1f)) { Text("Stop") } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) { OutlinedButton(onClick = shortScreen, modifier = Modifier.weight(1f)) { Text("Short screen") }; OutlinedButton(onClick = fullscreen, modifier = Modifier.weight(1f)) { Text("Full screen") } }
                }
            }
        }
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Receiver stream source", fontWeight = FontWeight.Bold)
                OutlinedTextField(receiverIp, onReceiverIp, modifier = Modifier.fillMaxWidth(), label = { Text("Receiver IP or hostname") }, placeholder = { Text("192.168.1.10") }, singleLine = true)
                OutlinedTextField(port, onPort, modifier = Modifier.fillMaxWidth(), label = { Text("Enigma2 Web Interface port") }, placeholder = { Text("80") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(serviceRef, { serviceRef = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Service reference (optional)") }, placeholder = { Text("1:0:1:...") }, singleLine = true)
                OutlinedButton(onClick = {
                    val ref = serviceRef.trim()
                    onUrl(if (ref.isBlank()) "http://${receiverIp.trim()}:80/web/streamcurrent.m3u" else "http://${receiverIp.trim()}:80/web/stream.m3u?ref=" + java.net.URLEncoder.encode(ref, Charsets.UTF_8.name()).replace("+", "%20"))
                }, modifier = Modifier.fillMaxWidth(), enabled = receiverIp.isNotBlank()) { Text("Build Enigma2 stream") }
                OutlinedTextField(url, onUrl, modifier = Modifier.fillMaxWidth(), label = { Text("Full stream URL") }, placeholder = { Text("http://receiver:80/web/streamcurrent.m3u") }, singleLine = true)
                Text("Use port 80 for Enigma2 Web Interface. The receiver can redirect the stream to its media port automatically.", style = MaterialTheme.typography.bodySmall, color = DccSubtle)
                Button(onClick = { play(url) }, modifier = Modifier.fillMaxWidth(), enabled = url.isNotBlank()) { Text("Watch live TV") }
            }
        }
        PlaybackError(error, dismissError)
    }
}

@Composable
private fun PlayerSurfacePlaceholder(url: String) {
    val context = LocalContext.current
    val previewPlayer = remember(url) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = true } }
    DisposableEffect(previewPlayer) { onDispose { previewPlayer.release() } }
    AndroidView(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black), factory = { PlayerView(context).apply { this.player = previewPlayer; useController = true; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT } })
}

@Composable
private fun SettingsPage(ip: String, onIp: (String) -> Unit, user: String, onUser: (String) -> Unit, password: String, onPassword: (String) -> Unit, saved: String?, onSave: () -> Unit, context: android.content.Context, prefs: android.content.SharedPreferences) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Receiver connection", fontWeight = FontWeight.Bold)
                OutlinedTextField(ip, onIp, modifier = Modifier.fillMaxWidth(), label = { Text("IP address or hostname") }, singleLine = true)
                OutlinedTextField(user, onUser, modifier = Modifier.fillMaxWidth(), label = { Text("Username") }, singleLine = true)
                OutlinedTextField(password, onPassword, modifier = Modifier.fillMaxWidth(), label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                Text("Enigma2 Web Interface: port 80", style = MaterialTheme.typography.bodySmall, color = DccSubtle)
                Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save receiver") }
                saved?.let { Text(it, color = DccAccent) }
            }
        }
        CustomThemeCard(context, prefs)
        BackupRestoreCard(context, prefs)
    }
}

@Composable
private fun ListenScreen(receiverIp: String, url: String, onUrl: (String) -> Unit, activeUrl: String, playing: Boolean, error: String?, dismissError: () -> Unit, play: () -> Unit, toggle: () -> Unit, stop: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Listen mode", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = DccInk), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Headphones, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                Text(if (activeUrl.isBlank()) "Audio stream ready" else if (playing) "Listening live" else "Audio paused", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Audio source", fontWeight = FontWeight.Bold)
                OutlinedTextField(url, onUrl, modifier = Modifier.fillMaxWidth(), label = { Text("Enigma2 audio stream URL") }, placeholder = { Text("http://receiver:80/web/streamcurrent.m3u") }, singleLine = true)
                Text("Uses the current radio/audio service through Enigma2 Web Interface port 80.", style = MaterialTheme.typography.bodySmall, color = DccSubtle)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Button(onClick = play, modifier = Modifier.weight(1f)) { Text("Start listening") }; OutlinedButton(onClick = toggle, modifier = Modifier.weight(1f), enabled = activeUrl.isNotBlank()) { Text(if (playing) "Pause" else "Resume") } }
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

@Composable
private fun PlayerSurface(player: ExoPlayer, modifier: Modifier, resize: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT) {
    val context = LocalContext.current
    AndroidView(modifier = modifier.background(Color.Black), factory = { PlayerView(context).apply { this.player = player; useController = true; resizeMode = resize } })
}
