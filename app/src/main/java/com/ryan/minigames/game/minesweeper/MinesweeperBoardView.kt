package com.ryan.minigames.game.minesweeper

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound

class MinesweeperBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }

    var engine: MinesweeperEngine? = null
        set(value) {
            field = value
            if (value?.board !== renderedBoard) {
                renderedBoard = value?.board
                val size = (value?.rows ?: 0) * (value?.cols ?: 0)
                effectStarts = LongArray(size)
                previousStates = arrayOfNulls(size)
                requestLayout()
            }
            invalidate()
        }

    var interactionMode: MinesweeperInteractionMode = MinesweeperInteractionMode.DIG

    var onCellClickListener: ((row: Int, col: Int) -> Unit)? = null
    var onCellLongClickListener: ((row: Int, col: Int) -> Unit)? = null

    private var cellSize: Float = 0f
    private val cellRect = RectF()
    private val textBounds = Rect()
    private var renderedBoard: Array<Array<MinesweeperCell>>? = null
    private var effectStarts = LongArray(0)
    private var previousStates = arrayOfNulls<CellState>(0)
    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun animateCellAction(row: Int, col: Int, action: () -> Unit) {
        val eng = engine ?: return
        val board = eng.board
        val previous = board.flatMap { line -> line.map { it.state } }
        val status = eng.status
        val wasFirstTap = !eng.firstTapDone
        action()
        if (eng.board !== board) return

        val solved = status != MinesweeperGameStatus.WON && eng.status == MinesweeperGameStatus.WON
        val exploded = status != MinesweeperGameStatus.LOST && eng.status == MinesweeperGameStatus.LOST
        val now = SystemClock.uptimeMillis()
        var newlyRevealed = 0
        var newlyFlagged = 0
        var newlyUnflagged = 0

        for (line in board) {
            for (cell in line) {
                val index = cell.row * eng.cols + cell.col
                val state = previous[index]
                if (state != cell.state) {
                    when {
                        cell.state == CellState.REVEALED -> newlyRevealed++
                        cell.state == CellState.FLAGGED -> newlyFlagged++
                        state == CellState.FLAGGED && cell.state == CellState.HIDDEN -> newlyUnflagged++
                    }
                }
                if (state == cell.state && !(solved && cell.state == CellState.REVEALED)) continue
                val distance = kotlin.math.abs(cell.row - row) + kotlin.math.abs(cell.col - col)
                effectStarts[index] = now + (distance * 22L).coerceAtMost(150L)
                previousStates[index] = state
            }
        }

        when {
            exploded -> sound.playMsBomb()
            solved -> sound.playMsWin()
            newlyFlagged > 0 -> sound.playMsFlag(placed = true)
            newlyUnflagged > 0 -> sound.playMsFlag(placed = false)
            newlyRevealed >= 3 || (wasFirstTap && newlyRevealed > 0) -> sound.playMsCascade()
            newlyRevealed > 0 -> sound.playMsReveal()
        }

        invalidate()
    }

    private val unrevealedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val revealedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val flaggedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val explodedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(255, 139, 125)
    }
    private val unrevealedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val revealedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val boardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = 0xFF231E1A.toInt()
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val mineBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF231E1A.toInt()
    }
    private val mineSpikePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
        color = 0xFF231E1A.toInt()
    }
    private val flagBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF231E1A.toInt()
    }
    private val flagPolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
        color = 0xFF231E1A.toInt()
    }

    private val numberColors = intArrayOf(0xFF231E1A.toInt(), 0xFF2451AE.toInt(), 0xFF236745.toInt(),
        0xFFAB2936.toInt(), 0xFF663999.toInt(), 0xFF8F4A17.toInt(), 0xFF057071.toInt(),
        0xFF9C326F.toInt(), 0xFF414858.toInt())

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val eng = engine ?: return false
            if (cellSize <= 0) return false
            val c = (e.x / cellSize).toInt()
            val r = (e.y / cellSize).toInt()
            if (r in 0 until eng.rows && c in 0 until eng.cols) {
                if (interactionMode == MinesweeperInteractionMode.FLAG) {
                    onCellLongClickListener?.invoke(r, c)
                } else {
                    onCellClickListener?.invoke(r, c)
                }
                return true
            }
            return false
        }

        override fun onLongPress(e: MotionEvent) {
            val eng = engine ?: return
            if (cellSize <= 0) return
            val c = (e.x / cellSize).toInt()
            val r = (e.y / cellSize).toInt()
            if (r in 0 until eng.rows && c in 0 until eng.cols) {
                onCellLongClickListener?.invoke(r, c)
            }
        }
    })

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val eng = engine
        if (eng == null) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }

        val availableW = MeasureSpec.getSize(widthMeasureSpec).toFloat()
        val desiredCellSize = availableW / eng.cols.toFloat()
        val calculatedH = (desiredCellSize * eng.rows).toInt()

        setMeasuredDimension(availableW.toInt(), calculatedH)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val eng = engine ?: return
        if (eng.cols > 0) {
            cellSize = w.toFloat() / eng.cols.toFloat()
            numberPaint.textSize = cellSize * 0.52f
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return
        if (cellSize <= 0) return

        val outlineColor = 0xFF231E1A.toInt()

        boardBorderPaint.color = outlineColor
        flagPolePaint.color = outlineColor

        unrevealedPaint.color = Color.rgb(185, 209, 152)
        unrevealedBorderPaint.color = outlineColor
        shadowPaint.color = 0xFF231E1A.toInt()

        // Revealed (Opened) Tiles: #FFFFFF with #000000 border
        revealedPaint.color = 0xFFF9F4EA.toInt()
        revealedBorderPaint.color = outlineColor

        flaggedBgPaint.color = Color.rgb(255, 221, 139)
        flagBannerPaint.color = Color.rgb(208, 57, 63)

        val corner = 4f
        val numColors = numberColors
        val now = SystemClock.uptimeMillis()
        var animateAgain = false

        for (r in 0 until eng.rows) {
            for (c in 0 until eng.cols) {
                val cell = eng.board[r][c]
                val left = c * cellSize + 1.5f
                val top = r * cellSize + 1.5f
                val right = left + cellSize - 3f
                val bottom = top + cellSize - 3f
                cellRect.set(left, top, right, bottom)
                val index = r * eng.cols + c
                val start = effectStarts[index]
                val duration = if (cell.isExploded) 380f else 250f
                val active = start != 0L && now - start < duration
                val progress = ((now - start) / duration).coerceIn(0f, 1f)
                val displayState = if (active && now < start) previousStates[index] ?: cell.state else cell.state
                val bounce = if (active && now >= start) kotlin.math.sin(progress * Math.PI).toFloat() else 0f
                if (active) {
                    animateAgain = true
                    canvas.save()
                    val scale = 1f + bounce * if (displayState == CellState.FLAGGED) 0.09f else -0.12f
                    canvas.scale(scale, scale, cellRect.centerX(), cellRect.centerY())
                }

                when (displayState) {
                    CellState.HIDDEN -> {
                        // Draw drop shadow for raised unrevealed tile
                        val shadowRect = RectF(left + 2f, top + 2f, right + 2f, bottom + 2f)
                        canvas.drawRoundRect(shadowRect, corner, corner, shadowPaint)

                        canvas.drawRoundRect(cellRect, corner, corner, unrevealedPaint)
                        canvas.drawRoundRect(cellRect, corner, corner, unrevealedBorderPaint)
                    }
                    CellState.FLAGGED -> {
                        val shadowRect = RectF(left + 2f, top + 2f, right + 2f, bottom + 2f)
                        canvas.drawRoundRect(shadowRect, corner, corner, shadowPaint)

                        canvas.drawRoundRect(cellRect, corner, corner, flaggedBgPaint)
                        canvas.drawRoundRect(cellRect, corner, corner, unrevealedBorderPaint)

                        drawFlag(canvas, cellRect)
                    }
                    CellState.REVEALED -> {
                        if (cell.isExploded) {
                            canvas.drawRoundRect(cellRect, corner, corner, explodedPaint)
                            canvas.drawRoundRect(cellRect, corner, corner, unrevealedBorderPaint)
                            drawMine(canvas, cellRect, isExploded = true)
                        } else if (cell.isMine) {
                            canvas.drawRoundRect(cellRect, corner, corner, revealedPaint)
                            canvas.drawRoundRect(cellRect, corner, corner, revealedBorderPaint)
                            drawMine(canvas, cellRect, isExploded = false)
                        } else {
                            // Flat opened tile, no drop shadow
                            canvas.drawRoundRect(cellRect, corner, corner, revealedPaint)
                            canvas.drawRoundRect(cellRect, corner, corner, revealedBorderPaint)

                            if (cell.adjacentMines > 0) {
                                val num = cell.adjacentMines
                                numberPaint.color = numColors.getOrElse(num) { outlineColor }

                                val text = num.toString()
                                numberPaint.getTextBounds(text, 0, text.length, textBounds)
                                val cx = cellRect.centerX()
                                val cy = cellRect.centerY() + textBounds.height() / 2f
                                canvas.drawText(text, cx, cy, numberPaint)
                            }
                        }
                    }
                }
                if (active) {
                    canvas.restore()
                    if (bounce > 0f && !cell.isExploded) {
                        flashPaint.color = if (eng.status == MinesweeperGameStatus.WON) Color.rgb(60, 192, 129)
                            else if (displayState == CellState.FLAGGED) Color.rgb(246, 193, 74) else Color.rgb(92, 187, 203)
                        flashPaint.alpha = (bounce * 130).toInt()
                        canvas.drawRoundRect(cellRect, corner, corner, flashPaint)
                    }
                    if (cell.isExploded) {
                        pulsePaint.color = Color.rgb(185, 39, 39)
                        pulsePaint.alpha = ((1f - progress) * 240).toInt()
                        pulsePaint.strokeWidth = cellSize * 0.074f
                        canvas.drawCircle(cellRect.centerX(), cellRect.centerY(), cellSize * (0.18f + progress * 0.52f), pulsePaint)
                    }
                }
            }
        }

        // Draw Outer Border
        val totalW = eng.cols * cellSize
        val totalH = eng.rows * cellSize
        canvas.drawRect(0f, 0f, totalW, totalH, boardBorderPaint)
        if (animateAgain) postInvalidateOnAnimation()
    }

    private fun drawFlag(canvas: Canvas, rect: RectF) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val size = rect.width() * 0.55f

        val poleX = cx - size * 0.25f
        val poleTop = cy - size * 0.45f
        val poleBottom = cy + size * 0.45f

        // Pole
        canvas.drawLine(poleX, poleTop, poleX, poleBottom, flagPolePaint)

        // Banner
        val path = Path().apply {
            moveTo(poleX, poleTop)
            lineTo(poleX + size * 0.65f, poleTop + size * 0.25f)
            lineTo(poleX, poleTop + size * 0.50f)
            close()
        }
        canvas.drawPath(path, flagBannerPaint)
        canvas.drawPath(path, unrevealedBorderPaint)
    }

    private fun drawMine(canvas: Canvas, rect: RectF, isExploded: Boolean) {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val radius = rect.width() * 0.22f

        // Spikes
        val spikeLen = radius * 1.55f
        canvas.drawLine(cx - spikeLen, cy, cx + spikeLen, cy, mineSpikePaint)
        canvas.drawLine(cx, cy - spikeLen, cx, cy + spikeLen, mineSpikePaint)
        val diag = spikeLen * 0.707f
        canvas.drawLine(cx - diag, cy - diag, cx + diag, cy + diag, mineSpikePaint)
        canvas.drawLine(cx - diag, cy + diag, cx + diag, cy - diag, mineSpikePaint)

        // Center ball
        mineBodyPaint.color = if (isExploded) Color.rgb(104, 25, 27) else 0xFF231E1A.toInt()
        canvas.drawCircle(cx, cy, radius, mineBodyPaint)
        canvas.drawCircle(cx, cy, radius, unrevealedBorderPaint)

        // White highlight glint
        val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0xFFF9F4EA.toInt()
        }
        canvas.drawCircle(cx - radius * 0.35f, cy - radius * 0.35f, radius * 0.22f, glintPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return true
    }
}

