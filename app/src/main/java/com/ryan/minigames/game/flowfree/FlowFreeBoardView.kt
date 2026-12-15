package com.ryan.minigames.game.flowfree

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound

class FlowFreeBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    var engine: FlowFreeEngine? = null
        set(value) {
            field = value
            completedColors.clear()
            value?.let { eng ->
                for (d in eng.level.dots) {
                    if (eng.isConnected(d.colorId)) {
                        completedColors.add(d.colorId)
                    }
                }
            }
            invalidate()
        }

    var onPipeChangedListener: (() -> Unit)? = null

    private var cellSize: Float = 0f
    private val boardPadding = 12f

    // Animations
    private val completedColors = mutableSetOf<Int>()
    private var pulseFraction: Float = 0f
    private var breathingAnimator: ValueAnimator? = null

    data class RippleEffect(val cx: Float, val cy: Float, val color: Int, var progress: Float = 0f)
    private val activeRipples = mutableListOf<RippleEffect>()
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val gridLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val pipePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val pipeOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val dotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFF9F4EA.toInt()
    }

    init {
        startBreathingAnimation()
    }

    private fun startBreathingAnimation() {
        breathingAnimator?.cancel()
        breathingAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1400L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                pulseFraction = anim.animatedFraction
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (breathingAnimator?.isRunning != true) {
            startBreathingAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        breathingAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    private fun triggerCompletionRipple(colorId: Int, palette: IntArray, pad: Float) {
        val eng = engine ?: return
        val dotsForColor = eng.level.dots.filter { it.colorId == colorId }
        val cColor = palette.getOrElse(colorId) { Color.CYAN }

        for (d in dotsForColor) {
            val cx = pad + d.col * cellSize + cellSize / 2f
            val cy = pad + d.row * cellSize + cellSize / 2f
            val ripple = RippleEffect(cx, cy, cColor)
            activeRipples.add(ripple)
        }

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val frac = anim.animatedFraction
                for (r in activeRipples) {
                    if (r.color == cColor) {
                        r.progress = frac
                    }
                }
                invalidate()
            }
            doOnEnd {
                activeRipples.removeAll { it.color == cColor }
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val size = if (height in 1 until width) height else width
        val finalSpec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        super.onMeasure(finalSpec, finalSpec)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        val eng = engine ?: return
        val size = eng.level.size
        if (size <= 0) return

        val outlineColor = 0xFF231E1A.toInt()

        borderPaint.color = outlineColor
        dotStrokePaint.color = outlineColor
        gridLinePaint.color = Color.rgb(117, 106, 158)
        bgPaint.color = Color.rgb(247, 244, 255)

        val density = resources.displayMetrics.density
        val pad = boardPadding * density
        val boardSize = minOf(w, h) - pad * 2
        cellSize = boardSize / size

        // 1. Board Background
        val boardRect = RectF(pad, pad, pad + boardSize, pad + boardSize)
        canvas.drawRoundRect(boardRect, 16f * density, 16f * density, bgPaint)

        // 2. Grid lines
        for (i in 1 until size) {
            val offset = pad + i * cellSize
            // Vertical
            canvas.drawLine(offset, pad, offset, pad + boardSize, gridLinePaint)
            // Horizontal
            canvas.drawLine(pad, offset, pad + boardSize, offset, gridLinePaint)
        }

        val palette = FlowColors.PALETTE_LIGHT
        val pipeWidth = cellSize * 0.44f
        val pipeOutlineWidth = pipeWidth + 6f * density

        // 3. Draw Pipes
        pipeOutlinePaint.color = outlineColor
        pipeOutlinePaint.strokeWidth = pipeOutlineWidth
        pipePaint.strokeWidth = pipeWidth

        for ((colorId, path) in eng.paths) {
            if (path.size < 2) continue
            val cColor = palette.getOrElse(colorId) { Color.GRAY }
            pipePaint.color = cColor

            val pPath = Path()
            val startCell = path[0]
            pPath.moveTo(pad + startCell.col * cellSize + cellSize / 2f, pad + startCell.row * cellSize + cellSize / 2f)
            for (i in 1 until path.size) {
                val cell = path[i]
                pPath.lineTo(pad + cell.col * cellSize + cellSize / 2f, pad + cell.row * cellSize + cellSize / 2f)
            }

            // Draw outline then color pipe
            canvas.drawPath(pPath, pipeOutlinePaint)
            canvas.drawPath(pPath, pipePaint)
        }

        // 4. Draw Dots (Endpoints)
        val baseDotRadius = cellSize * 0.32f
        for (dot in eng.level.dots) {
            val cx = pad + dot.col * cellSize + cellSize / 2f
            val cy = pad + dot.row * cellSize + cellSize / 2f
            val cColor = palette.getOrElse(dot.colorId) { Color.GRAY }
            val isDone = eng.isConnected(dot.colorId)

            val dotRadius = if (!isDone) baseDotRadius * (1f + 0.08f * pulseFraction) else baseDotRadius

            dotFillPaint.color = cColor
            canvas.drawCircle(cx, cy, dotRadius, dotFillPaint)
            canvas.drawCircle(cx, cy, dotRadius, dotStrokePaint)

            // Inner glint
            canvas.drawCircle(cx - dotRadius * 0.35f, cy - dotRadius * 0.35f, dotRadius * 0.25f, glintPaint)
        }

        // 5. Draw Active Connection Ripples
        for (r in activeRipples) {
            ripplePaint.color = r.color
            ripplePaint.strokeWidth = (3.5f * density) * (1f - r.progress)
            ripplePaint.alpha = ((1f - r.progress) * 240).toInt().coerceIn(0, 255)
            val maxR = cellSize * 0.85f
            canvas.drawCircle(r.cx, r.cy, cellSize * 0.35f + maxR * r.progress, ripplePaint)
        }

        // 6. Outer Board Border
        canvas.drawRoundRect(boardRect, 16f * density, 16f * density, borderPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return super.onTouchEvent(event)
        if (cellSize <= 0) return false

        val density = resources.displayMetrics.density
        val pad = boardPadding * density
        val col = ((event.x - pad) / cellSize).toInt()
        val row = ((event.y - pad) / cellSize).toInt()

        val palette = FlowColors.PALETTE_LIGHT

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (eng.isWon || eng.isShowcaseMode || event.x < pad || event.y < pad) return false
                if (row in 0 until eng.level.size && col in 0 until eng.level.size) {
                    if (eng.startPath(row, col)) {
                        MiniGamesApplication.instance.soundManager.playFlowStep(1)
                        parent?.requestDisallowInterceptTouchEvent(true)
                        invalidate()
                        onPipeChangedListener?.invoke()
                        return true
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val colorId = eng.activeColorId
                if (colorId != null) {
                    val targetR = row.coerceIn(0, eng.level.size - 1)
                    val targetC = col.coerceIn(0, eng.level.size - 1)
                    val sound = MiniGamesApplication.instance.soundManager
                    if (eng.extendPath(targetR, targetC)) {
                        val pathLen = eng.paths[colorId]?.size ?: 1
                        if (eng.isConnected(colorId)) {
                            if (!completedColors.contains(colorId)) {
                                completedColors.add(colorId)
                                triggerCompletionRipple(colorId, palette, pad)
                                if (eng.isWon) {
                                    sound.playFlowWin()
                                } else {
                                    sound.playFlowConnect()
                                }
                            } else {
                                sound.playFlowStep(pathLen)
                            }
                        } else {
                            completedColors.remove(colorId)
                            sound.playFlowStep(pathLen)
                        }
                        invalidate()
                        onPipeChangedListener?.invoke()
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val colorId = eng.activeColorId ?: return false
                val wasWon = eng.isWon
                eng.endPath()
                val sound = MiniGamesApplication.instance.soundManager
                if (eng.isConnected(colorId)) {
                    if (completedColors.add(colorId)) {
                        triggerCompletionRipple(colorId, palette, pad)
                        if (eng.isWon) {
                            sound.playFlowWin()
                        } else {
                            sound.playFlowConnect()
                        }
                    } else if (!wasWon && eng.isWon) {
                        sound.playFlowWin()
                    }
                } else {
                    completedColors.remove(colorId)
                }
                invalidate()
                if (!eng.isWon || !wasWon) onPipeChangedListener?.invoke()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

