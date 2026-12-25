package com.aistra.hail.firewall

fun main() {
    check(!bootNeedsFirewall(false, false))
    check(bootNeedsFirewall(true, false))
    check(bootNeedsFirewall(false, true))
    check(bootNeedsFirewall(true, true))
    check(safePackageName.matches("com.android.chrome"))
    check(safePackageName.matches("com.example.Test_12"))
    check(!safePackageName.matches("com.app; am start"))
    check(!safePackageName.matches("com.app\ncmd connectivity"))
    check(!safePackageName.matches("com..app"))
    check(!safePackageName.matches("https://com.app"))
    println("10 boot-policy and package-input checks passed")
}
