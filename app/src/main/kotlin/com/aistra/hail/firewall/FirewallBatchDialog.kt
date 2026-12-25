package com.aistra.hail.firewall

import dev.pranav.appintro.motion.SpringFilterChip
import dev.pranav.appintro.motion.SpringTextButton
import dev.pranav.appintro.motion.springTriStateToggleable

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.aistra.hail.R

@Composable
internal fun FirewallBatchDialog(count: Int, onDismiss: () -> Unit, apply: (Int, Boolean) -> Unit) {
    var mask by rememberSaveable { mutableIntStateOf(ALL_NETWORK_RULES) }
    var block by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.suite_apply_rules)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.suite_selected_count, count))
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpringFilterChip(block, { block = true }, { Text(stringResource(R.string.hail_fw_block)) })
                    SpringFilterChip(!block, { block = false }, { Text(stringResource(R.string.hail_fw_allow)) })
                }
                listOf(ALL_NETWORK_RULES to R.string.hail_fw_all_networks,
                    WIFI_RULE to R.string.hail_fw_wifi, MOBILE_RULE to R.string.hail_fw_mobile).forEach { (bits, label) ->
                    val state = ruleState(mask, bits)
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).springTriStateToggleable(
                        state = state, role = Role.Checkbox,
                        onClick = { mask = setNetworkMask(mask, bits, state != ToggleableState.On) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TriStateCheckbox(state, onClick = null)
                        Text(stringResource(label))
                    }
                }
                Text(stringResource(R.string.suite_batch_other_rules), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { SpringTextButton(onClick = { apply(mask and ALL_NETWORK_RULES, block) }, enabled = (mask and ALL_NETWORK_RULES) != 0 && count > 0) {
            Text(stringResource(if (block) R.string.hail_fw_block else R.string.hail_fw_allow))
        } },
        dismissButton = { SpringTextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}


internal fun ruleState(current: Int, bits: Int): ToggleableState = when {
    networkRuleSelected(current, bits) -> ToggleableState.On
    current and bits != 0 -> ToggleableState.Indeterminate
    else -> ToggleableState.Off
}
