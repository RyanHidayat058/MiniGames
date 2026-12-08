package com.ryan.minigames.game.flappydodger

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.MotionEvent
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ActionBoard
import kotlin.math.sin

internal class FlappyBoard(context: Context, private val game: FlappyGame) : ActionBoard(context), HasCustomTouchSound {
    override val lost get() = game.lost
    private var lastScore = game.score
    private val sky = LinearGradient(0f,0f,0f,950f,0xFF365278.toInt(),0xFFFFC596.toInt(),Shader.TileMode.CLAMP)
    private val hull = Path().apply {
        moveTo(-43f,-16f); lineTo(52f,-2f); lineTo(-27f,25f); lineTo(-14f,4f); close()
    }
    private val wing = Path().apply { moveTo(-43f,-16f); lineTo(-14f,4f); lineTo(52f,-2f) }

    init { contentDescription = "Arena Flappy Dodger. Ketuk untuk menaikkan pesawat kertas." }

    override fun simulate(dt: Float) = game.advance(dt)

    override fun afterFrame() {
        if (lastScore == game.score && !lost) return
        if (lastScore != game.score) {
            burst(245f,game.y*1000f,0xFFB8F2DE.toInt(),9)
            MiniGamesApplication.instance.soundManager.playFlappyScore()
            lastScore = game.score
        }
        onProgress?.invoke()
    }

    override fun onImpact() {
        MiniGamesApplication.instance.soundManager.playFlappyCrash()
        burst(240f,game.y*1000f,0xFFFFE5AD.toInt(),20)
    }

    override fun drawArena(canvas: Canvas) {
        paint.shader = sky
        canvas.drawRoundRect(1f,1f,999f,999f,29f,29f,paint)
        paint.shader = null
        paint.color = 0xFFFFCE9E.toInt()
        canvas.drawCircle(770f,210f,95f,paint)
        for (i in 0..6) {
            val raw = i*174f - elapsed*38f
            val x = ((raw % 1218f) + 1218f) % 1218f - 100f
            val h = 61f + ((i*41)%120)
            rect(canvas,x,905f-h,x+97f,913f,14f,0xFF586989.toInt())
            rect(canvas,x+25f,915f-h,x+41f,933f-h,5f,0xFFF1AC8D.toInt())
        }
        for (gate in game.obstacles) {
            val x = gate.x*1000f
            val w = FlappyGame.GATE_WIDTH*1000f
            val upper = (gate.center-gate.gap*.5f)*1000f
            val lower = (gate.center+gate.gap*.5f)*1000f
            drawGate(canvas,x,x+w,4f,upper,true)
            drawGate(canvas,x,x+w,lower,916f,false)
        }
        rect(canvas,0f,905f,1000f,1000f,17f,0xFF263752.toInt())
        paint.color = 0xFF9CF3DD.toInt()
        paint.strokeWidth = 5f
        canvas.drawLine(0f,911f,1000f,911f,paint)
        for (i in 0..7) {
            val x = ((i*145f - elapsed * 150f)%1160f + 1160f)%1160f
            rect(canvas,x-85f,942f,x-36f,949f,3f,0xFF506483.toInt())
        }
        val y = game.y*1000f + if (lost) sin(endTime*35f) * (1f-endTime/.30f).coerceAtLeast(0f)*11f else 0f
        canvas.save()
        canvas.translate(FlappyGame.GLIDER_X*1000f,y)
        canvas.rotate((game.velocity*27f).coerceIn(-30f,42f) + if (lost) endTime.coerceAtMost(.55f)*160f else 0f)
        paint.color=0xFF253450.toInt()
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=8f
        canvas.drawPath(hull,paint)
        paint.style=Paint.Style.FILL
        paint.color=0xFFFFF2CF.toInt()
        canvas.drawPath(hull,paint)
        paint.style=Paint.Style.STROKE
        paint.color=0xFFBD876E.toInt()
        paint.strokeWidth=4f
        canvas.drawPath(wing,paint)
        paint.style=Paint.Style.FILL
        canvas.restore()
    }

    private fun drawGate(canvas: Canvas,left:Float,right:Float,top:Float,bottom:Float,topGate:Boolean) {
        rect(canvas,left,top,right,bottom,17f,0xFF223857.toInt())
        rect(canvas,left+8f,top+5f,right-8f,bottom-5f,13f,0xFF446984.toInt())
        val edge = if (topGate) bottom-15f else top+15f
        rect(canvas,left+6f,edge-6f,right-6f,edge+6f,6f,0xFF94E9D3.toInt())
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            if (!acceptsInput) return false
            game.flap()
            MiniGamesApplication.instance.soundManager.playFlappyWind()
        } else if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
