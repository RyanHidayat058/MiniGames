package com.ryan.minigames.game.hanoi

import android.content.Context
import android.graphics.Canvas
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard
import kotlin.math.sin

internal class HanoiBoard(context: Context, private val game: HanoiGame) : PuzzleGridBoard(context,3), HasCustomTouchSound {
    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = .98f
    private val colors = intArrayOf(0xFFEE938B.toInt(),0xFFFAD481.toInt(),0xFF8CCFB4.toInt(),
        0xFF98BBF2.toInt(),0xFFC6A9EA.toInt())
    private var selected = -1
    private var moving = -1
    private var movingAt = -1f
    private var fromX = 0f
    private var fromY = 0f
    private var rejected = -1
    private var rejectedAt = -1f

    init { contentDescription = "Papan Hanoi. Pindahkan seluruh cakram dari A ke C. Tiang B sebagai perantara." }

    override fun advance(dt: Float) = Unit

    override fun tapCell(index: Int) {
        val pole = index % 3
        if (selected == pole) selected = -1
        else if (selected < 0) {
            if (game.top(pole) >= 0) selected = pole
        } else shift(selected,pole)
    }

    override fun releaseSelection(start: Int, end: Int) {
        if (start%3==end%3) tapCell(end) else shift(start%3,end%3)
    }

    private fun shift(from: Int, to: Int) {
        if (movingAt >= 0f && elapsed-movingAt < .22f) return
        val disc = game.top(from)
        if (disc < 0) return
        fromX = poleX(from)
        fromY = discY(disc)
        moving = game.move(from,to)
        if (moving < 0) {
            rejected = to
            rejectedAt = elapsed
            selected = from
            MiniGamesApplication.instance.soundManager.playHanoiInvalid()
        } else {
            selected = -1
            movingAt = elapsed
            MiniGamesApplication.instance.soundManager.playHanoiMove(moving)
            if (game.won) {
                burst(poleX(2),455f,0xFFFFD78C.toInt(),23)
                MiniGamesApplication.instance.soundManager.playHanoiWin()
            }
            onProgress?.invoke()
        }
    }

    private fun poleX(pole: Int) = grid.left + (pole + .5f)*tile
    private fun discY(disc: Int) = 741f - ((disc+1 until game.count).count { game.poles[it]==game.poles[disc] })*66f

    override fun drawArena(canvas: Canvas) {
        val ink=0xFF29354F.toInt()
        rect(canvas,0f,0f,1000f,1000f,31f,ink)
        rect(canvas,9f,9f,991f,991f,23f,0xFFFFF2DE.toInt())
        label(canvas,"A KE C",500f,151f,49f,ink)
        for (i in 0..2) {
            val x=poleX(i)
            val flash=if (rejected==i) pulse(elapsed-rejectedAt,.32f) else 0f
            val tint = when {
                selected == i -> 0xFFAFD5DA.toInt()
                i == 2 -> 0xFFC8E4C7.toInt()
                else -> 0xFFE5D9CA.toInt()
            }
            rect(canvas,x-140f,270f,x+140f,847f,28f,ColorUtils.blendARGB(tint,0xFFE78176.toInt(),flash*.62f))
            rect(canvas,x-15f,397f,x+15f,799f,13f,0xFF746A75.toInt())
            rect(canvas,x-136f,776f,x+136f,810f,10f,ink)
            label(canvas,('A'+i).toString(),x,897f,48f,ink)
            val poleLabel = when (i) {
                0 -> "MULAI"
                1 -> "PERANTARA"
                else -> "TUJUAN"
            }
            label(canvas,poleLabel,x,951f,31f,ink)
        }
        val progress=((elapsed+endTime-movingAt)/.27f).coerceIn(0f,1f)
        for (disc in game.count-1 downTo 0) if (disc != moving || progress >= 1f) drawDisc(canvas,disc,poleX(game.poles[disc]),discY(disc))
        if (moving >= 0 && progress < 1f) {
            val t=progress*progress*(3f-2f*progress)
            val lift=sin(progress*Math.PI.toFloat())*295f
            drawDisc(canvas,moving,fromX+(poleX(game.poles[moving])-fromX)*t,
                fromY+(discY(moving)-fromY)*t-lift)
        }
    }

    private fun drawDisc(canvas: Canvas, disc: Int, x: Float, y: Float) {
        val wave=if (game.won) pulse(endTime-.24f-disc*.058f,.39f) else 0f
        val half=54f+disc*19f
        val center=y-wave*17f
        rect(canvas,x-half-3f,center-29f,x+half+3f,center+31f,22f,0xFF28334A.toInt())
        rect(canvas,x-half,center-26f,x+half,center+26f,19f,colors[disc])
        rect(canvas,x-half+13f,center-17f,x+half-13f,center-10f,4f,0x66FFFFFF)
    }
}
