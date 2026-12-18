package com.jpn.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.animation.DecelerateInterpolator
import android.widget.Switch

/** JPN switch visuals with native Switch state, interaction and accessibility. */
class JpnSwitch(context: Context) : Switch(context) {
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    init {
        showText = false
        text = null
        thumbTintList = null
        trackTintList = null
        switchMinWidth = dp(40)
        minimumHeight = dp(25)
        applyJpnStyle(false)
    }

    internal fun applyJpnStyle(dark: Boolean) {
        showText = false
        text = null
        thumbTintList = null
        trackTintList = null
        splitTrack = false
        switchMinWidth = dp(40)
        thumbDrawable = JpnSwitchThumbDrawable(context, dark)
        trackDrawable = JpnSwitchTrackDrawable(context, dark)
    }
}

private class JpnSwitchTrackDrawable(
    context: Context,
    private val dark: Boolean
) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private fun dp(value: Float) = value * density
    private val offColor = if (dark) Color.rgb(73, 75, 87) else Color.rgb(218, 218, 228)
    private val onColor = if (dark) Color.rgb(170, 164, 224) else Color.rgb(112, 106, 165)
    private val disabledOff = if (dark) Color.rgb(61, 63, 73) else Color.rgb(226, 226, 233)
    private val disabledOn = if (dark) Color.rgb(112, 108, 145) else Color.rgb(177, 173, 205)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var checkedProgress = 0f
    private var pressProgress = 0f
    private var checked = false
    private var enabled = true
    private var pressed = false
    private var checkedAnimator: ValueAnimator? = null
    private var pressAnimator: ValueAnimator? = null

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val save = canvas.save()
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        canvas.scale(1f - pressProgress * 0.018f, 1f - pressProgress * 0.018f, cx, cy)
        val inset = dp(1.65f)
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        val color = blend(offColor, onColor, checkedProgress)
        paint.color = if (enabled) color else blend(disabledOff, disabledOn, checkedProgress)
        paint.alpha = if (enabled) 255 else 150
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, paint)
        canvas.restoreToCount(save)
    }

    override fun onStateChange(state: IntArray): Boolean {
        val nextChecked = state.contains(android.R.attr.state_checked)
        val nextEnabled = state.contains(android.R.attr.state_enabled)
        val nextPressed = state.contains(android.R.attr.state_pressed)
        if (checked != nextChecked) {
            checked = nextChecked
            checkedAnimator?.cancel()
            checkedAnimator = ValueAnimator.ofFloat(checkedProgress, if (checked) 1f else 0f).apply {
                duration = 190L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    checkedProgress = it.animatedValue as Float
                    invalidateSelf()
                }
                start()
            }
        }
        enabled = nextEnabled
        if (pressed != nextPressed) {
            pressed = nextPressed
            pressAnimator?.cancel()
            pressAnimator = ValueAnimator.ofFloat(pressProgress, if (pressed) 1f else 0f).apply {
                duration = if (pressed) 85L else 125L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    pressProgress = it.animatedValue as Float
                    invalidateSelf()
                }
                start()
            }
        }
        invalidateSelf()
        return true
    }

    private fun blend(from: Int, to: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        return Color.argb(
            (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f).toInt(),
            (Color.red(from) + (Color.red(to) - Color.red(from)) * f).toInt(),
            (Color.green(from) + (Color.green(to) - Color.green(from)) * f).toInt(),
            (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f).toInt()
        )
    }

    override fun isStateful() = true
    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
    override fun getIntrinsicWidth() = dp(40f).toInt()
    override fun getIntrinsicHeight() = dp(24f).toInt()
}

private class JpnSwitchThumbDrawable(
    context: Context,
    private val dark: Boolean
) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private fun dp(value: Float) = value * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var enabled = true
    private var pressed = false
    private var pressProgress = 0f
    private var pressAnimator: ValueAnimator? = null

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val radius = minOf(b.width(), b.height()).toFloat() / 2f - dp(1.1f)
        val scale = 1f - pressProgress * 0.045f
        val save = canvas.save()
        canvas.scale(scale, scale, cx, cy)
        paint.color = if (enabled) Color.WHITE else if (dark) Color.rgb(170, 171, 183) else Color.rgb(242, 242, 246)
        paint.alpha = if (enabled) 255 else 190
        canvas.drawCircle(cx, cy, radius, paint)
        canvas.restoreToCount(save)
    }

    override fun onStateChange(state: IntArray): Boolean {
        enabled = state.contains(android.R.attr.state_enabled)
        val nextPressed = state.contains(android.R.attr.state_pressed)
        if (pressed != nextPressed) {
            pressed = nextPressed
            pressAnimator?.cancel()
            pressAnimator = ValueAnimator.ofFloat(pressProgress, if (pressed) 1f else 0f).apply {
                duration = if (pressed) 85L else 125L
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    pressProgress = it.animatedValue as Float
                    invalidateSelf()
                }
                start()
            }
        }
        invalidateSelf()
        return true
    }

    override fun isStateful() = true
    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
    override fun getIntrinsicWidth() = dp(22f).toInt()
    override fun getIntrinsicHeight() = dp(22f).toInt()
}
