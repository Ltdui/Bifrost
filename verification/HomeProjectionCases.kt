package com.aistra.hail.ui.home
fun main() {
    var n=0
    for (same in listOf(false,true)) for (active in listOf(false,true))
        for (completed in listOf(false,true)) for (search in listOf(false,true)) {
            val result=homeProjectionDecision(same,active,completed,search)
            check(result == if (same && active) HomeProjectionDecision.RetainInFlight
                else if (completed && !active && !search) HomeProjectionDecision.ReusePresentation
                else HomeProjectionDecision.Compute)
            // In-flight B may never overwrite a newly requested A that matches a
            // previous completed request; A must supersede B.
            if (!same && active && completed) check(result == HomeProjectionDecision.Compute)
            n++
        }
    println("$n Home projection deduplication and stale-job supersession cases passed")
}
