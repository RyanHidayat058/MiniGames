package com.ryan.minigames.game.nonogram

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard

internal class NonogramBoard(context: Context, private val game: NonogramGame) : PuzzleGridBoard(context, game.size), HasCustomTouchSound {
    override val result get() = game.result
    override val resultDelay = 1.25f

    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }

    // Slightly wider clue header for 10x10..12x12 grids so numbers stay sharp and never overlap
    override val grid: RectF = if (game.size >= 10) {
        RectF(248f, 248f, 976f, 976f)
    } else {
        RectF(225f, 225f, 972f, 972f)
    }

    private val ink = 0xFF243046.toInt()
    private val neutralFill = 0xFF2F7E8A.toInt()
    private var changedCell = -1
    private var changedAt = -1f
    private var dragPaintValue = -1
    private var lastDraggedCell = -1

    init { contentDescription = "Papan Nonogram. Baca petunjuk di atas dan di kiri, sentuh atau geser untuk mengisi." }

    fun chooseCross(cross: Boolean) {
        game.cross = cross
        onProgress?.invoke()
    }

    override fun advance(dt: Float) = Unit

    override fun tapCell(index: Int) = Unit // Handled directly in onTouchEvent for smooth drag painting

    private fun cellIndexAt(x: Float, y: Float): Int {
        val vx = (x - arena.left) / arena.width().coerceAtLeast(1f) * 1000f
        val vy = (y - arena.top) / arena.height().coerceAtLeast(1f) * (1000f / boardRatio)
        if (!grid.contains(vx, vy)) return -1
        val col = ((vx - grid.left) / tile).toInt().coerceIn(0, game.size - 1)
        val row = ((vy - grid.top) / tile).toInt().coerceIn(0, game.size - 1)
        return row * game.size + col
    }

    private fun applyPaintAt(index: Int, paintVal: Int) {
        if (index < 0 || index == lastDraggedCell) return
        if (!game.setCell(index, paintVal)) return
        lastDraggedCell = index
        changedCell = index
        changedAt = elapsed
        if (result == ArcadeResult.WON) {
            sound.playNgWin()
            val cell = tileRect(index)
            burst(cell.centerX(), cell.centerY(), 0xFFFFD88F.toInt(), 20)
            burst(grid.centerX(), grid.centerY(), 0xFF7BF2B8.toInt(), 18)
        } else {
            when (paintVal) {
                1 -> sound.playNgFill(erased = false)
                2 -> sound.playNgCross()
                else -> sound.playNgFill(erased = true)
            }
        }
        onProgress?.invoke()
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!acceptsInput || game.isShowcaseMode) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val idx = cellIndexAt(event.x, event.y)
                if (idx < 0) return false
                val targetTool = if (game.cross) 2 else 1
                dragPaintValue = if (game.marks[idx] == targetTool) 0 else targetTool
                lastDraggedCell = -1
                applyPaintAt(idx, dragPaintValue)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragPaintValue < 0) return false
                val idx = cellIndexAt(event.x, event.y)
                if (idx >= 0) applyPaintAt(idx, dragPaintValue)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragPaintValue = -1
                lastDraggedCell = -1
                return true
            }
        }
        return false
    }

    override fun drawArena(canvas: Canvas) {
        val won = result == ArcadeResult.WON
        val revealedArt = won || game.isShowcaseMode
        rect(canvas, 3f, 3f, 997f, 997f, 32f, ink)
        rect(canvas, 12f, 12f, 988f, 988f, 26f, 0xFFF5EFE8.toInt())

        // Draw row & column clues (dimmed gently when satisfied)
        val clueSpace = grid.left - 24f
        for (i in 0 until game.size) {
            val x = grid.left + i * tile
            val y = grid.top + i * tile
            val rowSat = game.isRowSatisfied(i)
            val colSat = game.isColSatisfied(i)

            val colBg = if (colSat) 0xFFD9F0E1.toInt() else if (i % 2 == 0) 0xFFEBDFD2.toInt() else 0xFFF5EFE8.toInt()
            val rowBg = if (rowSat) 0xFFD9F0E1.toInt() else if (i % 2 == 0) 0xFFEBDFD2.toInt() else 0xFFF5EFE8.toInt()
            rect(canvas, x + 2f, 19f, x + tile - 2f, grid.top - 8f, 8f, colBg)
            rect(canvas, 19f, y + 2f, grid.left - 8f, y + tile - 2f, 8f, rowBg)

            val rowClue = game.rowClues[i]
            val colClue = game.columnClues[i]
            val font = minOf(46f, tile * 0.48f)
            val rowStride = minOf(font * 1.05f, (clueSpace - 18f) / maxOf(1, rowClue.size))
            val colStride = minOf(font * 1.05f, (clueSpace - 18f) / maxOf(1, colClue.size))
            val rowInk = if (rowSat) ColorUtils.setAlphaComponent(0xFF1F6E4A.toInt(), 175) else ink
            val colInk = if (colSat) ColorUtils.setAlphaComponent(0xFF1F6E4A.toInt(), 175) else ink

            rowClue.asReversed().forEachIndexed { offset, value ->
                label(canvas, value.toString(), grid.left - 24f - offset * rowStride, y + tile * 0.5f, minOf(font, rowStride * 0.92f), rowInk)
            }
            colClue.asReversed().forEachIndexed { offset, value ->
                label(canvas, value.toString(), x + tile * 0.5f, grid.top - 24f - offset * colStride, minOf(font, colStride * 0.92f), colInk)
            }
        }

        // Draw board cells
        for (index in game.marks.indices) {
            val bounds = tileRect(index)
            val state = game.marks[index]
            val r = index / game.size
            val c = index % game.size
            val fraction = if (index == changedCell) ((elapsed + endTime - changedAt) / .16f).coerceIn(0f, 1f) else 1f
            val motion = 1f - (1f - fraction) * (1f - fraction)

            // Diagonal color-reveal wave on victory (instant full color in showcase mode)
            val colorBlend = when {
                game.isShowcaseMode -> 1f
                won -> ((endTime - (r + c) * 0.032f) / 0.28f).coerceIn(0f, 1f)
                else -> 0f
            }
            val ripple = if (won) pulse(endTime - (r + c) * .032f, .36f) else 0f

            // Background cell
            paint.color = if (revealedArt) 0xFFFFFDF9.toInt() else 0xFFFFFCF7.toInt()
            canvas.drawRect(bounds, paint)

            if (state == 1) {
                val artColor = game.stageDef?.colorAt(index) ?: 0xFF3C9494.toInt()
                val baseFill = ColorUtils.blendARGB(neutralFill, artColor, colorBlend)
                paint.color = ColorUtils.blendARGB(baseFill, 0xFFFFFFFF.toInt(), ripple * 0.35f)
                val inset = if (revealedArt) 0f else tile * .40f * (1f - motion)
                canvas.drawRect(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset, paint)
            }

            // Hide X marks smoothly once full-color pixel art is revealed
            if (state == 2 && !revealedArt) {
                val crossR = tile * .20f * motion
                paint.color = 0xFFA75D55.toInt()
                paint.strokeCap = Paint.Cap.ROUND
                paint.strokeWidth = (tile * 0.09f).coerceIn(3f, 6f)
                canvas.drawLine(bounds.centerX() - crossR, bounds.centerY() - crossR, bounds.centerX() + crossR, bounds.centerY() + crossR, paint)
                canvas.drawLine(bounds.centerX() - crossR, bounds.centerY() + crossR, bounds.centerX() + crossR, bounds.centerY() - crossR, paint)
            }
        }

        // Draw grid lines (fade softly on color reveal so pixel art shines!)
        val gridAlpha = if (game.isShowcaseMode) 55 else if (won) (255 - (minOf(endTime / 0.5f, 1f) * 195).toInt()) else 255
        paint.color = ColorUtils.setAlphaComponent(ink, gridAlpha)
        paint.strokeCap = Paint.Cap.BUTT
        for (i in 0..game.size) {
            val isMajor = i == 0 || i == game.size || (game.size >= 8 && i % 5 == 0)
            paint.strokeWidth = if (i == 0 || i == game.size) 5f else if (isMajor) 4f else 2f
            val shift = i * tile
            canvas.drawLine(grid.left + shift, grid.top, grid.left + shift, grid.bottom, paint)
            canvas.drawLine(grid.left, grid.top + shift, grid.right, grid.top + shift, paint)
        }
    }
}
