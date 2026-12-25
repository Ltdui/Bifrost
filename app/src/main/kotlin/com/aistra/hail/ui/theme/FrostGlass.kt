package com.aistra.hail.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.colorResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import dev.pranav.applock.R as LockR

internal val LocalFrostGlass = staticCompositionLocalOf { false }

/** Only the main host owns the opaque gradient; pages let it through in Glass mode. */
@Composable
internal fun frostPageColor(): Color =
    if (LocalFrostGlass.current) Color.Transparent else MaterialTheme.colorScheme.background

/** Static tint and a fine edge highlight. No bitmap, blur, readback or animated shader. */
@Composable
internal fun Modifier.frostGlassPanel(shape: Shape = RoundedCornerShape(24.dp)): Modifier {
    if (!LocalFrostGlass.current) return this
    val top = colorResource(LockR.color.bf_glass_card_start)
    val bottom = colorResource(LockR.color.bf_glass_card_end)
    val edge = colorResource(LockR.color.bf_glass_border)
    val brush = remember(top, bottom) { Brush.verticalGradient(listOf(top, bottom)) }
    return background(brush, shape).border(1.dp, edge, shape)
}
