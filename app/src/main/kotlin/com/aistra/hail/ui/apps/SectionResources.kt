package com.aistra.hail.ui.apps

import com.aistra.hail.R

internal val UnifiedFeature.title: Int get() = when (this) {
    UnifiedFeature.Freeze -> R.string.suite_freeze
    UnifiedFeature.Lock -> R.string.frost_app_lock
    UnifiedFeature.Network -> R.string.hail_fw_title
}
internal val UnifiedFeature.icon: Int get() = when (this) {
    UnifiedFeature.Freeze -> R.drawable.ic_round_frozen
    UnifiedFeature.Lock -> R.drawable.ic_frost_app_lock
    UnifiedFeature.Network -> R.drawable.ic_frost_firewall
}
internal val UnifiedFeature.destination: Int get() = when (this) {
    UnifiedFeature.Freeze -> R.id.nav_apps
    UnifiedFeature.Lock -> R.id.nav_app_lock
    UnifiedFeature.Network -> R.id.nav_firewall
}
internal val FreezeState.label: Int get() = when (this) {
    FreezeState.Frozen -> R.string.frost_apps_frozen
    FreezeState.Active -> R.string.frost_apps_active
    FreezeState.Locked -> R.string.unified_locked
    FreezeState.Unlocked -> R.string.unified_unlocked
    FreezeState.NetworkBlocked -> R.string.unified_blocked
    FreezeState.NetworkAllowed -> R.string.unified_allowed
    else -> R.string.frost_apps_all
}

internal val SectionGlyph.drawable: Int get() = when (this) {
    SectionGlyph.Frozen -> R.drawable.ic_round_frozen
    SectionGlyph.Active -> R.drawable.ic_state_active
    SectionGlyph.Locked -> R.drawable.ic_state_lock_closed
    SectionGlyph.Unlocked -> R.drawable.ic_state_lock_open
    SectionGlyph.Blocked -> R.drawable.ic_state_firewall_blocked
    SectionGlyph.Allowed -> R.drawable.ic_frost_firewall
}
