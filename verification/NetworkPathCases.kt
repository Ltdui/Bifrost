package com.aistra.hail.firewall

fun main() {
    val pkg = "com.example.browser"
    val other = "com.example.reader"
    check(networkPathMask(true, false) == WIFI_RULE)
    check(networkPathMask(false, true) == MOBILE_RULE) // roaming is also cellular
    check(networkPathMask(true, true) == ALL_NETWORK_RULES)
    check(networkPathMask(false, false) == ALL_NETWORK_RULES)
    for (mask in 0..ALL_NETWORK_RULES) {
        check(deniedOn(mask, WIFI_RULE) == (mask and WIFI_RULE != 0))
        check(deniedOn(mask, MOBILE_RULE) == (mask and MOBILE_RULE != 0))
        check(deniedOn(mask, ALL_NETWORK_RULES) == (mask != 0))
        check(deniedOn(mask, 0) == (mask != 0))
        val toggle = flipNetworkRule(mapOf(pkg to mask, other to WIFI_RULE), pkg, ALL_NETWORK_RULES)
        check(toggle[other] == WIFI_RULE)
        check(toggle[pkg] == if (mask == ALL_NETWORK_RULES) null else ALL_NETWORK_RULES)
    }
    val legacy = mapOf(1 to 1, 2 to 2, 3 to 3, 4 to 2, 5 to 3, 6 to 2, 7 to 3)
    for ((old, canonical) in legacy) {
        check(parseRule("$pkg:$old") == (pkg to canonical))
    }
    check(parseRule("$pkg:8") == null)
    check(parseRule("$pkg:0") == null)
    check(parseRule("com.example.browser; whoami:7") == null)
    check(flipNetworkRule(mapOf(pkg to WIFI_RULE), pkg, WIFI_RULE).isEmpty())
    check(flipNetworkRule(mapOf(pkg to WIFI_RULE), pkg, MOBILE_RULE)[pkg] == ALL_NETWORK_RULES)
    check(flipNetworkRule(mapOf(pkg to ALL_NETWORK_RULES), pkg, MOBILE_RULE)[pkg] == WIFI_RULE)
    check(flipNetworkRule(emptyMap(), "invalid/app", ALL_NETWORK_RULES).isEmpty())
    println("42 network-path, migration and per-app toggle cases passed.")
}
