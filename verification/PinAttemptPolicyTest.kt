package dev.pranav.applock.features.lockscreen.ui

fun main() {
    var attempts = 0
    val validate: (String) -> Boolean = { attempts++; it == "7391" || it == "173910" }
    for (pin in listOf("", "7", "73", "739")) {
        check(submitPin(pin, 4, validate) == PinAttemptResult.INCOMPLETE)
    }
    check(attempts == 0)
    check(submitPin("7391", 4, validate) == PinAttemptResult.ACCEPTED)
    check(submitPin("8888", 4, validate) == PinAttemptResult.REJECTED)
    check(submitPin("173910", 4, validate) == PinAttemptResult.ACCEPTED)
    check(attempts == 3)

    val claim = LockRequestClaim()
    var pending = "active"
    val consume: (String) -> Boolean = { request ->
        (pending == request).also { if (it) pending = "" }
    }
    check(!claim.claim("stale", "test.protected", consume))
    check(claim.claim("active", "test.protected", consume))
    check(pending.isEmpty())
    check(claim.claim("active", "test.protected", consume)) // configuration recreation
    check(!claim.claim("active", "test.other", consume))
    check(!LockRequestClaim().claim("active", "test.protected", consume)) // new process/session
    pending = "replacement"
    check(!claim.claim("replacement", "test.protected", consume))
    check(LockRequestClaim().claim("replacement", "test.protected", consume))
    println("PASS: PIN length and authentication checks; scoped request retention and stale request rejection.")
}
