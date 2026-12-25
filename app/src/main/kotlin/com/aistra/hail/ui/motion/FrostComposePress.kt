package com.aistra.hail.ui.motion

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.pranav.appintro.motion.springPress

@Composable
internal fun Modifier.frostSpringPress(source: InteractionSource, pressedScale: Float = FrostMotion.BUTTON_SCALE): Modifier =
    springPress(source, pressedScale)
