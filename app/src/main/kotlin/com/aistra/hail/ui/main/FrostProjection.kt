package com.aistra.hail.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aistra.hail.utils.ProjectionCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class VisibleProjection<V>(val value: V?, val current: Boolean)

/** Keep the previous projection painted while a changed query is evaluated off-main.
 * Only an exact matching projection is actionable. A cancelled calculation cannot publish. */
@Composable
internal fun <K : Any, V : Any> frostProjection(
    key: K,
    cache: ProjectionCache<K, V>,
    calculate: suspend (K) -> V,
    compatibleFallback: (old: K, incoming: K) -> Boolean = { _, _ -> false },
): VisibleProjection<V> {
    val exact = remember(key) { cache.get(key) }
    var last by remember {
        mutableStateOf<Pair<K, V>?>(exact?.let { key to it } ?: cache.mostRecentMatching { old ->
            compatibleFallback(old, key)
        })
    }
    LaunchedEffect(key) {
        val next = exact ?: withContext(Dispatchers.Default) { calculate(key) }
        if (exact == null) cache.put(key, next)
        last = key to next
    }
    return VisibleProjection(exact ?: last?.second, exact != null || last?.first == key)
}
