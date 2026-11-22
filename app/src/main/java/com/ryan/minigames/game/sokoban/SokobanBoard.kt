package com.ryan.minigames.game.sokoban

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard
import kotlin.math.abs

internal class SokobanBoard(context: Context, private val game: SokobanGame) :
    PuzzleGridBoard(context, SokobanGame.SIZE) {
    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = .93f
    private val size = SokobanGame.SIZE
    private val wall = BooleanArray(size*size).apply { game.walls.forEach { this[it]=true } }
    private val goal = BooleanArray(size*size).apply { game.goals.forEach { this[it]=true } }
    private var from = game.player
    private var beforeBoxes = game.boxes.copyOf()
    private var movedAt = -1f
    private var blockedAt = -1f
    private var heldDirection: Int? = null
    private var repeatIn = 0f

    init { contentDescription = "Papan Sokoban. Dorong peti ke target." }

    override fun advance(dt: Float) {
        val direction = heldDirection ?: return
        repeatIn -= dt
        if (repeatIn <= 0f) {
            repeatIn += .14f
            steer(direction)
        }
    }

    fun holdDirection(direction: Int?) {
        heldDirection = direction?.takeIf { acceptsInput }
        val pressed = heldDirection ?: return
        repeatIn = .26f
        steer(pressed)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) holdDirection(null)
    }

    fun steer(delta: Int) {
        if (!acceptsInput || (movedAt >= 0f && elapsed - movedAt < .092f)) return
        val oldPlayer = game.player
        val oldBoxes = game.boxes.copyOf()
        if (!game.move(delta)) {
            blockedAt = elapsed
            return
        }
        from = oldPlayer
        beforeBoxes = oldBoxes
        movedAt = elapsed
        if (game.won) {
            for (position in game.goals) {
                val b = tileRect(position)
                burst(b.centerX(),b.centerY(),0xFFFFCF81.toInt(),10)
            }
        }
        onProgress?.invoke()
    }

    fun restart() {
        if (!acceptsInput) return
        holdDirection(null)
        game.restart()
        from = game.player
        beforeBoxes = game.boxes.copyOf()
        movedAt = -1f
        onProgress?.invoke()
    }

    override fun tapCell(index: Int) {
        val dx = index % size - game.player % size
        val dy = index / size - game.player / size
        if (abs(dx)+abs(dy)==1) steer(dx+dy*size)
    }

    override fun releaseSelection(start: Int, end: Int) {
        if (start == end) {
            tapCell(end)
            return
        }
        val dx = end % size - start % size
        val dy = end / size - start / size
        steer(if (abs(dx) >= abs(dy)) {
            if (dx > 0) 1 else -1
        } else if (dy > 0) size else -size)
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas,0f,0f,1000f,1000f,30f,0xFF1E2231.toInt())
        rect(canvas,8f,8f,992f,992f,24f,0xFF293748.toInt())
        for (i in wall.indices) {
            val b=tileRect(i,2f)
            val base = when {
                wall[i] -> 0xFF536675.toInt()
                (i/size+i%size)%2==0 -> 0xFFE4D1B0.toInt()
                else -> 0xFFD8C2A2.toInt()
            }
            rect(canvas,b.left,b.top,b.right,b.bottom,9f,base)
            if (wall[i]) rect(canvas,b.left+9f,b.top+10f,b.right-9f,b.top+18f,3f,0xFF7E909D.toInt())
            if (goal[i]) {
                paint.color=0xFF457B66.toInt()
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=7f
                canvas.drawCircle(b.centerX(),b.centerY(),tile*.275f,paint)
                paint.style=Paint.Style.FILL
                canvas.drawCircle(b.centerX(),b.centerY(),tile*.077f,paint)
            }
        }
        val phase=((elapsed+endTime-movedAt)/.12f).coerceIn(0f,1f)
        val t=1f-(1f-phase)*(1f-phase)
        for (index in game.boxes.indices) {
            val where=game.boxes[index]
            val old=tileRect(beforeBoxes[index])
            val now=tileRect(where)
            val x=old.centerX()+(now.centerX()-old.centerX())*t
            val y=old.centerY()+(now.centerY()-old.centerY())*t
            val wave = if (game.won) pulse(endTime - index*.073f,.36f) else 0f
            val half=tile*(.39f+wave*.06f)
            rect(canvas,x-half,y-half+5f,x+half,y+half+5f,12f,0xFF45352E.toInt())
            val color=if (goal[where]) ColorUtils.blendARGB(0xFF7DBE8F.toInt(),0xFFD9F0B1.toInt(),wave) else 0xFFCE8753.toInt()
            rect(canvas,x-half,y-half,x+half,y+half,12f,color)
            paint.color=0xFF694231.toInt()
            paint.strokeWidth=6f
            canvas.drawLine(x-half*.66f,y+half*.66f,x+half*.66f,y-half*.66f,paint)
        }
        val a=tileRect(from)
        val b=tileRect(game.player)
        val x=a.centerX()+(b.centerX()-a.centerX())*t
        val y=a.centerY()+(b.centerY()-a.centerY())*t
        paint.color=ColorUtils.blendARGB(0xFF345C8A.toInt(),0xFFDE695C.toInt(),pulse(elapsed-blockedAt,.21f))
        canvas.drawCircle(x,y,tile*.30f,paint)
        paint.color=0xFFF6EEE1.toInt()
        canvas.drawCircle(x-tile*.084f,y-tile*.034f,tile*.042f,paint)
        canvas.drawCircle(x+tile*.084f,y-tile*.034f,tile*.042f,paint)
    }
}
