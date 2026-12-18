package com.jpn.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.jpn.app.vpn.XrayVpnService
import libXray.LibXray
import org.json.JSONArray
import org.json.JSONObject

/**
 * Quick Settings VPN tile. Launcher shortcuts call the same background
 * connect/disconnect implementation through the companion entry points.
 */
class QuickSettingsTileService : TileService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var stateReceiverRegistered = false

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == XrayVpnService.ACTION_STATE_CHANGED) {
                logTile("state broadcast received state=${intent.getStringExtra("state")}")
                refreshTile()
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        logTile("onStartListening")
        registerStateReceiver()
        refreshTile()
    }

    override fun onStopListening() {
        if (stateReceiverRegistered) {
            unregisterReceiver(stateReceiver)
            stateReceiverRegistered = false
            logTile("state receiver unregistered")
        }
        super.onStopListening()
    }

    private fun registerStateReceiver() {
        if (stateReceiverRegistered) return

        val filter = IntentFilter(XrayVpnService.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(stateReceiver, filter)
        }
        stateReceiverRegistered = true
        logTile("state receiver registered")
    }

    override fun onClick() {
        super.onClick()
        val preferences = getSharedPreferences(PREFS, MODE_PRIVATE)
        val state = preferences.getString(KEY_VPN_STATE, "disconnected")
        logTile("onClick state=$state")
        if (state == "connected" || state == "connecting") {
            stopVpnFromTile(preferences)
            return
        }

        Thread {
            val checkStartedAt = SystemClock.elapsedRealtime()
            logTile("onClick background: isXrayRunning begin")
            val xrayRunning = isXrayRunning()
            logTile("onClick background: isXrayRunning end running=$xrayRunning duration=${SystemClock.elapsedRealtime() - checkStartedAt}ms")
            if (xrayRunning) {
                mainHandler.post { stopVpnFromTile(preferences) }
            } else {
                mainHandler.post {
                    if (VpnService.prepare(this) != null) {
                        val consentIntent = Intent(this, MainActivity::class.java).apply {
                            action = MainActivity.ACTION_QUICK_SETTINGS_TOGGLE
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivityAndCollapse(consentIntent)
                    } else {
                        startVpnInBackground(applicationContext)
                    }
                }
            }
        }.start()
    }

    private fun stopVpnFromTile(preferences: SharedPreferences) {
        stopVpn(applicationContext, preferences)
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: run {
            logTile("refreshTile skipped: qsTile=null")
            return
        }
        val preferences = getSharedPreferences(PREFS, MODE_PRIVATE)
        val state = preferences.getString(KEY_VPN_STATE, "disconnected")
        val connected = state == "connected"
        val connecting = state == "connecting"
        val disconnecting = state == "disconnecting"
        val serverName = preferences.getString("vpn_server_name", "JPN")?.takeIf { it.isNotBlank() } ?: "JPN"
        tile.label = if (connected) serverName else "JPN"
        tile.icon = Icon.createWithResource(this, R.drawable.jpn_power_symbol)
        tile.state = if (connected || connecting) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                connected -> serverName
                connecting -> "Подключение…"
                disconnecting -> "Отключение…"
                state == "error" -> "Ошибка"
                else -> "Выключено"
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = when {
                connected -> "VPN подключён"
                connecting -> "VPN подключается"
                disconnecting -> "VPN отключается"
                state == "error" -> preferences.getString("vpn_message", "Ошибка VPN")
                else -> "VPN выключен"
            }
        }
        tile.updateTile()
        logTile("refreshTile updated state=$state connected=$connected connecting=$connecting server=$serverName")
    }

    private fun logTile(message: String) {
        JpnDiagnostics.record(this, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms $message")
    }

    companion object {
        private const val PREFS = "jpn_settings"
        private const val KEY_VPN_STATE = "vpn_state"

        @JvmStatic
        fun startVpnFromShortcut(context: Context) {
            startVpnInBackground(context.applicationContext)
        }

        @JvmStatic
        fun stopVpnFromShortcut(context: Context) {
            stopVpn(context.applicationContext)
        }

        private fun stopVpn(
            context: Context,
            preferences: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        ) {
            preferences.edit()
                .putString(KEY_VPN_STATE, "disconnecting")
                .putString("vpn_message", "Отключение…")
                .apply()
            XrayVpnService.stop(context)
        }

        private fun startVpnInBackground(context: Context) {
            Thread {
                val startupStartedAt = SystemClock.elapsedRealtime()
                JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=$startupStartedAt ms startVpnInBackground begin")
                val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                try {
                    val stateCheckStartedAt = SystemClock.elapsedRealtime()
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=$stateCheckStartedAt ms background isXrayRunning begin")
                    val alreadyRunning = isXrayRunning()
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms background isXrayRunning end running=$alreadyRunning duration=${SystemClock.elapsedRealtime() - stateCheckStartedAt}ms")
                    if (alreadyRunning) return@Thread
                    val nodesReadStartedAt = SystemClock.elapsedRealtime()
                    val savedNodes = preferences.getString("saved_nodes_json", null)
                        ?: throw IllegalStateException("Сначала добавь сервер в JPN")
                    val nodes = JSONArray(savedNodes)
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms saved nodes loaded count=${nodes.length()} duration=${SystemClock.elapsedRealtime() - nodesReadStartedAt}ms")
                    if (nodes.length() == 0) throw IllegalStateException("В JPN нет сохранённых серверов")

                    var selectedIndex = preferences.getInt("selected_node_index", -1)
                    if (selectedIndex !in 0 until nodes.length()) {
                        selectedIndex = 0
                        preferences.edit().putInt("selected_node_index", selectedIndex).apply()
                    }

                    var outbound = JSONObject(nodes.getJSONObject(selectedIndex).toString())
                    val serverName = outbound.optString("tag").ifBlank { "Сервер " + (selectedIndex + 1) }
                    preferences.edit().putString("vpn_server_name", serverName).apply()
                    val rawShareLink = outbound.optString("jpnRawShareLink")
                    if (rawShareLink.isNotBlank()) {
                        val conversionStartedAt = SystemClock.elapsedRealtime()
                        JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=$conversionStartedAt ms share-link conversion begin")
                        val parsedResponse = JSONObject(
                            LibXray.invoke(
                                JSONObject()
                                    .put("apiVersion", 3)
                                    .put("method", "convertShareLinksToXrayJson")
                                    .put("payload", JSONObject().put("text", rawShareLink))
                                    .toString()
                            )
                        )
                        if (!parsedResponse.optBoolean("success", false)) {
                            throw IllegalStateException("Не удалось подготовить выбранный сервер")
                        }
                        val parsedOutbounds = parsedResponse.optJSONObject("data")?.optJSONArray("outbounds")
                        if (parsedOutbounds == null || parsedOutbounds.length() == 0) {
                            throw IllegalStateException("Xray не вернул конфигурацию сервера")
                        }
                        outbound = JSONObject(parsedOutbounds.getJSONObject(0).toString())
                        JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms share-link conversion end duration=${SystemClock.elapsedRealtime() - conversionStartedAt}ms")
                    }

                    val configStartedAt = SystemClock.elapsedRealtime()
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=$configStartedAt ms buildXrayConfig begin")
                    val config = buildXrayConfig(context, outbound, preferences)
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms buildXrayConfig end duration=${SystemClock.elapsedRealtime() - configStartedAt}ms")
                    preferences.edit()
                        .putString(KEY_VPN_STATE, "connecting")
                        .putString("vpn_message", "Подключение…")
                        .apply()
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms vpn_state=connecting saved totalPreparation=${SystemClock.elapsedRealtime() - startupStartedAt}ms")
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms XrayVpnService.start begin")
                    XrayVpnService.start(context, config)
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms XrayVpnService.start returned")
                } catch (error: Exception) {
                    JpnDiagnostics.record(context, "JPN-TILE-DIAG", "t=${SystemClock.elapsedRealtime()}ms startup failed after ${SystemClock.elapsedRealtime() - startupStartedAt}ms: ${error.javaClass.simpleName}: ${error.message}", error)
                    preferences.edit()
                        .putString(KEY_VPN_STATE, "error")
                        .putString("vpn_message", error.message ?: "Не удалось запустить VPN")
                        .apply()
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(context, error.message ?: "Не удалось запустить VPN", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }

        private fun buildXrayConfig(
            context: Context,
            selectedOutbound: JSONObject,
            preferences: SharedPreferences
        ): String {
            val directOutbound = JSONObject()
                .put("tag", "jpn-direct")
                .put("protocol", "freedom")
                .put("settings", JSONObject())
            val outbounds = JSONArray()
                .put(JSONObject(selectedOutbound.toString()))
                .put(directOutbound)
            val config = JSONObject()
                .put("log", JSONObject().put("loglevel", "warning"))
                .put("outbounds", outbounds)
                .put("env", JSONObject().put("xray.location.asset", context.filesDir.absolutePath))

            if (preferences.getBoolean("site_routing_enabled", false)) {
                val domains = JSONArray()
                preferences.getString("site_direct_geosite", "").orEmpty()
                    .lineSequence().map { it.trim() }.filter { it.isNotBlank() }
                    .distinct().forEach { domains.put("geosite:$it") }
                preferences.getString("site_manual_domains", "").orEmpty()
                    .lineSequence().map { it.substringBefore("#").trim() }.filter { it.isNotBlank() }
                    .distinct().forEach { entry ->
                        val rule = when {
                            entry.startsWith("domain:", true) || entry.startsWith("full:", true) ||
                                entry.startsWith("regexp:", true) || entry.startsWith("geosite:", true) -> entry
                            else -> "domain:$entry"
                        }
                        domains.put(rule)
                    }
                val ips = JSONArray()
                preferences.getString("site_direct_geoip", "").orEmpty()
                    .lineSequence().map { it.trim() }.filter { it.isNotBlank() }
                    .distinct().forEach { ips.put("geoip:$it") }
                preferences.getString("site_manual_ips", "").orEmpty()
                    .lineSequence().map { it.substringBefore("#").trim() }.filter { it.isNotBlank() }
                    .distinct().forEach { ips.put(it) }

                if (domains.length() > 0 || ips.length() > 0) {
                    val bypassRules = JSONArray()
                    if (domains.length() > 0) {
                        bypassRules.put(JSONObject().put("type", "field").put("domain", domains).put("outboundTag", "jpn-direct"))
                    }
                    if (ips.length() > 0) {
                        bypassRules.put(JSONObject().put("type", "field").put("ip", ips).put("outboundTag", "jpn-direct"))
                    }
                    config.put("routing", JSONObject().put("domainStrategy", "AsIs").put("rules", bypassRules))
                }
            }
            return config.toString()
        }

        private fun isXrayRunning(): Boolean = runCatching {
            val response = JSONObject(
                LibXray.invoke(JSONObject().put("apiVersion", 3).put("method", "getXrayState").toString())
            )
            response.opt("data") == true
        }.getOrDefault(false)

    }
}
