package com.aistra.hail.ui.main

import com.aistra.hail.firewall.FirewallMode

fun main() {
    var checks = 0
    fun verify(v: Boolean) { check(v); checks++ }
    for (fallback in listOf(false, true)) for (consent in VpnConsentUi.entries) for (mode in FirewallMode.entries) {
        val expected = fallback && (mode == FirewallMode.NEED_CONSENT || consent == VpnConsentUi.Needed ||
            (consent == VpnConsentUi.Unknown && mode !in setOf(FirewallMode.VPN, FirewallMode.VPN_WITH_STALE_RULES)))
        verify(showVpnSetup(fallback, consent, mode) == expected)
    }
    for (mode in FirewallMode.entries) for (enabled in listOf(false, true)) for (onList in listOf(false, true)) {
        val expected = mode !in setOf(FirewallMode.SHIZUKU, FirewallMode.VPN, FirewallMode.NO_RULES) &&
            (mode != FirewallMode.OFF || enabled || onList)
        verify(showFirewallStatus(mode, enabled, onList) == expected)
    }
    // Covers odd and even sizes, scaled density and icon-only modes.
    for (height in 45..110) for (icon in 16..32 step 4) for (top in 0..height-icon step 5)
        for (selected in listOf(false, true)) for (label in listOf(false, true)) {
            val offset = navIconOffset(height, top, icon, selected, label)
            verify(if (selected && label) offset == 0f else
                top + offset + icon / 2f == height / 2f)
        }
    verify(navIconOffset(0, 0, 24, false, true) == 0f)
    verify(navIconOffset(66, 0, 0, false, true) == 0f)
    println("$checks VPN setup, backend status and nav centering cases passed")
}
