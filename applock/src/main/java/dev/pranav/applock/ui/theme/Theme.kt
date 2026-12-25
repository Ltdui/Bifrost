package dev.pranav.applock.ui.theme

import androidx.compose.runtime.remember

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import dev.pranav.appintro.theme.ByfrostShapes

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppLockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val glass = remember(context) { BifrostGlass.enabled(context) }
    val wallpaper = bifrostWallpaperScheme(darkTheme)
    val colorScheme = wallpaper ?: if (darkTheme) darkColorScheme() else expressiveLightColorScheme()

    CompositionLocalProvider(LocalBifrostWallpaperColors provides (wallpaper != null)) {
        MaterialExpressiveTheme(
            colorScheme = if (glass) bifrostGlassScheme(colorScheme, wallpaper != null) else colorScheme,
            typography = Typography,
            shapes = ByfrostShapes,
            content = content,
            motionScheme = MotionScheme.expressive()
        )
    }
}
