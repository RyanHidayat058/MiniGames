package com.ryan.minigames.game.hashi

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.animation.doOnEnd
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

class HashiBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var engine: HashiEngine? = null
        set(value) {
            field = value
            selectedIslandId = null
            islandScales.clear()
            islandWobbles.clear()
            updateBoardGeometry()
            invalidate()
        }

    var onBridgeToggledListener: (() -> Unit)? = null

    private val boardRect = RectF()
    private var cellSize = 0f
    private var gridLeft = 0f
    private var gridTop = 0f

    private var selectedIslandId: Int? = null

    // Island Animations
    private val islandScales = mutableMapOf<Int, Float>() // Island ID -> Scale factor
    private val islandWobbles = mutableMapOf<Int, Float>() // Island ID -> X offset

    // Bridge Grow Animation
    private var lastToggledBridge: Pair<Int, Int>? = null
    private var bridgeGrowProgress: Float = 1f

    private fun triggerIslandPop(islandId: Int) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            interpolator = OvershootInterpolator(2.2f)
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                islandScales[islandId] = 1f + 0.28f * sin(f * PI.toFloat())
                invalidate()
            }
            doOnEnd {
                islandScales.remove(islandId)
                invalidate()
            }
            start()
        }
    }

    private fun triggerIslandWobble(islandId: Int) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                islandWobbles[islandId] = sin(f * 4 * PI.toFloat()) * (4.5f * resources.displayMetrics.density) * (1f - f)
                invalidate()
            }
            doOnEnd {
                islandWobbles.remove(islandId)
                invalidate()
            }
            start()
        }
    }

    private fun triggerBridgeGrow(i1: Int, i2: Int) {
        lastToggledBridge = Pair(minOf(i1, i2), maxOf(i1, i2))
        bridgeGrowProgress = 0f
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 160L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                bridgeGrowProgress = anim.animatedFraction
                invalidate()
            }
            doOnEnd {
                lastToggledBridge = null
                bridgeGrowProgress = 1f
                invalidate()
            }
            start()
        }
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val bridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val islandFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val islandStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val textBounds = Rect()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateBoardGeometry()
    }

    private fun updateBoardGeometry() {
        cellSize = 0f
        val level = engine?.level ?: return
        val gridSize = maxOf(level.rows, level.cols)
        val boardSize = minOf(width, height) - 32f * resources.displayMetrics.density
        if (gridSize <= 0 || boardSize <= 0f) return

        val boardLeft = (width - boardSize) / 2f
        val boardTop = (height - boardSize) / 2f
        boardRect.set(boardLeft, boardTop, boardLeft + boardSize, boardTop + boardSize)
        cellSize = boardSize / gridSize

        val islands = level.islands
        val centerCol = if (islands.isEmpty()) level.cols / 2f
            else (islands.minOf { it.col } + islands.maxOf { it.col } + 1) / 2f
        val centerRow = if (islands.isEmpty()) level.rows / 2f
            else (islands.minOf { it.row } + islands.maxOf { it.row } + 1) / 2f
        gridLeft = boardRect.centerX() - centerCol * cellSize
        gridTop = boardRect.centerY() - centerRow * cellSize
    }

    private fun columnCenter(col: Int) = gridLeft + (col + 0.5f) * cellSize

    private fun rowCenter(row: Int) = gridTop + (row + 0.5f) * cellSize

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val eng = engine ?: return
        if (cellSize <= 0f) return

        val outlineColor = Color.BLACK

        borderPaint.color = outlineColor
        islandStrokePaint.color = outlineColor
        bridgePaint.color = Color.rgb(31, 104, 161)
        shadowPaint.color = Color.BLACK
        bgPaint.color = Color.rgb(229, 245, 246)

        val density = resources.displayMetrics.density
        // 1. Board Background
        canvas.drawRoundRect(boardRect, 18f * density, 18f * density, bgPaint)
        canvas.drawRoundRect(boardRect, 18f * density, 18f * density, borderPaint)

        // 2. Draw Bridges
        val bridgeSpacing = 5f * density
        bridgePaint.strokeWidth = 3f * density

        for ((pair, count) in eng.bridges) {
            val i1 = eng.getIsland(pair.first) ?: continue
            val i2 = eng.getIsland(pair.second) ?: continue

            val x1 = columnCenter(i1.col)
            val y1 = rowCenter(i1.row)
            val fullX2 = columnCenter(i2.col)
            val fullY2 = rowCenter(i2.row)

            val isHorizontal = (i1.row == i2.row)

            val grow = if (lastToggledBridge == pair) bridgeGrowProgress else 1f
            val x2 = x1 + (fullX2 - x1) * grow
            val y2 = y1 + (fullY2 - y1) * grow

            if (count == 1) {
                canvas.drawLine(x1, y1, x2, y2, bridgePaint)
            } else if (count == 2) {
                if (isHorizontal) {
                    canvas.drawLine(x1, y1 - bridgeSpacing, x2, y2 - bridgeSpacing, bridgePaint)
                    canvas.drawLine(x1, y1 + bridgeSpacing, x2, y2 + bridgeSpacing, bridgePaint)
                } else {
                    canvas.drawLine(x1 - bridgeSpacing, y1, x2 - bridgeSpacing, y2, bridgePaint)
                    canvas.drawLine(x1 + bridgeSpacing, y1, x2 + bridgeSpacing, y2, bridgePaint)
                }
            }
        }

        // 3. Draw Islands
        val islandRadius = cellSize * 0.36f
        textPaint.textSize = islandRadius * 1.05f
        val shadowOffset = 3.5f * density

        for (isl in eng.level.islands) {
            val baseCx = columnCenter(isl.col)
            val cy = rowCenter(isl.row)
            val currentBridges = eng.getConnectedBridgesCount(isl.id)
            val isSelected = (isl.id == selectedIslandId)

            val scale = islandScales[isl.id] ?: 1f
            val wobbleX = islandWobbles[isl.id] ?: 0f
            val cx = baseCx + wobbleX
            val effectiveRadius = islandRadius * scale

            // Shadow
            canvas.drawCircle(cx + shadowOffset, cy + shadowOffset, effectiveRadius, shadowPaint)

            // Keep island completion and excess bridges visually distinct.
            val fillColor = when {
                currentBridges == isl.requiredBridges -> Color.rgb(139, 226, 173)
                currentBridges > isl.requiredBridges -> Color.rgb(180, 49, 65)
                else -> Color.WHITE
            }

            islandFillPaint.color = fillColor
            canvas.drawCircle(cx, cy, effectiveRadius, islandFillPaint)

            if (isSelected) {
                val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4.5f * density
                    color = Color.rgb(241, 180, 52)
                }
                canvas.drawCircle(cx, cy, effectiveRadius + 2f * density, selPaint)
            }

            canvas.drawCircle(cx, cy, effectiveRadius, islandStrokePaint)

            // Number Text
            val textStr = isl.requiredBridges.toString()
            textPaint.color = if (currentBridges > isl.requiredBridges) Color.WHITE else Color.BLACK
            textPaint.getTextBounds(textStr, 0, textStr.length, textBounds)
            canvas.drawText(textStr, cx, cy + textBounds.height() / 2f, textPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return super.onTouchEvent(event)
        if (eng.isWon) return false
        if (cellSize <= 0) return false

        val col = floor((event.x - gridLeft) / cellSize).toInt()
        val row = floor((event.y - gridTop) / cellSize).toInt()

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val clickedIsland = eng.level.islands.firstOrNull { it.row == row && it.col == col }
                if (clickedIsland != null) {
                    val prevSelected = selectedIslandId
                    if (prevSelected == null) {
                        selectedIslandId = clickedIsland.id
                        invalidate()
                    } else if (prevSelected == clickedIsland.id) {
                        // Deselect
                        selectedIslandId = null
                        invalidate()
                    } else {
                        // Check counts before toggling
                        val prevCount1 = eng.getConnectedBridgesCount(prevSelected)
                        val prevCount2 = eng.getConnectedBridgesCount(clickedIsland.id)
                        val req1 = eng.getIsland(prevSelected)?.requiredBridges ?: 0
                        val req2 = clickedIsland.requiredBridges

                        val toggled = eng.toggleBridge(prevSelected, clickedIsland.id)
                        val i1 = prevSelected
                        val i2 = clickedIsland.id
                        selectedIslandId = null

                        if (toggled) {
                            triggerBridgeGrow(i1, i2)
                            val newCount1 = eng.getConnectedBridgesCount(i1)
                            val newCount2 = eng.getConnectedBridgesCount(i2)

                            if (newCount1 == req1 && prevCount1 != req1) triggerIslandPop(i1)
                            else if (newCount1 > req1) triggerIslandWobble(i1)

                            if (newCount2 == req2 && prevCount2 != req2) triggerIslandPop(i2)
                            else if (newCount2 > req2) triggerIslandWobble(i2)

                            invalidate()
                            onBridgeToggledListener?.invoke()
                        } else {
                            invalidate()
                        }
                    }
                    return true
                } else {
                    // Clicked empty area: deselect
                    if (selectedIslandId != null) {
                        selectedIslandId = null
                        invalidate()
                    }
                }
            }
        }
        return super.onTouchEvent(event)
    }
}

