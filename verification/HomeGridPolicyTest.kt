package com.aistra.hail.ui.home

fun main() {
    val group = listOf(HomeAppState.Frozen, HomeAppState.Active, HomeAppState.Frozen, HomeAppState.Unavailable)
    check(homeGridCounts(group) == HomeCounts(4, 2, 1))
    check(homeGridCounts(emptyList()) == HomeCounts())
    check(group.count { HomeFilter.All.matches(it) } == 4)
    check(group.count { HomeFilter.Frozen.matches(it) } == 2)
    check(group.count { HomeFilter.Active.matches(it) } == 1)
    check(HomeFilter.Active.matches(HomeAppState.Unavailable).not())
    check(HomeFilter.Frozen.matches(HomeAppState.Unavailable).not())
    check(homeGridColumns(393, 1f, false) == 4)
    check(homeGridColumns(320, 1f, false) == 3)
    check(homeGridColumns(800, 1f, false) == 8)
    check(homeGridColumns(393, 1.5f, false) == 3)
    check(homeGridColumns(320, 2f, false) == 2)
    check(homeGridColumns(393, 1f, true) == 5)
    println("13 Home grid checks passed")
}
