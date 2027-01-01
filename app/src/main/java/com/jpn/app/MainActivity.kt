package com.jpn.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodManager.HIDE_NOT_ALWAYS
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.TextView
import libXray.LibXray
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.jpn.app.vpn.XrayVpnService
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * JPN MVP: HTTP(S) subscription import and Xray server selection.
 */
private class SectionIconDrawable(private val kind: String) : android.graphics.drawable.Drawable() {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.FILL
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }

    override fun draw(canvas: android.graphics.Canvas) {
        val b = bounds
        val save = canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.scale(b.width() / 24f, b.height() / 24f)

        if (kind == "servers") {
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawRoundRect(2f, 2f, 22f, 7.5f, 2f, 2f, paint)
            canvas.drawRoundRect(2f, 9.2f, 22f, 14.7f, 2f, 2f, paint)
            canvas.drawRoundRect(2f, 16.4f, 22f, 21.9f, 2f, 2f, paint)
            paint.color = 0xFF244A91.toInt()
            canvas.drawCircle(17.2f, 4.75f, 1.05f, paint)
            canvas.drawCircle(20f, 4.75f, 1.05f, paint)
            canvas.drawCircle(17.2f, 11.95f, 1.05f, paint)
            canvas.drawCircle(20f, 11.95f, 1.05f, paint)
            canvas.drawCircle(17.2f, 19.15f, 1.05f, paint)
            canvas.drawCircle(20f, 19.15f, 1.05f, paint)
        } else {
            // VK monogram vector from the current compact logo; no background.
            paint.color = 0xFFFFFFFF.toInt()
            paint.style = android.graphics.Paint.Style.FILL
            val vk = androidx.core.graphics.PathParser.createPathFromPathData(
                "M6.79 7.3H4.05c.13 6.24 3.25 9.99 8.72 9.99h.31v-3.57c2.01.2 3.53 1.67 4.14 3.57h2.84c-.78-2.84-2.83-4.41-4.11-5.01 1.28-.74 3.08-2.54 3.51-4.98h-2.58c-.56 1.98-2.22 3.78-3.8 3.95V7.3H10.5v6.92c-1.6-.4-3.62-2.34-3.71-6.92z"
            )
            canvas.save()
            canvas.scale(1.15f, 1.15f, 12f, 12f)
            canvas.drawPath(vk, paint)
            canvas.restore()
        }
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { paint.colorFilter = filter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}

private class PowerSymbolDrawable(private val color: Int) : android.graphics.drawable.Drawable() {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }

    override fun draw(canvas: android.graphics.Canvas) {
        val b = bounds
        val size = minOf(b.width(), b.height()).toFloat()
        val left = b.left + (b.width() - size) / 2f
        val top = b.top + (b.height() - size) / 2f
        val stroke = size * 0.115f
        paint.strokeWidth = stroke
        val inset = stroke * 1.05f
        val arc = android.graphics.RectF(
            left + inset,
            top + size * 0.22f,
            left + size - inset,
            top + size - inset
        )
        canvas.drawArc(arc, 135f, 270f, false, paint)
        canvas.drawLine(
            left + size / 2f, top + size * 0.10f,
            left + size / 2f, top + size * 0.48f,
            paint
        )
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { paint.colorFilter = filter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}

private class ConnectingBeamDrawable(
    private val beamColor: Int
) : android.graphics.drawable.Drawable() {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    private var rotation = 0f
    private val animator = android.animation.ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1350L
        repeatCount = android.animation.ValueAnimator.INFINITE
        interpolator = android.view.animation.LinearInterpolator()
        addUpdateListener {
            rotation = it.animatedValue as Float
            invalidateSelf()
        }
    }

    init { animator.start() }

    override fun draw(canvas: android.graphics.Canvas) {
        val b = bounds
        val centerX = b.exactCenterX()
        val centerY = b.exactCenterY()
        val imageSize = minOf(
            b.width() - 2f * (b.width() * 43f / 156f),
            b.height() - 2f * (b.height() * 43f / 156f)
        )
        val radius = imageSize * 0.495f
        val arc = android.graphics.RectF(
            centerX - radius, centerY - radius,
            centerX + radius, centerY + radius
        )
        val start = rotation - 28f

        paint.color = beamColor
        paint.strokeWidth = imageSize * 0.105f
        paint.alpha = 28
        canvas.drawArc(arc, start, 78f, false, paint)
        paint.strokeWidth = imageSize * 0.070f
        paint.alpha = 78
        canvas.drawArc(arc, start, 66f, false, paint)
        paint.strokeWidth = imageSize * 0.035f
        paint.alpha = 245
        canvas.drawArc(arc, start, 48f, false, paint)

        paint.style = android.graphics.Paint.Style.FILL
        paint.alpha = 255
        val headAngle = Math.toRadians((start + 48f).toDouble())
        val headX = centerX + radius * kotlin.math.cos(headAngle).toFloat()
        val headY = centerY + radius * kotlin.math.sin(headAngle).toFloat()
        canvas.drawCircle(headX, headY, imageSize * 0.035f, paint)
        paint.style = android.graphics.Paint.Style.STROKE
    }

    fun stop() {
        if (animator.isRunning) animator.cancel()
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { paint.colorFilter = filter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}

private class TechNetworkBackgroundDrawable(
    private val density: Float
) : android.graphics.drawable.Drawable() {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val nodes = arrayOf(
        floatArrayOf(0.06f, 0.10f), floatArrayOf(0.28f, 0.06f),
        floatArrayOf(0.48f, 0.17f), floatArrayOf(0.76f, 0.08f),
        floatArrayOf(0.94f, 0.22f), floatArrayOf(0.14f, 0.34f),
        floatArrayOf(0.39f, 0.39f), floatArrayOf(0.64f, 0.31f),
        floatArrayOf(0.87f, 0.43f), floatArrayOf(0.04f, 0.61f),
        floatArrayOf(0.27f, 0.69f), floatArrayOf(0.53f, 0.59f),
        floatArrayOf(0.78f, 0.72f), floatArrayOf(0.98f, 0.64f),
        floatArrayOf(0.13f, 0.91f), floatArrayOf(0.42f, 0.84f),
        floatArrayOf(0.68f, 0.94f), floatArrayOf(0.91f, 0.88f)
    )
    private val links = arrayOf(
        intArrayOf(0, 1), intArrayOf(1, 2), intArrayOf(2, 3), intArrayOf(3, 4),
        intArrayOf(0, 5), intArrayOf(1, 5), intArrayOf(1, 6), intArrayOf(2, 6),
        intArrayOf(2, 7), intArrayOf(3, 7), intArrayOf(3, 8), intArrayOf(4, 8),
        intArrayOf(5, 6), intArrayOf(6, 7), intArrayOf(7, 8),
        intArrayOf(5, 9), intArrayOf(5, 10), intArrayOf(6, 10), intArrayOf(6, 11),
        intArrayOf(7, 11), intArrayOf(7, 12), intArrayOf(8, 12), intArrayOf(8, 13),
        intArrayOf(9, 10), intArrayOf(10, 11), intArrayOf(11, 12), intArrayOf(12, 13),
        intArrayOf(9, 14), intArrayOf(10, 14), intArrayOf(10, 15), intArrayOf(11, 15),
        intArrayOf(11, 16), intArrayOf(12, 16), intArrayOf(12, 17), intArrayOf(13, 17),
        intArrayOf(14, 15), intArrayOf(15, 16), intArrayOf(16, 17)
    )

    override fun draw(canvas: android.graphics.Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return

        paint.style = android.graphics.Paint.Style.FILL
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, w, h,
            intArrayOf(0xFF080B19.toInt(), 0xFF10132B.toInt(), 0xFF090B1B.toInt()),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(b, paint)
        paint.shader = null

        paint.shader = android.graphics.RadialGradient(
            w * 0.08f, h * 0.18f, w * 0.72f,
            intArrayOf(0x332D4D9A, 0x112A3678, 0x000D1028),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(b, paint)
        paint.shader = android.graphics.RadialGradient(
            w * 0.92f, h * 0.78f, w * 0.66f,
            intArrayOf(0x332E1D70, 0x11231A58, 0x000D1028),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(b, paint)
        paint.shader = null

        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = 0.8f * density
        for ((index, link) in links.withIndex()) {
            val from = nodes[link[0]]
            val to = nodes[link[1]]
            paint.color = if (index % 3 == 0) 0x3D8D83E8 else 0x315A83C8
            canvas.drawLine(from[0] * w, from[1] * h, to[0] * w, to[1] * h, paint)
        }

        paint.style = android.graphics.Paint.Style.FILL
        for ((index, node) in nodes.withIndex()) {
            val x = node[0] * w
            val y = node[1] * h
            val radius = if (index % 4 == 0) 2.2f else 1.5f
            paint.color = 0x188F8AFF
            canvas.drawCircle(x, y, radius * 3.8f * density, paint)
            paint.color = if (index % 3 == 0) 0xA58F8BFF.toInt() else 0x8B6E9FE8.toInt()
            canvas.drawCircle(x, y, radius * density, paint)
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { paint.colorFilter = filter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
}

class MainActivity : Activity() {

    companion object {
        private const val PREFS = "jpn_settings"

        private const val KEY_SUBSCRIPTION_URL = "subscription_url"
        private const val KEY_SUBSCRIPTION_NAME = "subscription_name"
        private const val KEY_SUBSCRIPTION_ANNOUNCE = "subscription_announce"
        private const val KEY_SUBSCRIPTION_TRAFFIC = "subscription_traffic"
        private const val KEY_SUBSCRIPTION_CONTENT = "subscription_content"
        private const val KEY_SAVED_NODES = "saved_nodes_json"
        private const val KEY_VPN_STATE = "vpn_state"
        private const val KEY_SELECTED_NODE_INDEX = "selected_node_index"
        private const val VPN_REQUEST_CODE = 4102
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 4106
        private const val QR_IMAGE_REQUEST_CODE = 4107
        private const val KEY_NOTIFICATION_PERMISSION_REQUESTED = "notification_permission_requested"
        const val ACTION_QUICK_SETTINGS_TOGGLE = "com.jpn.app.action.QUICK_SETTINGS_TOGGLE"
        const val ACTION_SHORTCUT_CONNECT = "com.jpn.app.action.SHORTCUT_CONNECT"
        const val ACTION_SHORTCUT_DISCONNECT = "com.jpn.app.action.SHORTCUT_DISCONNECT"
        private const val MAX_SUBSCRIPTION_BYTES = 16 * 1024 * 1024
        const val KEY_PENDING_TURN_CAPTCHA = "turn_pending_captcha_url"
        @Volatile private var pingGStarted = false
        @Volatile var isVisible: Boolean = false
            private set
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val preferences by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    private lateinit var statusView: TextView
    private lateinit var subscriptionInput: EditText

    private lateinit var loadSubscriptionButton: Button
    private lateinit var nodesContainer: ListView
    private lateinit var wireGuardNodesContainer: ListView
    private lateinit var wireGuardNodesHeader: TextView
    private lateinit var ordinaryNodesHeader: TextView
    private var ordinaryNodeIndices: List<Int> = emptyList()
    private var wireGuardNodeIndices: List<Int> = emptyList()
    private lateinit var nodesHeader: TextView
    private lateinit var mainServersSection: LinearLayout
    private lateinit var turnServersSection: LinearLayout
    private lateinit var subscriptionAnnouncementView: TextView
    private lateinit var subscriptionTrafficView: TextView
    private lateinit var restoreDiagnosticView: TextView
    private lateinit var vpnButton: ImageButton
    private lateinit var refreshSubscriptionButton: ImageButton
    private lateinit var pingButton: ImageButton
    private lateinit var addSubscriptionButton: Button
    private lateinit var addSubscriptionArea: LinearLayout
    private var pendingXrayConfig: String? = null
    private var pendingSelectedOutbound: JSONObject? = null
    private var pendingSelectedName: String? = null
    private val nodes = mutableListOf<JSONObject>()
    private var selectedNodeIndex = -1
    private var lastHapticVpnState: String? = null
    private var pingCheckRunning = false
    private var pingWaitingForVpnStop = false
    private var pingRestoreVpn = false
    private var pingSuppressHaptics = false
    private var pingButtonForCheck: ImageButton? = null
    @Volatile private var lastTestVpnError: String? = null
    @Volatile private var testVpnStopCompleted = false
    @Volatile private var downloadedSubscriptionName: String? = null
    @Volatile private var downloadedSubscriptionAnnouncement: String? = null
    @Volatile private var downloadedSubscriptionTraffic: String? = null
    @Volatile private var downloadedSubscriptionMetadata: String? = null

    private val vpnStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val state = intent?.getStringExtra("state") ?: return
            if (intent.getBooleanExtra(XrayVpnService.EXTRA_TEST_MODE, false)) {
                if (state == "error") {
                    lastTestVpnError = intent.getStringExtra("message") ?: "Неизвестная ошибка запуска Xray"
                    testVpnStopCompleted = true
                } else if (state == "disconnected") {
                    // This acknowledgement is sent after the service closes the TUN descriptor.
                    testVpnStopCompleted = true
                }
                return
            }
            val message = intent.getStringExtra("message") ?: state
            val turnConnections = intent.getIntExtra(XrayVpnService.EXTRA_TURN_CONNECTIONS, -1)
            val turnLimit = intent.getIntExtra(XrayVpnService.EXTRA_TURN_CONNECTION_LIMIT, -1)
            showState(state, formatTurnStatus(message, turnConnections, turnLimit))
            if (pingRestoreVpn && (state == "connected" || state == "error")) {
                pingRestoreVpn = false
                pingSuppressHaptics = false
            }
            if (state == "disconnected" && pingWaitingForVpnStop) {
                pingWaitingForVpnStop = false
                pingCheckRunning = false
                mainHandler.postDelayed({ checkServersLatency(pingButtonForCheck) }, 250)
            }
            if (state == "disconnected" && pendingSelectedOutbound != null) {
                val outbound = pendingSelectedOutbound
                val name = pendingSelectedName ?: "Выбранный сервер"
                pendingSelectedOutbound = null
                pendingSelectedName = null
                if (outbound != null) mainHandler.postDelayed({ connectToOutbound(outbound, name) }, 300)
            }
        }
    }

    private var appliedDarkTheme: Boolean = false
    private var launchedFromQuickSettings: Boolean = false
    private var launchedFromShortcut: Boolean = false
    @Volatile private var pingGResult: Boolean? = null
    private var mainInitializationCompleted = false
    private var startupDialogShowing = false
    private var pingGWarningShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        launchedFromQuickSettings = intent?.action == ACTION_QUICK_SETTINGS_TOGGLE
        launchedFromShortcut = intent?.action == ACTION_SHORTCUT_CONNECT ||
            intent?.action == ACTION_SHORTCUT_DISCONNECT
        if (launchedFromQuickSettings || launchedFromShortcut) setTheme(R.style.JpnVpnConsentTheme)
        super.onCreate(savedInstanceState)
        if (!launchedFromQuickSettings && !launchedFromShortcut) JpnTheme.applyBeforeCreate(this)
        appliedDarkTheme = JpnTheme.isDark(this)
        lastHapticVpnState = preferences.getString(KEY_VPN_STATE, "disconnected")
        buildScreen()
        requestNotificationPermissionIfNeeded()
        startPingGCheck()
        ensureGeoDatabasesBeforeUse()

    }


    private fun requestNotificationPermissionIfNeeded() {
        if (launchedFromQuickSettings || launchedFromShortcut || Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            preferences.getBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, false)
        ) return

        preferences.edit().putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true).apply()
        requestPermissions(
            arrayOf("android.permission.POST_NOTIFICATIONS"),
            NOTIFICATION_PERMISSION_REQUEST_CODE
        )
    }

    private fun ensureGeoDatabasesBeforeUse() {
        if (GeoDatabaseInstaller.areDatabasesValid(this)) {
            continueMainInitialization()
            return
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), dp(8))
        }
        val message = TextView(this).apply {
            text = "Для корректной работы маршрутизации необходимы базы GeoSite и GeoIP. Загрузите их, чтобы продолжить."
            textSize = 14f
            setTextColor(JpnTheme.textPrimary(this@MainActivity))
        }
        val progressText = TextView(this).apply {
            text = "Базы не загружены"
            textSize = 13f
            setPadding(0, dp(14), 0, dp(6))
            setTextColor(JpnTheme.textSecondary(this@MainActivity))
        }
        val progress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
        }
        content.addView(message, matchWidth())
        content.addView(progressText, matchWidth())
        content.addView(progress, LinearLayout.LayoutParams(-1, dp(8)))

        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle("Требуется загрузить базы")
            .setView(content)
            .setCancelable(false)
            .setNegativeButton("Выход") { _, _ -> finish() }
            .setPositiveButton("Обновить базы", null)
            .create()

        dialog.setOnShowListener {
            val updateButton = dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
            updateButton.setOnClickListener {
                updateButton.isEnabled = false
                progress.progress = 0
                progressText.text = "Подготовка загрузки…"
                GeoDatabaseInstaller.installMissing(this,
                    onProgress = { percent, status ->
                        runOnUiThread {
                            if (!isFinishing && dialog.isShowing) {
                                progress.progress = percent
                                progressText.text = status
                            }
                        }
                    },
                    onComplete = { success, details ->
                        runOnUiThread {
                            if (isFinishing || isDestroyed || !dialog.isShowing) return@runOnUiThread
                            if (success && GeoDatabaseInstaller.areDatabasesValid(this)) {
                                progress.progress = 100
                                progressText.text = "Обе базы успешно загружены"
                                dialog.dismiss()
                                continueMainInitialization()
                            } else {
                                progressText.text = details
                                updateButton.isEnabled = true
                            }
                        }
                    }
                )
            }
        }
        dialog.show()
    }

    private fun continueMainInitialization() {
        DefaultSiteRoutingRules.ensure(this)
        restoreSavedSubscription()
        AutoSubscriptionScheduler.update(this)
        AutoGeoDatabaseScheduler.update(this)
        refreshVpnState()
        handleQuickSettingsIntent(intent)
        mainInitializationCompleted = true
        if (nodes.isEmpty() && !launchedFromQuickSettings && !launchedFromShortcut) {
            val noServersDialog = android.app.AlertDialog.Builder(this)
                .setTitle("Серверы не добавлены")
                .setMessage("Нажмите «+», чтобы добавить подписку.")
                .setPositiveButton("Понятно", null)
                .create()
            startupDialogShowing = true
            noServersDialog.setOnDismissListener {
                startupDialogShowing = false
                showPingGWarningIfReady()
            }
            noServersDialog.show()
        } else {
            showPingGWarningIfReady()
        }
    }

    private fun startPingGCheck() {
        if (launchedFromQuickSettings || launchedFromShortcut || pingGStarted) return
        pingGStarted = true

        Thread({
            val reachable = PingG()
            mainHandler.post {
                pingGResult = reachable
                showPingGWarningIfReady()
            }
        }, "JPN-PingG").start()
    }

    /**
     * Checks Google reachability through the device's current ordinary network path.
     * It does not start or invoke VPN, Xray, TURN, or any proxy mechanism.
     */
    private fun PingG(): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            val activeConnection = URL("https://www.gstatic.com/generate_204")
                .openConnection() as HttpURLConnection
            connection = activeConnection
            activeConnection.apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                instanceFollowRedirects = false
                useCaches = false
            }
            activeConnection.responseCode == 204
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    private fun showPingGWarningIfReady() {
        if (!mainInitializationCompleted ||
            startupDialogShowing ||
            pingGWarningShown ||
            pingGResult != false ||
            isFinishing ||
            isDestroyed
        ) return

        pingGWarningShown = true
        val warning = android.app.AlertDialog.Builder(this)
            .setTitle("Внимание")
            .setMessage("Возможно включен белый список. Проверь задержку TUN серверов. Если ни один не отвечает то используй TURN сервера")
            .setPositiveButton("Понятно", null)
            .create()
        startupDialogShowing = true
        warning.setOnDismissListener { startupDialogShowing = false }
        warning.show()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            launchedFromQuickSettings = intent.action == ACTION_QUICK_SETTINGS_TOGGLE
            launchedFromShortcut = intent.action == ACTION_SHORTCUT_CONNECT ||
                intent.action == ACTION_SHORTCUT_DISCONNECT
            handleQuickSettingsIntent(intent)
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = android.content.IntentFilter(XrayVpnService.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(vpnStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(vpnStateReceiver, filter)
        }
    }

    override fun onStop() {
        runCatching { unregisterReceiver(vpnStateReceiver) }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
        if (::vpnButton.isInitialized) refreshVpnState()
        val currentDarkTheme = JpnTheme.isDark(this)
        if (currentDarkTheme != appliedDarkTheme) {
            recreate()
            return
        }
        updateManagementButtonsState()
        if (::wireGuardNodesContainer.isInitialized) renderNodes()
        openPendingTurnCaptcha()
        applyPendingSiteRoutingRestart()
    }

    override fun onPause() {
        isVisible = false
        vpnButtonPulseAnimator?.cancel()
        vpnButtonPulseAnimator = null
        connectingBeamDrawable?.stop()
        connectingBeamDrawable = null
        if (::vpnButton.isInitialized) {
            vpnButton.foreground = null
            vpnButton.scaleX = 1f
            vpnButton.scaleY = 1f
        }
        super.onPause()
    }

    private fun openPendingTurnCaptcha() {
        val url = preferences.getString(KEY_PENDING_TURN_CAPTCHA, null) ?: return
        preferences.edit().remove(KEY_PENDING_TURN_CAPTCHA).apply()
        startActivity(Intent(this, TurnCaptchaActivity::class.java).apply {
            putExtra(XrayVpnService.EXTRA_CAPTCHA_URL, url)
        })
        XrayVpnService.captchaOpened(this)
    }

    private fun applyPendingSiteRoutingRestart() {
        if (!preferences.getBoolean("site_routing_restart_pending", false)) return
        preferences.edit().remove("site_routing_restart_pending").apply()
        if (!isVpnRunning()) return

        if (selectedNodeIndex !in nodes.indices) {
            selectedNodeIndex = preferences.getInt(KEY_SELECTED_NODE_INDEX, -1)
        }
        val selected = nodes.getOrNull(selectedNodeIndex)
        if (selected == null) {
            setStatus("Не удалось автоматически применить маршрутизацию: выбранный сервер не найден")
            return
        }
        val name = selected.optString("tag").ifBlank { "Сервер ${selectedNodeIndex + 1}" }
        setStatus("Применяю правила маршрутизации сайтов…")
        connectToOutbound(selected, name)
    }

    private fun applyMainIconTint(button: ImageButton) {
        val color = if (JpnTheme.isDark(this)) 0xFFF1F1F5.toInt() else 0xFF202124.toInt()
        button.imageTintList = android.content.res.ColorStateList.valueOf(color)
    }

    private fun buildScreen() {
        // The approved 1.5.2 main-screen design is dark regardless of Android's system theme.
        val dark = true
        val screen = android.widget.FrameLayout(this).apply {
            background = TechNetworkBackgroundDrawable(resources.displayMetrics.density)
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            background = android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(20), 0, dp(20), dp(88))
            background = android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        }
        val fixedTop = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(20), dp(40), dp(20), 0)
            background = android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        }

        fun glassPanel(): android.graphics.drawable.Drawable {
            val fill = if (dark) 0xB91C1940.toInt() else 0xDDEDEBFA.toInt()
            val stroke = if (dark) 0xAA9C79D8.toInt() else 0x997D72B8.toInt()
            val shape = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(fill)
                setStroke(dp(1), stroke)
            }
            return android.graphics.drawable.LayerDrawable(arrayOf(shape))
        }

        fun glassTextColor(): Int = if (dark) 0xFFF2F0FF.toInt() else 0xFF29243D.toInt()
        fun mutedTextColor(): Int = if (dark) 0xFFB9B2D3.toInt() else 0xFF716B87.toInt()

        statusView = TextView(this).apply {
            text = "Отключено"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(if (dark) 0xFFC6C0DE.toInt() else 0xFF625C7A.toInt())
            setPadding(dp(8), dp(6), dp(8), dp(12))
            setTextIsSelectable(false)
            isClickable = false
            isLongClickable = false
        }

        // Kept as the hidden input for the existing subscription import pipeline.
        subscriptionInput = EditText(this).apply {
            hint = "https://адрес-подписки"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
            setText(preferences.getString(KEY_SUBSCRIPTION_URL, ""))
            visibility = android.view.View.GONE
        }
        loadSubscriptionButton = Button(this).apply {
            text = "Загрузить / обновить подписку"
            visibility = android.view.View.GONE
            setOnClickListener { loadSubscription() }
        }

        vpnButton = ImageButton(this).apply {
            contentDescription = "Включить или выключить VPN"
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setPadding(dp(45), dp(45), dp(45), dp(45))
            setImageResource(R.drawable.jpn_power_symbol)
            imageTintList = android.content.res.ColorStateList.valueOf(
                if (dark) 0xFFF0E8FF.toInt() else 0xFF51447F.toInt()
            )
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(if (dark) 0x441A1740.toInt() else 0x55FFFFFF.toInt())
                setStroke(dp(2), if (dark) 0xFFB66BFF.toInt() else 0xFF8064C5.toInt())
            }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            minimumWidth = 0
            minimumHeight = 0
            elevation = dp(10).toFloat()
            foreground = null
            stateListAnimator = null
            setOnClickListener {
                pendingSelectedOutbound = null
                pendingSelectedName = null
                if (isVpnRunning()) {
                    XrayVpnService.stop(this@MainActivity, recoverIncompleteTurn = false)
                    setStatus("Отключение VPN…")
                } else {
                    if (selectedNodeIndex !in nodes.indices && nodes.isNotEmpty()) {
                        selectedNodeIndex = 0
                        preferences.edit().putInt(KEY_SELECTED_NODE_INDEX, selectedNodeIndex).apply()
                        renderNodes()
                    }
                    val selected = nodes.getOrNull(selectedNodeIndex)
                    if (selected == null) {
                        setStatus("Сначала добавь сервер")
                    } else {
                        val name = selected.optString("tag")
                            .ifBlank { "Сервер \${selectedNodeIndex + 1}" }
                        connectToOutbound(selected, name)
                    }
                }
            }
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val settingsButton = ImageButton(this@MainActivity).apply {
                setImageResource(R.drawable.jpn_settings_gear)
                imageTintList = android.content.res.ColorStateList.valueOf(glassTextColor())
                contentDescription = "Настройки"
                background = selectableItemBackground()
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                setPadding(dp(10), dp(10), dp(10), dp(10))
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, SettingsMenuActivity::class.java))
                }
            }
            addView(settingsButton, LinearLayout.LayoutParams(dp(44), dp(44)))
        }
        fixedTop.addView(titleRow, matchWidth())

        val vpnArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            clipChildren = false
            clipToPadding = false
            setPadding(0, 0, 0, dp(8))
            addView(vpnButton, LinearLayout.LayoutParams(dp(156), dp(156)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(8)
            })
            addView(statusView, matchWidth())
        }
        fixedTop.addView(vpnArea, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(18) })

        nodesHeader = TextView(this).apply {
            text = "Подписка"
            textSize = 15f
            setTextColor(glassTextColor())
            setPadding(dp(2), dp(8), dp(2), dp(2))
        }
        subscriptionAnnouncementView = TextView(this).apply {
            textSize = 12f
            setTextColor(mutedTextColor())
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            visibility = android.view.View.GONE
        }
        subscriptionTrafficView = TextView(this).apply {
            textSize = 12f
            setTextColor(mutedTextColor())
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            visibility = android.view.View.GONE
        }

        val pingAndManagementRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pingButton = ImageButton(this).apply {
            setImageResource(R.drawable.jpn_ping_speedometer)
            imageTintList = android.content.res.ColorStateList.valueOf(glassTextColor())
            contentDescription = "Проверка серверов"
            tooltipText = "Проверка серверов"
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            background = selectableItemBackground()
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener {
                if (blockManagementActionWhileTurn()) return@setOnClickListener
                checkServersLatency(this)
            }
        }
        refreshSubscriptionButton = ImageButton(this).apply {
            setImageResource(R.drawable.jpn_subscription_refresh)
            imageTintList = android.content.res.ColorStateList.valueOf(glassTextColor())
            contentDescription = "Обновить подписку"
            tooltipText = "Обновить подписку"
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            background = selectableItemBackground()
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener {
                if (blockManagementActionWhileTurn()) return@setOnClickListener
                val savedUrl = preferences.getString(KEY_SUBSCRIPTION_URL, null)
                if (savedUrl.isNullOrBlank()) {
                    setStatus("Нет сохранённой ссылки на подписку")
                } else {
                    subscriptionInput.setText(savedUrl)
                    loadSubscription()
                }
            }
        }
        val nodesMenuButton = ImageButton(this).apply {
            setImageResource(R.drawable.jpn_subscription_edit)
            imageTintList = android.content.res.ColorStateList.valueOf(glassTextColor())
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            contentDescription = "Изменить список серверов"
            tooltipText = "Редактировать подписку"
            background = selectableItemBackground()
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { anchor ->
                val popupContent = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(if (dark) 0xFF211C3A.toInt() else 0xFFF7F5FF.toInt())
                        cornerRadius = dp(14).toFloat()
                        setStroke(dp(1), if (dark) 0xFF8067B4.toInt() else 0xFFB7A9DB.toInt())
                    }
                }
                lateinit var popupWindow: android.widget.PopupWindow
                fun popupRow(label: String, action: () -> Unit) =
                    TextView(this@MainActivity).apply {
                        text = label
                        textSize = 14f
                        setTextColor(glassTextColor())
                        setPadding(dp(16), dp(12), dp(16), dp(12))
                        minHeight = dp(48)
                        background = selectableItemBackground()
                        isClickable = true
                        isFocusable = true
                        setOnClickListener { popupWindow.dismiss(); action() }
                    }
                popupContent.addView(popupRow("Редактировать") { showEditSubscriptionDialog() })
                popupContent.addView(popupRow("Удалить подписку") { confirmDeleteSubscription() })
                popupWindow = android.widget.PopupWindow(
                    popupContent, dp(240), android.view.ViewGroup.LayoutParams.WRAP_CONTENT, true
                ).apply {
                    elevation = dp(10).toFloat()
                    setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                }
                popupWindow.showAsDropDown(anchor)
            }
        }
        pingAndManagementRow.addView(pingButton, LinearLayout.LayoutParams(dp(42), dp(42)))
        pingAndManagementRow.addView(refreshSubscriptionButton, LinearLayout.LayoutParams(dp(42), dp(42)))
        pingAndManagementRow.addView(nodesMenuButton, LinearLayout.LayoutParams(dp(42), dp(42)))

        nodesContainer = ListView(this).apply {
            divider = android.graphics.drawable.ColorDrawable(if (dark) 0x557E70A8 else 0x55867AA8)
            dividerHeight = dp(1)
            choiceMode = android.widget.ListView.CHOICE_MODE_SINGLE
            setOnItemClickListener { _, _, position, _ ->
                val globalIndex = ordinaryNodeIndices.getOrNull(position) ?: return@setOnItemClickListener
                selectNodeAt(globalIndex)
            }
        }

        restoreDiagnosticView = TextView(this).apply {
            text = "Диагностика восстановления: ожидание"
            textSize = 11f
            setTextColor(mutedTextColor())
            setPadding(dp(2), dp(4), dp(2), dp(4))
            visibility = android.view.View.GONE
        }

        val subscriptionPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPanel()
            elevation = dp(5).toFloat()
            setPadding(dp(16), dp(10), dp(16), dp(12))
            addView(nodesHeader, matchWidth())
            addView(subscriptionAnnouncementView, matchWidth())
            addView(subscriptionTrafficView, matchWidth())
            addView(restoreDiagnosticView, matchWidth())
            addView(pingAndManagementRow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)
            ))
        }
        root.addView(subscriptionPanel, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })

        val mainContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(14))
            addView(nodesContainer, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }

        ordinaryNodesHeader = TextView(this).apply {
            text = "Доступные серверы"
            textSize = 12f
            setTextColor(mutedTextColor())
            setPadding(dp(2), dp(2), dp(2), dp(6))
        }

        wireGuardNodesHeader = TextView(this).apply {
            text = "TURN серверы"
            textSize = 12f
            setTextColor(mutedTextColor())
            setPadding(dp(2), dp(4), dp(2), dp(6))
        }
        wireGuardNodesContainer = ListView(this).apply {
            divider = android.graphics.drawable.ColorDrawable(if (dark) 0x557E70A8 else 0x55867AA8)
            dividerHeight = dp(1)
            choiceMode = android.widget.ListView.CHOICE_MODE_SINGLE
            setOnItemClickListener { _, _, position, _ ->
                val globalIndex = wireGuardNodeIndices.getOrNull(position) ?: return@setOnItemClickListener
                val node = nodes.getOrNull(globalIndex) ?: return@setOnItemClickListener
                if (!hasVkCallLink()) {
                    showMissingVkCallLinkMessage()
                    return@setOnItemClickListener
                }
                selectNodeAt(globalIndex)
            }
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_MOVE ->
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }

        val sectionPreferences = getSharedPreferences("jpn_settings", Context.MODE_PRIVATE)
        val mainExpanded = sectionPreferences.getBoolean("main_servers_expanded", true)
        val turnExpanded = sectionPreferences.getBoolean("turn_servers_expanded", false)
        fun makeSection(
            title: String,
            subtitle: String,
            content: LinearLayout,
            iconKind: String,
            initiallyExpanded: Boolean,
            preferenceKey: String
        ): LinearLayout {
            var expandedState = initiallyExpanded
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPanel()
                clipToOutline = false
                elevation = dp(5).toFloat()
            }
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                isClickable = true
                isFocusable = true
                background = selectableItemBackground()
            }
            val labels = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
            }
            labels.addView(TextView(this).apply {
                text = title
                textSize = 16f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                setTextColor(glassTextColor())
            }, matchWidth())
            labels.addView(TextView(this).apply {
                text = subtitle
                textSize = 12f
                setTextColor(mutedTextColor())
                setPadding(0, dp(3), 0, 0)
            }, matchWidth())
            val arrow = TextView(this).apply {
                text = if (initiallyExpanded) "⌃" else "⌄"
                textSize = 27f
                gravity = Gravity.CENTER
                setTextColor(glassTextColor())
                minWidth = dp(28)
            }
            val sectionIcon = android.widget.ImageView(this).apply {
                setImageDrawable(SectionIconDrawable(iconKind))
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                contentDescription = null
            }
            header.addView(sectionIcon, LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                marginEnd = dp(14)
            })
            header.addView(labels, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            header.addView(arrow, LinearLayout.LayoutParams(dp(30), dp(42)))
            content.visibility = if (initiallyExpanded) android.view.View.VISIBLE else android.view.View.GONE
            panel.addView(header, matchWidth())
            panel.addView(content, matchWidth())
            var contentAnimator: android.animation.ValueAnimator? = null

            fun resizeExpandedList(list: ListView) {
                list.post {
                    val adapter = list.adapter ?: return@post
                    val availableWidth = list.width
                    if (availableWidth <= 0) return@post
                    if (adapter.count == 0) {
                        list.layoutParams = list.layoutParams.apply { height = 0 }
                        return@post
                    }
                    var contentHeight = 0
                    for (index in 0 until adapter.count) {
                        val row = adapter.getView(index, null, list)
                        row.measure(
                            android.view.View.MeasureSpec.makeMeasureSpec(
                                availableWidth, android.view.View.MeasureSpec.EXACTLY
                            ),
                            android.view.View.MeasureSpec.makeMeasureSpec(
                                0, android.view.View.MeasureSpec.UNSPECIFIED
                            )
                        )
                        contentHeight += row.measuredHeight
                    }
                    contentHeight += list.dividerHeight * (adapter.count - 1).coerceAtLeast(0)
                    list.layoutParams = list.layoutParams.apply {
                        height = contentHeight.coerceAtMost(dp(220))
                    }
                }
            }

            fun animateContent(expand: Boolean, list: ListView) {
                contentAnimator?.cancel()
                if (expand) {
                    content.visibility = android.view.View.VISIBLE
                    content.alpha = 0f
                    content.layoutParams = content.layoutParams.apply { height = 0 }
                    content.requestLayout()

                    // The list needs a real width before its rows can be measured.
                    content.post {
                        resizeExpandedList(list)
                        content.post {
                            val width = content.width.takeIf { it > 0 } ?: panel.width
                            if (width <= 0) {
                                content.layoutParams = content.layoutParams.apply {
                                    height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                                }
                                content.alpha = 1f
                                return@post
                            }
                            content.measure(
                                android.view.View.MeasureSpec.makeMeasureSpec(
                                    width, android.view.View.MeasureSpec.EXACTLY
                                ),
                                android.view.View.MeasureSpec.makeMeasureSpec(
                                    0, android.view.View.MeasureSpec.UNSPECIFIED
                                )
                            )
                            val targetHeight = content.measuredHeight
                            contentAnimator = android.animation.ValueAnimator.ofInt(0, targetHeight).apply {
                                duration = 260L
                                interpolator = android.view.animation.DecelerateInterpolator(1.6f)
                                addUpdateListener { animation ->
                                    content.layoutParams = content.layoutParams.apply {
                                        height = animation.animatedValue as Int
                                    }
                                    content.alpha = animation.animatedFraction
                                }
                                addListener(object : android.animation.AnimatorListenerAdapter() {
                                    private var cancelled = false
                                    override fun onAnimationCancel(animation: android.animation.Animator) {
                                        cancelled = true
                                    }
                                    override fun onAnimationEnd(animation: android.animation.Animator) {
                                        if (cancelled) return
                                        content.layoutParams = content.layoutParams.apply {
                                            height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                                        }
                                        content.alpha = 1f
                                    }
                                })
                                start()
                            }
                        }
                    }
                } else {
                    val startHeight = content.height
                    if (startHeight <= 0) {
                        content.visibility = android.view.View.GONE
                        return
                    }
                    contentAnimator = android.animation.ValueAnimator.ofInt(startHeight, 0).apply {
                        duration = 230L
                        interpolator = android.view.animation.AccelerateInterpolator(1.4f)
                        addUpdateListener { animation ->
                            content.layoutParams = content.layoutParams.apply {
                                height = animation.animatedValue as Int
                            }
                            content.alpha = 1f - animation.animatedFraction
                        }
                        addListener(object : android.animation.AnimatorListenerAdapter() {
                            private var cancelled = false
                            override fun onAnimationCancel(animation: android.animation.Animator) {
                                cancelled = true
                            }
                            override fun onAnimationEnd(animation: android.animation.Animator) {
                                if (cancelled) return
                                content.visibility = android.view.View.GONE
                                content.layoutParams = content.layoutParams.apply {
                                    height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                                }
                                content.alpha = 1f
                            }
                        })
                        start()
                    }
                }
            }

            header.setOnClickListener {
                val expanded = !expandedState
                expandedState = expanded
                arrow.text = if (expanded) "⌃" else "⌄"
                val writeSucceeded = sectionPreferences.edit().putBoolean(preferenceKey, expanded).commit()
                val savedValue = sectionPreferences.getBoolean(preferenceKey, !expanded)
                restoreDiagnosticView.text =
                    "Состояние " + title + ": нажато=" + expanded + ", запись=" + (if (writeSucceeded) "OK" else "ОШИБКА") + ", прочитано=" + savedValue
                restoreDiagnosticView.visibility = android.view.View.VISIBLE
                if (title == "TUN серверы") {
                    animateContent(expanded, nodesContainer)
                } else {
                    animateContent(expanded, wireGuardNodesContainer)
                }
            }
            return panel
        }

        mainServersSection = makeSection(
            "TUN серверы",
            "Выберите сервер из подписки",
            mainContent,
            iconKind = "servers",
            initiallyExpanded = mainExpanded,
            preferenceKey = "main_servers_expanded"
        )
        val turnContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(0), dp(16), dp(14))
            addView(wireGuardNodesHeader, matchWidth())
            addView(wireGuardNodesContainer, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        turnServersSection = makeSection(
            "TURN серверы",
            "Подключение через VK Call · SRTP",
            turnContent,
            iconKind = "vk",
            initiallyExpanded = turnExpanded,
            preferenceKey = "turn_servers_expanded"
        )
        root.addView(mainServersSection, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })
        root.addView(turnServersSection, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(14) })

        addSubscriptionButton = Button(this).apply {
            text = "+"
            textSize = 48f
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(0, 0, 0, dp(4))
            contentDescription = "Добавить подписку"
            setTextColor(if (dark) 0xFFF0D7FF.toInt() else 0xFF66529C.toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(if (dark) 0x552B2450 else 0x66FFFFFF)
                setStroke(dp(1), if (dark) 0xAA9C79D8.toInt() else 0x997D72B8.toInt())
            }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = dp(4).toFloat()
            stateListAnimator = null
            setOnClickListener { anchor ->
                android.widget.PopupMenu(this@MainActivity, anchor).apply {
                    menu.add("Ввести ссылку вручную").setOnMenuItemClickListener {
                        showManualSubscriptionDialog(); true
                    }
                    menu.add("Вставить ссылку из буфера").setOnMenuItemClickListener {
                        pasteFromClipboard()
                        val value = subscriptionInput.text.toString().trim()
                        if (value.startsWith("https://", ignoreCase = true)) loadSubscription()
                        true
                    }
                    menu.add("Сканировать QR-код").setOnMenuItemClickListener {
                        scanSubscriptionQr(); true
                    }
                    menu.add("Загрузить QR-код из изображения").setOnMenuItemClickListener {
                        chooseSubscriptionQrImage(); true
                    }
                }.show()
            }
        }
        addSubscriptionArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(8))
            addView(addSubscriptionButton, LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            })
            addView(TextView(this@MainActivity).apply {
                text = "Добавить подписку"
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(glassTextColor())
                setPadding(0, dp(6), 0, 0)
            }, matchWidth())
        }
        root.addView(addSubscriptionArea, matchWidth())

        scroll.addView(root, android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        val pageContent = android.widget.FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            background = android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        }
        // Keep scrolling content below the fixed controls. A fade at its top edge
        // softens the transition without allowing list rows behind the VPN button.
        pageContent.addView(scroll, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ))
        pageContent.addView(fixedTop, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        ))
        val topFade = android.view.View(this).apply {
            isClickable = false
            isFocusable = false
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                if (dark) intArrayOf(0xFF11152D.toInt(), 0x0011152D)
                else intArrayOf(0xFFE7EDFA.toInt(), 0x00E7EDFA)
            )
        }
        pageContent.addView(topFade, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            dp(64)
        ))
        fixedTop.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            val top = view.height
            // Reserve the entire fade area above the scroll viewport so the
            // first row is fully readable in the resting position.
            (scroll.layoutParams as android.widget.FrameLayout.LayoutParams).apply {
                topMargin = top + dp(64)
                height = android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            }.also { scroll.layoutParams = it }
            (topFade.layoutParams as android.widget.FrameLayout.LayoutParams).apply {
                topMargin = top
            }.also { topFade.layoutParams = it }
        }
        screen.addView(pageContent, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(screen)
        screen.post { appendSectionVisibilityDiagnostic("после buildScreen") }
        // Main screen controls are styled explicitly; do not let the global theme recolor them.

        // Keep the same static network artwork behind both fixed and scrolling content.
        screen.background = TechNetworkBackgroundDrawable(resources.displayMetrics.density)
        window.statusBarColor = if (dark) 0xFF090817.toInt() else 0xFFF0ECFA.toInt()
        window.navigationBarColor = if (dark) 0xFF080B1B.toInt() else 0xFFF8F7FC.toInt()
        window.decorView.systemUiVisibility = if (dark) 0 else
            android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }

    private fun showEditSubscriptionDialog() {
        val savedUrl = preferences.getString(KEY_SUBSCRIPTION_URL, "").orEmpty()
        val parsed = runCatching { URL(savedUrl) }.getOrNull()

        fun fieldLabel(value: String) = TextView(this).apply {
            text = value
            textSize = 12f
            setTextColor(JpnTheme.textSecondary(this@MainActivity))
            setPadding(dp(12), dp(8), dp(12), 0)
        }

        fun editor(inputTypeValue: Int, value: String) = EditText(this).apply {
            setSingleLine(true)
            inputType = inputTypeValue
            setText(value)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }

        val addressInput = editor(
            android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI,
            parsed?.host.orEmpty()
        )
        val portInput = editor(
            android.text.InputType.TYPE_CLASS_NUMBER,
            (parsed?.port?.takeIf { it > 0 } ?: 443).toString()
        )
        // Keep the complete URL path: some subscription UIDs contain multiple segments.
        val uidInput = editor(
            android.text.InputType.TYPE_CLASS_TEXT,
            parsed?.path.orEmpty().removePrefix("/")
        )

        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(4))
            addView(fieldLabel("Адрес сервера"), matchWidth())
            addView(addressInput, matchWidth())
            addView(fieldLabel("Порт"), matchWidth())
            addView(portInput, matchWidth())
            addView(fieldLabel("UID подписки"), matchWidth())
            addView(uidInput, matchWidth())
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("Редактировать подписку")
            .setView(fields)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                val host = addressInput.text.toString().trim()
                val port = portInput.text.toString().trim().toIntOrNull()
                val uid = uidInput.text.toString().trim().trim('/')
                if (host.isBlank() || port == null || port !in 1..65535 || uid.isBlank() ||
                    host.contains("/") || host.contains(":") ||
                    uid.contains("?") || uid.contains("#") || uid.any { it.isWhitespace() }
                ) {
                    setStatus("Проверь адрес сервера, порт и UID подписки")
                    return@setPositiveButton
                }
                val subscriptionUrl = "https://$host:$port/$uid"
                val previousUrl = preferences.getString(KEY_SUBSCRIPTION_URL, savedUrl).orEmpty()
                val previousNodes = preferences.getString(KEY_SAVED_NODES, null)

                // Hide old servers while the edited subscription is being verified.
                subscriptionInput.setText(subscriptionUrl)
                nodes.clear()
                preferences.edit()
                    .putString(KEY_SAVED_NODES, "[]")
                    .apply()
                renderNodes()

                loadSubscription(
                    requireServers = true,
                    onFailure = { errorMessage ->
                        // Roll back the URL and the exact previously saved server list.
                        preferences.edit().apply {
                            putString(KEY_SUBSCRIPTION_URL, previousUrl)
                            if (previousNodes == null) remove(KEY_SAVED_NODES)
                            else putString(KEY_SAVED_NODES, previousNodes)
                        }.apply()
                        subscriptionInput.setText(previousUrl)
                        restoreSavedSubscription()
                        setStatus("Ошибка подписки: $errorMessage")
                    }
                )
            }
            .show()
    }

    private fun showManualSubscriptionDialog() {
        val input = EditText(this).apply {
            hint = "https://адрес-подписки"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
            setText(subscriptionInput.text)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Добавить подписку")
            .setView(input)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Загрузить") { _, _ ->
                subscriptionInput.setText(input.text.toString().trim())
                loadSubscription()
            }
            .show()
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 16f
        setPadding(dp(12), dp(12), 0, dp(4))
    }

    private fun loadSubscription(
        requireServers: Boolean = false,
        onFailure: ((String) -> Unit)? = null
    ) {
        if (blockManagementActionWhileTurn()) {
            onFailure?.invoke("изменение подписки сейчас недоступно")
            return
        }
        val subscriptionUrl = subscriptionInput.text.toString().trim()
        val parsedUrl = runCatching { URL(subscriptionUrl) }.getOrNull()
        if (parsedUrl == null || parsedUrl.protocol != "https") {
            val errorMessage = "укажи корректную HTTPS-ссылку на подписку"
            if (onFailure != null) onFailure.invoke(errorMessage)
            else setStatus("Укажи корректную HTTPS-ссылку на подписку")
            return
        }

        preferences.edit().putString(KEY_SUBSCRIPTION_URL, subscriptionUrl).apply()
        loadSubscriptionButton.isEnabled = false
        setStatus("Загружаю подписку…")

        Thread {
            try {
                val body = downloadSubscription(subscriptionUrl)
                val bodyMetadata = extractAnnouncementFromBody(body)
                val subscriptionAnnouncement = downloadedSubscriptionAnnouncement ?: bodyMetadata.second
                val subscriptionName = downloadedSubscriptionName
                    ?: runCatching { URL(subscriptionUrl).host }.getOrNull()?.takeIf { it.isNotBlank() }
                val subscriptionText = decodeSubscriptionBody(bodyMetadata.first)
                val subscriptionMetadata = runCatching {
                    downloadedSubscriptionMetadata?.let { JSONObject(it) }
                }.getOrNull()
                val imported = parseSubscriptionEntries(subscriptionText, subscriptionMetadata)
                if (requireServers && imported.isEmpty()) {
                    throw IllegalStateException("новая подписка не содержит серверов")
                }
                mainHandler.post {
                    nodes.clear()
                    nodes.addAll(imported)
                    preferences.edit()
                        .putString(KEY_SUBSCRIPTION_CONTENT, subscriptionText)
                        .putString(KEY_SUBSCRIPTION_NAME, subscriptionName)
                        .putString(KEY_SUBSCRIPTION_ANNOUNCE, subscriptionAnnouncement)
                        .putString(KEY_SUBSCRIPTION_TRAFFIC, downloadedSubscriptionTraffic)
                        .putString("subscription_meta_json", subscriptionMetadata?.toString())
                        .putString(KEY_SAVED_NODES, JSONArray(imported).toString())
                        .putLong(SubscriptionAutoUpdateActivity.KEY_LAST_UPDATE, System.currentTimeMillis())
                        .apply()
                    AutoSubscriptionScheduler.update(this@MainActivity)
                    renderNodes()
                    loadSubscriptionButton.isEnabled = true
                    refreshVpnState()
                    checkServersLatency()
                }
            } catch (error: Exception) {
                mainHandler.post {
                    loadSubscriptionButton.isEnabled = true
                    val errorMessage = error.message ?: "не удалось загрузить"
                    if (onFailure != null) onFailure.invoke(errorMessage)
                    else setStatus("Ошибка подписки: $errorMessage")
                }
            }
        }.start()
    }

    private fun downloadSubscription(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "JPN/${BuildConfig.VERSION_NAME}")
            SubscriptionRequestHeaders.apply(this@MainActivity, connection)
            connection.setRequestProperty("Accept", "text/plain, application/json, */*")
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("сервер вернул HTTP $code")
            }

            val output = java.io.ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_SUBSCRIPTION_BYTES) {
                        throw IllegalStateException("подписка превышает 16 МБ")
                    }
                    output.write(buffer, 0, count)
                }
            }
            val profileTitleHeader = connection.getHeaderField("profile-title")
            val profileTitle = profileTitleHeader
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            downloadedSubscriptionName = profileTitle?.let { decodeProfileTitle(it) }
            downloadedSubscriptionAnnouncement = connection.getHeaderField("announce")
                ?.let { decodeAnnouncement(it) }
            downloadedSubscriptionTraffic = connection.getHeaderField("subscription-userinfo")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            downloadedSubscriptionMetadata = SubscriptionMetadata.fromHeaders(connection.headerFields).toString()
            return String(output.toByteArray(), StandardCharsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    private fun decodeProfileTitle(raw: String): String? {
        val value = raw.trim()
        if (value.isBlank()) return null

        fun usable(candidate: String?): String? {
            val text = candidate?.trim() ?: return null
            if (text.isBlank() || text.any { it.code == 65533 }) return null
            if (text.any { it.isISOControl() && !it.isWhitespace() }) return null
            return text.takeIf { it.any { char -> char.isLetterOrDigit() } }
        }

        // profile-title may be explicitly wrapped as "base64:<payload>".
        val encodedValue = value.removePrefix("base64:").removePrefix("BASE64:")
        val compact = encodedValue.filterNot { it.isWhitespace() }
        val decoded = listOf(
            Base64.DEFAULT,
            Base64.URL_SAFE or Base64.NO_WRAP,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        ).firstNotNullOfOrNull { flags ->
            runCatching {
                usable(String(Base64.decode(compact, flags), StandardCharsets.UTF_8))
            }.getOrNull()
        }
        if (decoded != null) return decoded

        // Some servers expose a UTF-8 header through a Latin-1 decoder.
        val repaired = runCatching {
            val bytes = ByteArray(value.length) { index -> value[index].code.toByte() }
            usable(String(bytes, StandardCharsets.UTF_8))
        }.getOrNull()
        return repaired ?: usable(value)
    }

    private fun formatSubscriptionTraffic(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        // 3x-ui sends: upload=N; download=N; total=N; expire=N.
        // total=0 is a valid unlimited plan, not missing traffic data.
        val fields = raw.split(Regex("\\s*[,;]\\s*")).mapNotNull { item ->
            val pair = item.split("=", limit = 2)
            if (pair.size != 2) null else pair[0].trim().lowercase() to pair[1].trim().toLongOrNull()
        }.toMap()
        val uploaded = fields["upload"]?.takeIf { it >= 0L } ?: return null
        val downloaded = fields["download"]?.takeIf { it >= 0L } ?: return null
        val total = fields["total"]?.takeIf { it >= 0L } ?: return null
        val used = (uploaded.toDouble() + downloaded.toDouble()).toLong()
        if (total == 0L) {
            return "Использовано: ${formatTrafficBytes(used)} · безлимит"
        }
        val percent = (used.toDouble() * 100.0 / total.toDouble()).toInt()
        return "Использовано: ${formatTrafficBytes(used)} из ${formatTrafficBytes(total)} · $percent%"
    }

    private fun formatTrafficBytes(bytes: Long): String {
        val units = arrayOf("Б", "КБ", "МБ", "ГБ", "ТБ", "ПБ")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) { value /= 1024.0; unit++ }
        val digits = if (unit == 0 || value >= 100.0) 0 else if (value >= 10.0) 1 else 2
        return "%.${digits}f %s".format(java.util.Locale.getDefault(), value, units[unit])
    }

    private fun decodeAnnouncement(raw: String): String? {
        val value = raw.trim()
        if (value.isBlank()) return null
        val decoded = if (value.startsWith("base64:", ignoreCase = true)) {
            val payload = value.substringAfter(":").filterNot { it.isWhitespace() }
            runCatching {
                String(Base64.decode(payload, Base64.DEFAULT), StandardCharsets.UTF_8).trim()
            }.getOrNull()
        } else value
        return decoded?.takeIf { it.isNotBlank() && it.none { ch -> ch == '\u0000' } }?.take(500)
    }

    private fun extractAnnouncementFromBody(body: String): Pair<String, String?> {
        var announcement: String? = null
        val cleaned = body.lineSequence().filter { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("#announce:", ignoreCase = true)) {
                announcement = decodeAnnouncement(trimmed.substringAfter(":"))
                false
            } else true
        }.joinToString("\n")
        return cleaned to announcement
    }

    private fun decodeSubscriptionBody(body: String): String =
        SubscriptionParser.decodeBody(body)


    /**
     * Counts share-link entries in decoded subscription text without logging or
     * displaying any server addresses, IDs, passwords, or other credentials.
     * For Xray JSON subscriptions, counts the outbounds array.
     */
    private fun countSubscriptionCandidates(text: String): Int {
        val source = text.removePrefix("\uFEFF").trim()
        if (source.startsWith("{")) {
            val jsonCount = runCatching {
                JSONObject(source).optJSONArray("outbounds")?.length()
            }.getOrNull()
            if (jsonCount != null) return jsonCount
        }

        val schemePattern = Regex(
            "(?i)(?:^|[\\r\\n])\\s*(?:vless|vmess|trojan|ss|socks|hysteria2|hy2)://"
        )
        val directCount = schemePattern.findAll(source).count()
        if (directCount > 0) return directCount

        // A subscription may be Base64 wrapped. Decode only for counting;
        // libXray remains responsible for the actual parsing and validation.
        val compact = source.filterNot { it.isWhitespace() }
        val flags = intArrayOf(Base64.DEFAULT, Base64.URL_SAFE or Base64.NO_WRAP)
        for (flag in flags) {
            val decoded = runCatching {
                String(Base64.decode(compact, flag), StandardCharsets.UTF_8).trim()
            }.getOrNull() ?: continue
            val decodedCount = schemePattern.findAll(decoded).count()
            if (decodedCount > 0) return decodedCount
            if (decoded.startsWith("{")) {
                val jsonCount = runCatching {
                    JSONObject(decoded).optJSONArray("outbounds")?.length()
                }.getOrNull()
                if (jsonCount != null) return jsonCount
            }
        }
        return 0
    }

    /**
     * Re-validates each subscription entry independently to identify which
     * entry numbers are rejected by libXray. No link contents or credentials
     * are logged or shown to the user.
     */
    private fun findRejectedCandidateIndexes(text: String): List<String> {
        val source = text.removePrefix("\uFEFF").trim()
        val candidates = mutableListOf<Pair<String, String>>()

        if (source.startsWith("{")) {
            val outbounds = runCatching {
                JSONObject(source).optJSONArray("outbounds")
            }.getOrNull()
            if (outbounds != null) {
                for (i in 0 until outbounds.length()) {
                    val outbound = outbounds.optJSONObject(i) ?: continue
                    val protocol = outbound.optString("protocol").ifBlank { "неизвестный протокол" }
                    val config = JSONObject().put("outbounds", JSONArray().put(outbound))
                    candidates.add(config.toString() to protocol)
                }
            }
        } else {
            val lines = source.lineSequence().map { it.trim() }
                .filter { line ->
                    val scheme = line.substringBefore("://", "")
                    line.contains("://") &&
                        scheme.matches(Regex("(?i)vless|vmess|trojan|ss|socks|hysteria2|hy2"))
                }
            for (line in lines) {
                val protocol = line.substringBefore("://").uppercase()
                    .let { if (it == "HY2") "HYSTERIA2" else it }
                candidates.add(line to protocol)
            }
        }

        if (candidates.isEmpty()) {
            val compact = source.filterNot { it.isWhitespace() }
            val flags = intArrayOf(Base64.DEFAULT, Base64.URL_SAFE or Base64.NO_WRAP)
            for (flag in flags) {
                val decoded = runCatching {
                    String(Base64.decode(compact, flag), StandardCharsets.UTF_8).trim()
                }.getOrNull() ?: continue
                if (decoded.isNotBlank() && decoded != source) {
                    val result = findRejectedCandidateIndexes(decoded)
                    if (result.isNotEmpty()) return result
                }
            }
            return emptyList()
        }

        return candidates.mapIndexedNotNull { index, candidate ->
            val validation = runCatching {
                JSONObject(
                    LibXray.invoke(
                        JSONObject()
                            .put("apiVersion", 3)
                            .put("method", "convertShareLinksToXrayJson")
                            .put("payload", JSONObject().put("text", candidate.first))
                            .toString()
                    )
                )
            }.getOrNull()

            if (validation?.optBoolean("success", false) == true) {
                null
            } else {
                val rawError = validation?.optString("error").orEmpty().lowercase()
                val safeReason = when {
                    "invalid vless identifier" in rawError -> "неверный идентификатор VLESS"
                    "unsupported vless encryption value" in rawError -> "Xray не поддерживает указанное значение encryption VLESS"
                    "missing required vless encryption=none setting" in rawError -> "в конфигурации VLESS отсутствует обязательное encryption=none"
                    "vless encryption field used in an invalid configuration section" in rawError -> "параметр encryption VLESS находится не в том разделе конфигурации"
                    "unsupported vless flow" in rawError -> "неподдерживаемый режим VLESS"
                    "invalid server address or port" in rawError -> "неверный адрес сервера или порт"
                    "unsupported or invalid transport settings" in rawError -> "неподдерживаемые или некорректные параметры транспорта"
                    "invalid tls/reality settings" in rawError -> "некорректные параметры TLS/Reality"
                    "xray rejected the outbound configuration" in rawError -> "Xray отклонил конфигурацию"
                    else -> "ошибка разбора или проверки конфигурации Xray"
                }
                "№${index + 1} (${candidate.second}): $safeReason"
            }
        }
    }

    /**
     * Shows only non-secret VLESS transport/security metadata for comparison.
     * Values such as server, UUID, password, SNI, keys, host and paths are never shown.
     */
    private fun describeSubscriptionCandidates(text: String): List<String> {
        val source = text.removePrefix("\uFEFF").trim()
        val candidates = mutableListOf<Pair<String, String>>()

        if (source.startsWith("{")) {
            val outbounds = runCatching {
                JSONObject(source).optJSONArray("outbounds")
            }.getOrNull()
            if (outbounds != null) {
                for (i in 0 until outbounds.length()) {
                    val outbound = outbounds.optJSONObject(i) ?: continue
                    if (!outbound.optString("protocol").equals("vless", true)) continue
                    candidates.add("json" to outbound.toString())
                }
            }
        } else {
            source.lineSequence().map { it.trim() }
                .filter { it.startsWith("vless://", true) }
                .forEach { candidates.add("uri" to it) }
        }

        if (candidates.isEmpty()) {
            val compact = source.filterNot { it.isWhitespace() }
            val flags = intArrayOf(Base64.DEFAULT, Base64.URL_SAFE or Base64.NO_WRAP)
            for (flag in flags) {
                val decoded = runCatching {
                    String(Base64.decode(compact, flag), StandardCharsets.UTF_8).trim()
                }.getOrNull() ?: continue
                if (decoded.isNotBlank() && decoded != source) {
                    val result = describeSubscriptionCandidates(decoded)
                    if (result.isNotEmpty()) return result
                }
            }
            return emptyList()
        }

        return candidates.mapIndexed { index, candidate ->
            val security: String
            val network: String
            val flowPresent: Boolean
            val sniPresent: Boolean
            val publicKeyPresent: Boolean
            val shortIdPresent: Boolean
            val fingerprintPresent: Boolean
            val pathPresent: Boolean
            val hostPresent: Boolean
            val serviceNamePresent: Boolean

            if (candidate.first == "json") {
                val outbound = JSONObject(candidate.second)
                val stream = outbound.optJSONObject("streamSettings") ?: JSONObject()
                security = stream.optString("security").ifBlank { "не задана" }
                network = stream.optString("network").ifBlank { "не задан" }
                val settings = outbound.optJSONObject("settings") ?: JSONObject()
                val vnext = settings.optJSONArray("vnext")
                val user = vnext?.optJSONObject(0)?.optJSONArray("users")?.optJSONObject(0)
                flowPresent = !user?.optString("flow").isNullOrBlank()
                val tls = stream.optJSONObject("tlsSettings") ?: JSONObject()
                val reality = stream.optJSONObject("realitySettings") ?: JSONObject()
                sniPresent = !tls.optString("serverName").isBlank() ||
                    !reality.optString("serverName").isBlank()
                publicKeyPresent = !reality.optString("publicKey").isBlank()
                shortIdPresent = !reality.optString("shortId").isBlank()
                fingerprintPresent = !tls.optString("fingerprint").isBlank() ||
                    !reality.optString("fingerprint").isBlank()
                val transport = stream.optJSONObject("wsSettings")
                    ?: stream.optJSONObject("httpSettings")
                    ?: stream.optJSONObject("splithttpSettings")
                    ?: JSONObject()
                pathPresent = !transport.optString("path").isBlank()
                hostPresent = !transport.optJSONObject("headers")?.optString("Host").isNullOrBlank() ||
                    !transport.optString("host").isBlank()
                serviceNamePresent = !stream.optJSONObject("grpcSettings")
                    ?.optString("serviceName").isNullOrBlank()
            } else {
                val uri = android.net.Uri.parse(candidate.second)
                security = uri.getQueryParameter("security") ?: "не задана"
                network = uri.getQueryParameter("type") ?: "не задан"
                flowPresent = !uri.getQueryParameter("flow").isNullOrBlank()
                sniPresent = !uri.getQueryParameter("sni").isNullOrBlank()
                publicKeyPresent = !uri.getQueryParameter("pbk").isNullOrBlank()
                shortIdPresent = !uri.getQueryParameter("sid").isNullOrBlank()
                fingerprintPresent = !uri.getQueryParameter("fp").isNullOrBlank()
                pathPresent = !uri.getQueryParameter("path").isNullOrBlank()
                hostPresent = !uri.getQueryParameter("host").isNullOrBlank()
                serviceNamePresent = !uri.getQueryParameter("serviceName").isNullOrBlank()
            }

            fun yesNo(value: Boolean) = if (value) "есть" else "нет"
            "№${index + 1} security=$security, transport=$network, flow=${yesNo(flowPresent)}, " +
                "SNI=${yesNo(sniPresent)}, pbk=${yesNo(publicKeyPresent)}, sid=${yesNo(shortIdPresent)}, " +
                "fp=${yesNo(fingerprintPresent)}, path=${yesNo(pathPresent)}, host=${yesNo(hostPresent)}, " +
                "serviceName=${yesNo(serviceNamePresent)}"
        }
    }

    /**
     * Imports every subscription entry independently. A failed entry is retained
     * as a private raw link and can be retried when the user taps it.
     */
    private fun parseSubscriptionEntries(text: String, metadata: JSONObject? = null): MutableList<JSONObject> =
        SubscriptionParser.parseEntries(text, metadata)

    /**
     * JPN only lists servers protected by TLS or REALITY.
     * Other security modes (including none) are intentionally excluded.
     */
    private fun hasTlsOrRealityProtection(outbound: JSONObject): Boolean {
        val streamSettings = outbound.optJSONObject("streamSettings") ?: return false
        val security = streamSettings.optString("security")
        return security.equals("tls", ignoreCase = true) ||
            security.equals("reality", ignoreCase = true)
    }

    private fun confirmDeleteSubscription() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Удалить подписку?")
            .setMessage("Будут удалены адрес подписки и все сохранённые серверы. Активное VPN-подключение при этом не отключится.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                preferences.edit()
                    .remove(KEY_SUBSCRIPTION_URL)
                    .remove(KEY_SUBSCRIPTION_CONTENT)
                    .remove(KEY_SUBSCRIPTION_ANNOUNCE)
                    .remove(KEY_SUBSCRIPTION_TRAFFIC)
                    .remove(KEY_SAVED_NODES)
                    .apply()
                AutoSubscriptionScheduler.update(this@MainActivity)
                subscriptionInput.setText("")
                nodes.clear()
                renderNodes()
                setStatus("Подписка и сохранённые серверы удалены")
            }
            .show()
    }

    private fun appendSectionVisibilityDiagnostic(stage: String) {
        if (!::restoreDiagnosticView.isInitialized || !::mainServersSection.isInitialized ||
            !::nodesContainer.isInitialized
        ) return

        fun visibilityName(view: android.view.View): String = when (view.visibility) {
            android.view.View.VISIBLE -> "VISIBLE"
            android.view.View.INVISIBLE -> "INVISIBLE"
            else -> "GONE"
        }

        val mainContent = nodesContainer.parent as? android.view.View
        val sectionContent = mainServersSection.getChildAt(1)
        val contentHeight = sectionContent?.layoutParams?.height ?: -1
        val contentAlpha = sectionContent?.alpha ?: -1f
        val snapshot = "UI $stage: панель=${visibilityName(mainServersSection)}, " +
            "контент=${sectionContent?.let { visibilityName(it) } ?: "нет"}, " +
            "список=${visibilityName(nodesContainer)}, " +
            "mainContent=${mainContent?.let { visibilityName(it) } ?: "нет"}, " +
            "height=$contentHeight, alpha=$contentAlpha"
        val current = restoreDiagnosticView.text?.toString().orEmpty()
        restoreDiagnosticView.text = if (current.isBlank()) snapshot else "$current\n$snapshot"
        restoreDiagnosticView.visibility = android.view.View.VISIBLE
    }

    private fun restoreSavedSubscription() {
        val saved = preferences.getString(KEY_SAVED_NODES, null)
        if (saved == null) {
            restoreDiagnosticView.text = "Диагностика: сохранённый список отсутствует"
            restoreDiagnosticView.visibility = android.view.View.VISIBLE
            return
        }

        try {
            val array = JSONArray(saved)
            var savedWireGuardCount = 0
            val savedProtocolSummary = linkedMapOf<String, Int>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val protocol = item.optString("protocol").ifBlank { "(пусто)" }
                savedProtocolSummary[protocol] = (savedProtocolSummary[protocol] ?: 0) + 1
                if (protocol.equals("wireguard", ignoreCase = true)) {
                    savedWireGuardCount++
                }
            }

            nodes.clear()
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.let { nodes.add(JSONObject(it.toString())) }
            }

            // The Activity can be recreated while the VPN service keeps running.
            // Restore the selected row from persistent state instead of relying
            // on the Activity-local selectedNodeIndex (which starts at -1).
            val savedIndex = preferences.getInt(KEY_SELECTED_NODE_INDEX, -1)
            val activeServerName = if (isVpnRunning()) {
                preferences.getString("vpn_server_name", null)?.trim().orEmpty()
            } else {
                ""
            }
            val activeNameMatches = if (activeServerName.isNotBlank()) {
                nodes.indices.filter { index ->
                    val nodeName = nodes[index].optString("tag")
                        .ifBlank { "Сервер ${index + 1}" }
                    nodeName.equals(activeServerName, ignoreCase = true)
                }
            } else {
                emptyList()
            }

            selectedNodeIndex = when {
                activeNameMatches.size == 1 -> activeNameMatches.single()
                savedIndex in nodes.indices -> savedIndex
                else -> -1
            }
            if (selectedNodeIndex >= 0 && selectedNodeIndex != savedIndex) {
                preferences.edit().putInt(KEY_SELECTED_NODE_INDEX, selectedNodeIndex).apply()
            }

            renderNodes()
            nodesContainer.post { appendSectionVisibilityDiagnostic("после восстановления серверов") }
            val restoredWireGuardCount = nodes.count {
                it.optString("protocol").equals("wireguard", ignoreCase = true)
            }
            val protocols = savedProtocolSummary.entries.joinToString { "${it.key}: ${it.value}" }
            restoreDiagnosticView.text =
                "Диагностика запуска: TUN pref=${getSharedPreferences("jpn_settings", Context.MODE_PRIVATE).getBoolean("main_servers_expanded", true)}, TURN pref=${getSharedPreferences("jpn_settings", Context.MODE_PRIVATE).getBoolean("turn_servers_expanded", false)}; JSON=${array.length()}, WG в JSON=$savedWireGuardCount, WG после восстановления=$restoredWireGuardCount; протоколы: ${protocols.ifBlank { "нет" }}"
            restoreDiagnosticView.visibility = android.view.View.VISIBLE
        } catch (error: Exception) {
            nodes.clear()
            renderNodes()
            restoreDiagnosticView.text =
                "Ошибка восстановления списка: ${error.javaClass.simpleName}: ${error.message ?: "без описания"}"
            restoreDiagnosticView.visibility = android.view.View.VISIBLE
        }
    }

    private fun safeImportError(message: String?): String {
        val error = message.orEmpty().lowercase()
        return when {
            "invalid server address or port" in error -> "неверный адрес сервера или порт"
            "invalid vless identifier" in error -> "неверный идентификатор VLESS"
            "unsupported vless encryption value" in error -> "Xray не поддерживает указанное значение encryption VLESS"
            "missing required vless encryption=none setting" in error -> "в конфигурации VLESS отсутствует обязательное encryption=none"
            "vless encryption field used in an invalid configuration section" in error -> "параметр encryption VLESS находится не в том разделе конфигурации"
            "unsupported vless flow" in error -> "неподдерживаемый режим VLESS"
            "unsupported or invalid transport" in error -> "неподдерживаемые параметры транспорта"
            "invalid tls" in error || "reality" in error -> "некорректные параметры TLS/Reality"
            else -> "ошибка разбора конфигурации"
        }
    }

    private fun parseShareLinks(text: String): JSONArray {
        val request = JSONObject()
            .put("apiVersion", 3)
            .put("method", "convertShareLinksToXrayJson")
            .put("payload", JSONObject().put("text", text))
        val response = JSONObject(LibXray.invoke(request.toString()))
        if (!response.optBoolean("success", false)) {
            throw IllegalArgumentException(
                response.optString("error").ifBlank { "Xray не смог разобрать подписку" }
            )
        }
        return response.optJSONObject("data")?.optJSONArray("outbounds")
            ?: throw IllegalArgumentException("Xray не вернул список серверов")
    }

    /**
     * Measures the selected Xray outbound directly through libXray.
     * This follows Happ's proxy-delay check and does not create an Android VPN/TUN interface.
     */
    private fun checkServersLatency(button: ImageButton? = null) {
        if (blockManagementActionWhileTurn()) return
        if (pingCheckRunning) return
        val checkIndices = ordinaryNodeIndices.toList()
        if (checkIndices.isEmpty()) {
            setStatus("Нет основных серверов для проверки")
            return
        }

        pingCheckRunning = true
        pingButtonForCheck = button
        button?.isEnabled = false
        button?.alpha = 0.45f
        vpnButton.isEnabled = false
        nodesContainer.isEnabled = false
        wireGuardNodesContainer.isEnabled = false

        // libXray pingBatch refuses to run while the regular VPN core is alive.
        // Stop the tunnel, perform checks in isolation, then restore the same server.
        if (isVpnRunning()) {
            pingRestoreVpn = true
            pingSuppressHaptics = true
            pingWaitingForVpnStop = true
            setStatus("Временно отключаю VPN для проверки серверов…")
            XrayVpnService.stop(this, recoverIncompleteTurn = false)
            return
        }

        val snapshot = checkIndices.map { globalIndex ->
            globalIndex to JSONObject(nodes[globalIndex].toString())
        }
        setStatus("Подготавливаю проверку основных серверов…")

        Thread {
            try {
                snapshot.forEachIndexed { index, entry ->
                    val globalIndex = entry.first
                    val savedNode = entry.second
                    mainHandler.post {
                        setStatus("Проверяю основной сервер ${index + 1} из ${snapshot.size}…")
                    }

                    var result: Int? = null
                    var failure: String? = null
                    try {
                        val outbound = resolveOutboundForCheck(savedNode)
                        val config = buildXrayConfig(outbound)
                        val request = JSONObject()
                            .put("apiVersion", 3)
                            .put("method", "pingBatch")
                            .put(
                                "payload",
                                JSONObject()
                                    .put(
                                        "configs",
                                        JSONArray().put(
                                            JSONObject()
                                                .put("xrayJson", config)
                                                .put("outboundTag", outbound.optString("tag"))
                                        )
                                    )
                                    .put("timeout", 7)
                                    .put("url", "https://www.gstatic.com/generate_204")
                            )
                        val response = JSONObject(LibXray.invoke(request.toString()))
                        if (!response.optBoolean("success", false)) {
                            throw IllegalStateException(
                                response.optString("error").ifBlank { "Ошибка проверки Xray" }
                            )
                        }
                        val pingResult = response.optJSONObject("data")
                            ?.optJSONArray("results")
                            ?.optJSONObject(0)
                            ?: throw IllegalStateException("Xray не вернул результат проверки")
                        if (pingResult.optBoolean("success", false)) {
                            result = pingResult.optLong("delay").coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                        } else {
                            throw IllegalStateException(
                                pingResult.optString("error").ifBlank { "Сервер не ответил" }
                            )
                        }
                    } catch (error: Exception) {
                        failure = generateSequence(error as Throwable?) { it.cause }
                            .take(5)
                            .joinToString(" → ") { cause ->
                                "${cause.javaClass.simpleName}: ${cause.message ?: "без текста"}"
                            }
                    }

                    mainHandler.post {
                        if (globalIndex in nodes.indices) {
                            nodes[globalIndex].remove("jpnPingMs")
                            nodes[globalIndex].remove("jpnPingFailed")
                            nodes[globalIndex].remove("jpnPingError")
                            if (result != null) {
                                nodes[globalIndex].put("jpnPingMs", result)
                            } else {
                                nodes[globalIndex].put("jpnPingFailed", true)
                                nodes[globalIndex].put("jpnPingError", failure ?: "Причина не определена")
                            }
                            renderNodes()
                        }
                    }
                }
            } finally {
                mainHandler.post {
                    pingCheckRunning = false
                    button?.isEnabled = true
                    button?.alpha = 1f
                    vpnButton.isEnabled = true
                    nodesContainer.isEnabled = true
                    wireGuardNodesContainer.isEnabled = true
                    val available = ordinaryNodeIndices.count { nodes[it].optInt("jpnPingMs", -1) >= 0 }
                    if (pingRestoreVpn) {
                        val restoreIndex = selectedNodeIndex.takeIf { it in nodes.indices }
                            ?: preferences.getInt(KEY_SELECTED_NODE_INDEX, -1)
                        val selected = nodes.getOrNull(restoreIndex)
                        if (selected != null) {
                            val name = selected.optString("tag").ifBlank { "Сервер ${restoreIndex + 1}" }
                            setStatus("Проверка завершена: доступно $available из ${snapshot.size}. Восстанавливаю VPN…")
                            connectToOutbound(selected, name)
                        } else {
                            pingRestoreVpn = false
                            pingSuppressHaptics = false
                            setStatus("Проверка завершена: доступно $available из ${snapshot.size}. Не удалось восстановить VPN: сервер не выбран")
                        }
                    } else {
                        setStatus("Проверка завершена: доступно $available из ${snapshot.size}")
                    }
                }
            }
        }.start()
    }

    private fun resolveOutboundForCheck(node: JSONObject): JSONObject {
        val rawShareLink = node.optString("jpnRawShareLink")
        if (rawShareLink.isBlank()) return JSONObject(node.toString())
        val parsed = parseShareLinks(rawShareLink)
        if (parsed.length() == 0) throw IllegalArgumentException("Не удалось разобрать конфигурацию сервера")
        return JSONObject(parsed.getJSONObject(0).toString())
    }

    private fun describeConnectionParameters(outbound: JSONObject): String {
        val values = mutableListOf<String>()
        fun addIfPresent(value: String?) {
            val normalized = value?.trim().orEmpty()
            if (normalized.isNotEmpty() && !normalized.equals("none", ignoreCase = true)) {
                values.add(normalized.uppercase(java.util.Locale.ROOT))
            }
        }

        addIfPresent(outbound.optString("protocol"))
        val streamSettings = outbound.optJSONObject("streamSettings")
        addIfPresent(streamSettings?.optString("network"))
        addIfPresent(streamSettings?.optString("security"))
        return values.joinToString(" / ")
    }

    private fun selectNodeAt(globalIndex: Int) {
        val node = nodes.getOrNull(globalIndex) ?: return
        selectedNodeIndex = globalIndex
        preferences.edit().putInt(KEY_SELECTED_NODE_INDEX, selectedNodeIndex).apply()
        renderNodes()
        val name = node.optString("tag").ifBlank { "Сервер ${globalIndex + 1}" }
        if (isVpnRunning()) {
            connectToOutbound(node, name)
        } else {
            setStatus("Выбран сервер: $name. VPN выключен — для подключения нажми «Вкл/Выкл».")
        }
    }

    private fun createNodesAdapter(indices: List<Int>): android.widget.BaseAdapter =
        object : android.widget.BaseAdapter() {
            override fun getCount(): Int = indices.size
            override fun getItem(position: Int): JSONObject = nodes[indices[position]]
            override fun getItemId(position: Int): Long = indices[position].toLong()

            override fun getView(position: Int, convertView: android.view.View?, parent: android.view.ViewGroup): android.view.View {
                val row = (convertView as? LinearLayout) ?: LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(9), dp(16), dp(9))
                    minimumHeight = dp(44)

                    addView(TextView(this@MainActivity).apply {
                        tag = "server_logo"
                        gravity = Gravity.CENTER
                        textSize = 20f
                        setTextColor(android.graphics.Color.WHITE)
                        background = android.graphics.drawable.GradientDrawable().apply {
                            shape = android.graphics.drawable.GradientDrawable.OVAL
                            setColor(0xFF293650.toInt())
                        }
                    }, LinearLayout.LayoutParams(dp(42), dp(32)).apply { marginEnd = dp(12) })

                    val serverTexts = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(TextView(this@MainActivity).apply {
                            tag = "server_name"
                            textSize = 16f
                            setTextColor(0xFF202124.toInt())
                            gravity = Gravity.CENTER_VERTICAL
                        }, matchWidth())
                        addView(TextView(this@MainActivity).apply {
                            tag = "server_parameters"
                            textSize = 11f
                            setTextColor(0xFF73777D.toInt())
                            gravity = Gravity.CENTER_VERTICAL
                            visibility = android.view.View.GONE
                        }, matchWidth())
                    }
                    addView(serverTexts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

                    addView(TextView(this@MainActivity).apply {
                        tag = "server_latency"
                        textSize = 14f
                        setTextColor(0xFF60646A.toInt())
                        gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
                        setPadding(dp(12), 0, 0, 0)
                    }, LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ))
                }

                val globalIndex = indices[position]
                val node = nodes[globalIndex]
                val name = node.optString("tag").ifBlank { "Сервер ${globalIndex + 1}" }
                val isWireGuard = node.optString("protocol").equals("wireguard", ignoreCase = true)
                val latency = node.optInt("jpnPingMs", -1)
                val latencyText = if (isWireGuard) "" else when {
                    latency >= 0 -> "$latency мс"
                    node.optBoolean("jpnPingFailed", false) -> "∞"
                    node.optBoolean("jpnNeedsValidation", false) -> "не проверен"
                    else -> ""
                }

                val emojiPattern = Regex("""(?:[\x{1F1E6}-\x{1F1FF}]{2}|[0-9#*]\uFE0F?\u20E3|[\x{1F300}-\x{1FAFF}\x{2600}-\x{27BF}](?:\uFE0F|[\x{1F3FB}-\x{1F3FF}])?(?:\u200D[\x{1F300}-\x{1FAFF}\x{2600}-\x{27BF}]\uFE0F?)*)""")
                val emoji = if (isWireGuard) null else emojiPattern.find(name)
                val displayName = if (emoji == null) name else name.removeRange(emoji.range).trim()
                row.findViewWithTag<TextView>("server_logo").apply {
                    visibility = if (isWireGuard) android.view.View.GONE else android.view.View.VISIBLE
                    text = emoji?.value ?: "≡"
                }
                row.findViewWithTag<TextView>("server_name").text = displayName.ifBlank { name }
                val connectionParameters = describeConnectionParameters(node)
                row.findViewWithTag<TextView>("server_parameters").apply {
                    text = connectionParameters
                    visibility = if (connectionParameters.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
                }
                row.findViewWithTag<TextView>("server_latency").apply {
                    text = latencyText
                    visibility = if (latencyText.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
                }

                if (globalIndex == selectedNodeIndex) {
                    row.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    row.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(0x664F4380)
                        cornerRadius = dp(8).toFloat()
                    }
                } else {
                    row.background = android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
                }
                row.findViewWithTag<TextView>("server_name").setTextColor(0xFFF1EDFF.toInt())
                row.findViewWithTag<TextView>("server_parameters").setTextColor(0xFFB8AED8.toInt())
                row.findViewWithTag<TextView>("server_latency").setTextColor(0xFFC9BFE5.toInt())
                return row
            }
        }

    private fun renderNodes() {
        nodesHeader.text = if (nodes.isEmpty()) {
            "Серверы не найдены"
        } else {
            val savedName = preferences.getString(KEY_SUBSCRIPTION_NAME, null)
            decodeProfileTitle(savedName.orEmpty())
                ?: runCatching {
                    URL(preferences.getString(KEY_SUBSCRIPTION_URL, null)).host
                }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "Подписка"
        }

        val announcement = preferences.getString(KEY_SUBSCRIPTION_ANNOUNCE, null).orEmpty().trim()
        subscriptionAnnouncementView.text = announcement
        subscriptionAnnouncementView.visibility = if (nodes.isNotEmpty() && announcement.isNotBlank()) android.view.View.VISIBLE else android.view.View.GONE

        val trafficText = formatSubscriptionTraffic(preferences.getString(KEY_SUBSCRIPTION_TRAFFIC, null))
        subscriptionTrafficView.text = trafficText.orEmpty()
        subscriptionTrafficView.visibility = if (nodes.isNotEmpty() && trafficText != null) android.view.View.VISIBLE else android.view.View.GONE

        selectedNodeIndex = selectedNodeIndex.takeIf { it in nodes.indices } ?: -1
        ordinaryNodeIndices = nodes.indices.filter {
            !nodes[it].optString("protocol").equals("wireguard", ignoreCase = true)
        }
        wireGuardNodeIndices = nodes.indices.filter {
            nodes[it].optString("protocol").equals("wireguard", ignoreCase = true)
        }
        // WireGuard entries are intentionally excluded from latency checks.
        wireGuardNodeIndices.forEach { index ->
            nodes[index].remove("jpnPingMs")
            nodes[index].remove("jpnPingFailed")
            nodes[index].remove("jpnPingError")
        }

        nodesContainer.adapter = createNodesAdapter(ordinaryNodeIndices)
        val hasServers = nodes.isNotEmpty()
        if (::mainServersSection.isInitialized) mainServersSection.visibility = if (hasServers) android.view.View.VISIBLE else android.view.View.GONE
        if (::turnServersSection.isInitialized) turnServersSection.visibility = if (hasServers) android.view.View.VISIBLE else android.view.View.GONE
        wireGuardNodesContainer.adapter = createNodesAdapter(wireGuardNodeIndices)
        ordinaryNodesHeader.visibility = if (ordinaryNodeIndices.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
        nodesContainer.visibility = if (ordinaryNodeIndices.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
        wireGuardNodesHeader.visibility = if (wireGuardNodeIndices.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
        wireGuardNodesContainer.visibility = if (wireGuardNodeIndices.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
        wireGuardNodesContainer.alpha = if (hasVkCallLink()) 1f else 0.45f
        if (::addSubscriptionButton.isInitialized) {
            val addSubscriptionVisibility = if (nodes.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
            addSubscriptionButton.visibility = addSubscriptionVisibility
            addSubscriptionArea.visibility = addSubscriptionVisibility
        }

        fun resizeList(list: ListView) {
            list.post {
                val adapter = list.adapter ?: return@post
                val availableWidth = list.width
                if (availableWidth <= 0 || adapter.count == 0) {
                    list.layoutParams = list.layoutParams.apply { height = 0 }
                    return@post
                }
                var contentHeight = 0
                for (index in 0 until adapter.count) {
                    val row = adapter.getView(index, null, list)
                    row.measure(
                        android.view.View.MeasureSpec.makeMeasureSpec(
                            availableWidth, android.view.View.MeasureSpec.EXACTLY
                        ),
                        android.view.View.MeasureSpec.makeMeasureSpec(
                            0, android.view.View.MeasureSpec.UNSPECIFIED
                        )
                    )
                    contentHeight += row.measuredHeight
                }
                contentHeight += list.dividerHeight * (adapter.count - 1).coerceAtLeast(0)
                list.layoutParams = list.layoutParams.apply {
                    height = contentHeight.coerceAtMost(dp(220))
                }
            }
        }
        resizeList(nodesContainer)
        resizeList(wireGuardNodesContainer)
    }

    private fun connectToOutbound(outbound: JSONObject, name: String) {
        val rawShareLink = outbound.optString("jpnRawShareLink")
        if (rawShareLink.isNotBlank()) {
            hideKeyboard()
            setStatus("Проверяю сервер: $name…")
            Thread {
                try {
                    val parsed = parseShareLinks(rawShareLink)
                    if (parsed.length() == 0) throw IllegalArgumentException("Xray не вернул конфигурацию сервера")
                    val resolved = JSONObject(parsed.getJSONObject(0).toString())
                    mainHandler.post { connectToOutbound(resolved, name) }
                } catch (error: Exception) {
                    mainHandler.post {
                        setStatus("Сервер сохранён, но пока не поддерживается: ${safeImportError(error.message)}")
                        if (launchedFromShortcut) finish()
                    }
                }
            }.start()
            return
        }
        if (outbound.optString("protocol").equals("wireguard", ignoreCase = true) && !hasVkCallLink()) {
            showMissingVkCallLinkMessage()
            return
        }

        getSharedPreferences("jpn_settings", MODE_PRIVATE)
            .edit()
            .putString("vpn_server_name", name)
            .apply()

        if (isVpnRunning()) {
            pendingSelectedOutbound = JSONObject(outbound.toString())
            pendingSelectedName = name
            setStatus("Переключаюсь на сервер: $name…")
            XrayVpnService.stop(this, recoverIncompleteTurn = false)
            return
        }

        hideKeyboard()
        updateVpnButtonAppearance(running = true, connecting = true)
        setStatus("Подключаюсь: $name…")

        Thread {
            try {
                val config = buildXrayConfig(outbound)
                mainHandler.post {
                    pendingXrayConfig = config
                    val permissionIntent = VpnService.prepare(this)
                    if (permissionIntent != null) {
                        @Suppress("DEPRECATION")
                        startActivityForResult(permissionIntent, VPN_REQUEST_CODE)
                    } else {
                        startVpnService(config)
                    }
                }
            } catch (error: Exception) {
                mainHandler.post {
                    updateVpnButtonAppearance(running = false, connecting = false)
                    setStatus("Ошибка конфигурации: ${error.message ?: "не удалось подготовить"}")
                    if (launchedFromShortcut) finish()
                }
            }
        }.start()
    }


    private fun hasVkCallLink(): Boolean =
        getSharedPreferences("jpn_settings", Context.MODE_PRIVATE)
            .getString(TurnSettingsActivity.KEY_VK_LINK, "")
            .orEmpty().trim().isNotEmpty()

    private fun showMissingVkCallLinkMessage() {
        val message = "Чтобы заработало, добавь линк ВК"
        setStatus(message)
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
        if (launchedFromShortcut) finish()
    }

    private fun turnPeerAddressFromWireGuard(outbound: JSONObject): String {
        val peers = outbound.optJSONObject("settings")?.optJSONArray("peers")
            ?: throw IllegalArgumentException("В WireGuard-профиле не найдены настройки Peer")
        if (peers.length() != 1) {
            throw IllegalArgumentException("TURN поддерживает WireGuard-профиль только с одним Peer")
        }
        val endpoint = peers.optJSONObject(0)?.optString("endpoint").orEmpty().trim()
        if (endpoint.isBlank()) {
            throw IllegalArgumentException("В WireGuard-профиле не указан Endpoint")
        }
        val host = if (endpoint.startsWith("[")) {
            endpoint.substringAfter("[", "").substringBefore("]", "")
        } else {
            endpoint.substringBeforeLast(":", "")
        }.trim()
        val port = endpoint.substringAfterLast(":", "").toIntOrNull()
        if (host.isBlank() || port == null || port !in 1..65535) {
            throw IllegalArgumentException("Не удалось определить адрес WireGuard-сервера из Endpoint")
        }
        val formattedHost = if (host.contains(":")) "[$host]" else host
        return "$formattedHost:56000"
    }

    private fun buildXrayConfig(selectedOutbound: JSONObject): String {
        val routingPreferences = getSharedPreferences("jpn_settings", Context.MODE_PRIVATE)
        val directOutbound = JSONObject()
            .put("tag", "jpn-direct")
            .put("protocol", "freedom")
            .put("settings", JSONObject())
        val metadata = selectedOutbound.optJSONObject("jpnSubscriptionMetadata")
        val selected = SubscriptionMetadata.applyToOutbound(selectedOutbound)
        selected.remove("jpnSubscriptionMetadata")

        // TURN is an additional transport for a WireGuard profile. The original
        // remote WG endpoint is replaced only in this in-memory Xray config;
        // the saved subscription profile remains unchanged.
        val turnPrefs = getSharedPreferences("jpn_settings", Context.MODE_PRIVATE)
        val selectedIsWireGuard =
            selected.optString("protocol").equals("wireguard", ignoreCase = true)
        val turnConfig = if (selectedIsWireGuard) {
            val vkLinks = turnPrefs.getString(TurnSettingsActivity.KEY_VK_LINK, "").orEmpty()
                .lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
            val vkLink = vkLinks.firstOrNull().orEmpty()
            if (vkLinks.isEmpty()) {
                throw IllegalArgumentException("Чтобы заработало, добавь хотя бы одну ссылку VK Call")
            }
            val vkCookieAuth = turnPrefs.getBoolean(TurnSettingsActivity.KEY_VK_COOKIE_AUTH, true)
            if (vkCookieAuth && !VKCookieStore.hasSavedCookie(this)) {
                throw IllegalArgumentException("Для авторизации VK сначала войди в аккаунт в настройках TURN")
            }
            val turnPeer = turnPeerAddressFromWireGuard(selected)
            val localPort = turnPrefs.getString(TurnSettingsActivity.KEY_LOCAL_PORT, "9000")
                ?.toIntOrNull()?.takeIf { it in 1024..65535 }
                ?: throw IllegalArgumentException("Некорректный локальный UDP-порт TURN")
            val threads = turnPrefs.getString(TurnSettingsActivity.KEY_THREADS, "20")
                ?.toIntOrNull()?.takeIf { it in 1..64 }
                ?: throw IllegalArgumentException("Проверь количество потоков TURN")
            val streamsPerCredential = 10
            val peers = selected.optJSONObject("settings")?.optJSONArray("peers")
                ?: throw IllegalArgumentException("В WireGuard-профиле не найдены настройки Peer")
            val wgPeer = peers.optJSONObject(0)
                ?: throw IllegalArgumentException("Некорректный WireGuard Peer")
            wgPeer.put("endpoint", "127.0.0.1:$localPort")
            JSONObject()
                .put("peer", turnPeer)
                .put("vkLink", vkLink)
                .put("vkLinks", JSONArray(vkLinks))
                .put("vkCookieAuth", vkCookieAuth)
                .put("listen", "127.0.0.1:$localPort")
                .put("threads", threads)
                .put("streamsPerCredential", streamsPerCredential)
        } else {
            null
        }

        val subscriptionDns = selectedOutbound.optJSONObject("jpnSubscriptionDns")
        selected.remove("jpnSubscriptionDns")

        // Happ keeps the DoH hostname for TLS SNI and pins that hostname to
        // the resolver IP. Using https://1.1.1.1 directly can fail certificate
        // validation because the certificate is issued to cloudflare-dns.com.
        val useSubscriptionDns = SubscriptionMetadata.boolean(metadata, "dns-from-json-enable") == true &&
            subscriptionDns?.optJSONArray("servers") != null
        val dns = if (useSubscriptionDns) {
            JSONObject(subscriptionDns!!.toString())
        } else {
            JSONObject()
                .put("servers", JSONArray()
                    .put("https://cloudflare-dns.com/dns-query")
                    .put("https://dns.google/dns-query"))
                .put("hosts", JSONObject()
                    .put("cloudflare-dns.com", "1.1.1.1")
                    .put("dns.google", "8.8.8.8")
                    .put("domain:googleapis.cn", "googleapis.com"))
        }
        if (metadata?.has("preferred-ip-type") == true) {
            dns.put("queryStrategy", SubscriptionMetadata.preferredIpQueryStrategy(metadata))
        } else if (!dns.has("queryStrategy")) {
            dns.put("queryStrategy", "UseIP")
        }

        val dnsHosts = dns.optJSONObject("hosts") ?: JSONObject().also { dns.put("hosts", it) }
        SubscriptionMetadata.addResolveAddress(dnsHosts, selected, metadata)
        SubscriptionMetadata.addServerResolutionDns(dns, dnsHosts, selected, metadata)

        // Match Happ's normal VPN mode: Android's system DNS server is
        // reached through the selected proxy like all other traffic. Xray's
        // DNS section remains available for resolving proxy/server hostnames.
        // There is no separate DNS outbound or direct/site-routing exception.
        val outbounds = JSONArray().put(selected).put(directOutbound)
        val config = JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("dns", dns)
            .put("outbounds", outbounds)
            .put("env", JSONObject().put("xray.location.asset", filesDir.absolutePath))
        if (turnConfig != null) config.put("jpnTurn", turnConfig)

        val tunMtu = metadata?.optString("xray-tun-mtu")?.toIntOrNull()
            ?.takeIf { it in 1280..9000 } ?: 1500
        config.put("jpnTunMtu", tunMtu)
        config.put("jpnSniffingEnabled", SubscriptionMetadata.boolean(metadata, "sniffing-enable") ?: true)

        val routingRules = JSONArray()
        // Site routing belongs to TUN mode only; TURN must not bypass the tunnel.
        if (turnConfig == null && routingPreferences.getBoolean("site_routing_enabled", false)) {
            val domains = JSONArray()
            routingPreferences.getString("site_direct_geosite", "").orEmpty()
                .lineSequence().map { it.trim() }.filter { it.isNotBlank() }
                .distinct().forEach { category -> domains.put("geosite:$category") }
            routingPreferences.getString("site_manual_domains", "").orEmpty()
                .lineSequence().map { it.substringBefore("#").trim() }.filter { it.isNotBlank() }
                .distinct().forEach { entry ->
                    val rule = when {
                        entry.startsWith("domain:", true) ||
                            entry.startsWith("full:", true) ||
                            entry.startsWith("regexp:", true) ||
                            entry.startsWith("geosite:", true) -> entry
                        else -> "domain:$entry"
                    }
                    domains.put(rule)
                }

            val ips = JSONArray()
            routingPreferences.getString("site_direct_geoip", "").orEmpty()
                .lineSequence().map { it.trim() }.filter { it.isNotBlank() }
                .distinct().forEach { category -> ips.put("geoip:$category") }
            routingPreferences.getString("site_manual_ips", "").orEmpty()
                .lineSequence().map { it.substringBefore("#").trim() }.filter { it.isNotBlank() }
                .distinct().forEach { ips.put(it) }

            // Xray combines conditions within one rule using AND semantics.
            // Domain and IP matches must therefore use separate direct rules.
            if (domains.length() > 0) {
                routingRules.put(JSONObject()
                    .put("type", "field")
                    .put("domain", domains)
                    .put("outboundTag", "jpn-direct"))
            }
            if (ips.length() > 0) {
                routingRules.put(JSONObject()
                    .put("type", "field")
                    .put("ip", ips)
                    .put("outboundTag", "jpn-direct"))
            }
        }

        config.put("routing", JSONObject()
            .put("domainStrategy", "AsIs")
            .put("rules", routingRules))
        return config.toString()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == QR_IMAGE_REQUEST_CODE) {
            if (resultCode == RESULT_OK) {
                val imageUri = data?.data
                if (imageUri == null) {
                    setStatus("Изображение QR-кода не выбрано")
                } else {
                    decodeSubscriptionQrImage(imageUri)
                }
            } else {
                setStatus("Загрузка изображения отменена")
            }
            return
        }
        if (requestCode != VPN_REQUEST_CODE) return

        val config = pendingXrayConfig
        pendingXrayConfig = null
        if (resultCode == RESULT_OK && config != null) {
            startVpnService(config)
        } else {
            updateVpnButtonAppearance(running = false, connecting = false)
            setStatus("Разрешение Android VPN не предоставлено")
        }
        if (launchedFromQuickSettings || launchedFromShortcut) finish()
    }

    private fun handleQuickSettingsIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_QUICK_SETTINGS_TOGGLE -> {
                intent.action = null
                if (isVpnRunning()) {
                    setStatus("Отключение VPN…")
                    XrayVpnService.stop(this)
                    return
                }
                connectToCurrentSelectedServer()
            }
            ACTION_SHORTCUT_CONNECT -> {
                intent.action = null
                if (isVpnRunning()) {
                    finish()
                    return
                }
                connectToCurrentSelectedServer()
            }
            ACTION_SHORTCUT_DISCONNECT -> {
                intent.action = null
                if (isVpnRunning()) XrayVpnService.stop(this)
                finish()
            }
        }
    }

    private fun connectToCurrentSelectedServer() {
        if (selectedNodeIndex !in nodes.indices) {
            selectedNodeIndex = preferences.getInt(KEY_SELECTED_NODE_INDEX, -1)
        }
        if (selectedNodeIndex !in nodes.indices && nodes.isNotEmpty()) {
            selectedNodeIndex = 0
            preferences.edit().putInt(KEY_SELECTED_NODE_INDEX, selectedNodeIndex).apply()
            renderNodes()
        }

        val selected = nodes.getOrNull(selectedNodeIndex)
        if (selected == null) {
            setStatus("Сначала добавь сервер в JPN")
            if (launchedFromShortcut) {
                android.widget.Toast.makeText(this, "Сначала добавь сервер в JPN", android.widget.Toast.LENGTH_LONG).show()
                finish()
            }
            return
        }
        val name = selected.optString("tag").ifBlank { "Сервер ${selectedNodeIndex + 1}" }
        connectToOutbound(selected, name)
    }

    private fun startVpnService(config: String) {
        try {
            XrayVpnService.start(this, config)
            setStatus("Запуск VPN…")
        } catch (error: Exception) {
            updateVpnButtonAppearance(running = false, connecting = false)
            setStatus("Не удалось запустить VPN: ${error.message ?: "ошибка"}")
            if (launchedFromShortcut) finish()
        }
        if (launchedFromShortcut) finish()
    }

    private fun chooseSubscriptionQrImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        startActivityForResult(intent, QR_IMAGE_REQUEST_CODE)
    }

    private fun decodeSubscriptionQrImage(uri: android.net.Uri) {
        setStatus("Распознаю QR-код на устройстве…")
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        try {
            val image = InputImage.fromFilePath(this, uri)
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                        ?.rawValue?.trim()
                    if (value.isNullOrBlank()) {
                        setStatus("В выбранном изображении QR-код не найден")
                    } else {
                        handleScannedQr(value)
                    }
                }
                .addOnFailureListener {
                    setStatus("Не удалось распознать QR-код на изображении")
                }
                .addOnCompleteListener {
                    scanner.close()
                }
        } catch (_: Exception) {
            scanner.close()
            setStatus("Не удалось открыть выбранное изображение")
        }
    }

    private fun scanSubscriptionQr() {
        setStatus("Открываю сканер QR-кода…")
        GmsBarcodeScanning.getClient(this)
            .startScan()
            .addOnSuccessListener { barcode ->
                val value = barcode.rawValue?.trim()
                if (value.isNullOrBlank()) {
                    setStatus("В QR-коде нет текста")
                } else {
                    handleScannedQr(value)
                }
            }
            .addOnCanceledListener {
                setStatus("Сканирование QR-кода отменено")
            }
            .addOnFailureListener {
                setStatus("Не удалось открыть сканер QR-кодов")
            }
    }

    private fun handleScannedQr(value: String) {
        // Always show the exact text recognized by the QR scanner in the
        // subscription field before starting the corresponding import flow.
        subscriptionInput.setText(value)
        subscriptionInput.setSelection(subscriptionInput.text.length)

        if (value.startsWith("https://", ignoreCase = true)) {
            loadSubscription()
            return
        }

        // Raw share links / subscription payloads are parsed in the background
        // immediately, just like pressing the subscription load action.
        setStatus("Загружаю данные из QR-кода…")
        Thread {
            val imported = runCatching {
                val decoded = decodeSubscriptionBody(value)
                parseSubscriptionEntries(decoded)
            }.getOrElse {
                mainHandler.post {
                    setStatus("QR распознан, но ссылка не поддерживается")
                }
                return@Thread
            }

            mainHandler.post {
                if (imported.isEmpty()) {
                    setStatus("В QR-коде не найдено серверов с защитой TLS или REALITY")
                    return@post
                }

                nodes.addAll(imported)
                preferences.edit()
                    .putString(KEY_SAVED_NODES, JSONArray(nodes).toString())
                    .apply()
                renderNodes()
                setStatus("Из QR-кода добавлено серверов: ${imported.size}. Всего в списке: ${nodes.size}")
                checkServersLatency()
            }
        }.start()
    }

    private fun pasteFromClipboard() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip: ClipData? = clipboard.primaryClip
        val value = clip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()

        if (value.isNullOrBlank()) {
            setStatus("В буфере обмена нет текста")
            return
        }
        subscriptionInput.setText(value)
        subscriptionInput.setSelection(subscriptionInput.text.length)
        setStatus("Ссылка вставлена в поле «Подписка»")
    }

    private fun isVpnRunning(): Boolean {
        val savedState = preferences.getString(KEY_VPN_STATE, "disconnected")
        if (savedState == "connected") return true

        return runCatching {
            val request = JSONObject()
                .put("apiVersion", 3)
                .put("method", "getXrayState")
            val response = JSONObject(LibXray.invoke(request.toString()))
            response.opt("data") == true
        }.getOrDefault(false)
    }

    private fun refreshVpnState() {
        val savedState = preferences.getString(KEY_VPN_STATE, "disconnected")
        val connecting = savedState == "connecting"
        val running = isVpnRunning() || connecting
        updateVpnButtonAppearance(running, connecting)
        if (connecting) {
            setStatus("Подключение…")
        } else if (running) {
            setStatus(formatTurnStatus("VPN подключён"))
        } else {
            val state = preferences.getString(KEY_VPN_STATE, "disconnected")
            val message = preferences.getString("vpn_message", "Отключено")
            setStatus(if (state == "error") message ?: "Ошибка VPN" else "Отключено")
        }
    }

    private fun showState(state: String, message: String) {
        updateVpnButtonAppearance(state == "connected" || state == "connecting", state == "connecting")
        updateManagementButtonsState()
        setStatus(message)

        // Vibrate only after a real stable-state transition. Ignore the
        // temporary disconnect while switching between servers.
        if (!pingSuppressHaptics &&
            (state == "connected" || state == "disconnected") &&
            state != lastHapticVpnState && pendingSelectedOutbound == null
        ) {
            vibrateForVpnTransition()
            lastHapticVpnState = state
        }
    }

    private fun formatTurnStatus(
        message: String,
        connections: Int = -1,
        limit: Int = -1
    ): String {
        val saved = preferences
        val actualLimit = if (limit >= 0) limit else saved.getInt("turn_connection_limit", 0)
        if (actualLimit <= 0) return message
        val actualConnections = if (connections >= 0) connections else saved.getInt("turn_connections", 0)
        return "$message · ${actualConnections.coerceIn(0, actualLimit)}/$actualLimit"
    }

    private fun vibrateForVpnTransition() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(65, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(65)
            }
        }
    }

    private var connectingBeamDrawable: ConnectingBeamDrawable? = null
    private var vpnButtonPulseAnimator: android.animation.ValueAnimator? = null
    private var vpnButtonAnimationState: String = ""

    private fun updateVpnButtonAppearance(running: Boolean, connecting: Boolean = false) {
        if (!::vpnButton.isInitialized) return

        val state = when {
            connecting -> "connecting"
            running -> "connected"
            else -> "disconnected"
        }
        val symbolColor = when (state) {
            "connected" -> 0xFFFFFFFF.toInt()
            "connecting" -> 0xFFF7EFFF.toInt()
            else -> 0xFFB8AED8.toInt()
        }
        val centerColor = when (state) {
            "connecting" -> 0xF07855B0.toInt()
            "connected" -> 0xF08B63D8.toInt()
            else -> 0x883A315F.toInt()
        }
        val edgeColor = when (state) {
            "connecting" -> 0xE33C2B68.toInt()
            "connected" -> 0xE52D2458.toInt()
            else -> 0x771C1940.toInt()
        }
        val outerColor = when (state) {
            "connected" -> 0xCC17132F.toInt()
            "connecting" -> 0xBB17132F.toInt()
            else -> 0x66100D25.toInt()
        }
        val borderColor = when (state) {
            "connecting" -> 0xFFFFD6FF.toInt()
            "connected" -> 0xFFFFC5FF.toInt()
            else -> 0x667F70A8.toInt()
        }

        vpnButton.setImageResource(R.drawable.jpn_power_symbol)
        vpnButton.imageTintList = android.content.res.ColorStateList.valueOf(symbolColor)
        vpnButton.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setGradientType(android.graphics.drawable.GradientDrawable.RADIAL_GRADIENT)
            setGradientCenter(0.34f, 0.28f)
            setGradientRadius(dp(112).toFloat())
            setColors(intArrayOf(centerColor, edgeColor, outerColor))
            setStroke(if (state == "disconnected") dp(1) else dp(2), borderColor)
        }
        vpnButton.alpha = 1f
        vpnButton.elevation = dp(when (state) {
            "connected" -> 16
            "connecting" -> 13
            else -> 4
        }).toFloat()
        vpnButton.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        vpnButton.clipToOutline = true

        if (connecting) {
            if (connectingBeamDrawable == null) {
                connectingBeamDrawable = ConnectingBeamDrawable(0xFFEAD8FF.toInt())
            }
            vpnButton.foreground = connectingBeamDrawable
        } else {
            connectingBeamDrawable?.stop()
            connectingBeamDrawable = null
            vpnButton.foreground = null
        }

        if (vpnButtonAnimationState != state || vpnButtonPulseAnimator == null) {
            vpnButtonPulseAnimator?.cancel()
            vpnButton.scaleX = 1f
            vpnButton.scaleY = 1f
            vpnButtonAnimationState = state

            val peakScale = when (state) {
                "connecting" -> 1.028f
                "connected" -> 1.038f
                else -> 1.014f
            }
            val baseElevation = dp(when (state) {
                "connected" -> 12
                "connecting" -> 9
                else -> 2
            }).toFloat()
            val peakElevation = when (state) {
                "connecting" -> dp(19).toFloat()
                "connected" -> dp(22).toFloat()
                else -> dp(4).toFloat()
            }
            vpnButtonPulseAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = when (state) {
                    "connecting" -> 1050L
                    "connected" -> 1750L
                    else -> 2600L
                }
                repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE
                interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                addUpdateListener { animation ->
                    val fraction = animation.animatedValue as Float
                    val scale = 1f + (peakScale - 1f) * fraction
                    vpnButton.scaleX = scale
                    vpnButton.scaleY = scale
                    vpnButton.elevation = baseElevation + (peakElevation - baseElevation) * fraction
                }
                start()
            }
        }
    }

    private fun isTurnProxyRunning(): Boolean =
        com.jpn.app.vpn.TurnDiagnostics.isProcessRunning(this)

    private fun blockManagementActionWhileTurn(): Boolean {
        if (!isTurnProxyRunning()) return false
        android.widget.Toast.makeText(
            this,
            "Сначала отключи TURN",
            android.widget.Toast.LENGTH_LONG
        ).show()
        return true
    }

    private fun updateManagementButtonsState() {
        if (!::refreshSubscriptionButton.isInitialized || !::pingButton.isInitialized) return
        val blocked = isTurnProxyRunning()
        val buttonAlpha = if (blocked) 0.38f else 1f
        refreshSubscriptionButton.alpha = buttonAlpha
        pingButton.alpha = buttonAlpha
        refreshSubscriptionButton.contentDescription = if (blocked)
            "Обновление подписки недоступно во время подключения через TURN"
        else "Обновить подписку"
        pingButton.contentDescription = if (blocked)
            "Проверка серверов недоступна во время подключения через TURN"
        else "Проверка серверов"
    }

    private fun setStatus(message: String) {
        if (::statusView.isInitialized) statusView.text = message
        updateManagementButtonsState()
    }

    private fun hideKeyboard() {
        val manager = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        manager.hideSoftInputFromWindow(subscriptionInput.windowToken, HIDE_NOT_ALWAYS)
        subscriptionInput.clearFocus()
    }

    /**
     * Apply standard Android pressed/ripple feedback to every settings row.
     * Reuse this helper for all settings items added in the future.
     */
    private fun selectableItemBackground(): android.graphics.drawable.Drawable? {
        val value = android.util.TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, value, true)
        return if (value.resourceId != 0) getDrawable(value.resourceId) else null
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}