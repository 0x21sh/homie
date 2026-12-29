package com.m57.hermescontrol.tile

import android.annotation.SuppressLint
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.m57.hermescontrol.livecall.LiveCallEntryActivity

class LiveCallTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { launchCall() } else launchCall()
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated") // PendingIntent overload starts at API 34.
    private fun launchCall() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(LiveCallEntryActivity.pendingIntent(this))
        } else {
            startActivityAndCollapse(LiveCallEntryActivity.intent(this))
        }
    }
}
