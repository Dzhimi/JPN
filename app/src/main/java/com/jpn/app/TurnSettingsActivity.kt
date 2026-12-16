package com.jpn.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Switch
import android.widget.Toast

class TurnSettingsActivity : Activity() {

    private lateinit var vkLinkInput: EditText
    private lateinit var threadsInput: EditText
    private lateinit var vkAuthStatus: TextView
    private lateinit var vkAuthSwitch: Switch
    private lateinit var transportModeGroup: RadioGroup
    private var srtpTransportButtonId = View.NO_ID
    private var diagnosticsTapCount = 0
    private var lastDiagnosticsTap = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JpnTheme.applyBeforeCreate(this)

        val prefs = getSharedPreferences("jpn_settings", MODE_PRIVATE)
        if (!VKCookieStore.hasSavedCookie(this)) {
            showVkLoginRequired()
            return
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(20))
        }
        root.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(dp(18), dp(12) + insets.systemWindowInsetTop,
                dp(18), dp(20) + insets.systemWindowInsetBottom)
            insets
        }

        root.addView(TextView(this).apply {
            text = "‹   Назад"
            textSize = 18f
            setTextColor(0xFF514B83.toInt())
            setPadding(dp(4), dp(8), dp(4), dp(12))
            setOnClickListener { finish() }
        })

        root.addView(TextView(this).apply {
            text = "Ссылка VK Call"
            textSize = 22f
            setPadding(0, 0, 0, dp(14))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                val now = SystemClock.elapsedRealtime()
                if (now - lastDiagnosticsTap > 2500L) diagnosticsTapCount = 0
                lastDiagnosticsTap = now
                diagnosticsTapCount++
                if (diagnosticsTapCount >= 5) {
                    diagnosticsTapCount = 0
                    prefs.edit().putBoolean(KEY_TURN_DIAGNOSTICS_VISIBLE, true).apply()
                    Toast.makeText(this@TurnSettingsActivity,
                        "Диагностика TURN включена в меню настроек",
                        Toast.LENGTH_SHORT).show()
                }
            }
        })

        root.addView(TextView(this).apply {
            text = "Транспорт TURN"
            textSize = 14f
            setPadding(0, dp(8), 0, dp(5))
        })
        transportModeGroup = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            val savedTransport = prefs.getString(KEY_TRANSPORT_MODE, TRANSPORT_LEGACY)
                ?: TRANSPORT_LEGACY
            val legacy = RadioButton(this@TurnSettingsActivity).apply {
                id = View.generateViewId()
                text = "Legacy (DTLS)"
                isChecked = savedTransport != TRANSPORT_SRTP
            }
            val srtp = RadioButton(this@TurnSettingsActivity).apply {
                id = View.generateViewId()
                text = "SRTP"
                isEnabled = true
                isChecked = savedTransport == TRANSPORT_SRTP
            }
            srtpTransportButtonId = srtp.id
            addView(legacy)
            addView(srtp)
        }
        root.addView(transportModeGroup, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        root.addView(TextView(this).apply {
            text = "SRTP требует сервер, запущенный с параметром -srtp. PING/PONG используется только в Legacy."
            textSize = 12f
            setPadding(0, dp(2), 0, dp(6))
        })
        root.addView(TextView(this).apply {
            text = "Ссылка VK Call"
            textSize = 14f
            setPadding(0, dp(8), 0, dp(5))
        })
        vkLinkInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setSingleLine(false)
            minLines = 2
            maxLines = 4
            hint = "Каждая ссылка VK Call с новой строки"
            setText(prefs.getString(KEY_VK_LINK, "").orEmpty())
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.addView(vkLinkInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        vkAuthStatus = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(8), 0, dp(4))
        }
        root.addView(vkAuthStatus)
        vkAuthSwitch = Switch(this).apply {
            text = "Использовать авторизацию аккаунта VK"
            isChecked = prefs.getBoolean(KEY_VK_COOKIE_AUTH, false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(KEY_VK_COOKIE_AUTH, checked).apply()
                updateVkAuthStatus()
            }
        }
        root.addView(vkAuthSwitch)
        root.addView(Button(this).apply {
            text = "Войти через VK"
            setOnClickListener {
                startActivity(Intent(this@TurnSettingsActivity, VKAuthActivity::class.java))
            }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        root.addView(TextView(this).apply {
            text = "Общее количество подключений"
            textSize = 14f
            setPadding(0, dp(14), 0, dp(5))
        })
        threadsInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            hint = "Например, 10"
            setText(prefs.getString(KEY_THREADS, "40") ?: "40")
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        root.addView(threadsInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        root.addView(Button(this).apply {
            text = "Сохранить"
            setOnClickListener { saveSettings() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18) })

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        JpnTheme.apply(this, scroll)
    }

    override fun onResume() {
        super.onResume()
        updateVkAuthStatus()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VK_AUTH) {
            recreate()
        }
    }

    private fun showVkLoginRequired() {
        val pageBackground = if (JpnTheme.isDark(this)) 0xFF18191E.toInt() else android.graphics.Color.WHITE
        val root = android.widget.FrameLayout(this).apply {
            setBackgroundColor(pageBackground)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        content.addView(TextView(this).apply {
            text = "Нет активной сессии VK"
            textSize = 26f
            gravity = android.view.Gravity.CENTER
            setTextColor(JpnTheme.textPrimary(this@TurnSettingsActivity))
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        content.addView(Button(this).apply {
            text = "Войти в VK"
            textSize = 26f
            isAllCaps = false
            setTextColor(JpnTheme.textPrimary(this@TurnSettingsActivity))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(JpnTheme.surface(this@TurnSettingsActivity))
                setStroke(dp(3), JpnTheme.textPrimary(this@TurnSettingsActivity))
                cornerRadius = dp(18).toFloat()
            }
            setOnClickListener {
                startActivityForResult(
                    Intent(this@TurnSettingsActivity, VKAuthActivity::class.java),
                    REQUEST_VK_AUTH
                )
            }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(112)
        ).apply {
            topMargin = dp(38)
        })
        root.addView(content, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)
        window.statusBarColor = pageBackground
        window.navigationBarColor = pageBackground
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            window.decorView.systemUiVisibility = if (JpnTheme.isDark(this)) 0 else
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    private fun updateVkAuthStatus() {
        if (!::vkAuthStatus.isInitialized) return
        val enabled = getSharedPreferences("jpn_settings", MODE_PRIVATE)
            .getBoolean(KEY_VK_COOKIE_AUTH, false)
        val saved = VKCookieStore.hasSavedCookie(this)
        vkAuthStatus.text = when {
            enabled && saved -> "Авторизация VK включена. Сессия зашифрована на устройстве."
            enabled -> "Авторизация VK включена, но сначала нужно войти в аккаунт."
            saved -> "Сессия VK сохранена, но сейчас используется анонимный режим."
            else -> "Сейчас используется анонимный режим VK."
        }
    }

    private fun saveSettings() {
        val links = vkLinkInput.text.toString().lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
        if (links.any { !it.startsWith("https://", true) || !it.contains("/join/") }) {
            vkLinkInput.error = "Каждая ссылка должна быть HTTPS-ссылкой VK Call с /join/"
            return
        }
        val threads = threadsInput.text.toString().trim().toIntOrNull()
        if (threads == null || threads !in 1..64) {
            threadsInput.error = "Укажи число от 1 до 64"
            return
        }
        val selectedTransport = if (transportModeGroup.checkedRadioButtonId == srtpTransportButtonId) {
            TRANSPORT_SRTP
        } else {
            TRANSPORT_LEGACY
        }
        getSharedPreferences("jpn_settings", MODE_PRIVATE).edit()
            .putString(KEY_VK_LINK, links.joinToString("\n"))
            .putString(KEY_THREADS, threads.toString())
            .putString(KEY_TRANSPORT_MODE, selectedTransport)
            .apply()
        Toast.makeText(this, "Настройки TURN сохранены. Транспорт применится при следующем запуске TURN.", Toast.LENGTH_LONG).show()
        setResult(RESULT_OK)
        finish()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val KEY_ENABLED = "turn_enabled"
        const val KEY_PEER = "turn_peer"
        const val KEY_VK_LINK = "turn_vk_link"
        const val KEY_VK_COOKIE_AUTH = "turn_vk_cookie_auth"
        const val KEY_LOCAL_PORT = "turn_local_port"
        const val KEY_THREADS = "turn_threads"
        const val KEY_TRANSPORT_MODE = "turn_transport_mode"
        const val TRANSPORT_LEGACY = "legacy"
        const val TRANSPORT_SRTP = "srtp"
        const val KEY_TURN_DIAGNOSTICS_VISIBLE = "turn_diagnostics_visible"
        private const val REQUEST_VK_AUTH = 7101
    }
}
