package com.dcc.android

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/** Shared Compose wrapper for the Media3 player used by video playback screens. */
@Composable
fun DccPlayerSurface(
    player: ExoPlayer,
    modifier: Modifier,
    resize: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier.background(Color.Black),
        factory = {
            PlayerView(context).apply {
                this.player = player
                useController = true
                resizeMode = resize
            }
        },
        update = { view ->
            view.player = player
            view.resizeMode = resize
        }
    )
}
