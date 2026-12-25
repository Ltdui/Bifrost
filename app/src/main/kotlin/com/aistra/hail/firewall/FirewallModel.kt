package com.aistra.hail.firewall

internal enum class FirewallMode {
    OFF, STARTING, NO_RULES, SHIZUKU, VPN, VPN_WITH_STALE_RULES, NEED_CONSENT,
    OTHER_VPN, FALLBACK_OFF, CLEANUP_PENDING, ERROR,
}

internal fun bootNeedsFirewall(enabled: Boolean, cleanupPending: Boolean): Boolean =
    enabled || cleanupPending

internal val safePackageName = Regex("[A-Za-z][A-Za-z0-9_]*(?:[.][A-Za-z][A-Za-z0-9_]*)+")

internal const val WIFI_RULE = 1
internal const val MOBILE_RULE = 2
internal const val ALL_NETWORK_RULES = WIFI_RULE or MOBILE_RULE
private const val LEGACY_ROAMING_RULE = 4
private const val LEGACY_NETWORK_RULES = ALL_NETWORK_RULES or LEGACY_ROAMING_RULE

/** Roaming is cellular data. Unknown or mixed paths still use the strictest rule. */
internal fun networkPathMask(wifi: Boolean, cellular: Boolean): Int =
    ((if (wifi) WIFI_RULE else 0) or (if (cellular) MOBILE_RULE else 0))
        .takeIf { it != 0 } ?: ALL_NETWORK_RULES

internal fun deniedOn(mask: Int, availablePaths: Int): Boolean =
    mask and (if (availablePaths == 0) ALL_NETWORK_RULES else availablePaths) != 0

internal fun parseRule(entry: String): Pair<String, Int>? {
    val name = entry.substringBefore(':')
    val mask = entry.substringAfter(':', "").toIntOrNull() ?: return null
    if (!safePackageName.matches(name) || mask !in 1..LEGACY_NETWORK_RULES) return null
    // Preserve existing protection: a roaming-only rule becomes a mobile-data rule.
    val roaming = if (mask and LEGACY_ROAMING_RULE != 0) MOBILE_RULE else 0
    return name to ((mask and ALL_NETWORK_RULES) or roaming)
}

internal fun networkRuleSelected(current: Int, requested: Int): Boolean =
    requested != 0 && (current and requested) == requested

internal fun setNetworkMask(current: Int, requested: Int, selected: Boolean): Int =
    if (selected) current or requested else current and requested.inv()

internal fun flipNetworkRule(rules: Map<String, Int>, pkg: String, mask: Int): Map<String, Int> =
    applyNetworkRules(rules, listOf(pkg), mask, !networkRuleSelected(rules[pkg] ?: 0, mask)).rules

internal data class NetworkRulesChange(val rules: Map<String, Int>, val changed: Int)

internal fun applyNetworkRules(
    current: Map<String, Int>, eligiblePackages: Collection<String>, mask: Int, blocked: Boolean,
): NetworkRulesChange {
    if (mask !in 1..ALL_NETWORK_RULES) return NetworkRulesChange(current, 0)
    val next = current.toMutableMap()
    var changed = 0
    eligiblePackages.distinct().filter(safePackageName::matches).forEach { pkg ->
        val old = next[pkg] ?: 0
        val update = setNetworkMask(old, mask, blocked)
        if (old != update) {
            changed++
            if (update == 0) next.remove(pkg) else next[pkg] = update
        }
    }
    return NetworkRulesChange(next, changed)
}
