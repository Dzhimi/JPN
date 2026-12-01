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

/**
 * Shared JPN visual system.
 *
 * Keep all theme colors here so every programmatically-built screen uses the
 * same cyber-blue palette in both light and dark modes.
 */
object JpnTheme {
    private const val PREFS = "jpn_settings"
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"

    private object Palette {
        // Dark surfaces: deep navy with restrained blue separation.
        const val darkBackground = 0xFF071626.toInt()
        const val darkSurface = 0xFF0D2238.toInt()
        const val darkSurfaceRaised = 0xFF12304B.toInt()
        const val darkBorder = 0xFF244761.toInt()
        const val darkText = 0xFFEAF7FF.toInt()
        const val darkSecondary = 0xFF9BB8CC.toInt()
        const val darkAccent = 0xFF39DDF5.toInt()
        const val darkAccentSoft = 0xFF173F55.toInt()

        // Light surfaces: cool white with blue-tinted cards and borders.
        const val lightBackground = 0xFFF2F7FB.toInt()
        const val lightSurface = 0xFFFFFFFF.toInt()
        const val lightSurfaceRaised = 0xFFEAF3F9.toInt()
        const val lightBorder = 0xFFC9DCE9.toInt()
        const val lightText = 0xFF102A40.toInt()
        const val lightSecondary = 0xFF58758A.toInt()
        const val lightAccent = 0xFF008FB8.toInt()
        const val lightAccentSoft = 0xFFDDF5FB.toInt()
    }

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

    fun background(activity: Activity): Int =
        if (isDark(activity)) Palette.darkBackground else Palette.lightBackground

    fun textPrimary(activity: Activity): Int =
        if (isDark(activity)) Palette.darkText else Palette.lightText

    fun textSecondary(activity: Activity): Int =
        if (isDark(activity)) Palette.darkSecondary else Palette.lightSecondary

    fun surface(activity: Activity): Int =
        if (isDark(activity)) Palette.darkSurface else Palette.lightSurface

    fun surfaceRaised(activity: Activity): Int =
        if (isDark(activity)) Palette.darkSurfaceRaised else Palette.lightSurfaceRaised

    fun border(activity: Activity): Int =
        if (isDark(activity)) Palette.darkBorder else Palette.lightBorder

    fun accent(activity: Activity): Int =
        if (isDark(activity)) Palette.darkAccent else Palette.lightAccent

    fun applyBeforeCreate(activity: Activity) {
        activity.setTheme(if (isDark(activity)) R.style.JpnDarkTheme else R.style.JpnLightTheme)
    }

    fun styleButton(activity: Activity, button: Button) {
        val dark = isDark(activity)
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val fill = if (dark) Palette.darkSurfaceRaised else Palette.lightSurface
        val text = if (dark) Palette.darkText else Palette.lightText
        val stroke = if (dark) Palette.darkAccentSoft else Palette.lightBorder
        val pressedFill = if (dark) 0xFF19415C.toInt() else Palette.lightAccentSoft
        val pressedStroke = if (dark) Palette.darkAccent else Palette.lightAccent

        fun shape(color: Int, outline: Int) = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = dp(1000).toFloat()
            setStroke(dp(1).coerceAtLeast(1), outline)
        }
        button.background = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(pressedFill, pressedStroke))
            addState(intArrayOf(), shape(fill, stroke))
        }
        button.setTextColor(text)
        button.isAllCaps = false
        button.stateListAnimator = null
        button.elevation = 0f
        button.setPadding(dp(18), button.paddingTop, dp(18), button.paddingBottom)
    }

    fun apply(activity: Activity, root: View) {
        val dark = isDark(activity)
        val bg = background(activity)
        val surface = surfaceRaised(activity)
        val primary = textPrimary(activity)
        val secondary = textSecondary(activity)
        val border = border(activity)
        val density = activity.resources.displayMetrics.density
        val accent = accent(activity)
        root.setBackgroundColor(bg)

        fun walk(view: View) {
            if (view is Button && view !is android.widget.CompoundButton) {
                styleButton(activity, view)
            } else if (view is TextView) {
                val old = view.currentTextColor
                val value = view.text?.toString().orEmpty()
                val isBackLabel = value.contains("Назад")
                val wasAccent = old == 0xFF514B83.toInt() || old == 0xFF706AA5.toInt() ||
                    old == 0xFFAAA4E0.toInt() || old == 0xFF244A83.toInt()
                val isMuted = old == 0xFF9A9AA0.toInt() || old == 0xFF73777D.toInt() ||
                    old == 0xFF777777.toInt() || old == 0xFF888888.toInt() ||
                    old == 0xFF666666.toInt() || old == 0xFF55565C.toInt()
                when {
                    isBackLabel || wasAccent -> view.setTextColor(accent)
                    isMuted -> view.setTextColor(secondary)
                    else -> view.setTextColor(primary)
                }
            }

            if (view is EditText) {
                view.setTextColor(primary)
                view.setHintTextColor(secondary)
                view.background = GradientDrawable().apply {
                    setColor(surface)
                    cornerRadius = 12f * density
                    setStroke(density.toInt().coerceAtLeast(1), border)
                }
            } else if (view is LinearLayout && view.background is GradientDrawable &&
                view !is android.widget.Button && view !is android.widget.ImageButton) {
                (view.background.mutate() as GradientDrawable).also {
                    it.setColor(surface)
                    it.setStroke(density.toInt().coerceAtLeast(1), border)
                    view.background = it
                }
            }

            if (view is android.widget.CompoundButton && Build.VERSION.SDK_INT >= 21) {
                view.buttonTintList = ColorStateList.valueOf(accent)
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) walk(view.getChildAt(index))
            }
        }

        walk(root)
        activity.window.statusBarColor = bg
        activity.window.navigationBarColor = bg
        if (Build.VERSION.SDK_INT >= 26) {
            activity.window.decorView.systemUiVisibility =
                if (dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                    View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }
}
