package com.aistra.hail.ui.frost

import dev.pranav.appintro.motion.SpringOutlinedButton
import dev.pranav.appintro.motion.SpringSwitch
import dev.pranav.appintro.motion.SpringTextButton
import dev.pranav.appintro.motion.springTriStateToggleable

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.aistra.hail.HailApp.Companion.app
import com.aistra.hail.R
import com.aistra.hail.firewall.*
import dev.pranav.applock.SingleAppLockActivity

@Composable
internal fun SuiteAppControls(pkg: String, revision: Int, onFirewall: () -> Unit, onLock: () -> Unit) {
    val context = LocalContext.current
    var policy by remember(pkg, revision) { mutableStateOf(FirewallPrefs.policy(context)) }
    val mode by FirewallPrefs.mode.collectAsStateWithLifecycle()
    val canChange = remember(pkg, revision) { FirewallPrefs.canEditRule(context, pkg) }
    val canLock = remember(pkg, revision) { SingleAppLockActivity.isEligible(context, pkg) }
    var error by remember(pkg, revision) { mutableStateOf(false) }
    val locked = remember(pkg, revision) { app.appLockRepository.isAppLocked(pkg) }
    val protectionOn = remember(revision) { app.appLockRepository.isProtectEnabled() }
    val colors = MaterialTheme.colorScheme

    Surface(color = colors.surfaceContainer, contentColor = colors.onSurface, shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.hail_fw_title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium)
            Text(stringResource(when {
                !canChange -> R.string.suite_firewall_unsupported
                !policy.enabled -> R.string.suite_firewall_saved_off
                else -> mode.label
            }), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (canChange) {
                listOf(WIFI_RULE to R.string.hail_fw_wifi, MOBILE_RULE to R.string.hail_fw_mobile,
                    ALL_NETWORK_RULES to R.string.hail_fw_all_networks).forEach { (bits, title) ->
                    val state = ruleState(policy.rules[pkg] ?: 0, bits)
                    val change = {
                        error = !FirewallPrefs.toggleRule(context, pkg, bits)
                        policy = FirewallPrefs.policy(context)
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .springTriStateToggleable(state, role = Role.Checkbox, onClick = change),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(title))
                            Text(stringResource(when (state) {
                                ToggleableState.On -> R.string.hail_fw_blocked
                                ToggleableState.Indeterminate -> R.string.hail_fw_partially_blocked
                                ToggleableState.Off -> R.string.hail_fw_allowed
                            }),
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        if (bits == ALL_NETWORK_RULES) TriStateCheckbox(state, onClick = null)
                        else SpringSwitch(state == ToggleableState.On, onCheckedChange = null)
                    }
                }
            }
            if (error) Text(stringResource(R.string.hail_fw_write_error), color = colors.error)
            SpringTextButton(onClick = onFirewall, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.suite_manage_firewall))
            }
        }
    }
    if (canLock) Surface(color = colors.surfaceContainer, contentColor = colors.onSurface,
        shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.frost_app_lock), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium)
            Text(stringResource(if (locked) R.string.suite_lock_selected else R.string.suite_lock_not_selected),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (locked && !protectionOn) Text(stringResource(R.string.suite_lock_paused),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            SpringOutlinedButton(onClick = onLock, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.suite_manage_lock))
            }
        }
    }
}
