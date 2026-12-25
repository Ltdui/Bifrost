package dev.pranav.applock.features.lockscreen.ui

import androidx.compose.runtime.remember
import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import dev.pranav.applock.ui.theme.BifrostPalette
import dev.pranav.applock.ui.theme.LocalBifrostWallpaperColors
import dev.pranav.applock.ui.theme.BifrostGlass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.colorResource
import dev.pranav.applock.R

internal val LocalLockPromptBackdrop = staticCompositionLocalOf { false }

/** Opaque frame before Compose is attached; use the same top tone as the drawn prompt. */
internal fun lockPromptWindowColor(context: Context): Int {
    if (BifrostGlass.enabled(context)) return ContextCompat.getColor(context, R.color.bf_glass_top)
    val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    return BifrostPalette.wallpaperScheme(context, dark)?.surface?.toArgb()
        ?: ContextCompat.getColor(context, R.color.lock_prompt_top)
}

/** One opaque canvas; do not reveal the protected app's contents before authentication. */
@Composable
internal fun LockPromptBackdrop(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val glass = remember(context) { BifrostGlass.enabled(context) }
    val wallpaper = LocalBifrostWallpaperColors.current
    val palette = MaterialTheme.colorScheme
    val top = when {
        glass -> colorResource(R.color.bf_glass_top)
        wallpaper -> palette.surface
        else -> colorResource(R.color.lock_prompt_top)
    }
    val body = when {
        glass -> colorResource(R.color.bf_glass_mid)
        wallpaper -> palette.surfaceContainer
        else -> colorResource(R.color.lock_prompt_body)
    }
    val bottom = if (glass) colorResource(R.color.bf_glass_bottom) else body
    val brush = remember(top, body, bottom, glass) {
        Brush.verticalGradient(0f to top, (if (glass) 0.55f else 0.24f) to body, 1f to bottom)
    }
    Box(
        Modifier.fillMaxSize().background(brush),
    ) {
        CompositionLocalProvider(LocalLockPromptBackdrop provides true, content = content)
    }
}
