package com.aistra.hail.ui.home

fun main() {
    val self = "com.aistra.hail.suitepreview"
    check(isQuickFreezeTarget("com.example.active", self, false) { true })
    check(!isQuickFreezeTarget("com.example.frozen", self, false) { false })
    check(!isQuickFreezeTarget("com.example.uninstalled", self, false) { false })
    check(!isQuickFreezeTarget("com.example.whitelisted", self, true) { error("must not query protected app") })
    check(!isQuickFreezeTarget(self, self, false) { error("must not query own package") })
    println("5 quick-freeze target cases passed: eligible, already frozen, missing, whitelisted, and own package.")
}
