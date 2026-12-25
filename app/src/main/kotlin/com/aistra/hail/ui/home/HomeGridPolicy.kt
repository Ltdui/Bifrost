package com.aistra.hail.ui.home

internal enum class HomeFilter { All, Frozen, Active }
internal enum class HomeAppState { Frozen, Active, Unavailable }
internal data class HomeCounts(val all: Int = 0, val frozen: Int = 0, val active: Int = 0)
internal data class HomeGridState(val filter: HomeFilter = HomeFilter.All, val counts: HomeCounts = HomeCounts(), val visible: Int = 0)

internal fun HomeFilter.matches(state: HomeAppState): Boolean = when (this) {
    HomeFilter.All -> true
    HomeFilter.Frozen -> state == HomeAppState.Frozen
    HomeFilter.Active -> state == HomeAppState.Active
}

internal fun homeGridCounts(states: Iterable<HomeAppState>): HomeCounts {
    var all = 0
    var frozen = 0
    var active = 0
    for (state in states) {
        all++
        if (state == HomeAppState.Frozen) frozen++
        if (state == HomeAppState.Active) active++
    }
    return HomeCounts(all, frozen, active)
}

internal fun homeGridColumns(widthDp: Int, fontScale: Float, compact: Boolean): Int {
    val cell = (if (compact) 72f else 86f) * fontScale.coerceIn(1f, 2f)
    return (widthDp / cell).toInt().coerceIn(2, if (compact) 10 else 8)
}

internal enum class HomeProjectionDecision { RetainInFlight, ReusePresentation, Compute }
internal fun homeProjectionDecision(sameRequest: Boolean, active: Boolean,
    completedMatches: Boolean, searching: Boolean): HomeProjectionDecision = when {
    sameRequest && active -> HomeProjectionDecision.RetainInFlight
    completedMatches && !active && !searching -> HomeProjectionDecision.ReusePresentation
    else -> HomeProjectionDecision.Compute
}
