package dev.pranav.applock.services

fun main() {
    var n = 0
    fun verify(value: Boolean) { check(value); n++ }
    for (running in listOf(false,true)) for (interactive in listOf(false,true))
        for (interval in listOf(175L,250L)) {
            verify(foregroundPollDelay(running,interactive,interval) ==
                if (running && interactive) interval else null)
        }
    for (running in listOf(false,true)) for (interactive in listOf(false,true))
        for (locked in listOf(false,true)) for (generation in -1L..3L) for (current in -1L..3L)
            verify(usageMonitorCurrent(running,interactive,locked,generation,current) ==
                (running && interactive && !locked && generation == current))
    // An asleep monitor does not schedule its next periodic tick. Screen-on
    // reuses the unchanged active cadence; never infer a battery percentage.
    verify(foregroundPollDelay(true,false,175L)==null)
    verify(foregroundPollDelay(true,true,175L)==175L)
    verify(foregroundPollDelay(true,false,250L)==null)
    verify(foregroundPollDelay(true,true,250L)==250L)
    println("$n screen power, cadence and canceled timer generation cases passed")
}
