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

/** Animated lavender button background shared by text and icon-only controls. */
internal class JpnButtonBackgroundDrawable(
    context: Context,
    private val dark: Boolean,
    private val primary: Boolean,
    private val iconOnly: Boolean = false
) : Drawable() {
    private val density = context.resources.displayMetrics.density
    private fun dp(value: Float) = value * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val accent = if (dark) 0xFF7568C8.toInt() else 0xFF706AA5.toInt()
    private val base = if (dark) 0xFF272930.toInt() else Color.WHITE
    private val border = if (dark) 0xFFAAA4E0.toInt() else 0xFF9B94D0.toInt()
    private var pressProgress = 0f
    private var pressed = false
    private var enabled = true
    private var pressAnimator: ValueAnimator? = null

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val save = canvas.save()
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val scale = 1f - pressProgress * 0.035f
        canvas.scale(scale, scale, cx, cy)

        rect.set(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat())
        val radius = if (iconOnly) dp(12f) else rect.height() / 2f
        val pressedColor = if (primary) {
            if (dark) 0xFF6558B2.toInt() else 0xFF5E588F.toInt()
        } else {
            if (dark) 0xFF3B3D49.toInt() else 0xFFF0EFF8.toInt()
        }
        paint.color = if (primary) blend(accent, pressedColor, pressProgress)
            else blend(base, pressedColor, pressProgress)
        paint.alpha = if (enabled) 255 else 115
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rect, radius, radius, paint)

        if (!primary) {
            paint.color = border
            paint.alpha = if (enabled) 210 else 90
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1f)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        paint.style = Paint.Style.FILL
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
}
