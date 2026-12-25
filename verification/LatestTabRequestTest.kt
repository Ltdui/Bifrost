package com.aistra.hail.ui.main
fun main() {
    val q = LatestTabRequest()
    val a = TabRequest(1, true, false)
    val b = TabRequest(2, true, true)
    val c = TabRequest(3, false, false)
    check(q.offer(a))
    check(!q.offer(b))
    check(!q.offer(c))
    check(q.take() == c)
    check(q.take() == null)
    check(q.offer(b))
    q.clear()
    check(q.take() == null)
    check(q.offer(a))
    check(q.take() == a)
    println("9 latest-tab coalescing assertions passed")
}
