package com.aistra.hail.ui.apps

fun main() {
    check(batchFeatureActions(UnifiedFeature.Freeze) == listOf(BatchFeatureAction.Freeze, BatchFeatureAction.Unfreeze))
    check(batchFeatureActions(UnifiedFeature.Lock) == listOf(BatchFeatureAction.EnableLock, BatchFeatureAction.DisableLock))
    check(batchFeatureActions(UnifiedFeature.Network) == listOf(BatchFeatureAction.BlockInternet, BatchFeatureAction.AllowInternet, BatchFeatureAction.NetworkOptions))
    val full = UnifiedFeature.entries.flatMap(::batchFeatureActions)
    check(full.size == 7 && full.toSet() == BatchFeatureAction.entries.toSet())
    // Browse, HomeList and empty selection never expose the header actions.
    var visibilityChecks = 0
    for (batch in listOf(false, true)) for (count in -1..100) {
        check(showBatchHeaderActions(batch, count) == (batch && count > 0))
        visibilityChecks++
    }
    // Selection lifecycle: enter, select, add, deselect, exit, browse with stale count.
    check(!showBatchHeaderActions(false, 0))
    check(!showBatchHeaderActions(true, 0))
    check(showBatchHeaderActions(true, 1))
    check(showBatchHeaderActions(true, 2))
    check(!showBatchHeaderActions(true, 0))
    check(!showBatchHeaderActions(false, 2))
    println("${visibilityChecks + 6} batch header visibility cases passed")
    val all = listOf("a", "b", "c", "d")
    fun subset(mask: Int) = all.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet()
    var tested = 0
    for (selectedMask in 0..15) for (shownMask in 0..15) {
        val selected = subset(selectedMask)
        val shown = subset(shownMask)
        val next = toggleShownBatchSelection(selected, shown)
        check(next - shown == selected - shown)
        check(if (selected.containsAll(shown)) next.intersect(shown).isEmpty() else next.containsAll(shown))
        if (shown.isEmpty()) check(next == selected)
        for (batch in listOf(false, true)) {
            check(batchMenuCurrent(batch, selected, shown) == (batch && shown.isNotEmpty() && selected == shown))
        }
        tested++
    }
    println("7 grouped actions, $tested filtered selection combinations and ${tested*2} stale/empty batch menu checks passed")
}
