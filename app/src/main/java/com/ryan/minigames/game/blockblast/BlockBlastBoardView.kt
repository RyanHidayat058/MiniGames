package com.ryan.minigames.game.blockblast

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.roundToInt

data class BlastParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var rotation: Float,
    var vRot: Float,
    val color: Int,
    var alpha: Float = 1f
)

class BlockBlastBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    var engine: BlockBlastEngine? = null
        set(value) {
            field = value
            invalidate()
        }

    var selectedPiece: BlockBlastPiece? = null
        set(value) {
            field = value
            previewRow = -1
            previewCol = -1
            invalidate()
        }

    var selectedDockIndex: Int = -1

    var onPiecePlacedListener: ((dockIndex: Int, row: Int, col: Int) -> Unit)? = null

    var previewRow: Int = -1
        private set

    var previewCol: Int = -1
        private set

    private var activeDraggedPiece: BlockBlastPiece? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF231E1A.toInt()
    }

    private val emptyCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F9F4EA")
    }

    private val emptyCellStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.parseColor("#231E1A")
    }

    private val boardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = 0xFF231E1A.toInt()
    }

    private val ghostValidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(127, 217, 176)
        alpha = 180
    }

    private val ghostInvalidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(238, 115, 139)
        alpha = 140
    }

    private val cellCornerRadius = 8f
    private val padding = 8f
    private val tileRenderer = BlockBlastTileRenderer()

    private val activeParticles = mutableListOf<BlastParticle>()
    private var blastAnimator: ValueAnimator? = null
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val particleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = 0xFF231E1A.toInt()
    }

    fun triggerClearAnimation(clearedCells: List<BlockBlastEngine.ClearedCell>) {
        if (clearedCells.isEmpty()) return
        val cellSize = calculateCellSize()
        if (cellSize <= 0) return

        blastAnimator?.cancel()
        activeParticles.clear()

        val random = kotlin.random.Random
        for (cell in clearedCells) {
            val cx = padding + cell.col * cellSize + cellSize / 2f
            val cy = padding + cell.row * cellSize + cellSize / 2f

            for (i in 0 until 6) {
                val angle = random.nextDouble(0.0, 2 * Math.PI)
                val speed = random.nextDouble(4.0, 14.0).toFloat()
                val vx = (kotlin.math.cos(angle) * speed).toFloat()
                val vy = (kotlin.math.sin(angle) * speed).toFloat() - 4.5f
                val size = cellSize * random.nextDouble(0.24, 0.44).toFloat()
                val rot = random.nextDouble(0.0, 360.0).toFloat()
                val vRot = random.nextDouble(-20.0, 20.0).toFloat()

                activeParticles.add(
                    BlastParticle(
                        x = cx + random.nextDouble(-cellSize * 0.25, cellSize * 0.25).toFloat(),
                        y = cy + random.nextDouble(-cellSize * 0.25, cellSize * 0.25).toFloat(),
                        vx = vx,
                        vy = vy,
                        size = size,
                        rotation = rot,
                        vRot = vRot,
                        color = cell.color,
                        alpha = 1f
                    )
                )
            }
        }

        blastAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 450L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                for (p in activeParticles) {
                    p.x += p.vx
                    p.y += p.vy
                    p.vy += 0.75f
                    p.rotation += p.vRot
                    p.alpha = (1f - fraction).coerceIn(0f, 1f)
                }
                invalidate()
            }
            doOnEnd {
                activeParticles.clear()
                invalidate()
            }
            start()
        }
    }

    fun calculateCellSize(): Float {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return 0f
        val boardSize = minOf(w, h) - padding * 2
        return boardSize / BlockBlastEngine.GRID_SIZE
    }

    fun updateDragPreview(piece: BlockBlastPiece, pieceBoardX: Float, pieceBoardY: Float) {
        val cellSize = calculateCellSize()
        if (cellSize <= 0) return

        val boardSize = minOf(width.toFloat(), height.toFloat())
        val pieceW = piece.width * cellSize
        val pieceH = piece.height * cellSize

        val startX = pieceBoardX - padding
        val startY = pieceBoardY - padding

        // Check if dragged piece is reasonably hovering over or near the board
        val margin = cellSize * 0.75f
        if (startX + pieceW >= -margin && startX <= boardSize + margin &&
            startY + pieceH >= -margin && startY <= boardSize + margin
        ) {
            val col = (startX / cellSize).roundToInt()
                .coerceIn(0, BlockBlastEngine.GRID_SIZE - piece.width)
            val row = (startY / cellSize).roundToInt()
                .coerceIn(0, BlockBlastEngine.GRID_SIZE - piece.height)

            activeDraggedPiece = piece
            previewRow = row
            previewCol = col
        } else {
            clearDragPreview()
        }
        invalidate()
    }

    fun clearDragPreview() {
        activeDraggedPiece = null
        previewRow = -1
        previewCol = -1
        invalidate()
    }

    fun getValidPlacementTarget(): Pair<Int, Int>? {
        val eng = engine ?: return null
        val piece = activeDraggedPiece ?: selectedPiece ?: return null
        val r = previewRow
        val c = previewCol
        return if (r >= 0 && c >= 0 && eng.canPlace(piece, r, c)) {
            Pair(r, c)
        } else {
            null
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val size = if (height in 1 until width) height else width
        val finalMeasureSpec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        super.onMeasure(finalMeasureSpec, finalMeasureSpec)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        boardBorderPaint.color = 0xFF231E1A.toInt()
        fillPaint.color = Color.rgb(222, 205, 251)
        emptyCellPaint.color = Color.rgb(247, 241, 255)
        emptyCellStrokePaint.color = Color.rgb(136, 108, 175)
        strokePaint.color = 0xFF231E1A.toInt()

        val boardSize = minOf(w, h) - padding * 2
        val cellSize = boardSize / BlockBlastEngine.GRID_SIZE

        // Draw Outer Board Box
        val boardRect = RectF(padding, padding, padding + boardSize, padding + boardSize)
        canvas.drawRoundRect(boardRect, 16f, 16f, fillPaint)
        canvas.drawRoundRect(boardRect, 16f, 16f, boardBorderPaint)

        val eng = engine ?: return

        // 1. Draw 8x8 Grid
        for (r in 0 until BlockBlastEngine.GRID_SIZE) {
            for (c in 0 until BlockBlastEngine.GRID_SIZE) {
                val left = padding + c * cellSize + 2f
                val top = padding + r * cellSize + 2f
                val right = left + cellSize - 4f
                val bottom = top + cellSize - 4f
                val cellRect = RectF(left, top, right, bottom)

                val cellColor = eng.board[r][c]
                if (cellColor != 0) {
                    tileRenderer.drawBlock(
                        canvas = canvas,
                        rect = cellRect,
                        cornerRadius = cellCornerRadius,
                        baseColor = cellColor,
                        theme = eng.currentTheme,
                        seedKey = r * 13 + c * 7
                    )
                } else {
                    canvas.drawRoundRect(cellRect, cellCornerRadius, cellCornerRadius, emptyCellPaint)
                    canvas.drawRoundRect(cellRect, cellCornerRadius, cellCornerRadius, emptyCellStrokePaint)
                }
            }
        }

        // 2. Draw Ghost Preview if Piece Selected or Dragged
        val piece = activeDraggedPiece ?: selectedPiece
        if (piece != null && previewRow >= 0 && previewCol >= 0) {
            val canFit = eng.canPlace(piece, previewRow, previewCol)
            val ghostPaint = if (canFit) ghostValidPaint else ghostInvalidPaint

            for (r in 0 until piece.height) {
                for (c in 0 until piece.width) {
                    if (piece.matrix[r][c] == 1) {
                        val targetR = previewRow + r
                        val targetC = previewCol + c
                        if (targetR in 0 until BlockBlastEngine.GRID_SIZE && targetC in 0 until BlockBlastEngine.GRID_SIZE) {
                            val left = padding + targetC * cellSize + 2f
                            val top = padding + targetR * cellSize + 2f
                            val right = left + cellSize - 4f
                            val bottom = top + cellSize - 4f
                            val ghostRect = RectF(left, top, right, bottom)

                            canvas.drawRoundRect(ghostRect, cellCornerRadius, cellCornerRadius, ghostPaint)
                            canvas.drawRoundRect(ghostRect, cellCornerRadius, cellCornerRadius, strokePaint)
                        }
                    }
                }
            }
        }

        // 3. Draw Active Shatter Particles
        for (p in activeParticles) {
            if (p.alpha <= 0.02f) continue
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rotation)

            particlePaint.color = p.color
            particlePaint.alpha = (p.alpha * 255).toInt().coerceIn(0, 255)
            particleStrokePaint.alpha = (p.alpha * 255).toInt().coerceIn(0, 255)

            val half = p.size / 2f
            val pRect = RectF(-half, -half, half, half)
            canvas.drawRoundRect(pRect, 3f, 3f, particlePaint)
            canvas.drawRoundRect(pRect, 3f, 3f, particleStrokePaint)
            canvas.restore()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (selectedPiece == null || selectedDockIndex < 0) return super.onTouchEvent(event)

        val cellSize = calculateCellSize()
        if (cellSize <= 0) return false

        val touchX = event.x - padding
        val touchY = event.y - padding

        val piece = selectedPiece ?: return false
        val col = ((touchX / cellSize) - piece.width / 2f).roundToInt()
            .coerceIn(0, BlockBlastEngine.GRID_SIZE - piece.width)
        val row = ((touchY / cellSize) - piece.height / 2f).roundToInt()
            .coerceIn(0, BlockBlastEngine.GRID_SIZE - piece.height)

        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                previewRow = row
                previewCol = col
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val targetR = previewRow
                val targetC = previewCol
                previewRow = -1
                previewCol = -1
                invalidate()

                if (targetR >= 0 && targetC >= 0) {
                    onPiecePlacedListener?.invoke(selectedDockIndex, targetR, targetC)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                previewRow = -1
                previewCol = -1
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
