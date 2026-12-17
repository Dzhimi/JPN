package com.jpn.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.view.animation.DecelerateInterpolator
import android.widget.CheckBox

/** JPN checkbox visuals with native CheckBox interaction and accessibility. */
class JpnCheckBox(context: Context) : CheckBox(context) {
    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    init {
        buttonTintList = null
        buttonDrawable = InsetDrawable(
            JpnCheckboxDrawable(context, false),
            0, 0, dp(8), 0
        )
    }

    internal fun applyJpnStyle(dark: Boolean) {
        buttonTintList = null
        buttonDrawable = InsetDrawable(
            JpnCheckboxDrawable(context, dark),
            0, 0, dp(8), 0
        )
    }
}

private class JpnCheckboxDrawable(
    context: Context,
    private val dark: Boolean
) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private fun dp(value: Float) = value * density

    private val accent = if (dark) Color.rgb(170, 164, 224) else Color.rgb(112, 106, 165)
    private val outline = if (dark) Color.rgb(170, 164, 224) else Color.rgb(112, 106, 165)
    private val disabledOutline = if (dark) Color.rgb(104, 106, 121) else Color.rgb(174, 175, 186)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.7f)
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    private val focusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
    }
    private val pressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape = RectF()
    private val checkPath = Path()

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

        val save = canvas.save()
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val side = minOf(b.width(), b.height()).toFloat()
        val boxSide = side - dp(4f)
        val half = boxSide / 2f
        val scale = 1f - pressProgress * 0.045f
        canvas.scale(scale, scale, cx, cy)

        shape.set(cx - half, cy - half, cx + half, cy + half)
        val radius = dp(5.2f)

        if (focused || pressed) {
            focusPaint.color = accent
            focusPaint.alpha = if (focused) 105 else 65
            val extra = dp(if (focused) 2.5f else 1.5f)
            val focusRect = RectF(shape).apply { inset(-extra, -extra) }
            canvas.drawRoundRect(focusRect, radius + extra, radius + extra, focusPaint)
        }

        val fillColor = blend(Color.TRANSPARENT, accent, checkProgress)
        fillPaint.color = fillColor
        // Preserve the interpolated alpha: forcing 255 made unchecked boxes
        // render as opaque black on light backgrounds.
        fillPaint.alpha = (Color.alpha(fillColor) * if (enabled) 1f else 0.47f).toInt()
        canvas.drawRoundRect(shape, radius, radius, fillPaint)

        strokePaint.color = if (enabled) outline else disabledOutline
        strokePaint.alpha = if (enabled) 255 else 150
        canvas.drawRoundRect(shape, radius, radius, strokePaint)

        if (pressed) {
            pressPaint.color = accent
            pressPaint.alpha = 28
            canvas.drawCircle(cx, cy, boxSide * 0.43f, pressPaint)
        }

        if (checkProgress > 0.001f) {
            val checkScale = 0.82f + 0.18f * checkProgress
            val checkSave = canvas.save()
            canvas.scale(checkScale, checkScale, cx, cy)
            checkPath.reset()
            checkPath.moveTo(cx - boxSide * 0.23f, cy + boxSide * 0.01f)
            checkPath.lineTo(cx - boxSide * 0.055f, cy + boxSide * 0.19f)
            checkPath.lineTo(cx + boxSide * 0.27f, cy - boxSide * 0.19f)
            checkPaint.alpha = (255 * checkProgress * if (enabled) 1f else 0.55f).toInt()
            canvas.drawPath(checkPath, checkPaint)
            canvas.restoreToCount(checkSave)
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
            addUpdateListener {
                checkProgress = it.animatedValue as Float
                invalidateSelf()
            }
            start()
        }
    }

    private fun animatePress(target: Float) {
        pressAnimator?.cancel()
        pressAnimator = ValueAnimator.ofFloat(pressProgress, target).apply {
            duration = if (target > 0f) 85L else 125L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                pressProgress = it.animatedValue as Float
                invalidateSelf()
            }
            start()
        }
    }

    private fun blend(from: Int, to: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val a = (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f).toInt()
        val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * f).toInt()
        val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * f).toInt()
        val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f).toInt()
        return Color.argb(a, r, g, b)
    }

    override fun isStateful(): Boolean = true

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        strokePaint.colorFilter = colorFilter
        checkPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth(): Int = dp(24f).toInt()
    override fun getIntrinsicHeight(): Int = dp(24f).toInt()
}
