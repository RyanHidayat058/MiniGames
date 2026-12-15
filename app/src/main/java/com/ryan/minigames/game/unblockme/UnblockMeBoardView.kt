package com.ryan.minigames.game.unblockme

import android.animation.ValueAnimator
import androidx.core.animation.doOnEnd
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.roundToInt

class UnblockMeBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    private var drawnBoardVersion = -1

    var engine: UnblockMeEngine? = null
        set(value) {
            if (field !== value || drawnBoardVersion != value?.boardVersion) {
                resetAnimations()
                drawnBoardVersion = value?.boardVersion ?: -1
            }
            field = value
            invalidate()
        }

    var onMoveListener: (() -> Unit)? = null
    var onExitAnimationFinished: (() -> Unit)? = null

    private var cellSize: Float = 0f
    private val boardPadding = 12f
    private val blockCorner = 14f

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val gridCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val blockFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val blockStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val exitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF231E1A.toInt()
    }
    private val woodTones = intArrayOf(0xFFF6C96A.toInt(), 0xFFF4BE57.toInt(), 0xFFFAD788.toInt())
    private val grainPath = Path()
    private val grainMask = Path()
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val finishPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var exitProgress = 0f

    // Drag interaction tracking
    private var draggedBlockId: Int? = null
    private var dragStartTouchX: Float = 0f
    private var dragStartTouchY: Float = 0f
    private var dragInitialCoord: Float = 0f
    private var dragCurrentCoord: Float = 0f
    private var dragMinCoord: Int = 0
    private var dragMaxCoord: Int = 0

    // Smooth Snap & Exit Animation
    private var snapAnimator: ValueAnimator? = null
    private var exitAnimator: ValueAnimator? = null
    var isExitAnimating: Boolean = false
        private set
    private var exitProgressCol: Float = 4f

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

        val outlineColor = 0xFF231E1A.toInt()

        borderPaint.color = outlineColor
        blockStrokePaint.color = outlineColor
        shadowPaint.color = 0xFF231E1A.toInt()

        bgPaint.color = Color.rgb(160, 101, 47)
        gridCellPaint.color = Color.rgb(188, 130, 70)

        val density = resources.displayMetrics.density
        val pad = boardPadding * density
        val boardSize = minOf(w, h) - pad * 2
        if (boardSize <= 0f) return
        cellSize = boardSize / UNBLOCK_GRID_SIZE

        // 1. Draw Board Background
        val boardRect = RectF(pad, pad, pad + boardSize, pad + boardSize)
        canvas.drawRoundRect(boardRect, 18f * density, 18f * density, bgPaint)
        canvas.drawRoundRect(boardRect, 18f * density, 18f * density, borderPaint)

        // 2. Draw Exit Slot on right wall at row 2
        val exitTop = pad + UNBLOCK_EXIT_ROW * cellSize + 4f
        val exitBottom = exitTop + cellSize - 8f
        val exitLeft = pad + boardSize - 2f
        val exitRight = pad + boardSize + 8f * density
        val exitRect = RectF(exitLeft, exitTop, exitRight, exitBottom)
        exitPaint.color = if (isExitAnimating) Color.rgb(174, 89, 36) else Color.rgb(93, 48, 29)
        canvas.drawRoundRect(exitRect, 6f * density, 6f * density, exitPaint)
        canvas.drawRoundRect(exitRect, 6f * density, 6f * density, borderPaint)

        // Draw exit arrow >
        val arrowPath = Path().apply {
            moveTo(exitLeft + 2f * density, exitTop + cellSize * 0.25f)
            lineTo(exitRight - 2f * density, exitTop + cellSize * 0.45f)
            lineTo(exitLeft + 2f * density, exitTop + cellSize * 0.65f)
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = Color.rgb(255, 224, 149)
        }
        canvas.drawPath(arrowPath, arrowPaint)

        // 3. Draw Grid Slots
        for (r in 0 until UNBLOCK_GRID_SIZE) {
            for (c in 0 until UNBLOCK_GRID_SIZE) {
                val left = pad + c * cellSize + 2.5f
                val top = pad + r * cellSize + 2.5f
                val right = left + cellSize - 5f
                val bottom = top + cellSize - 5f
                val slotRect = RectF(left, top, right, bottom)
                canvas.drawRoundRect(slotRect, 8f, 8f, gridCellPaint)
            }
        }

        val eng = engine ?: return

        val boardClip = Path().apply {
            addRoundRect(boardRect, 18f * density, 18f * density, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(boardClip)
        for (block in eng.blocks) {
            if (block.isTarget && eng.isWon && !isExitAnimating) continue
            val isBeingDragged = (block.id == draggedBlockId)
            val shadowOffset = if (isBeingDragged) 7f * density else 4f * density

            val effectiveCol = when {
                block.isTarget && isExitAnimating -> exitProgressCol
                isBeingDragged && block.isHorizontal -> dragCurrentCoord
                else -> block.col.toFloat()
            }
            val effectiveRow = if (isBeingDragged && !block.isHorizontal) dragCurrentCoord else block.row.toFloat()

            val left = pad + effectiveCol * cellSize + 3f
            val top = pad + effectiveRow * cellSize + 3f
            val blockW = if (block.isHorizontal) block.length * cellSize - 6f else cellSize - 6f
            val blockH = if (block.isHorizontal) cellSize - 6f else block.length * cellSize - 6f
            val right = left + blockW
            val bottom = top + blockH

            // Shadow
            val sRect = RectF(left + shadowOffset, top + shadowOffset, right + shadowOffset, bottom + shadowOffset)
            canvas.drawRoundRect(sRect, blockCorner, blockCorner, shadowPaint)

            val bRect = RectF(left, top, right, bottom)
            blockFillPaint.color = if (block.isTarget) Color.rgb(216, 78, 61) else woodTones[Math.floorMod(block.id, woodTones.size)]
            canvas.drawRoundRect(bRect, blockCorner, blockCorner, blockFillPaint)
            drawWoodGrain(canvas, bRect, block.isHorizontal, block.isTarget, block.id, density)
            canvas.drawRoundRect(bRect, blockCorner, blockCorner, blockStrokePaint)
        }

        canvas.restore()
        canvas.drawRoundRect(boardRect, 18f * density, 18f * density, borderPaint)
        if (isExitAnimating) drawFinishBurst(canvas, exitRect, cellSize)
    }

    private fun drawWoodGrain(canvas: Canvas, rect: RectF, horizontal: Boolean, target: Boolean, id: Int, dp: Float) {
        grainMask.reset()
        grainMask.addRoundRect(rect, blockCorner, blockCorner, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(grainMask)
        canvas.translate(rect.centerX(), rect.centerY())
        if (!horizontal) canvas.rotate(90f)
        val length = if (horizontal) rect.width() else rect.height()
        val breadth = if (horizontal) rect.height() else rect.width()
        grainPaint.color = if (target) Color.rgb(120, 31, 28) else Color.rgb(174, 107, 32)
        grainPaint.alpha = 104
        grainPaint.strokeWidth = maxOf(dp, breadth * 0.024f)
        for (line in 0..3) {
            val y = (line - 1.5f) * breadth * 0.21f
            val bend = if ((id + line) % 2 == 0) 1f else -1f
            grainPath.reset()
            grainPath.moveTo(-length * 0.53f, y)
            grainPath.cubicTo(
                -length * 0.24f, y + bend * breadth * 0.11f,
                length * 0.12f, y - bend * breadth * 0.095f,
                length * 0.53f, y + bend * breadth * 0.03f
            )
            canvas.drawPath(grainPath, grainPaint)
        }
        canvas.restore()
    }

    private fun drawFinishBurst(canvas: Canvas, gate: RectF, cell: Float) {
        val burst = ((exitProgress - 0.22f) / 0.78f).coerceIn(0f, 1f)
        if (burst <= 0f) return
        val x = gate.left - cell * 0.24f
        val y = gate.centerY()
        val alpha = ((1f - burst) * 255f).toInt()
        finishPaint.style = Paint.Style.STROKE
        finishPaint.color = Color.rgb(255, 220, 111)
        finishPaint.alpha = alpha
        finishPaint.strokeWidth = cell * 0.06f
        canvas.drawCircle(x, y, cell * (0.18f + burst * 0.65f), finishPaint)

        finishPaint.style = Paint.Style.FILL
        for (spark in 0 until 9) {
            val angle = Math.PI * (0.5 + spark / 8.0)
            val ray = cell * (0.2f + burst * (0.52f + spark % 3 * 0.14f))
            val px = x + kotlin.math.cos(angle).toFloat() * ray
            val py = y + kotlin.math.sin(angle).toFloat() * ray
            finishPaint.color = if (spark % 2 == 0) Color.rgb(255, 225, 130) else Color.rgb(255, 102, 74)
            finishPaint.alpha = alpha
            val size = cell * (0.08f - burst * 0.04f)
            canvas.save()
            canvas.rotate(30f + spark * 18f + burst * 65f, px, py)
            canvas.drawRect(px - size, py - size, px + size, py + size, finishPaint)
            canvas.restore()
        }
    }

    private fun resetAnimations() {
        snapAnimator?.removeAllListeners()
        snapAnimator?.cancel()
        snapAnimator = null
        exitAnimator?.removeAllListeners()
        exitAnimator?.cancel()
        exitAnimator = null
        isExitAnimating = false
        exitProgress = 0f
        draggedBlockId = null
    }

    override fun onDetachedFromWindow() {
        resetAnimations()
        super.onDetachedFromWindow()
    }

    private fun dragCoordinate(event: MotionEvent, block: UnblockBlock): Float {
        val delta = if (block.isHorizontal) event.x - dragStartTouchX else event.y - dragStartTouchY
        return (dragInitialCoord + delta / cellSize).coerceIn(dragMinCoord.toFloat(), dragMaxCoord.toFloat())
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return super.onTouchEvent(event)
        if (eng.isWon || cellSize <= 0f || snapAnimator != null) return false

        val pad = boardPadding * resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (event.x < pad || event.y < pad) return false
                val touchCol = ((event.x - pad) / cellSize).toInt()
                val touchRow = ((event.y - pad) / cellSize).toInt()
                val block = eng.blocks.firstOrNull { it.occupies(touchRow, touchCol) } ?: return false
                val range = eng.getValidRange(block.id)
                draggedBlockId = block.id
                dragStartTouchX = event.x
                dragStartTouchY = event.y
                dragMinCoord = range.first
                dragMaxCoord = range.last
                dragInitialCoord = block.coordinate.toFloat()
                dragCurrentCoord = dragInitialCoord
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val block = eng.blocks.firstOrNull { it.id == draggedBlockId } ?: return true
                dragCurrentCoord = dragCoordinate(event, block)
                invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> {
                draggedBlockId = null
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                val block = eng.blocks.firstOrNull { it.id == draggedBlockId } ?: return true
                val releasedAt = dragCoordinate(event, block)
                val changed = eng.moveBlock(block.id, releasedAt.roundToInt())
                val settledAt = eng.blocks.first { it.id == block.id }.coordinate.toFloat()
                if (eng.isWon) {
                    draggedBlockId = null
                    prepareExitAnimation(releasedAt, settledAt)
                } else {
                    animateSnap(releasedAt, settledAt)
                }
                if (changed) onMoveListener?.invoke()
                if (eng.isWon) exitAnimator?.start()
                return true
            }
        }
        return true
    }

    private fun animateSnap(from: Float, to: Float) {
        if (from == to) {
            draggedBlockId = null
            invalidate()
            return
        }
        dragCurrentCoord = from
        snapAnimator = ValueAnimator.ofFloat(from, to).apply {
            duration = 130L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                dragCurrentCoord = it.animatedValue as Float
                invalidate()
            }
            doOnEnd {
                snapAnimator = null
                draggedBlockId = null
                invalidate()
            }
        }
        snapAnimator?.start()
    }

    private fun prepareExitAnimation(from: Float, gate: Float) {
        isExitAnimating = true
        exitProgress = 0f
        exitProgressCol = from
        exitAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = UnblockMeEngine.EXIT_ANIMATION_MS
            addUpdateListener {
                exitProgress = it.animatedFraction
                val slide = (exitProgress / 0.76f).coerceAtMost(1f)
                exitProgressCol = from + (gate - from) * slide +
                    (UNBLOCK_GRID_SIZE - gate + 0.15f) * slide * slide
                invalidate()
            }
            doOnEnd {
                exitAnimator = null
                isExitAnimating = false
                invalidate()
                onExitAnimationFinished?.invoke()
            }
        }
    }
}
