package dev.pranav.applock.data.manager

import dev.pranav.applock.data.repository.BackendImplementation as Backend

fun main() {
    fun select(allowed: Boolean, monitoring: Boolean, accessibility: Boolean, enabled: Boolean = true) =
        selectAutoBackend(enabled, allowed, monitoring, accessibility)

    val switchSequence = listOf(
        select(allowed = true, monitoring = false, accessibility = true),
        select(allowed = true, monitoring = true, accessibility = true),
        select(allowed = false, monitoring = true, accessibility = true),
        select(allowed = true, monitoring = false, accessibility = true),
        select(allowed = true, monitoring = true, accessibility = true),
    )
    check(switchSequence == listOf(
        Backend.ACCESSIBILITY, Backend.SHIZUKU, Backend.ACCESSIBILITY,
        Backend.ACCESSIBILITY, Backend.SHIZUKU,
    )) { switchSequence }

    // A connected/authorized binder does not take over until task reading succeeds.
    check(select(allowed = true, monitoring = false, accessibility = false) == null)
    check(select(allowed = true, monitoring = false, accessibility = true) == Backend.ACCESSIBILITY)
    check(select(allowed = true, monitoring = true, accessibility = false) == Backend.SHIZUKU)

    // A stale monitoring flag cannot win after binder loss, revoked permission, or app protection disabled.
    check(select(allowed = false, monitoring = true, accessibility = false) == null)
    check(select(allowed = true, monitoring = true, accessibility = true, enabled = false) == null)

    val bits = listOf(false, true)
    for (enabled in bits) for (allowed in bits) for (monitoring in bits) for (accessibility in bits) {
        val state = select(allowed, monitoring, accessibility, enabled)
        check(state != Backend.AUTO && state != Backend.USAGE_STATS)
        if (state == Backend.SHIZUKU) check(enabled && allowed && monitoring)
        if (state == Backend.ACCESSIBILITY) check(enabled && accessibility && !(allowed && monitoring))
    }
    println("PASS: Shizuku ready → lost → recovered; failover, inactive, and all 16 readiness combinations")
}
