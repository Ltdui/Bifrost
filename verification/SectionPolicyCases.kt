package com.aistra.hail.ui.apps

fun main() {
    var count = 0
    fun verify(condition: Boolean) { check(condition); count++ }
    val states = mapOf(
        UnifiedFeature.Freeze to listOf(FreezeState.Frozen, FreezeState.Active),
        UnifiedFeature.Network to listOf(FreezeState.NetworkBlocked, FreezeState.NetworkAllowed),
        UnifiedFeature.Lock to listOf(FreezeState.Locked, FreezeState.Unlocked),
    )
    for (feature in UnifiedFeature.entries) {
        verify(sectionFilters(feature) == states.getValue(feature))
        for (filter in FreezeState.entries) {
            val expected = if (filter == FreezeState.All || filter in states.getValue(feature) ||
                (feature == UnifiedFeature.Freeze && filter == FreezeState.None)) filter else FreezeState.All
            verify(sectionFilter(feature, filter) == expected)
        }
        for (lock in listOf(false, true)) for (network in listOf(false, true)) for (mask in 0..3) {
            verify(sectionIncludes(feature, lock, network, mask) == when (feature) {
                UnifiedFeature.Freeze -> true
                UnifiedFeature.Lock -> lock
                UnifiedFeature.Network -> network || mask != 0
            })
        }
    }
    verify(states.values.flatten().toSet().size == 6)
    println("$count isolated section filter, eligibility and stale state cases passed")
}
