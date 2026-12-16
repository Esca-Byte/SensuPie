package com.sensupie.app.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.sensupie.app.data.PieStateRepository

class PieTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        PieStateRepository.init(applicationContext)
        PieStateRepository.updateSettings { it.copy(isPaused = !it.isPaused) }
        syncTile()
    }

    private fun syncTile() {
        PieStateRepository.init(applicationContext)
        val tile = qsTile ?: return
        val settings = PieStateRepository.settings.value
        val a11yOn = PieStateRepository.isAccessibilityEnabled(applicationContext)
        tile.state = when {
            !a11yOn -> Tile.STATE_UNAVAILABLE
            settings.isPaused -> Tile.STATE_INACTIVE
            else -> Tile.STATE_ACTIVE
        }
        tile.subtitle = when {
            !a11yOn -> "Off"
            settings.isPaused -> "Paused"
            else -> "Active"
        }
        tile.updateTile()
    }
}
