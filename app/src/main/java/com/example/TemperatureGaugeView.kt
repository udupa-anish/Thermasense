package com.example.thermasense

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.math.*

class TemperatureGaugeView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    // ── Public state ──────────────────────────────────────────────
    var maxTemp       = 125f
    var currentTemp   = 0f      ; set(v) { field = v; invalidate() }
    var thresholdTemp = 100f    ; set(v) { field = v; invalidate() }
    var isLightMode   = false   ; set(v) { field = v; updateColors(); invalidate() }
    var accentColor   = 0xFFF5A623.toInt() ; set(v) { field = v; updateColors(); invalidate() }

    // ── Arc geometry ──────────────────────────────────────────────
    // Arc starts at bottom-left and sweeps clockwise, leaving a gap at the bottom
    private val START_ANGLE = 135f   // degrees (bottom-left)
    private val SWEEP_ANGLE = 270f   // total sweep (leaves 90° gap at bottom)

    // ── Paints ────────────────────────────────────────────────────
    private val trackPaint    = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint     = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickPaint     = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickMajPaint  = Paint(Paint.ANTI_ALIAS_FLAG)
    private val threshPaint   = Paint(Paint.ANTI_ALIAS_FLAG)
    private val threshDotPaint= Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint     = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cornerPaint   = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textTempPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textUnitPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textLabelPaint= Paint(Paint.ANTI_ALIAS_FLAG)
    private val textSubPaint  = Paint(Paint.ANTI_ALIAS_FLAG)

    private val ovalRect = RectF()

    init { updateColors() }

    private fun updateColors() {
        val bg        = if (isLightMode) 0xFFFFFFFF.toInt() else 0xFF0D0D0D.toInt()
        val track     = if (isLightMode) 0xFFE8E0D4.toInt() else 0xFF1A1A1A.toInt()
        val tick      = if (isLightMode) 0xFFCCC5B8.toInt() else 0xFF252525.toInt()
        val tickMaj   = if (isLightMode) 0xFFB0A898.toInt() else 0xFF3A3A3A.toInt()
        val textPri   = if (isLightMode) 0xFF1E1912.toInt() else 0xFFFFFFFF.toInt()
        val textDim   = if (isLightMode) 0xFFADA59A.toInt() else 0xFF2E2E2E.toInt()
        val textSub   = if (isLightMode) 0xFF9A9087.toInt() else 0xFF444444.toInt()
        val corner    = if (isLightMode) 0xFFD0C8BC.toInt() else 0xFF252525.toInt()

        trackPaint.apply {
            color = track; style = Paint.Style.STROKE
            strokeWidth = 6f; strokeCap = Paint.Cap.ROUND
        }
        fillPaint.apply {
            color = accentColor; style = Paint.Style.STROKE
            strokeWidth = 6f; strokeCap = Paint.Cap.ROUND
        }
        glowPaint.apply {
            color = accentColor and 0x25FFFFFF.toInt(); style = Paint.Style.STROKE
            strokeWidth = 18f; strokeCap = Paint.Cap.ROUND
            maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
        }
        tickPaint.apply {
            color = tick; style = Paint.Style.STROKE; strokeWidth = 1f
        }
        tickMajPaint.apply {
            color = tickMaj; style = Paint.Style.STROKE; strokeWidth = 1.5f
        }
        threshPaint.apply {
            color = if (isLightMode) 0xFFC4593A.toInt() else 0xFFF5A623.toInt()
            style = Paint.Style.STROKE; strokeWidth = 2.5f; strokeCap = Paint.Cap.ROUND
        }
        threshDotPaint.apply {
            color = if (isLightMode) 0xFFC4593A.toInt() else 0xFFF5A623.toInt()
            style = Paint.Style.FILL
        }
        cornerPaint.apply {
            color = corner; style = Paint.Style.STROKE; strokeWidth = 2f
        }
        textTempPaint.apply {
            color = textPri; textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        }
        textUnitPaint.apply {
            color = accentColor; textAlign = Paint.Align.LEFT
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        textLabelPaint.apply {
            color = textDim; textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            letterSpacing = 0.25f
        }
        textSubPaint.apply {
            color = textSub; textAlign = Paint.Align.CENTER
            typeface = Typeface.create("monospace", Typeface.NORMAL)
            letterSpacing = 0.12f
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val padding = 48f
        val radius = min(w, h) / 2f - padding

        // ── Arc oval ─────────────────────────────────────────────
        ovalRect.set(cx - radius, cy - radius, cx + radius, cy + radius)

        // ── Corner brackets ───────────────────────────────────────
        val bLen = 28f; val bOff = 16f
        val corners = listOf(
            Pair(bOff to bOff, Pair(bOff + bLen to bOff, bOff to bOff + bLen)),         // TL
            Pair(w - bOff to bOff, Pair(w - bOff - bLen to bOff, w - bOff to bOff + bLen)),  // TR
            Pair(bOff to h - bOff, Pair(bOff + bLen to h - bOff, bOff to h - bOff - bLen)), // BL
            Pair(w - bOff to h - bOff, Pair(w - bOff - bLen to h - bOff, w - bOff to h - bOff - bLen)) // BR
        )
        corners.forEach { (corner, lines) ->
            val (cx0, cy0) = corner
            canvas.drawLine(cx0, cy0, lines.first.first, lines.first.second, cornerPaint)
            canvas.drawLine(cx0, cy0, lines.second.first, lines.second.second, cornerPaint)
        }

        // ── Tick marks ────────────────────────────────────────────
        val numTicks = 60
        for (i in 0..numTicks) {
            val fraction = i.toFloat() / numTicks
            val angleDeg = START_ANGLE + fraction * SWEEP_ANGLE
            val angleRad = Math.toRadians(angleDeg.toDouble())
            val isMajor = i % 10 == 0
            val isMid   = i % 5 == 0
            val outerR  = radius + 4f
            val innerR  = when {
                isMajor -> radius - 14f
                isMid   -> radius - 9f
                else    -> radius - 5f
            }
            val paint = if (isMajor || isMid) tickMajPaint else tickPaint
            canvas.drawLine(
                cx + outerR * cos(angleRad).toFloat(),
                cy + outerR * sin(angleRad).toFloat(),
                cx + innerR * cos(angleRad).toFloat(),
                cy + innerR * sin(angleRad).toFloat(),
                paint
            )
        }

        // ── Track arc ─────────────────────────────────────────────
        canvas.drawArc(ovalRect, START_ANGLE, SWEEP_ANGLE, false, trackPaint)

        // ── Fill arc (current temperature) ────────────────────────
        val tempFraction = (currentTemp / maxTemp).coerceIn(0f, 1f)
        val fillSweep = SWEEP_ANGLE * tempFraction
        if (fillSweep > 0f) {
            // Glow first, then solid
            canvas.drawArc(ovalRect, START_ANGLE, fillSweep, false, glowPaint)
            canvas.drawArc(ovalRect, START_ANGLE, fillSweep, false, fillPaint)
        }

        // ── Threshold marker ──────────────────────────────────────
        val thrFraction = (thresholdTemp / maxTemp).coerceIn(0f, 1f)
        val thrAngleDeg = START_ANGLE + thrFraction * SWEEP_ANGLE
        val thrAngleRad = Math.toRadians(thrAngleDeg.toDouble())
        val markerOuter = radius + 14f
        val markerInner = radius - 20f
        canvas.drawLine(
            cx + markerOuter * cos(thrAngleRad).toFloat(),
            cy + markerOuter * sin(thrAngleRad).toFloat(),
            cx + markerInner * cos(thrAngleRad).toFloat(),
            cy + markerInner * sin(thrAngleRad).toFloat(),
            threshPaint
        )
        // Dot at the outer end
        val dotR = 5f
        canvas.drawCircle(
            cx + (markerOuter + dotR) * cos(thrAngleRad).toFloat(),
            cy + (markerOuter + dotR) * sin(thrAngleRad).toFloat(),
            dotR, threshDotPaint
        )

        // ── Center text ───────────────────────────────────────────
        val showTemp  = currentTemp > 0f
        val tempStr   = if (showTemp) {
            if (currentTemp % 1f == 0f) currentTemp.toInt().toString()
            else "%.1f".format(currentTemp)
        } else "--"

        // Temperature number
        textTempPaint.textSize = radius * 0.72f
        canvas.drawText(tempStr, cx - radius * 0.06f, cy + radius * 0.24f, textTempPaint)

        // Unit
        textUnitPaint.textSize = radius * 0.22f
        val tempWidth = textTempPaint.measureText(tempStr)
        canvas.drawText("°C", cx - radius * 0.06f + tempWidth / 2f + 4f, cy - radius * 0.06f, textUnitPaint)

        // Sub label
        textSubPaint.textSize = radius * 0.11f
        val subText = if (showTemp) "live: ${"%.2f".format(currentTemp)}" else "AWAITING SIGNAL"
        canvas.drawText(subText, cx, cy + radius * 0.52f, textSubPaint)
    }

    // Called from MainActivity to update unit label (°C / °F)
    private var unitLabel = "°C"
    fun setUnit(unit: String) { unitLabel = unit; invalidate() }
}
