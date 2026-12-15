package com.ryan.minigames.ui.common

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

data class ChartSlice(
    val label: String,
    val value: Float,
    val color: Int
)

class NeobrutalistPieChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val slices = mutableListOf<ChartSlice>()

    private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val inkColor = Color.parseColor("#231E1A")
    private val ivoryColor = Color.parseColor("#F9F4EA")
    private val oatSandColor = Color.parseColor("#E3D9C6")

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = inkColor
    }

    private val centerHolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = oatSandColor
    }

    private val oval = RectF()

    fun setData(newSlices: List<ChartSlice>) {
        slices.clear()
        slices.addAll(newSlices.filter { it.value > 0f })
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        borderPaint.color = inkColor
        centerHolePaint.color = ivoryColor

        val size = minOf(w, h) - 16f
        val left = (w - size) / 2f
        val top = (h - size) / 2f
        val right = left + size
        val bottom = top + size
        oval.set(left, top, right, bottom)

        val total = slices.sumOf { it.value.toDouble() }.toFloat()

        if (total <= 0f) {
            // Draw placeholder empty donut
            canvas.drawOval(oval, emptyPaint)
            canvas.drawOval(oval, borderPaint)

            val holeRadius = size * 0.28f
            canvas.drawCircle(w / 2f, h / 2f, holeRadius, centerHolePaint)
            canvas.drawCircle(w / 2f, h / 2f, holeRadius, borderPaint)
            return
        }

        var currentAngle = -90f
        for (slice in slices) {
            val sweep = (slice.value / total) * 360f
            slicePaint.color = slice.color

            canvas.drawArc(oval, currentAngle, sweep, true, slicePaint)
            canvas.drawArc(oval, currentAngle, sweep, true, borderPaint)

            currentAngle += sweep
        }

        // Cut donut center hole (Neobrutalism donut chart)
        val holeRadius = size * 0.28f
        canvas.drawCircle(w / 2f, h / 2f, holeRadius, centerHolePaint)
        canvas.drawCircle(w / 2f, h / 2f, holeRadius, borderPaint)
    }
}

