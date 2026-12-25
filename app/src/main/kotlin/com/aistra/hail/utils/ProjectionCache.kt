package com.aistra.hail.utils

/** Bounded, main-thread-independent presentation-only memoization. No Activity or View. */
internal class ProjectionCache<K : Any, V : Any>(private val limit: Int = 3) {
    private val entries = LinkedHashMap<K, V>(limit, .75f, true)
    @Synchronized fun get(key: K): V? = entries[key]
    /** Bounded read-only fallback for a recreated screen after catalog generation changes.
     * Never report this as an exact cache hit. */
    @Synchronized fun mostRecentMatching(predicate: (K) -> Boolean): Pair<K, V>? =
        entries.entries.lastOrNull { predicate(it.key) }?.let { it.key to it.value }

    @Synchronized fun put(key: K, value: V) {
        entries[key] = value
        while (entries.size > limit) entries.remove(entries.keys.first())
    }
}
