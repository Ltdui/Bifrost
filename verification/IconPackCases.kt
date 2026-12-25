package com.aistra.hail.utils

fun main() {
    val pack = IconPackIndex()
    pack.add("ComponentInfo{fixture.app/.Second}", "second")
    pack.add("ComponentInfo{fixture.app/fixture.app.Main}", "@drawable/primary")
    pack.add("fixture.app", "@mipmap/package_default")
    pack.add("ComponentInfo{fixture.application/.Main}", "neighbor")
    pack.add("fixture.empty", "")
    pack.add("ComponentInfo{fixture.app/.Main}", "duplicate_ignored")
    check(pack.candidates("fixture.app", "fixture.app.Main") == listOf("primary", "package_default", "second"))
    check(pack.candidates("fixture.app", ".Main") == listOf("primary", "package_default", "second"))
    check(pack.candidates("fixture.app", null) == listOf("package_default", "second"))
    check(pack.candidates("fixture.app", ".Missing") == listOf("package_default", "second"))
    check(pack.candidates("fixture.app", ".Second") == listOf("second", "package_default"))
    check(pack.candidates("fixture.application", ".Main") == listOf("neighbor"))
    check(pack.candidates("fixture", null).isEmpty())
    check(pack.candidates("fixture.empty", null).isEmpty())
    check(IconPackIndex().candidates("fixture.app", ".Main").isEmpty())
    println("9 icon-pack mapping checks passed")
}
