package com.aistra.hail.ui.main

/** At most one navigation dispatch per display frame; the newest intent wins. */
internal data class TabRequest(val destination: Int, val movingLeft: Boolean, val swipe: Boolean)
internal class LatestTabRequest {
    private var pending: TabRequest? = null
    fun offer(request: TabRequest): Boolean {
        val schedule = pending == null
        pending = request
        return schedule
    }
    fun take(): TabRequest? = pending.also { pending = null }
    fun clear() { pending = null }
}
