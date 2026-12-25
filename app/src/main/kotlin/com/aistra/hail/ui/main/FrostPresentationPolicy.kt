package com.aistra.hail.ui.main

import com.aistra.hail.firewall.FirewallMode

internal enum class VpnConsentUi { Checking, Needed, Granted, Unknown }

/** A setup affordance, never authorization for starting a VPN. */
internal fun showVpnSetup(fallback: Boolean, consent: VpnConsentUi, mode: FirewallMode): Boolean =
    fallback && when {
        mode == FirewallMode.NEED_CONSENT -> true
        consent == VpnConsentUi.Granted || consent == VpnConsentUi.Checking -> false
        consent == VpnConsentUi.Needed -> true
        else -> mode != FirewallMode.VPN && mode != FirewallMode.VPN_WITH_STALE_RULES
    }

/** Hide routine healthy backend labels but retain real warnings / application progress. */
internal fun showFirewallStatus(mode: FirewallMode, enabled: Boolean, onList: Boolean): Boolean = when (mode) {
    FirewallMode.SHIZUKU, FirewallMode.VPN, FirewallMode.NO_RULES -> false
    FirewallMode.OFF -> enabled || onList
    else -> true
}

/** Keep the label slot measured, moving only the icon's render translation. */
internal fun navIconOffset(height: Int, iconTop: Int, iconHeight: Int, selected: Boolean, hasLabel: Boolean): Float =
    if (height <= 0 || iconHeight <= 0 || (selected && hasLabel)) 0f
    else (height - iconHeight) / 2f - iconTop
