package dev.pranav.applock.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.colorResource
import dev.pranav.applock.R

/** Appearance-only preference shared by the Bifrost host and its separate PIN windows. */
object BifrostGlass {
    const val KEY = "bifrost_surface_style"
    const val MATERIAL = "material"
    const val GLASS = "glass"

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
            .getString(KEY, MATERIAL) == GLASS
}

/** These roles stay opaque: only intentional panels tint the app-owned backdrop. */
@Composable
fun bifrostGlassScheme(base: ColorScheme, wallpaper: Boolean): ColorScheme = base.copy(
    primary = if (wallpaper) base.primary else colorResource(R.color.bf_glass_primary),
    onPrimary = if (wallpaper) base.onPrimary else colorResource(R.color.bf_glass_on_primary),
    primaryContainer = if (wallpaper) base.primaryContainer else colorResource(R.color.bf_glass_primary_container),
    onPrimaryContainer = if (wallpaper) base.onPrimaryContainer else colorResource(R.color.bf_glass_on_primary_container),
    secondary = if (wallpaper) base.secondary else colorResource(R.color.bf_glass_secondary),
    onSecondary = if (wallpaper) base.onSecondary else colorResource(R.color.bf_glass_on_secondary),
    secondaryContainer = if (wallpaper) base.secondaryContainer else colorResource(R.color.bf_glass_secondary_container),
    onSecondaryContainer = if (wallpaper) base.onSecondaryContainer else colorResource(R.color.bf_glass_on_secondary_container),
    tertiary = if (wallpaper) base.tertiary else colorResource(R.color.bf_glass_tertiary),
    onTertiary = if (wallpaper) base.onTertiary else colorResource(R.color.bf_glass_on_tertiary),
    tertiaryContainer = if (wallpaper) base.tertiaryContainer else colorResource(R.color.bf_glass_tertiary_container),
    onTertiaryContainer = if (wallpaper) base.onTertiaryContainer else colorResource(R.color.bf_glass_on_tertiary_container),
    surfaceTint = if (wallpaper) base.surfaceTint else colorResource(R.color.bf_glass_primary),
    background = colorResource(R.color.bf_glass_top),
    onBackground = colorResource(R.color.bf_glass_text),
    surface = colorResource(R.color.bf_glass_surface),
    onSurface = colorResource(R.color.bf_glass_text),
    surfaceVariant = colorResource(R.color.bf_glass_raised),
    onSurfaceVariant = colorResource(R.color.bf_glass_muted),
    surfaceContainerLowest = colorResource(R.color.bf_glass_top),
    surfaceContainerLow = colorResource(R.color.bf_glass_surface),
    surfaceContainer = colorResource(R.color.bf_glass_surface),
    surfaceContainerHigh = colorResource(R.color.bf_glass_raised),
    surfaceContainerHighest = colorResource(R.color.bf_glass_bright),
    surfaceBright = colorResource(R.color.bf_glass_bright),
    surfaceDim = colorResource(R.color.bf_glass_surface),
    outline = colorResource(R.color.bf_glass_outline),
    outlineVariant = colorResource(R.color.bf_glass_border),
)
