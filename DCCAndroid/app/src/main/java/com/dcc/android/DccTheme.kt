package com.dcc.android

import android.app.Activity
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DccBlue = Color(0xFF3B82F6)
private val DccNavy = Color(0xFF10243A)

@Composable
fun DccTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val preferences = context.getSharedPreferences("dcc_receiver", android.content.Context.MODE_PRIVATE)
    val mode = preferences.getString("theme_mode", "system") ?: "system"
    val accent = preferences.getString("theme_accent", "blue") ?: "blue"
    val backgroundName = preferences.getString("theme_background", "light") ?: "light"
    val wallpaperUri = preferences.getString("theme_wallpaper", "") ?: ""

    val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val useDark = when (mode) { "light" -> false; "dark" -> true; else -> systemDark }
    val accentColor = when (accent) {
        "purple" -> Color(0xFF8B5CF6)
        "green" -> Color(0xFF10B981)
        "orange" -> Color(0xFFF97316)
        "pink" -> Color(0xFFEC4899)
        else -> DccBlue
    }
    val backgroundColor = when (backgroundName) {
        "navy" -> if (useDark) Color(0xFF07111F) else Color(0xFF0E2948)
        "blue" -> if (useDark) Color(0xFF101F32) else Color(0xFFEAF1FF)
        "grey" -> if (useDark) Color(0xFF17191C) else Color(0xFFF1F2F4)
        "cream" -> if (useDark) Color(0xFF201B16) else Color(0xFFF8F5EC)
        else -> if (useDark) Color(0xFF07111F) else Color(0xFFF4F7FB)
    }

    SideEffect {
        (context as? Activity)?.window?.apply {
            statusBarColor = if (useDark) android.graphics.Color.rgb(7, 17, 31) else android.graphics.Color.rgb(244, 247, 251)
            navigationBarColor = statusBarColor
            decorView.systemUiVisibility = if (useDark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    val lightColors = lightColorScheme(
        primary = accentColor, onPrimary = Color.White,
        primaryContainer = accentColor.copy(alpha = 0.13f), onPrimaryContainer = DccNavy,
        secondary = Color(0xFF14B8A6), background = backgroundColor, onBackground = DccNavy,
        surface = Color.White, onSurface = DccNavy, surfaceVariant = Color(0xFFEAF0F6),
        outline = Color(0xFFD8E1EA), error = Color(0xFFB42318)
    )
    val darkColors = darkColorScheme(
        primary = accentColor, onPrimary = Color.White,
        primaryContainer = accentColor.copy(alpha = 0.28f), onPrimaryContainer = Color(0xFFEAF0F7),
        secondary = Color(0xFF2DD4BF), background = backgroundColor,
        onBackground = Color(0xFFEAF0F7), surface = Color(0xFF102033),
        onSurface = Color(0xFFEAF0F7), surfaceVariant = Color(0xFF24364A),
        outline = Color(0xFF52647A), error = Color(0xFFFFB4AB)
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(30.dp)
    )
    val wallpaperBitmap = remember(wallpaperUri) {
        if (wallpaperUri.isBlank()) null else runCatching {
            context.contentResolver.openInputStream(Uri.parse(wallpaperUri)).use { input -> input?.let(BitmapFactory::decodeStream) }
        }.getOrNull()
    }

    MaterialTheme(colorScheme = if (useDark) darkColors else lightColors, shapes = shapes) {
        Box(Modifier.fillMaxSize()) {
            if (wallpaperBitmap != null) {
                Image(bitmap = wallpaperBitmap.asImageBitmap(), contentDescription = "Custom app wallpaper", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(backgroundColor.copy(alpha = if (useDark) 0.66f else 0.80f)))
            } else Box(Modifier.fillMaxSize().background(backgroundColor))
            content()
        }
    }
}
