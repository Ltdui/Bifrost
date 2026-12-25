package com.aistra.hail.ui.apps

/** Presentation policy isolated from Android APIs for host regression tests. */
internal enum class FreezeState { All, Frozen, Active, None, Locked, Unlocked, NetworkBlocked, NetworkAllowed }

internal fun matchesUnifiedFilter(filter: FreezeState, frozen: Boolean, locked: Boolean,
                                  mask: Int, networkEligible: Boolean): Boolean = when (filter) {
    FreezeState.All -> true
    FreezeState.Frozen -> frozen
    FreezeState.Active -> !frozen
    FreezeState.None -> false
    FreezeState.Locked -> locked
    FreezeState.Unlocked -> !locked
    FreezeState.NetworkBlocked -> mask != 0
    FreezeState.NetworkAllowed -> networkEligible && mask == 0
}

internal fun canReuseUnifiedProjection(filter: FreezeState, missingBefore: Set<String>, missingAfter: Set<String>) =
    filter in setOf(FreezeState.All, FreezeState.Frozen, FreezeState.Active, FreezeState.None) &&
        missingBefore == missingAfter

internal fun managementRequestCurrent(resumed: Boolean, currentEpoch: Int, requestEpoch: Int, configured: Boolean) =
    resumed && currentEpoch == requestEpoch && configured

internal enum class UnifiedFeature { Freeze, Lock, Network }

/** Feature groups preserve all seven existing batch choices; More stays in overflow. */
internal enum class BatchFeatureAction {
    Freeze, Unfreeze, EnableLock, DisableLock, BlockInternet, AllowInternet, NetworkOptions
}

internal fun batchFeatureActions(feature: UnifiedFeature): List<BatchFeatureAction> = when (feature) {
    UnifiedFeature.Freeze -> listOf(BatchFeatureAction.Freeze, BatchFeatureAction.Unfreeze)
    UnifiedFeature.Lock -> listOf(BatchFeatureAction.EnableLock, BatchFeatureAction.DisableLock)
    UnifiedFeature.Network -> listOf(BatchFeatureAction.BlockInternet, BatchFeatureAction.AllowInternet, BatchFeatureAction.NetworkOptions)
}

/** Select/deselect only the current filtered result; retain other selections. */
internal fun toggleShownBatchSelection(selected: Set<String>, shown: Set<String>): Set<String> =
    if (shown.isEmpty()) selected else if (selected.containsAll(shown)) selected - shown else selected + shown

internal fun batchMenuCurrent(batchMode: Boolean, current: Set<String>, snapshot: Set<String>): Boolean =
    batchMode && snapshot.isNotEmpty() && current == snapshot
