package com.aistra.hail.ui.main
fun main() {
    val h = RouteHandoff()
    check(h.forDestination(1) == null)
    val a = h.begin(10, 1)
    check(h.forDestination(10) == a)
    check(h.forDestination(11) == null)
    val b = h.begin(11, 2)
    check(h.complete(a) == null)
    check(h.forDestination(11) == b)
    check(h.complete(b) == 2)
    check(h.complete(b) == null)
    val c = h.begin(12, 3)
    h.cancel()
    check(h.complete(c) == null)
    val d = h.begin(12, 3)
    check(d.generation > c.generation)
    check(h.complete(d) == 3)
    // All directed tab pairs, including Settings -> Apps, and a rapid third
    // request before a previous layout/animator reports readiness.
    var pairs = 0
    for (from in 0..2) for (to in 0..2) if (from != to) {
        val old = h.begin(from, from)
        val next = h.begin(to, to)
        check(h.complete(old) == null)
        check(h.forDestination(to) == next)
        check(h.complete(next) == to)
        pairs++
    }
    for (i in 0..99) {
        val first = h.begin(i%3, i%3)
        val second = h.begin((i+1)%3, (i+1)%3)
        val latest = h.begin((i+2)%3, (i+2)%3)
        check(h.complete(first) == null && h.complete(second) == null)
        check(h.complete(latest) == (i+2)%3)
    }
    println("10 original route readiness assertions, $pairs directed tab pairs and 100 interrupted sequences passed")
}
