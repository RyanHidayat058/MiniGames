package com.ryan.minigames.game.blockblast

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class BlockBlastDragOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var draggingPiece: BlockBlastPiece? = null
        private set

    var currentX: Float = 0f
        private set

    var currentY: Float = 0f
        private set

    var cellSize: Float = 0f
        private set

    var blockTheme: BlockBlastTheme = BlockBlastTheme.MARBLE

    private val tileRenderer = BlockBlastTileRenderer()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF231E1A.toInt()
    }

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#231E1A")
    }

    private val blockCornerRadius = 8f

    init {
        visibility = GONE
    }

    fun startDrag(piece: BlockBlastPiece, x: Float, y: Float, targetCellSize: Float) {
        draggingPiece = piece
        currentX = x
        currentY = y
        cellSize = targetCellSize
        visibility = VISIBLE
        invalidate()
    }

    fun updateDrag(x: Float, y: Float) {
        currentX = x
        currentY = y
        invalidate()
    }

    fun endDrag() {
        draggingPiece = null
        visibility = GONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val piece = draggingPiece ?: return
        if (cellSize <= 0) return

        val totalW = piece.width * cellSize
        val totalH = piece.height * cellSize

        // currentX and currentY represent the exact top-left corner of the piece
        val startX = currentX
        val startY = currentY

        // Draw shadow offset (4dp)
        val shadowOffset = 4f * resources.displayMetrics.density
        for (r in 0 until piece.height) {
            for (c in 0 until piece.width) {
                if (piece.matrix[r][c] == 1) {
                    val left = startX + c * cellSize + 2f + shadowOffset
                    val top = startY + r * cellSize + 2f + shadowOffset
                    val right = left + cellSize - 4f
                    val bottom = top + cellSize - 4f
                    val rect = RectF(left, top, right, bottom)
                    canvas.drawRoundRect(rect, blockCornerRadius, blockCornerRadius, shadowPaint)
                }
            }
        }

        // Draw piece blocks
        for (r in 0 until piece.height) {
            for (c in 0 until piece.width) {
                if (piece.matrix[r][c] == 1) {
                    val left = startX + c * cellSize + 2f
                    val top = startY + r * cellSize + 2f
                    val right = left + cellSize - 4f
                    val bottom = top + cellSize - 4f
                    val rect = RectF(left, top, right, bottom)
                    tileRenderer.drawBlock(
                        canvas = canvas,
                        rect = rect,
                        cornerRadius = blockCornerRadius,
                        baseColor = piece.color,
                        theme = blockTheme,
                        seedKey = r * 11 + c * 5 + piece.id.hashCode()
                    )
                }
            }
        }
    }
}

