package com.jpn.app

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast

/** Transparent launcher-shortcut gateway; never opens the JPN main screen. */
class ShortcutActionActivity : Activity() {
    companion object {
        private const val VPN_REQUEST_CODE = 4182
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.action) {
            MainActivity.ACTION_SHORTCUT_CONNECT -> connect()
            MainActivity.ACTION_SHORTCUT_DISCONNECT -> {
                QuickSettingsTileService.stopVpnFromShortcut(applicationContext)
                finish()
            }
            else -> finish()
        }
    }

    private fun connect() {
        val consentIntent = VpnService.prepare(this)
        if (consentIntent != null) {
            startActivityForResult(consentIntent, VPN_REQUEST_CODE)
        } else {
            QuickSettingsTileService.startVpnFromShortcut(applicationContext)
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != VPN_REQUEST_CODE) return
        if (resultCode == RESULT_OK) {
            QuickSettingsTileService.startVpnFromShortcut(applicationContext)
        } else {
            Toast.makeText(applicationContext, "Разрешение Android VPN не предоставлено", Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
