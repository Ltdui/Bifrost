package com.aistra.hail.ui.home

fun main() {
    var cases = 0
    val own = "test.bifrost"
    val protected = setOf(own, "test.launcher", "test.keyboard", "test.vpn", "test.admin", "test.shizuku")
    val normal = ManagedFreezeMetadata(installed = true, system = false, uid = 10643)
    fun compare(expected: Boolean, name: String = "test.app",
                metadata: ManagedFreezeMetadata? = normal, active: Boolean = true) {
        check(isManagedHoldFreezeTarget(name, protected, { metadata }, { active }) == expected)
        cases++
    }
    // Both lists hit the same long-press gate, while short-tap still filters whitelist.
    for (whitelisted in listOf(false, true)) {
        check(isQuickFreezeTarget("test.app", own, whitelisted) { true } == !whitelisted)
        compare(true)
        cases++
    }
    for (name in protected) {
        check(!isManagedHoldFreezeTarget(name, protected, { error("do not inspect protected") }, { error("do not inspect active state") }))
        cases++
    }
    compare(false, metadata = normal.copy(system = true))
    compare(false, metadata = normal.copy(uid = 9999))
    compare(true, metadata = normal.copy(uid = 10000))
    compare(false, metadata = normal.copy(installed = false))
    compare(false, metadata = null)
    compare(false, active = false)
    for (metadata in listOf(null, normal.copy(system = true), normal.copy(installed = false), normal.copy(uid = 0))) {
        check(!isManagedHoldFreezeTarget("test.app", protected, { metadata }) { error("do not check state until safe") })
        cases++
    }
    println("PASS: $cases managed hold-freeze and short-tap policy cases")
}
