package com.aistra.hail.utils

/** Pure single-flight refresh policy. Caller serializes access. */
internal class CatalogRefreshPolicy(private val maxAgeMs: Long = 30_000L) {
    private var generation = 0L
    private var completedGeneration = -1L
    private var loadedAt = Long.MIN_VALUE
    var running = false
        private set

    fun invalidate() { generation++ }
    fun begin(now: Long, force: Boolean): Long? {
        if (force) invalidate()
        if (running) return null
        if (completedGeneration == generation && loadedAt != Long.MIN_VALUE &&
            now - loadedAt in 0 until maxAgeMs) return null
        running = true
        return generation
    }

    /** Return next ticket only if something changed while the previous scan was running. */
    fun finish(ticket: Long, now: Long, success: Boolean): Long? {
        if (success) {
            completedGeneration = ticket
            loadedAt = now
        }
        if (generation != ticket) return generation
        running = false
        return null
    }
}
