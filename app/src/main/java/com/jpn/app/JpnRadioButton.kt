package com.jpn.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.view.animation.DecelerateInterpolator
import android.widget.RadioButton

/** JPN radio button visuals with native RadioButton selection and accessibility. */
class JpnRadioButton(context: Context) : RadioButton(context) {
    init {
        buttonTintList = null
        buttonDrawable = InsetDrawable(
            JpnRadioDrawable(context, false),
            (10 * resources.displayMetrics.density).toInt(), 0, 0, 0
        )
        val d = resources.displayMetrics.density
        setPadding((12*d).toInt(), (10*d).toInt(), (12*d).toInt(), (10*d).toInt())
        minHeight = (48*d).toInt()
        compoundDrawablePadding = (9*d).toInt()
    }

    internal fun applyJpnStyle(dark: Boolean) {
        buttonTintList = null
        buttonDrawable = InsetDrawable(
            JpnRadioDrawable(context, dark),
            (10 * resources.displayMetrics.density).toInt(), 0, 0, 0
        )
        val density = resources.displayMetrics.density
        fun px(value: Int) = (value * density).toInt()
        val accent = if (dark) Color.rgb(170,164,224) else Color.rgb(112,106,165)
        val normalFill = if (dark) Color.rgb(39,41,48) else Color.WHITE
        val selectedFill = if (dark) Color.rgb(50,49,64) else Color.rgb(244,242,251)
        val normalStroke = if (dark) Color.rgb(67,70,81) else Color.rgb(226,227,231)
        fun card(fill: Int, stroke: Int) = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = px(12).toFloat()
            setStroke(px(1).coerceAtLeast(1), stroke)
        }
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_checked), card(selectedFill, accent))
            addState(intArrayOf(android.R.attr.state_pressed),
                card(if (dark) Color.rgb(48,49,59) else Color.rgb(248,247,252), accent))
            addState(intArrayOf(), card(normalFill, normalStroke))
        }
    }
}

private class JpnRadioDrawable(context: Context, private val dark: Boolean) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private fun dp(value: Float) = value * density
    private val accent = if (dark) Color.rgb(170,164,224) else Color.rgb(112,106,165)
    private val normalRing = if (dark) Color.rgb(151,154,168) else Color.rgb(133,135,148)
    private val disabledRing = if (dark) Color.rgb(104,106,121) else Color.rgb(174,175,186)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.8f)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var checkProgress = 0f
    private var pressProgress = 0f
    private var checked = false
    private var focused = false
    private var pressed = false
    private var enabled = true
    private var checkAnimator: ValueAnimator? = null
    private var pressAnimator: ValueAnimator? = null

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val radius = (minOf(b.width(), b.height()).toFloat() - dp(5f)) / 2f
        val save = canvas.save()
        canvas.scale(1f - pressProgress * 0.045f, 1f - pressProgress * 0.045f, cx, cy)
        if (focused || pressed) {
            haloPaint.color = accent
            haloPaint.alpha = if (focused) 38 else 26
            canvas.drawCircle(cx, cy, radius + dp(4f), haloPaint)
        }
        ringPaint.color = if (enabled) {
            if (checked || checkProgress > 0f) accent else normalRing
        } else disabledRing
        ringPaint.alpha = if (enabled) 255 else 145
        canvas.drawCircle(cx, cy, radius, ringPaint)
        if (checkProgress > 0.001f) {
            dotPaint.alpha = (255 * checkProgress * if (enabled) 1f else 0.55f).toInt()
            canvas.drawCircle(cx, cy, radius * 0.53f * checkProgress, dotPaint)
        }
        canvas.restoreToCount(save)
    }

    override fun onStateChange(state: IntArray): Boolean {
        val nextChecked = state.contains(android.R.attr.state_checked)
        val nextEnabled = state.contains(android.R.attr.state_enabled)
        val nextFocused = state.contains(android.R.attr.state_focused)
        val nextPressed = state.contains(android.R.attr.state_pressed)
        if (checked != nextChecked) {
            checked = nextChecked
            animateCheck(if (checked) 1f else 0f)
        }
        enabled = nextEnabled
        focused = nextFocused
        if (pressed != nextPressed) {
            pressed = nextPressed
            animatePress(if (pressed) 1f else 0f)
        }
        invalidateSelf()
        return true
    }

    private fun animateCheck(target: Float) {
        checkAnimator?.cancel()
        checkAnimator = ValueAnimator.ofFloat(checkProgress, target).apply {
            duration = 190L
            interpolator = DecelerateInterpolator()
            addUpdateListener { checkProgress = it.animatedValue as Float; invalidateSelf() }
            start()
        }
    }

    private fun animatePress(target: Float) {
        pressAnimator?.cancel()
        pressAnimator = ValueAnimator.ofFloat(pressProgress, target).apply {
            duration = if (target > 0f) 85L else 125L
            interpolator = DecelerateInterpolator()
            addUpdateListener { pressProgress = it.animatedValue as Float; invalidateSelf() }
            start()
        }
    }

    override fun isStateful(): Boolean = true
    override fun setAlpha(alpha: Int) {
        ringPaint.alpha = alpha
        dotPaint.alpha = alpha
        invalidateSelf()
    }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        ringPaint.colorFilter = colorFilter
        dotPaint.colorFilter = colorFilter
        invalidateSelf()
    }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    override fun getIntrinsicWidth(): Int = dp(24f).toInt()
    override fun getIntrinsicHeight(): Int = dp(24f).toInt()
}
