package dev.pranav.applock.features.lockscreen.ui

fun main() {
    var count = 0
    fun verify(v: Boolean) { check(v); count++ }
    for (pending in listOf(null) + (0..20).map { it })
        for (length in 0..20) for (resumed in listOf(false,true)) for (allowed in listOf(false,true)) {
            verify(mayCompletePinFeedback(pending, length, resumed, allowed) ==
                (pending != null && pending == length && length >= 4 && resumed && allowed))
        }
    verify(pinIndicatorDuration(false) == 600)
    verify(pinIndicatorDuration(true) in 100..180)
    println("$count final PIN effect and invalid/stale submission cases passed")
}
