package com.example.thermasense

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.*

class GaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    // ── Public properties (set from MainActivity) ─────────────────
    var currentTemp   = 0f   // 0..maxTemp
    var thresholdTemp = 100f // user-set alert threshold
    var maxTemp       = 125f

    // Theme colors — set by MainActivity when theme changes
    var trackColor        = Color.parseColor("#1A1A1A")
    var arcColor          = Color.parseColor("#F5A623")
    var tickColor         = Color.parseColor("#1F3535")
    var tickMajorColor    = Color.parseColor("#2A4A4A")
    var thresholdColor    = Color.parseColor("#F5A623")
    var thresholdBgColor  = Color.parseColor("#2A1A00")

    // ── Paints ────────────────────────────────────────────────────
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL)
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val thresholdDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val thresholdRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val thresholdLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // Arc sweep: 270° arc starting from 135° (bottom-left to bottom-right)
    private val START_ANGLE = 135f
    private val SWEEP_ANGLE = 270f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val strokeW = w * 0.055f
        val radius  = (min(w, h) / 2f) - strokeW - 4f

        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        // ── 1. Draw tick marks ────────────────────────────────────
        val totalTicks = 60
        val outerR = radius + strokeW * 0.1f
        val innerMinorR = outerR - w * 0.04f
        val innerMajorR = outerR - w * 0.07f

        tickPaint.strokeWidth = w * 0.008f

        for (i in 0..totalTicks) {
            val angle = START_ANGLE + (SWEEP_ANGLE * i / totalTicks)
            val rad   = Math.toRadians(angle.toDouble())
            val isMajor = i % 10 == 0
            val innerR = if (isMajor) innerMajorR else innerMinorR
            val ox = cx + outerR * cos(rad).toFloat()
            val oy = cy + outerR * sin(rad).toFloat()
            val ix = cx + innerR * cos(rad).toFloat()
            val iy = cy + innerR * sin(rad).toFloat()
            tickPaint.color = if (isMajor) tickMajorColor else tickColor
            tickPaint.strokeWidth = if (isMajor) w * 0.010f else w * 0.006f
            canvas.drawLine(ix, iy, ox, oy, tickPaint)
        }

        // ── 2. Track ring ─────────────────────────────────────────
        trackPaint.color = trackColor
        trackPaint.strokeWidth = strokeW
        canvas.drawArc(oval, START_ANGLE, SWEEP_ANGLE, false, trackPaint)

        // ── 3. Arc fill (current temperature) ────────────────────
        val tempFraction  = (currentTemp / maxTemp).coerceIn(0f, 1f)
        val tempSweep     = SWEEP_ANGLE * tempFraction

        if (tempSweep > 0f) {
            // Glow layer
            arcGlowPaint.color = arcColor
            arcGlowPaint.strokeWidth = strokeW * 1.4f
            arcGlowPaint.alpha = 60
            canvas.drawArc(oval, START_ANGLE, tempSweep, false, arcGlowPaint)

            // Solid arc
            arcPaint.color = arcColor
            arcPaint.strokeWidth = strokeW
            canvas.drawArc(oval, START_ANGLE, tempSweep, false, arcPaint)
        }

        // ── 4. Threshold marker ───────────────────────────────────
        val threshFraction = (thresholdTemp / maxTemp).coerceIn(0f, 1f)
        val threshAngle    = START_ANGLE + SWEEP_ANGLE * threshFraction
        val threshRad      = Math.toRadians(threshAngle.toDouble())

        // Line from just inside to just outside the ring
        val lineInnerR = radius - strokeW * 0.5f
        val lineOuterR = radius + strokeW * 0.5f
        val tlx = cx + lineInnerR * cos(threshRad).toFloat()
        val tly = cy + lineInnerR * sin(threshRad).toFloat()
        val tox = cx + lineOuterR * cos(threshRad).toFloat()
        val toy = cy + lineOuterR * sin(threshRad).toFloat()
        thresholdLinePaint.color = thresholdColor
        thresholdLinePaint.strokeWidth = w * 0.013f
        thresholdLinePaint.alpha = 200
        canvas.drawLine(tlx, tly, tox, toy, thresholdLinePaint)

        // Dot at the outer tip of the marker
        val dotR = strokeW * 0.48f
        val dotX = cx + (lineOuterR + dotR * 0.6f) * cos(threshRad).toFloat()
        val dotY = cy + (lineOuterR + dotR * 0.6f) * sin(threshRad).toFloat()

        // Dot background circle
        thresholdDotPaint.color = thresholdBgColor
        canvas.drawCircle(dotX, dotY, dotR * 1.6f, thresholdDotPaint)

        // Dot fill
        thresholdDotPaint.color = thresholdColor
        canvas.drawCircle(dotX, dotY, dotR, thresholdDotPaint)

        // Dot ring
        thresholdRingPaint.color = thresholdColor
        thresholdRingPaint.strokeWidth = w * 0.007f
        thresholdRingPaint.alpha = 120
        canvas.drawCircle(dotX, dotY, dotR * 1.5f, thresholdRingPaint)
    }

    fun setTheme(dark: Boolean) {
        if (dark) {
            trackColor       = Color.parseColor("#1A1A1A")
            arcColor         = Color.parseColor("#F5A623")
            tickColor        = Color.parseColor("#1E2A2A")
            tickMajorColor   = Color.parseColor("#2A3D3D")
            thresholdColor   = Color.parseColor("#F5A623")
            thresholdBgColor = Color.parseColor("#2A1A00")
        } else {
            trackColor       = Color.parseColor("#E0D8CC")
            arcColor         = Color.parseColor("#C4593A")
            tickColor        = Color.parseColor("#D8D0C4")
            tickMajorColor   = Color.parseColor("#C8BFB0")
            thresholdColor   = Color.parseColor("#C4593A")
            thresholdBgColor = Color.parseColor("#F5E8E3")
        }
        invalidate()
    }

    fun animateToTemp(newTemp: Float) {
        val animator = android.animation.ValueAnimator.ofFloat(currentTemp, newTemp).apply {
            duration = 500
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener {
                currentTemp = it.animatedValue as Float
                invalidate()
            }
        }
        animator.start()
    }

    fun updateThreshold(temp: Float) {
        thresholdTemp = temp
        invalidate()
    }
}
