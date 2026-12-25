package dev.pranav.applock.services

internal fun foregroundPollDelay(running: Boolean, interactive: Boolean, intervalMs: Long): Long? =
    if (running && interactive) intervalMs else null

internal fun usageMonitorCurrent(running: Boolean, interactive: Boolean, deviceLocked: Boolean,
                                 generation: Long, currentGeneration: Long): Boolean =
    running && interactive && !deviceLocked && generation == currentGeneration
