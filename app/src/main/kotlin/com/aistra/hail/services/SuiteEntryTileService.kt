package com.aistra.hail.services

import android.annotation.SuppressLint
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.aistra.hail.utils.SuiteEntrypoints

abstract class SuiteEntryTileService(private val destinationAction: String) : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateState()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        updateState()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            unlockAndRun { openPage() }
        } else {
            openPage()
        }
    }

    private fun updateState() {
        // This is an "open" action, not a reflection of the feature's enabled state.
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openPage() {
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(SuiteEntrypoints.pendingActivity(this, destinationAction))
        } else {
            startActivityAndCollapse(SuiteEntrypoints.intent(this, destinationAction))
        }
    }
}

class OpenFreezeTileService : SuiteEntryTileService(SuiteEntrypoints.OPEN_FREEZE)
class OpenFirewallTileService : SuiteEntryTileService(SuiteEntrypoints.OPEN_FIREWALL)
class OpenAppLockTileService : SuiteEntryTileService(SuiteEntrypoints.OPEN_APP_LOCK)
