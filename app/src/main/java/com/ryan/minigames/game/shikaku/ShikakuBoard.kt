package com.ryan.minigames.game.shikaku

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard

internal class ShikakuBoard(context: Context, private val game: ShikakuGame) : PuzzleGridBoard(context, game.size) {
    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = .91f
    private val ink = 0xFF233246.toInt()
    private val fills = intArrayOf(0xFFA7D9F3.toInt(),0xFFFFDBB0.toInt(),0xFFC3E7BB.toInt(),0xFFDFC7F0.toInt())
    private var anchor = -1
    private var preview: ShikakuRect? = null
    private var feedback: ShikakuRect? = null
    private var feedbackAt = -1f
    private var invalid = false

    init { contentDescription = "Papan Shikaku. Seret antara dua sudut persegi panjang." }

    override fun advance(dt: Float) = Unit

    override fun previewSelection(start: Int, end: Int) {
        preview = if (start >= 0 && (anchor >= 0 || start != end)) {
            game.corners(if (anchor >= 0 && start == end) anchor else start,end)
        } else null
        invalidate()
    }

    override fun releaseSelection(start: Int, end: Int) {
        if (start == end) tapCell(end) else commit(game.corners(start,end))
    }

    override fun tapCell(index: Int) {
        if (anchor < 0) {
            if (game.remove(index)) onProgress?.invoke()
            else if (game.clues[index] == 1) commit(game.corners(index,index))
            else anchor = index
        } else if (anchor == index) {
            anchor = -1
        } else commit(game.corners(anchor,index))
    }

    private fun commit(rect: ShikakuRect) {
        anchor = -1
        feedback = rect
        feedbackAt = elapsed
        invalid = !game.place(rect)
        if (invalid) announceForAccessibility("Kotak harus memuat satu angka yang sama dengan luasnya dan tidak bertumpuk.")
        else {
            if (game.won) burst(500f,500f,0xFFFFD294.toInt(),20)
            onProgress?.invoke()
        }
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 0f,0f,1000f,1000f,30f,ink)
        rect(canvas, 8f,8f,992f,992f,24f,0xFFFFF8EB.toInt())
        val won = game.won
        game.rectangles.forEachIndexed { index, r ->
            val wave = if (won) pulse(endTime - (r.left+r.top)*.041f,.38f) else 0f
            drawArea(canvas,r,ColorUtils.blendARGB(fills[(r.left+r.top*3+index) % fills.size],0xFFFFFFFF.toInt(),wave*.65f),ink)
        }
        paint.color = 0x884B6279.toInt()
        paint.strokeWidth = 2f
        for (i in 0..game.size) {
            val delta=i*tile
            canvas.drawLine(grid.left+delta,grid.top,grid.left+delta,grid.bottom,paint)
            canvas.drawLine(grid.left,grid.top+delta,grid.right,grid.top+delta,paint)
        }
        if (anchor >= 0) drawArea(canvas,game.corners(anchor,anchor),0x40659DF0,0xFF4C7EBB.toInt())
        preview?.let { drawArea(canvas,it,0x54659DF0,0xFF4C7EBB.toInt()) }
        feedback?.let {
            val alpha=(1f-(elapsed+endTime-feedbackAt)/.32f).coerceIn(0f,1f)
            if (alpha > 0) {
                val tint = if (invalid) 0xFFE37074.toInt() else 0xFFFDC355.toInt()
                drawArea(canvas,it,ColorUtils.setAlphaComponent(tint,(90*alpha).toInt()),ColorUtils.setAlphaComponent(tint,(225*alpha).toInt()))
            }
        }
        for (i in game.clues.indices) if (game.clues[i] > 0) {
            val cell = tileRect(i)
            label(canvas,game.clues[i].toString(),cell.centerX(),cell.centerY(),tile*.35f,ink)
        }
    }

    private fun drawArea(canvas: Canvas, r: ShikakuRect, fill: Int, line: Int) {
        val left=grid.left+r.left*tile+3f
        val top=grid.top+r.top*tile+3f
        val right=grid.left+(r.right+1)*tile-3f
        val bottom=grid.top+(r.bottom+1)*tile-3f
        rect(canvas,left,top,right,bottom,12f,fill)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=5f
        rect(canvas,left,top,right,bottom,12f,line)
        paint.style=Paint.Style.FILL
    }
}
