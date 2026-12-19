package com.jpn.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class TurnAdvancedSettingsActivity : Activity() {

    private lateinit var threadsInput: EditText
    private lateinit var vkAuthStatus: TextView
    private lateinit var vkAuthSwitch: JpnSwitch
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
            text = "Расширенные настройки TURN"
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
                    prefs.edit().putBoolean(TurnSettingsActivity.KEY_TURN_DIAGNOSTICS_VISIBLE,
                        true).apply()
                    Toast.makeText(this@TurnAdvancedSettingsActivity,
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
            val savedTransport = prefs.getString(
                TurnSettingsActivity.KEY_TRANSPORT_MODE,
                TurnSettingsActivity.TRANSPORT_SRTP
            ) ?: TurnSettingsActivity.TRANSPORT_SRTP
            val legacy = JpnRadioButton(this@TurnAdvancedSettingsActivity).apply {
                id = View.generateViewId()
                text = "Legacy (DTLS)"
                textSize = 14f
                isChecked = savedTransport != TurnSettingsActivity.TRANSPORT_SRTP
            }
            val srtp = JpnRadioButton(this@TurnAdvancedSettingsActivity).apply {
                id = View.generateViewId()
                text = "SRTP"
                textSize = 14f
                isChecked = savedTransport == TurnSettingsActivity.TRANSPORT_SRTP
            }
            srtpTransportButtonId = srtp.id
            addView(legacy, RadioGroup.LayoutParams(0,
                RadioGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            })
            addView(srtp, RadioGroup.LayoutParams(0,
                RadioGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        root.addView(transportModeGroup, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        root.addView(TextView(this).apply {
            text = "SRTP требует сервер, запущенный с параметром -srtp. PING/PONG используется только в Legacy."
            textSize = 12f
            setPadding(0, dp(2), 0, dp(6))
        })

        vkAuthStatus = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(8), 0, dp(4))
        }
        root.addView(vkAuthStatus)
        vkAuthSwitch = JpnSwitch(this).apply {
            isChecked = prefs.getBoolean(TurnSettingsActivity.KEY_VK_COOKIE_AUTH, true)
            contentDescription = "Использовать авторизацию аккаунта VK"
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(TurnSettingsActivity.KEY_VK_COOKIE_AUTH, checked).apply()
                updateVkAuthStatus()
            }
        }
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            addView(TextView(this@TurnAdvancedSettingsActivity).apply {
                text = "Использовать авторизацию аккаунта VK"
                textSize = 14f
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(vkAuthSwitch)
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        root.addView(Button(this).apply {
            text = "Войти через VK"
            setOnClickListener {
                startActivity(Intent(this@TurnAdvancedSettingsActivity, VKAuthActivity::class.java))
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
            hint = "Например, 20"
            setText(prefs.getString(TurnSettingsActivity.KEY_THREADS, "20") ?: "20")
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
        if (requestCode == REQUEST_VK_AUTH) recreate()
    }

    private fun showVkLoginRequired() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(dp(18), dp(12), dp(18), dp(20))
        }
        root.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(dp(18), dp(12) + insets.systemWindowInsetTop,
                dp(18), dp(20) + insets.systemWindowInsetBottom)
            insets
        }

        root.addView(TextView(this).apply {
            text = "Нет активной сессии VK"
            textSize = 16f
            gravity = android.view.Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        root.addView(Button(this).apply {
            text = "Войти через VK"
            setOnClickListener {
                startActivityForResult(
                    Intent(this@TurnAdvancedSettingsActivity, VKAuthActivity::class.java),
                    REQUEST_VK_AUTH
                )
            }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18) })

        setContentView(root)
        JpnTheme.apply(this, root)
    }

    private fun updateVkAuthStatus() {
        if (!::vkAuthStatus.isInitialized) return
        val enabled = getSharedPreferences("jpn_settings", MODE_PRIVATE)
            .getBoolean(TurnSettingsActivity.KEY_VK_COOKIE_AUTH, true)
        val saved = VKCookieStore.hasSavedCookie(this)
        vkAuthStatus.text = when {
            enabled && saved -> "Авторизация VK включена. Сессия зашифрована на устройстве."
            enabled -> "Авторизация VK включена, но сначала нужно войти в аккаунт."
            saved -> "Сессия VK сохранена, но сейчас используется анонимный режим."
            else -> "Сейчас используется анонимный режим VK."
        }
    }

    private fun saveSettings() {
        val threads = threadsInput.text.toString().trim().toIntOrNull()
        if (threads == null || threads !in 1..64) {
            threadsInput.error = "Укажи число от 1 до 64"
            return
        }
        val selectedTransport = if (
            transportModeGroup.checkedRadioButtonId == srtpTransportButtonId
        ) TurnSettingsActivity.TRANSPORT_SRTP else TurnSettingsActivity.TRANSPORT_LEGACY

        getSharedPreferences("jpn_settings", MODE_PRIVATE).edit()
            .putString(TurnSettingsActivity.KEY_THREADS, threads.toString())
            .putString(TurnSettingsActivity.KEY_TRANSPORT_MODE, selectedTransport)
            .apply()
        Toast.makeText(this,
            "Настройки TURN сохранены. Транспорт применится при следующем запуске TURN.",
            Toast.LENGTH_LONG).show()
        setResult(RESULT_OK)
        finish()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_VK_AUTH = 7101
    }
}
