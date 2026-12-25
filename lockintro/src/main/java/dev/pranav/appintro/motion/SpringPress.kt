@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.pranav.appintro.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

/** A single motion policy for app-owned Compose controls. Native click handlers and
 * their own Material ripple share the exact same interaction source. No added gesture. */


@Composable
fun Modifier.springPress(source: InteractionSource, pressedScale: Float = SpringPressTokens.Button): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = SpringPressTokens.Damping, stiffness = SpringPressTokens.Stiffness),
        label = "Byfrost press"
    )
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

@Composable
fun Modifier.springClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return springPress(source, SpringPressTokens.Card).clip(RoundedCornerShape(16.dp))
        .clickable(source, ripple(bounded = true), enabled = enabled, onClick = onClick)
}

@Composable
fun Modifier.springToggleable(value: Boolean, enabled: Boolean = true, role: Role? = null, onValueChange: (Boolean) -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return springPress(source, SpringPressTokens.Card).clip(RoundedCornerShape(16.dp))
        .toggleable(value, source, ripple(bounded = true), enabled, role, onValueChange)
}

@Composable
fun Modifier.springTriStateToggleable(state: ToggleableState, enabled: Boolean = true, role: Role? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    return springPress(source, SpringPressTokens.Card).clip(RoundedCornerShape(16.dp))
        .triStateToggleable(state, source, ripple(bounded = true), enabled, role, onClick)
}

@Composable
fun SpringButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(), content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    Button(onClick = onClick, modifier = modifier.springPress(source), enabled = enabled, colors = colors,
        interactionSource = source, content = content)
}

@Composable
fun SpringButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: ButtonShapes, colors: ButtonColors = ButtonDefaults.buttonColors(), content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    Button(onClick = onClick, modifier = modifier.springPress(source), enabled = enabled, shapes = shapes,
        colors = colors, interactionSource = source, content = content)
}

@Composable
fun SpringTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(), content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    TextButton(onClick, modifier.springPress(source), enabled, colors = colors, interactionSource = source, content = content)
}

@Composable
fun SpringOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    OutlinedButton(onClick, modifier.springPress(source), enabled, interactionSource = source, content = content)
}

@Composable
fun SpringFilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape, colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding, content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    FilledTonalButton(onClick, modifier.springPress(source), enabled, shape = shape, colors = colors,
        contentPadding = contentPadding, interactionSource = source, content = content)
}

@Composable
fun SpringFilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: ButtonShapes, colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null, content: @Composable RowScope.() -> Unit) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    FilledTonalButton(onClick = onClick, modifier = modifier.springPress(source), enabled = enabled, shapes = shapes,
        colors = colors, elevation = elevation, contentPadding = contentPadding, interactionSource = source, content = content)
}

@Composable
fun SpringIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    IconButton(onClick, modifier.springPress(source, SpringPressTokens.Icon), enabled, interactionSource = source, content = content)
}

@Composable
fun SpringFilledTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = CircleShape, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    FilledTonalIconButton(onClick, modifier.springPress(source, SpringPressTokens.Icon), enabled,
        shape = shape, interactionSource = source, content = content)
}

@Composable
fun SpringFilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit,
    modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    FilterChip(selected, onClick, label, modifier.springPress(source), shape = RoundedCornerShape(50), interactionSource = source)
}

@Composable
fun SpringFloatingActionButton(onClick: () -> Unit, containerColor: Color = FloatingActionButtonDefaults.containerColor,
    contentColor: Color = contentColorFor(containerColor), content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    FloatingActionButton(onClick, Modifier.springPress(source, SpringPressTokens.Icon),
        containerColor = containerColor, contentColor = contentColor, interactionSource = source, content = content)
}

@Composable
fun SpringSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (onCheckedChange == null) {
        Switch(checked, null, modifier, enabled = enabled)
    } else {
        val source = remember { MutableInteractionSource() }
        Switch(checked, onCheckedChange, modifier.springPress(source, SpringPressTokens.Icon).clip(CircleShape),
            enabled = enabled, interactionSource = source)
    }
}

@Composable
fun SpringCheckbox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (onCheckedChange == null) {
        Checkbox(checked, null, modifier, enabled)
    } else {
        val source = remember { MutableInteractionSource() }
        Checkbox(checked, onCheckedChange, modifier.springPress(source, SpringPressTokens.Icon).clip(CircleShape),
            enabled, interactionSource = source)
    }
}

@Composable
fun SpringRadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier,
    colors: RadioButtonColors = RadioButtonDefaults.colors()) {
    if (onClick == null) {
        RadioButton(selected, null, modifier, colors = colors)
    } else {
        val source = remember { MutableInteractionSource() }
        RadioButton(selected, onClick, modifier.springPress(source, SpringPressTokens.Icon).clip(CircleShape),
            colors = colors, interactionSource = source)
    }
}

@Composable
fun SpringSurface(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape, color: Color, contentColor: Color = contentColorFor(color), content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Surface(onClick, modifier.springPress(source, SpringPressTokens.Card), enabled, shape, color,
        contentColor, interactionSource = source, content = content)
}
