package com.aistra.hail.ui.main

/** Main-thread only. A stale pre-draw must not retarget the indicator after rapid navigation. */
internal data class RouteTicket(val generation: Long, val destination: Int, val selectedTab: Int)
internal class RouteHandoff {
    private var generation = 0L
    private var pending: RouteTicket? = null
    fun begin(destination: Int, tab: Int): RouteTicket =
        RouteTicket(++generation, destination, tab).also { pending = it }
    fun forDestination(destination: Int?): RouteTicket? = pending?.takeIf { it.destination == destination }
    fun complete(ticket: RouteTicket): Int? {
        if (pending != ticket) return null
        pending = null
        return ticket.selectedTab
    }
    fun cancel() { pending = null }
}
