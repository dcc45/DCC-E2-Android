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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

private val AppBlue = Color(0xFF3B82F6)
private val AppMuted = Color(0xFF68788B)
private val AppBorder = Color(0xFFE5EBF2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DccTheme { DccApp() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
private fun DccApp() {
    var selected by remember { mutableIntStateOf(0) }
    var streamUrl by remember { mutableStateOf("") }
    var listenUrl by remember { mutableStateOf("") }
    var videoInput by remember { mutableStateOf("") }
    var audioInput by remember { mutableStateOf("") }
    var videoError by remember { mutableStateOf<String?>(null) }
    var audioError by remember { mutableStateOf<String?>(null) }
    var activePlayback by remember { mutableStateOf(PlaybackKind.NONE) }
    var fullscreen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val preferences = remember { context.getSharedPreferences("dcc_receiver", android.content.Context.MODE_PRIVATE) }
    var receiverIp by remember { mutableStateOf(preferences.getString("ip", "") ?: "") }
    var receiverUser by remember { mutableStateOf(preferences.getString("user", "root") ?: "root") }
    var receiverPassword by remember { mutableStateOf(preferences.getString("password", "") ?: "") }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    val httpFactory = remember(receiverUser, receiverPassword) {
        val factory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent("DCC-Android/1.0")
            .setDefaultRequestProperties(mapOf("Accept" to "*/*", "Connection" to "keep-alive"))
        if (receiverUser.isNotBlank()) {
            val credentials = Base64.encodeToString("$receiverUser:$receiverPassword".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            factory.setDefaultRequestProperties(mapOf("Accept" to "*/*", "Connection" to "keep-alive", "Authorization" to "Basic $credentials"))
        }
        factory
    }
    val sourceFactory = remember(httpFactory, context) { DefaultMediaSourceFactory(context).setDataSourceFactory(httpFactory) }
    val player = remember(sourceFactory) { ExoPlayer.Builder(context).setMediaSourceFactory(sourceFactory).build().apply {
        setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true)
    } }

    DisposableEffect(player) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlayerError(playbackError: androidx.media3.common.PlaybackException) {
                val cause = generateSequence(playbackError as Throwable?) { it.cause }
                    .mapNotNull { it.message?.takeIf(String::isNotBlank) }
                    .firstOrNull()
                val detail = buildString {
                    append(playbackError.errorCodeName)
                    if (!cause.isNullOrBlank() && cause != playbackError.localizedMessage) append(" — ").append(cause)
                }
                val message = "Unable to play ${if (activePlayback == PlaybackKind.AUDIO) "audio" else "video"} stream ($detail). Check the full service URL, receiver reachability, and Web Interface credentials."
                if (activePlayback == PlaybackKind.AUDIO) audioError = message else videoError = message
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    fun startPlayback(rawUrl: String, kind: PlaybackKind) {
        val candidate = rawUrl.trim()
        val uri = runCatching { Uri.parse(candidate) }.getOrNull()
        if (uri == null || uri.scheme?.lowercase() !in setOf("http", "https") || uri.host.isNullOrBlank()) {
            val message = "Enter a complete HTTP or HTTPS stream URL, including the receiver, port, and service reference."
            if (kind == PlaybackKind.AUDIO) audioError = message else videoError = message
            return
        }
        if (uri.userInfo != null) {
            val message = "Do not put a username or password in the URL. Save receiver credentials in Settings instead."
            if (kind == PlaybackKind.AUDIO) audioError = message else videoError = message
            return
        }
        activePlayback = kind
        if (kind == PlaybackKind.AUDIO) {
            audioError = null; videoError = null; listenUrl = candidate; streamUrl = ""
        } else {
            videoError = null; audioError = null; streamUrl = candidate; listenUrl = ""
        }
        runCatching {
            player.stop()
            player.clearMediaItems()
            // Enigma2 port 8001 streams are MPEG transport streams. Giving Media3 the
            // container type avoids relying on a filename extension in service-reference URLs.
            val mime = streamMimeType(uri)
            val item = MediaItem.Builder().setUri(uri).apply { if (mime != null) setMimeType(mime) }.build()
            if (kind == PlaybackKind.AUDIO) {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, true).build()
            } else {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, false).build()
            }
            player.setMediaItem(item)
            player.prepare()
            player.playWhenReady = true
            player.play()
        }.onFailure { failure ->
            val message = "Could not start playback: ${failure.localizedMessage ?: failure.javaClass.simpleName}"
            if (kind == PlaybackKind.AUDIO) audioError = message else videoError = message
        }
    }

    fun stopPlayback() {
        player.stop(); player.clearMediaItems()
        streamUrl = ""; listenUrl = ""; activePlayback = PlaybackKind.NONE; isPlaying = false
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }
    if (fullscreen) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (activePlayback == PlaybackKind.VIDEO && streamUrl.isNotBlank()) PlayerSurface(player, Modifier.fillMaxSize(), AspectRatioFrameLayout.RESIZE_MODE_FIT)
            IconButton(onClick = { fullscreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f))) {
                Text("×", color = Color.White, fontSize = 28.sp)
            }
            Text("LIVE · Dreambox", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart).padding(20.dp))
            TextButton(onClick = { fullscreen = false; selected = 2 }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) { Text("MINIMIZE", color = Color.White) }
        }
    } else {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                val title = when (selected) { 1 -> "Devices"; 2 -> "Live TV"; 3 -> "Tools & Remote"; 4 -> "Settings"; 5 -> "PVR / Recordings"; 6 -> "Listen mode"; else -> "DCC Control Center" }
                TopAppBar(title = { Text(title, fontWeight = FontWeight.Bold) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent))
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(selected == 0, { selected = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                    NavigationBarItem(selected == 1, { selected = 1 }, icon = { Icon(Icons.Default.Devices, null) }, label = { Text("Devices") })
                    NavigationBarItem(selected == 2, { selected = 2 }, icon = { Icon(Icons.Default.LiveTv, null) }, label = { Text("Watch") })
                    NavigationBarItem(selected == 3, { selected = 3 }, icon = { Icon(Icons.Default.Terminal, null) }, label = { Text("Tools") })
                    NavigationBarItem(selected == 4, { selected = 4 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Settings") })
                    NavigationBarItem(selected == 5, { selected = 5 }, icon = { Icon(Icons.Default.VideoLibrary, null) }, label = { Text("PVR") })
                    NavigationBarItem(selected == 6, { selected = 6 }, icon = { Icon(Icons.Default.Headphones, null) }, label = { Text("Listen") })
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if ((streamUrl.isNotBlank() || listenUrl.isNotBlank()) && selected != 2 && selected != 6) {
                    Row(Modifier.fillMaxWidth().background(Color(0xFF10243A)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (activePlayback == PlaybackKind.AUDIO) "♫  AUDIO" else "▶  ${if (isPlaying) "LIVE" else "PAUSED"} · Dreambox", color = Color.White, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { selected = if (activePlayback == PlaybackKind.AUDIO) 6 else 2 }) { Text("OPEN", color = Color.White) }
                        TextButton(onClick = { stopPlayback() }) { Text("×", color = Color.White, fontSize = 20.sp) }
                    }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (selected) {
                        0 -> HomeScreen(receiverIp, onOpenSettings = { selected = 4 }, onOpenDevices = { selected = 1 }, onOpenStream = { selected = 2 }, onOpenTools = { selected = 3 })
                        1 -> DevicesScreen(receiverIp)
                        2 -> StreamScreen(
                            player = player, streamUrl = streamUrl, urlInput = videoInput,
                            onUrlChange = { videoInput = it }, playing = isPlaying, error = videoError,
                            onErrorDismiss = { videoError = null }, onPlay = { startPlayback(videoInput, PlaybackKind.VIDEO) },
                            onToggle = { if (isPlaying) player.pause() else if (streamUrl.isNotBlank()) player.play() else videoError = "Enter a complete stream URL first." },
                            onFullscreen = { if (streamUrl.isNotBlank()) fullscreen = true }, onMinimize = { selected = 0 }, onStop = { stopPlayback() }
                        )
                        3 -> ToolsScreen(AppLanguage.ENGLISH, receiverIp, receiverUser, receiverPassword)
                        4 -> ReceiverSettingsScreen(
                            ip = receiverIp, onIpChange = { receiverIp = it; savedMessage = null },
                            username = receiverUser, onUsernameChange = { receiverUser = it; savedMessage = null },
                            password = receiverPassword, onPasswordChange = { receiverPassword = it; savedMessage = null }, savedMessage = savedMessage,
                            onSave = {
                                receiverIp = receiverIp.trim(); receiverUser = receiverUser.trim()
                                preferences.edit().putString("ip", receiverIp).putString("user", receiverUser).putString("password", receiverPassword).apply()
                                savedMessage = "Receiver details saved on this device."
                            }
                        )
                        5 -> PvrScreen(receiverIp, receiverUser, receiverPassword)
                        6 -> ListenScreen(
                            player = player, listenUrl = listenUrl, urlInput = audioInput, playing = isPlaying, error = audioError,
                            onUrlChange = { audioInput = it }, onPlay = { startPlayback(audioInput, PlaybackKind.AUDIO) },
                            onToggle = { if (isPlaying) player.pause() else if (listenUrl.isNotBlank()) player.play() else audioError = "Enter a complete audio service URL first." },
                            onStop = { stopPlayback() }, onErrorDismiss = { audioError = null }
                        )
                    }
                }
            }
        }
    }
}

private enum class PlaybackKind { NONE, VIDEO, AUDIO }

private fun streamMimeType(uri: Uri): String? {
    val path = uri.path.orEmpty().lowercase()
    return when {
        path.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
        path.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
        path.endsWith(".mp4") || path.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
        path.endsWith(".mp3") -> MimeTypes.AUDIO_MPEG
        path.endsWith(".aac") -> MimeTypes.AUDIO_AAC
        path.endsWith(".ts") || uri.port == 8001 -> MimeTypes.VIDEO_MP2T
        else -> null
    }
}

@Composable
private fun ReceiverSettingsScreen(
    ip: String, onIpChange: (String) -> Unit,
    username: String, onUsernameChange: (String) -> Unit,
    password: String, onPasswordChange: (String) -> Unit,
    savedMessage: String?, onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Receiver settings", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold)
            Text("These connection details are stored on this device and used for receiver requests.", color = AppMuted)
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, AppBorder)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(ip, onIpChange, Modifier.fillMaxWidth(), label = { Text("Receiver IP or hostname") }, placeholder = { Text("192.168.1.104") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                OutlinedTextField(username, onUsernameChange, Modifier.fillMaxWidth(), label = { Text("Username") }, placeholder = { Text("root") }, singleLine = true)
                OutlinedTextField(password, onPasswordChange, Modifier.fillMaxWidth(), label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(15.dp)) { Text("Save connection") }
                savedMessage?.let { Text(it, color = AppBlue) }
            }
        }
    }
}

