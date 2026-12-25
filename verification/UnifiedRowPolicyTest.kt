package com.aistra.hail.ui.apps

fun main() {
    var checks = 0
    fun verify(value: Boolean) { check(value); checks++ }
    // All independent combinations: freeze/lock and none/Wi-Fi/mobile/both network rules.
    for (frozen in listOf(false, true)) for (locked in listOf(false, true))
        for (mask in 0..3) for (eligible in listOf(false, true)) {
            verify(matchesUnifiedFilter(FreezeState.All, frozen, locked, mask, eligible))
            verify(matchesUnifiedFilter(FreezeState.Frozen, frozen, locked, mask, eligible) == frozen)
            verify(matchesUnifiedFilter(FreezeState.Active, frozen, locked, mask, eligible) == !frozen)
            verify(matchesUnifiedFilter(FreezeState.Locked, frozen, locked, mask, eligible) == locked)
            verify(matchesUnifiedFilter(FreezeState.Unlocked, frozen, locked, mask, eligible) == !locked)
            verify(matchesUnifiedFilter(FreezeState.NetworkBlocked, frozen, locked, mask, eligible) == (mask != 0))
            verify(matchesUnifiedFilter(FreezeState.NetworkAllowed, frozen, locked, mask, eligible) == (mask == 0 && eligible))
            verify(!matchesUnifiedFilter(FreezeState.None, frozen, locked, mask, eligible))
        }
    for (filter in FreezeState.entries) {
        verify(canReuseUnifiedProjection(filter, emptySet(), emptySet()) ==
            (filter in setOf(FreezeState.All, FreezeState.Frozen, FreezeState.Active, FreezeState.None)))
        verify(!canReuseUnifiedProjection(filter, setOf("missing.app"), emptySet()))
    }
    for (resumed in listOf(false, true)) for (configured in listOf(false, true)) for (epoch in 0..2)
        verify(managementRequestCurrent(resumed, 1, epoch, configured) == (resumed && configured && epoch == 1))
    println("$checks unified filter, projection and authorization epoch checks passed")
}
