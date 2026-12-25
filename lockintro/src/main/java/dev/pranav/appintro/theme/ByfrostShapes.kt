package dev.pranav.appintro.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Shared component corner scale, not a full-screen clipping policy.
 * Explicit keypad, navigation capsule and security surface shapes take precedence. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val ByfrostShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
    largeIncreased = RoundedCornerShape(36.dp),
)
