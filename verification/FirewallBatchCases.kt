package com.aistra.hail.firewall

fun main() {
    val a = "test.mock.alpha"
    val b = "test.mock.beta"
    val n = "test.mock.stays"
    val start = mapOf(a to MOBILE_RULE, b to ALL_NETWORK_RULES, n to WIFI_RULE)
    val add = applyNetworkRules(start, listOf(a, a, b, "not-safe/app"), ALL_NETWORK_RULES, true)
    check(add.changed == 1)
    check(add.rules[a] == ALL_NETWORK_RULES)
    check(add.rules[b] == ALL_NETWORK_RULES)
    check(add.rules[n] == WIFI_RULE)
    check("not-safe/app" !in add.rules)
    check(start[a] == MOBILE_RULE)
    val allowMobile = applyNetworkRules(add.rules, listOf(a, b), MOBILE_RULE, false)
    check(allowMobile.changed == 2)
    check(allowMobile.rules.values.all { it == WIFI_RULE })
    val allowAll = applyNetworkRules(add.rules, listOf(a, b), ALL_NETWORK_RULES, false)
    check(allowAll.changed == 2)
    check(allowAll.rules == mapOf(n to WIFI_RULE))
    check(applyNetworkRules(start, listOf(a,b), 8, true) == NetworkRulesChange(start, 0))
    check(applyNetworkRules(start, listOf(a,b), 4, true) == NetworkRulesChange(start, 0))
    check(applyNetworkRules(start, listOf(a,b), 0, false) == NetworkRulesChange(start, 0))
    check(applyNetworkRules(start, emptyList(), ALL_NETWORK_RULES, true) == NetworkRulesChange(start, 0))
    for (current in 0..ALL_NETWORK_RULES) {
        val fullySelected = networkRuleSelected(current, ALL_NETWORK_RULES)
        check(fullySelected == (current == ALL_NETWORK_RULES))
        check(setNetworkMask(current, ALL_NETWORK_RULES, !fullySelected) ==
            if (fullySelected) 0 else ALL_NETWORK_RULES)
    }
    println("22 firewall batch and checkbox-state checks passed.")
}
