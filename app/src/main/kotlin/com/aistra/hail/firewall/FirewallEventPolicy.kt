package com.aistra.hail.firewall

internal data class NetworkRuleFingerprint(
    val internet: Boolean,
    val wifi: Boolean,
    val cellular: Boolean,
    val vpn: Boolean,
    val validated: Boolean,
    val captivePortal: Boolean,
    val unmetered: Boolean,
    val notSuspended: Boolean,
)

internal fun reconcileCapabilityEvent(previous: NetworkRuleFingerprint?, current: NetworkRuleFingerprint,
                                     mode: FirewallMode, confirmed: Boolean): Boolean =
    previous != current || !confirmed ||
        (mode != FirewallMode.SHIZUKU && mode != FirewallMode.VPN && mode != FirewallMode.NO_RULES)

internal fun refreshFirewallNotification(previous: FirewallMode?, current: FirewallMode): Boolean =
    previous != current
