package com.ryan.minigames.game.cardmemory

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard
import kotlin.math.abs

internal class CardMemoryBoard(context: Context, private val game: CardMemoryGame) : PuzzleGridBoard(context, game.columns) {
    override val result get() = game.result
    override val resultDelay = .87f
    private val rows = game.cards.size / game.columns
    override val grid = RectF(24f, (1000f - 952f * rows / game.columns) / 2f, 976f,
        (1000f + 952f * rows / game.columns) / 2f)
    private val flip = FloatArray(game.cards.size) { if (game.matched(it)) 1f else 0f }
    private val ranks = arrayOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A", "JK1", "JK2")
    private val heart = Path().apply {
        moveTo(0f, .41f)
        cubicTo(-1.09f, -.23f, -.22f, -.77f, 0f, -.29f)
        cubicTo(.22f, -.77f, 1.09f, -.23f, 0f, .41f)
        close()
    }
    private var matchedFirst = -1
    private var matchedSecond = -1
    private var matchedAt = -1f

    init { contentDescription = "Papan kartu remi. Cocokkan dua kartu bernilai sama." }

    override fun advance(dt: Float) {
        if (game.advance(dt)) onProgress?.invoke()
        for (i in flip.indices) {
            val change = if (faceUp(i)) dt / .14f else -dt / .16f
            flip[i] = (flip[i] + change).coerceIn(0f, 1f)
        }
    }

    override fun tapCell(index: Int) {
        val first = game.opened
        if (!game.select(index)) return
        if (first >= 0 && game.matched(index)) {
            matchedFirst = first
            matchedSecond = index
            matchedAt = elapsed
            for (card in listOf(first, index)) {
                val bounds = tileRect(card)
                burst(bounds.centerX(), bounds.centerY(), 0xFFFDD5AE.toInt(), 7)
            }
        }
        onProgress?.invoke()
    }

    private fun faceUp(index: Int) = game.matched(index) || game.opened == index || game.second == index

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 3f, grid.top - 21f, 997f, grid.bottom + 21f, 32f, 0xFF231519.toInt())
        rect(canvas, 12f, grid.top - 12f, 988f, grid.bottom + 12f, 24f, 0xFF56313B.toInt())
        for (index in game.cards.indices) {
            val cell = tileRect(index, 6f)
            cell.inset(tile * .075f, 0f)
            val matched = game.matched(index)
            val justMatched = index == matchedFirst || index == matchedSecond
            val matchAge = elapsed + endTime - matchedAt
            val fraction = when {
                justMatched && matched -> maxOf(flip[index], (matchAge / .15f).coerceIn(0f, 1f))
                matched -> 1f
                acceptsInput -> flip[index]
                else -> 0f
            }
            val bump = if (justMatched) .10f * pulse(matchAge, .35f) else 0f
            val celebration = if (result == ArcadeResult.WON) {
                .10f * pulse(endTime - (index % game.columns + index / game.columns) * .046f, .37f)
            } else 0f
            val scale = 1f + bump + celebration
            canvas.save()
            canvas.scale(abs(1f - 2f * fraction).coerceAtLeast(.055f) * scale, scale, cell.centerX(), cell.centerY())
            if (fraction >= .5f) drawFace(canvas, cell, game.rank(index), matched)
            else drawBack(canvas, cell)
            canvas.restore()
        }
    }

    private fun drawBack(canvas: Canvas, cell: RectF) {
        rect(canvas, cell.left, cell.top, cell.right, cell.bottom, 12f, 0xFFE5BDB7.toInt())
        rect(canvas, cell.left+6f, cell.top+6f, cell.right-6f, cell.bottom-6f, 9f, 0xFF943F58.toInt())
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = 0xFFFFD4A8.toInt()
        canvas.drawRoundRect(cell.left+13f,cell.top+13f,cell.right-13f,cell.bottom-13f,7f,7f,paint)
        paint.style = Paint.Style.FILL
        drawHeart(canvas, cell.centerX(), cell.centerY(), tile * .30f, 0xFFFFD4A8.toInt())
    }

    private fun drawFace(canvas: Canvas, cell: RectF, rank: Int, matched: Boolean) {
        rect(canvas, cell.left, cell.top, cell.right, cell.bottom, 12f,
            if (matched) 0xFFBCE7CC.toInt() else 0xFFFFF9EE.toInt())
        val ink = 0xFFB7304F.toInt()
        label(canvas, ranks[rank], cell.centerX(), cell.top + tile * .18f, tile * .19f, ink)
        drawHeart(canvas, cell.centerX(), cell.centerY() + tile * .12f, tile * .39f, ink)
    }

    private fun drawHeart(canvas: Canvas, x: Float, y: Float, size: Float, color: Int) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(size, size)
        paint.color = color
        canvas.drawPath(heart, paint)
        canvas.restore()
    }
}
