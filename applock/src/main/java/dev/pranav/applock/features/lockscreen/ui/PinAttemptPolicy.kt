package dev.pranav.applock.features.lockscreen.ui

internal enum class PinAttemptResult { INCOMPLETE, ACCEPTED, REJECTED }

/** A short entry is not an authentication attempt and must not be cleared. */
internal inline fun submitPin(
    pin: String,
    minLength: Int,
    validate: (String) -> Boolean,
): PinAttemptResult = when {
    pin.length < minLength -> PinAttemptResult.INCOMPLETE
    validate(pin) -> PinAttemptResult.ACCEPTED
    else -> PinAttemptResult.REJECTED
}

/** Bind an already-consumed request to this activity session, not to a saved-state Bundle. */
internal class LockRequestClaim {
    private var claimedRequest: Pair<String, String>? = null

    fun claim(id: String, packageName: String, consume: (String) -> Boolean): Boolean {
        val request = id to packageName
        if (claimedRequest == request) return true
        if (claimedRequest != null || !consume(id)) return false
        claimedRequest = request
        return true
    }
}
