package com.dcc.android

import android.content.Context
import android.media.AudioManager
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
    val prefs = remember { context.getSharedPreferences("dcc_receiver", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(0) }

    // One shared profile for every feature. This is the only receiver configuration.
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
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context).setDataSourceFactory(dataSourceFactory))
            .build()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayerError(playbackError: PlaybackException) {
                val cause = playbackError.cause?.message ?: playbackError.localizedMessage ?: "Unknown playback error"
                error = "Playback failed (${playbackError.errorCodeName}): $cause. Check the receiver address, Web Interface, credentials, and device volume."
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
                } else {
                    withContext(Dispatchers.IO) { EnigmaStream.resolveUrl(entered, username, password) }
                }
            } catch (e: Exception) {
                error = e.message ?: "Could not resolve the Enigma2 stream"
                return@launch
            }

            val uri = runCatching { Uri.parse(candidate) }.getOrNull()
            if (uri == null || (!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) || uri.host.isNullOrBlank()) {
                error = "Enter a complete HTTP or HTTPS stream URL"
                return@launch
            }

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)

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
                        NavigationBarItem(
                            selected = page == index,
                            onClick = { page = index },
                            icon = { Icon(icons[index], contentDescription = label) },
                            label = { Text(label, maxLines = 1) }
                        )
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
                    2 -> VideoPage(player, receiverIp, { receiverIp = it }, videoPort, { videoPort = it; prefs.edit().putString("video_port", it).apply() }, videoUrl, { videoUrl = it }, activeUrl.takeIf { activeKind == "video" } ?: "", playing, error, { error = null }, { startPlayback("video", it) }, { if (playing) player.pause() else player.play() }, { player.stop(); activeUrl = "" }, { fullscreen = true }, { fullscreen = false })
                    3 -> ToolsScreen(AppLanguage.ENGLISH, receiverIp, username, password)
                    4 -> SettingsPage(receiverIp, { receiverIp = it }, username, { username = it }, password, { password = it }, savedMessage, {
                        receiverIp = receiverIp.trim(); username = username.trim()
                        prefs.edit().putString("ip", receiverIp).putString("user", username).putString("password", password).putString("video_port", "80").apply()
                        videoPort = "80"
                        videoUrl = if (receiverIp.isBlank()) "" else "http://$receiverIp:80/web/streamcurrent.m3u"
                        audioUrl = if (receiverIp.isBlank()) "" else "http://$receiverIp:80/web/streamcurrent.m3u"
                        savedMessage = "Receiver profile saved and applied to the whole app."
                    }, context, prefs)
                    5 -> PvrScreen(receiverIp, username, password)
                    6 -> ListenScreen(receiverIp, audioUrl, { audioUrl = it }, activeUrl.takeIf { activeKind == "audio" } ?: "", playing, error, { error = null }, { startPlayback("audio", audioUrl) }, { if (playing) player.pause() else player.play() }, { player.stop(); activeUrl = "" })
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(ip: String, onIp: (String) -> Unit, user: String, onUser: (String) -> Unit, password: String, onPassword: (String) -> Unit, saved: String?, onSave: () -> Unit, context: Context, prefs: android.content.SharedPreferences) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("One receiver profile", fontWeight = FontWeight.Bold)
                OutlinedTextField(ip, onIp, modifier = Modifier.fillMaxWidth(), label = { Text("IP address or hostname") }, singleLine = true)
                OutlinedTextField(user, onUser, modifier = Modifier.fillMaxWidth(), label = { Text("Username") }, singleLine = true)
                OutlinedTextField(password, onPassword, modifier = Modifier.fillMaxWidth(), label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                Text("This profile is shared by Video, Listen, Devices, PVR, Tools, and Screenshot.", style = MaterialTheme.typography.bodySmall, color = DccSubtle)
                Text("Enigma2 Web Interface: port 80", style = MaterialTheme.typography.bodySmall, color = DccSubtle)
                Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save receiver profile") }
                saved?.let { Text(it, color = DccAccent) }
            }
        }
        CustomThemeCard(context, prefs)
        BackupRestoreCard(context, prefs)
    }
}

@Composable
private fun PlayerSurface(player: ExoPlayer, modifier: Modifier, resize: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT) {
    val context = LocalContext.current
    AndroidView(modifier = modifier.background(Color.Black), factory = { PlayerView(context).apply { this.player = player; useController = true; resizeMode = resize } })
}
