package com.kilomote.tv.widget

import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.lgcast.player.R
import com.kilomote.tv.data.TvStore
import com.kilomote.tv.net.WebOsClient

class KiloMoteTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val prefs = getSharedPreferences("webos", Context.MODE_PRIVATE)
        val tvName = TvStore.activeName(prefs)
        tile.label = tvName
        tile.icon = Icon.createWithResource(this, R.drawable.km_ic_power)
        tile.state = Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = "Checking…"
        tile.updateTile()

        Thread {
            val client = WebOsClient(this)
            val presence = client.probePresence(1500)
            val isOn = presence is WebOsClient.Presence.On
            tile.state = if (isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) {
                tile.subtitle = if (isOn) "On" else "Standby"
            }
            tile.updateTile()
        }.start()
    }

    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        val turningOff = tile.state == Tile.STATE_ACTIVE
        tile.state = if (turningOff) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = if (turningOff) "Standby" else "Waking…"
        }
        tile.updateTile()

        Thread {
            val client = WebOsClient(this)
            if (turningOff) client.turnOff() else client.sendWakeOnLan()
        }.start()
    }
}
