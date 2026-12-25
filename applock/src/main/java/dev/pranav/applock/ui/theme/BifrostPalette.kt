package dev.pranav.applock.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** The host, embedded App Lock UI and standalone PIN windows use the same system palette policy. */
object BifrostPalette {
    const val KEY = "frost_dynamic_color"
    const val DEFAULT = true
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun enabled(context: Context): Boolean = supported &&
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
            .getBoolean(KEY, DEFAULT)

    fun wallpaperScheme(context: Context, dark: Boolean): ColorScheme? =
        if (enabled(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else null
}

val LocalBifrostWallpaperColors = staticCompositionLocalOf { false }

@Composable
fun bifrostWallpaperScheme(dark: Boolean): ColorScheme? {
    // Read configuration in composition so Android resource-overlay changes can invalidate colors.
    LocalConfiguration.current
    return BifrostPalette.wallpaperScheme(LocalContext.current, dark)
}
