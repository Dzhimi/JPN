package com.jpn.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class TurnSettingsActivity : Activity() {

    private var diagnosticsTapCount = 0
    private var lastDiagnosticsTap = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JpnTheme.applyBeforeCreate(this)

        if (!VKCookieStore.hasSavedCookie(this)) {
            showVkLoginRequired()
            return
        }

        val prefs = getSharedPreferences("jpn_settings", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(20))
        }
        root.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(dp(18), dp(12) + insets.systemWindowInsetTop,
                dp(18), dp(20) + insets.systemWindowInsetBottom)
            insets
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val backButton = TextView(this).apply {
            text = "‹   Назад"
            textSize = 18f
            setTextColor(0xFF514B83.toInt())
            setPadding(dp(4), dp(8), dp(4), dp(8))
            isClickable = true
            isFocusable = true
            setOnClickListener { finish() }
        }
        header.addView(backButton, LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        ))

        val moreButton = TextView(this).apply {
            text = "⋯"
            textSize = 28f
            gravity = Gravity.CENTER
            minWidth = dp(48)
            minHeight = dp(48)
            contentDescription = "Дополнительные настройки"
            isClickable = true
            isFocusable = true
            val value = android.util.TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, value, true)
            foreground = if (value.resourceId != 0) getDrawable(value.resourceId) else null
            setOnClickListener {
                PopupMenu(this@TurnSettingsActivity, this).apply {
                    menu.add("Расширенные настройки").setOnMenuItemClickListener {
                        startActivity(Intent(this@TurnSettingsActivity,
                            TurnAdvancedSettingsActivity::class.java))
                        true
                    }
                }.show()
            }
        }
        header.addView(moreButton)
        root.addView(header)

        val centerArea = FrameLayout(this)
        root.addView(centerArea, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val centerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        centerContent.addView(TextView(this).apply {
            text = "Ссылка VK Call"
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { handleDiagnosticsTap(prefs) }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val linkInput = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setSingleLine(false)
            minLines = 2
            maxLines = 4
            hint = "Каждая ссылка VK Call с новой строки"
            setText(prefs.getString(KEY_VK_LINK, "").orEmpty())
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int,
                    count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int,
                    before: Int, count: Int) = Unit

                override fun afterTextChanged(s: Editable?) {
                    prefs.edit().putString(KEY_VK_LINK, s?.toString().orEmpty()).apply()
                }
            })
        }
        centerContent.addView(linkInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        centerArea.addView(centerContent, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }
        setContentView(scroll)
        JpnTheme.apply(this, scroll)
    }

    private fun showVkLoginRequired() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(20))
        }
        root.setOnApplyWindowInsetsListener { view, insets ->
            view.setPadding(dp(18), dp(12) + insets.systemWindowInsetTop,
                dp(18), dp(20) + insets.systemWindowInsetBottom)
            insets
        }

        val backButton = TextView(this).apply {
            text = "‹   Назад"
            textSize = 18f
            setTextColor(0xFF514B83.toInt())
            setPadding(dp(4), dp(8), dp(4), dp(8))
            isClickable = true
            isFocusable = true
            setOnClickListener { finish() }
        }
        root.addView(backButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val centerArea = FrameLayout(this)
        root.addView(centerArea, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val centerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        centerContent.addView(TextView(this).apply {
            text = "Нет активной сессии VK"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        centerContent.addView(Button(this).apply {
            text = "Войти через VK"
            setOnClickListener {
                startActivityForResult(
                    Intent(this@TurnSettingsActivity, VKAuthActivity::class.java),
                    REQUEST_VK_AUTH
                )
            }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18) })

        centerArea.addView(centerContent, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        ))

        setContentView(root)
        root.requestApplyInsets()
        JpnTheme.apply(this, root)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VK_AUTH && resultCode == RESULT_OK &&
            VKCookieStore.hasSavedCookie(this)) {
            recreate()
        }
    }

    private fun handleDiagnosticsTap(prefs: android.content.SharedPreferences) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastDiagnosticsTap > 2500L) diagnosticsTapCount = 0
        lastDiagnosticsTap = now
        diagnosticsTapCount++
        if (diagnosticsTapCount >= 5) {
            diagnosticsTapCount = 0
            prefs.edit().putBoolean(KEY_TURN_DIAGNOSTICS_VISIBLE, true).apply()
            Toast.makeText(this,
                "Диагностика TURN включена в меню настроек",
                Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQUEST_VK_AUTH = 7102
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
    }
}
