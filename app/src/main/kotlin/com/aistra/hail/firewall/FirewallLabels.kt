package com.aistra.hail.firewall

import com.aistra.hail.R

internal val FirewallMode.label: Int get() = when (this) {
    FirewallMode.OFF -> R.string.hail_fw_off
    FirewallMode.STARTING -> R.string.hail_fw_starting
    FirewallMode.NO_RULES -> R.string.hail_fw_no_rules
    FirewallMode.SHIZUKU -> R.string.hail_fw_shizuku
    FirewallMode.VPN -> R.string.hail_fw_vpn
    FirewallMode.VPN_WITH_STALE_RULES -> R.string.hail_fw_stale
    FirewallMode.NEED_CONSENT -> R.string.hail_fw_consent
    FirewallMode.OTHER_VPN -> R.string.hail_fw_other_vpn
    FirewallMode.FALLBACK_OFF -> R.string.hail_fw_fallback_off
    FirewallMode.CLEANUP_PENDING -> R.string.hail_fw_cleanup
    FirewallMode.ERROR -> R.string.hail_fw_error
}
