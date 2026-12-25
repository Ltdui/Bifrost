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

/** Hide the entire header action strip outside a nonempty batch selection. */
internal fun showBatchHeaderActions(batch: Boolean, selectedCount: Int): Boolean =
    batch && selectedCount > 0

/** Each destination has one action surface and independent status filters. */
internal fun sectionFilters(feature: UnifiedFeature): List<FreezeState> = when (feature) {
    UnifiedFeature.Freeze -> listOf(FreezeState.Frozen, FreezeState.Active)
    UnifiedFeature.Lock -> listOf(FreezeState.Locked, FreezeState.Unlocked)
    UnifiedFeature.Network -> listOf(FreezeState.NetworkBlocked, FreezeState.NetworkAllowed)
}
internal fun sectionFilter(feature: UnifiedFeature, filter: FreezeState): FreezeState =
    if (filter == FreezeState.All || filter in sectionFilters(feature) ||
        (feature == UnifiedFeature.Freeze && filter == FreezeState.None)) filter else FreezeState.All

internal fun sectionIncludes(feature: UnifiedFeature, lockEligible: Boolean,
                             networkEligible: Boolean, mask: Int): Boolean = when (feature) {
    UnifiedFeature.Freeze -> true
    UnifiedFeature.Lock -> lockEligible
    UnifiedFeature.Network -> networkEligible || mask != 0
}

/** A row's glyph tracks its confirmed or saved state, never an optimistic tap. */
internal enum class SectionGlyph { Frozen, Active, Locked, Unlocked, Blocked, Allowed }

internal fun sectionGlyph(feature: UnifiedFeature, frozen: Boolean, locked: Boolean,
                          networkMask: Int, networkConfirmed: Boolean, networkPending: Boolean): SectionGlyph =
    when (feature) {
        UnifiedFeature.Freeze -> if (frozen) SectionGlyph.Frozen else SectionGlyph.Active
        UnifiedFeature.Lock -> if (locked) SectionGlyph.Locked else SectionGlyph.Unlocked
        UnifiedFeature.Network -> if (networkMask != 0 || networkConfirmed || networkPending)
            SectionGlyph.Blocked else SectionGlyph.Allowed
    }
