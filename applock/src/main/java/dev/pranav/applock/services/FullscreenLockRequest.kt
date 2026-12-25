package dev.pranav.applock.services

import java.util.UUID

/** A single, one-shot launch request shared by the service and activity on the main thread. */
internal object FullscreenLockRequest {
    const val EXTRA_REQUEST_ID = "fullscreen_lock_request_id"

    private var pending: String? = null

    fun issue(): String = UUID.randomUUID().toString().also { pending = it }

    fun consume(id: String): Boolean {
        if (pending != id) return false
        pending = null
        return true
    }

    fun clear() {
        pending = null
    }
}
