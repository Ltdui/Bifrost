package com.aistra.hail.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.pranav.appintro.motion.*
import me.zhanghai.compose.preference.Preference
import me.zhanghai.compose.preference.LocalPreferenceTheme
import me.zhanghai.compose.preference.ListPreferenceType

@Composable
internal fun SpringPreference(title: @Composable () -> Unit, icon: @Composable (() -> Unit)? = null,
    summary: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Preference(title = title, icon = icon, summary = summary, modifier = Modifier.springClickable(onClick = onClick))
}

@Composable
internal fun SpringSwitchPreference(value: Boolean, onValueChange: (Boolean) -> Unit, title: @Composable () -> Unit,
    enabled: Boolean = true, icon: @Composable (() -> Unit)? = null, summary: @Composable (() -> Unit)? = null) {
    val theme = LocalPreferenceTheme.current
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    Preference(title = title, enabled = enabled, icon = icon, summary = summary,
        modifier = Modifier.springToggleable(value, enabled, Role.Switch, onValueChange),
        widgetContainer = {
            Switch(value, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(
                start = theme.horizontalSpacing, end = theme.padding.calculateEndPadding(direction),
                top = theme.padding.calculateTopPadding(), bottom = theme.padding.calculateBottomPadding()))
        })
}

@Composable
internal fun <T> SpringListPreference(value: T, onValueChange: (T) -> Unit, values: List<T>,
    title: @Composable () -> Unit, icon: @Composable (() -> Unit)? = null, summary: @Composable (() -> Unit)? = null,
    type: ListPreferenceType, valueToText: (T) -> AnnotatedString) {
    var open by rememberSaveable { mutableStateOf(false) }
    val choose: (T) -> Unit = { onValueChange(it); open = false }
    if (type == ListPreferenceType.ALERT_DIALOG && open) {
        AlertDialog(onDismissRequest = { open = false }, title = title,
            text = { LazyColumn {
                items(values) { item ->
                    val source = remember { MutableInteractionSource() }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .springPress(source, SpringPressTokens.Card).clip(RoundedCornerShape(16.dp))
                        .selectable(item == value, source, ripple(bounded = true), role = Role.RadioButton,
                            onClick = { choose(item) }).padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(item == value, onClick = null)
                        Spacer(Modifier.width(24.dp))
                        Text(valueToText(item), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            } },
            confirmButton = {}, dismissButton = { SpringTextButton(onClick = { open = false }) {
                Text(stringResource(android.R.string.cancel))
            } })
    } else if (type == ListPreferenceType.DROPDOWN_MENU && open) {
        val theme = LocalPreferenceTheme.current
        val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
        Box(Modifier.fillMaxWidth().padding(start = theme.padding.calculateStartPadding(direction),
            end = theme.padding.calculateEndPadding(direction))) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(20.dp)) {
                values.forEach { item ->
                    val source = remember { MutableInteractionSource() }
                    DropdownMenuItem(text = { Text(valueToText(item)) }, onClick = { choose(item) },
                        modifier = Modifier.springPress(source).clip(RoundedCornerShape(12.dp))
                            .background(if (item == value) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent),
                        interactionSource = source)
                }
            }
        }
    }
    SpringPreference(title, icon, summary) { open = true }
}