@Composable
private fun StreamScreen(
    player: ExoPlayer, streamUrl: String, urlInput: String, onUrlChange: (String) -> Unit,
    playing: Boolean, error: String?, onErrorDismiss: () -> Unit,
    onPlay: () -> Unit, onToggle: () -> Unit, onFullscreen: () -> Unit, onMinimize: () -> Unit, onStop: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("LIVE STREAM", style = MaterialTheme.typography.labelMedium, color = AppBlue, fontWeight = FontWeight.Bold)
            Text("Watch live TV", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.ExtraBold)
            Text("Use the complete stream URL from your Enigma2 receiver.", color = AppMuted)
        }
        if (streamUrl.isNotBlank()) {
            Box {
                PlayerSurface(player, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(22.dp)))
                TextButton(onClick = onFullscreen, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)) { Text("FULL SCREEN", color = Color.White) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onToggle, modifier = Modifier.weight(1f)) { Text(if (playing) "Pause" else "Play") }
                OutlinedButton(onClick = onStop, modifier = Modifier.weight(1f)) { Text("Stop") }
                OutlinedButton(onClick = onMinimize) { Text("Minimize") }
            }
            Text(if (playing) "●  Playing from receiver" else "Stream ready", color = if (playing) AppBlue else AppMuted, style = MaterialTheme.typography.bodySmall)
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(22.dp)).background(Color(0xFF10243A)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.LiveTv, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
                    Text("Your stream preview appears here", color = Color.White)
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, AppBorder)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Video stream URL", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = urlInput, onValueChange = onUrlChange, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Full HTTP/HTTPS stream URL") },
                    placeholder = { Text("http://192.168.1.104:8001/<service-reference>") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Port 8001 URLs usually need the channel service reference after the port; the receiver root URL alone is not a playable stream.", color = AppMuted, style = MaterialTheme.typography.bodySmall)
                Button(onClick = onPlay, enabled = urlInput.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(15.dp)) { Text("Connect and play") }
            }
        }
        error?.let { PlaybackErrorCard(it, onErrorDismiss) }
    }
}

@Composable
private fun PlaybackErrorCard(message: String, onDismiss: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1F0)), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, color = Color(0xFF9C2F26), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

@Composable
private fun PlayerSurface(player: ExoPlayer, modifier: Modifier, resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT) {
    val context = androidx.compose.ui.platform.LocalContext.current
    AndroidView(modifier = modifier.background(Color.Black), factory = {
        PlayerView(context).apply {
            this.player = player
            useController = true
            this.resizeMode = resizeMode
            setShutterBackgroundColor(android.graphics.Color.BLACK)
        }
    }, update = { it.player = player })
}
