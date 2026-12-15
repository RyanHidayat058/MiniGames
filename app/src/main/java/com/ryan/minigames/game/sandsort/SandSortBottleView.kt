package com.ryan.minigames.game.sandsort

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.animation.doOnEnd
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.sin

class SandSortBottleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    companion object {
        val SAND_COLORS = intArrayOf(
            Color.parseColor("#EF4444"), // 0: Red
            Color.parseColor("#3B82F6"), // 1: Blue
            Color.parseColor("#EAB308"), // 2: Yellow
            Color.parseColor("#10B981"), // 3: Green
            Color.parseColor("#8B5CF6"), // 4: Purple
            Color.parseColor("#F97316"), // 5: Orange
            Color.parseColor("#06B6D4"), // 6: Cyan
            Color.parseColor("#EC4899"), // 7: Pink
            Color.parseColor("#64748B")  // 8: Slate
        )
    }

    var bottle: SandBottle? = null
        set(value) {
            field = value
            invalidate()
        }

    var isAnimatingPour: Boolean = false
    private var errorFlash = 0f
    private var errorAnimator: ValueAnimator? = null
    private var previewLayers: List<Int>? = null
    private var previewUnits = 0f

    val mouthY: Float get() = 26f * resources.displayMetrics.density

    fun previewSand(layers: List<Int>?, units: Float = 0f) {
        previewLayers = layers
        previewUnits = units
        invalidate()
    }

    fun showInvalidPour() {
        errorAnimator?.cancel()
        errorAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 290L
            addUpdateListener {
                val progress = it.animatedFraction
                translationX = sin(progress * 5f * Math.PI).toFloat() * (1f - progress) * 8f * resources.displayMetrics.density
                errorFlash = 1f - progress
                invalidate()
            }
            doOnEnd {
                translationX = 0f
                errorFlash = 0f
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        errorAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    var isSelectedBottle: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (!isAnimatingPour) {
                animate()
                    .translationY(if (value) -10f * resources.displayMetrics.density else 0f)
                    .setDuration(180)
                    .start()
            }
            invalidate()
        }

    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val glassFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFF9F4EA.toInt()
    }

    private val sandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val corkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(196, 133, 61)
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        val density = resources.displayMetrics.density
        val strokeWidthPx = 3.2f * density

        val outlineColor = androidx.core.graphics.ColorUtils.blendARGB(0xFF231E1A.toInt(), Color.rgb(204, 45, 52), errorFlash)
        val fillColor = Color.rgb(232, 247, 253)

        glassPaint.color = outlineColor
        glassPaint.strokeWidth = strokeWidthPx
        rimPaint.color = outlineColor
        rimPaint.strokeWidth = strokeWidthPx
        glassFillPaint.color = fillColor

        val paddingX = minOf(14f * density, w * 0.21f)
        val tubeLeft = paddingX
        val tubeRight = w - paddingX
        val tubeWidth = tubeRight - tubeLeft
        val tubeTop = mouthY
        val tubeBottom = h - 16f * density
        val tubeHeight = tubeBottom - tubeTop
        if (tubeWidth <= 1.4f * strokeWidthPx || tubeHeight <= 1.4f * strokeWidthPx) return
        val cornerRadius = tubeWidth / 2f

        // Outer tube path (for the glass outline)
        val outerRadii = floatArrayOf(
            0f, 0f,                         // Top-Left (flat)
            0f, 0f,                         // Top-Right (flat)
            cornerRadius, cornerRadius,     // Bottom-Right (rounded)
            cornerRadius, cornerRadius      // Bottom-Left (rounded)
        )
        val tubePath = Path().apply {
            addRoundRect(RectF(tubeLeft, tubeTop, tubeRight, tubeBottom), outerRadii, Path.Direction.CW)
        }

        // Inner clipping path (inset by strokeWidth * 0.7f so sand never bleeds past the thick stroke!)
        val inset = strokeWidthPx * 0.7f
        val innerLeft = tubeLeft + inset
        val innerRight = tubeRight - inset
        val innerTop = tubeTop + inset
        val innerBottom = tubeBottom - inset
        val innerCornerRadius = (innerRight - innerLeft) / 2f
        val innerRadii = floatArrayOf(
            0f, 0f,
            0f, 0f,
            innerCornerRadius, innerCornerRadius,
            innerCornerRadius, innerCornerRadius
        )
        val innerPath = Path().apply {
            addRoundRect(RectF(innerLeft, innerTop, innerRight, innerBottom), innerRadii, Path.Direction.CW)
        }

        // 1. Draw inner glass fill & sand inside innerPath
        canvas.save()
        canvas.clipPath(innerPath)

        // Glass background fill
        canvas.drawPath(innerPath, glassFillPaint)

        // Draw sand layers (capacity 4)
        val bot = bottle
        val layers = previewLayers ?: bot?.layers.orEmpty()
        if (layers.isNotEmpty()) {
            val layerHeight = (innerBottom - innerTop) / 4f
            val units = if (previewLayers == null) layers.size.toFloat() else previewUnits

            for (i in layers.indices) {
                val fill = (units - i).coerceIn(0f, 1f)
                if (fill <= 0f) break
                val colorIndex = layers[i] % SAND_COLORS.size
                sandPaint.color = SAND_COLORS[colorIndex]

                val layerBottom = innerBottom - (i * layerHeight)
                val layerTop = layerBottom - layerHeight * fill

                val layerRect = RectF(innerLeft, layerTop, innerRight, layerBottom + 1f)
                canvas.drawRect(layerRect, sandPaint)
            }
        }
        canvas.restore()

        // 2. Draw thick outer glass tube outline (covers the boundary cleanly)
        canvas.drawPath(tubePath, glassPaint)

        // 3. Draw Bottle Rim Lip at top
        val rimRect = RectF(tubeLeft - 5f * density, tubeTop - 7f * density, tubeRight + 5f * density, tubeTop + 2f * density)
        canvas.drawRoundRect(rimRect, 4f * density, 4f * density, glassFillPaint)
        canvas.drawRoundRect(rimRect, 4f * density, 4f * density, rimPaint)

        // 4. If completed, draw cork stopper!
        if (previewLayers == null && bot != null && bot.isCompleted()) {
            val corkRect = RectF(tubeLeft + 4f * density, tubeTop - 18f * density, tubeRight - 4f * density, tubeTop - 3f * density)
            canvas.drawRoundRect(corkRect, 4f * density, 4f * density, corkPaint)
            canvas.drawRoundRect(corkRect, 4f * density, 4f * density, glassPaint)
        }
    }
}

