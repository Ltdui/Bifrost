package com.aistra.hail.utils

fun main() {
    val p = CatalogRefreshPolicy()
    val first = p.begin(0, false)!!
    check(p.begin(1, false) == null)
    check(p.finish(first, 10, true) == null)
    check(!p.running)
    check(p.begin(11, false) == null)
    check(p.begin(29_999, false) == null)
    p.invalidate()
    val second = p.begin(30, false)!!
    check(second != first)
    p.invalidate()
    p.invalidate()
    check(p.begin(31, false) == null)
    val third = p.finish(second, 32, true)!!
    check(third > second && p.running)
    check(p.finish(third, 33, true) == null)
    check(p.begin(34, false) == null)
    val force = p.begin(34, true)!!
    check(p.finish(force, 35, false) == null)
    check(p.begin(36, false) != null)
    println("13 catalog single-flight, expiry, invalidation and retry assertions passed")
}
