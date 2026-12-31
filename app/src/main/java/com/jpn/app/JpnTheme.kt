package com.jpn.app

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

object JpnTheme {
    private const val PREFS = "jpn_settings"
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"

    fun isDark(activity: Activity): Boolean {
        return when (activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
            .getString("interface_theme", SYSTEM)) {
            DARK -> true
            LIGHT -> false
            else -> (activity.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
    }

    fun textPrimary(activity: Activity): Int = if (isDark(activity)) 0xFFEFF0F5.toInt() else 0xFF202124.toInt()
    fun textSecondary(activity: Activity): Int = if (isDark(activity)) 0xFFAEB1BC.toInt() else 0xFF666666.toInt()
    fun surface(activity: Activity): Int = if (isDark(activity)) 0xFF272930.toInt() else 0xFFF4F5F6.toInt()
    fun border(activity: Activity): Int = if (isDark(activity)) 0xFF434651.toInt() else 0xFFE2E3E7.toInt()

    fun applyBeforeCreate(activity: Activity) {
        activity.setTheme(if (isDark(activity)) R.style.JpnDarkTheme else R.style.JpnLightTheme)
    }

    fun styleButton(activity: Activity, button: Button) {
        val dark = isDark(activity)
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val fillTop = if (dark) 0xD92C2450.toInt() else 0xFFF7F3FF.toInt()
        val fillBottom = if (dark) 0xC51A1A38.toInt() else 0xFFECEBFA.toInt()
        val text = if (dark) 0xFFF2F0FF.toInt() else 0xFF29243D.toInt()
        val stroke = if (dark) 0xAA9C79D8.toInt() else 0x997D72B8.toInt()
        val pressedTop = if (dark) 0xEF44376D.toInt() else 0xFFFFFFFF.toInt()
        val pressedBottom = if (dark) 0xE52B2854.toInt() else 0xFFE4E0F5.toInt()

        fun shape(top: Int, bottom: Int, outline: Int) = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)
        ).apply {
            cornerRadius = dp(1000).toFloat()
            setStroke(dp(1).coerceAtLeast(1), outline)
        }
        button.background = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(pressedTop, pressedBottom, stroke))
            addState(intArrayOf(), shape(fillTop, fillBottom, stroke))
        }
        button.setTextColor(text)
        button.isAllCaps = false
        button.stateListAnimator = null
        button.elevation = 0f
        button.setPadding(dp(18), button.paddingTop, dp(18), button.paddingBottom)
    }

    fun apply(activity: Activity, root: View) {
        val dark = isDark(activity)
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val bgTop = if (dark) 0xFF090817.toInt() else 0xFFF0ECFA.toInt()
        val bgMiddle = if (dark) 0xFF0B0D1D.toInt() else 0xFFE7EDFA.toInt()
        val bgBottom = if (dark) 0xFF11152D.toInt() else 0xFFF8F7FC.toInt()
        val primary = if (dark) 0xFFF2F0FF.toInt() else 0xFF29243D.toInt()
        val secondary = if (dark) 0xFFB9B2D3.toInt() else 0xFF716B87.toInt()
        val accent = if (dark) 0xFFC5A8FF.toInt() else 0xFF7063A8.toInt()
        val fieldTop = if (dark) 0xD9232044.toInt() else 0xFFF8F6FF.toInt()
        val fieldBottom = if (dark) 0xC51A1A38.toInt() else 0xFFEDEBFA.toInt()
        val border = if (dark) 0xAA9C79D8.toInt() else 0x997D72B8.toInt()

        root.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(bgTop, bgMiddle, bgBottom)
        )

        fun walk(v: View) {
            if (v is Button && v !is android.widget.CompoundButton) {
                styleButton(activity, v)
            } else if (v is TextView) {
                val label = v.text?.toString().orEmpty()
                val old = v.currentTextColor
                val isBackLabel = label.contains("Назад")
                val isMuted = old == 0xFF9A9AA0.toInt() || old == 0xFF73777D.toInt() ||
                    old == 0xFF777777.toInt() || old == 0xFF888888.toInt() ||
                    old == 0xFF666666.toInt() || old == 0xFF55565C.toInt()
                if (isBackLabel) v.setTextColor(accent)
                else if (isMuted) v.setTextColor(secondary)
                else if (old != Color.TRANSPARENT) v.setTextColor(primary)
            }

            if (v is EditText) {
                v.setTextColor(primary)
                v.setHintTextColor(secondary)
                v.background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(fieldTop, fieldBottom)
                ).apply {
                    cornerRadius = dp(13).toFloat()
                    setStroke(dp(1).coerceAtLeast(1), border)
                }
            } else if (v is LinearLayout && v.background is GradientDrawable &&
                v !is android.widget.Button && v !is android.widget.ImageButton) {
                v.background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    if (dark) intArrayOf(0xD9232044.toInt(), 0xC51A1A38.toInt())
                    else intArrayOf(0xFFF7F3FF.toInt(), 0xFFECEBFA.toInt())
                ).apply {
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1).coerceAtLeast(1), border)
                }
            } else if (v.background is GradientDrawable && v !is Button) {
                val oldBackground = v.background as GradientDrawable
                if (v !is EditText) {
                    v.background = GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        if (dark) intArrayOf(0xD9232044.toInt(), 0xC51A1A38.toInt())
                        else intArrayOf(0xFFF7F3FF.toInt(), 0xFFECEBFA.toInt())
                    ).apply {
                        cornerRadius = dp(14).toFloat()
                        setStroke(dp(1).coerceAtLeast(1), border)
                    }
                }
            }

            if (v is JpnSwitch) {
                v.applyJpnStyle(dark)
            } else if (v is JpnCheckBox) {
                v.applyJpnStyle(dark)
            } else if (v is JpnRadioButton) {
                v.applyJpnStyle(dark)
            } else if (v is android.widget.CompoundButton && Build.VERSION.SDK_INT >= 21) {
                v.buttonTintList = ColorStateList.valueOf(accent)
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        activity.window.statusBarColor = bgTop
        activity.window.navigationBarColor = bgBottom
        if (Build.VERSION.SDK_INT >= 26) activity.window.decorView.systemUiVisibility =
            if (dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }
}