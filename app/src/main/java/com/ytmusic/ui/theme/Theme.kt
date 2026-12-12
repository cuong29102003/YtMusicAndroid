package com.ytmusic.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.setStatusBarColor
import androidx.core.view.setNavigationBarColor

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF1DB954),      // YouTube Music green
    primaryContainer = Color(0xFF1ED760),
    secondary = Color(0xFF00E676),
    surface = Color(0xFF121212),
    background = Color(0xFF000000),
    onBackground = Color.White,
    onSurface = Color.White,
    outline = Color(0xFF333333)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1DB954),
    primaryContainer = Color(0xFF1ED760),
    secondary = Color(0xFF00E676),
    surface = Color.White,
    background = Color(0xFFF5F5F5),
    onBackground = Color.Black,
    onSurface = Color.Black,
    outline = Color(0xFFE0E0E0)
)

@Composable
fun Theme(
    darkTheme: Boolean = androidx.compose.material3.isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = androidx.compose.ui.platform.LocalView.current
    val activity = (view.context as? Activity)

    SideEffect {
        activity?.window?.apply {
            WindowCompat.setDecorFitsSystemWindows(this, false)
            setStatusBarColor(colorScheme.surface.toArgb())
            setNavigationBarColor(colorScheme.surface.toArgb())
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = androidx.compose.material3.Typography(),
        content = content
    )
}