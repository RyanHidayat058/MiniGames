package com.ryan.minigames.game.blockblast

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.ryan.minigames.audio.HasCustomTouchSound

class BlockBlastDockItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    var blockTheme: BlockBlastTheme = BlockBlastTheme.MARBLE
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val tileRenderer = BlockBlastTileRenderer()

    var piece: BlockBlastPiece? = null
        set(value) {
            field = value
            invalidate()
        }

    var isSelectedPiece: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var canFitOnBoard: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    var isBeingDragged: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF231E1A.toInt()
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F9F4EA")
    }

    private val selectedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(255, 222, 131)
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = 0xFF231E1A.toInt()
    }

    private val cornerRadius = 12f
    private val blockCornerRadius = 6f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        borderPaint.color = 0xFF231E1A.toInt()
        bgPaint.color = 0xFFF9F4EA.toInt()
        strokePaint.color = 0xFF231E1A.toInt()

        // 1. Draw Dock Slot Background (Card)
        val bgRect = RectF(2f, 2f, w - 2f, h - 2f)
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, if (isSelectedPiece) selectedBgPaint else bgPaint)
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, borderPaint)

        val p = piece ?: return
        if (isBeingDragged) return

        // If piece cannot fit on board, dim slightly
        val alpha = if (canFitOnBoard) 255 else 110

        // 2. Center and scale shape inside slot
        val maxDim = maxOf(p.width, p.height).coerceAtLeast(1)
        val padding = 16f
        val availableW = w - padding * 2
        val availableH = h - padding * 2
        val cellSize = (minOf(availableW / maxDim, availableH / maxDim)).coerceAtMost(w / 3.5f)

        val totalShapeW = p.width * cellSize
        val totalShapeH = p.height * cellSize
        val startX = (w - totalShapeW) / 2f
        val startY = (h - totalShapeH) / 2f

        for (r in 0 until p.height) {
            for (c in 0 until p.width) {
                if (p.matrix[r][c] == 1) {
                    val left = startX + c * cellSize + 2f
                    val top = startY + r * cellSize + 2f
                    val right = left + cellSize - 4f
                    val bottom = top + cellSize - 4f
                    val blockRect = RectF(left, top, right, bottom)

                    tileRenderer.drawBlock(
                        canvas = canvas,
                        rect = blockRect,
                        cornerRadius = blockCornerRadius,
                        baseColor = p.color,
                        theme = blockTheme,
                        seedKey = r * 11 + c * 5 + p.id.hashCode(),
                        alpha = alpha
                    )
                }
            }
        }
    }
}

