package com.ryan.minigames.game.fruitslicer

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ActionBoard
import kotlin.math.abs
import kotlin.math.hypot

internal class FruitSlicerBoard(context: Context, private val game: FruitSlicerGame) : ActionBoard(context), HasCustomTouchSound {
    override val lost get() = game.lost
    override val resultDelay = .83f
    private var pointerId = MotionEvent.INVALID_POINTER_ID
    private var lastX = 0f
    private var lastY = 0f
    private var missed = game.missed
    private val swipe = ArrayDeque<SwipePoint>()
    private val halves = mutableListOf<Half>()
    private val colors = intArrayOf(0xFFFF846D.toInt(),0xFFFFBC62.toInt(),0xFFBCDD7D.toInt(),0xFFC69AEB.toInt())
    private val tint = LinearGradient(0f,0f,1000f,1000f,0xFFFFEDCE.toInt(),0xFFF6C6A5.toInt(),Shader.TileMode.CLAMP)
    private val leaf = Path().apply { moveTo(0f,-38f); quadTo(20f,-64f,46f,-46f); quadTo(29f,-25f,0f,-38f); close() }
    private var flashAt = -10f
    private var flashX = 500f
    private var flashY = 480f
    private var flashColor = 0xFFFF8763.toInt()
    private var scorePop: ScorePop? = null

    init { contentDescription = "Arena Fruit Slicer. Gesek untuk memotong buah dan hindari bom." }

    override fun simulate(dt: Float) = game.advance(dt)

    override fun afterFrame() {
        if (missed != game.missed) {
            missed = game.missed
            flashAt = elapsed
            flashX = 500f
            flashY = 970f
            flashColor = 0xFFD39549.toInt()
            onProgress?.invoke()
        }
    }

    override fun onImpact() = Unit

    private fun swipeTo(viewX: Float, viewY: Float) {
        if (!acceptsInput) return
        val x=((viewX-arena.left)/arena.width()).coerceIn(0f,1f)
        val y=((viewY-arena.top)/arena.height()).coerceIn(0f,1f)
        if (hypot(x-lastX,y-lastY) < .014f) return
        if (swipe.isEmpty()) swipe.add(SwipePoint(lastX,lastY,elapsed))
        swipe.add(SwipePoint(x,y,elapsed))
        if (swipe.size > 15) swipe.removeFirst()
        val scoreBefore = game.score
        val hits = game.cut(lastX,lastY,x,y)
        val vertical = abs(x-lastX)<abs(y-lastY)
        val sound = MiniGamesApplication.instance.soundManager
        var slicedBomb = false
        var slicedFruit = false
        for (hit in hits) {
            val fx = hit.x*1000f
            val fy = hit.y*1000f
            if (hit.bomb) {
                slicedBomb = true
                flashAt=elapsed
                flashX=fx
                flashY=fy
                flashColor=0xFFFF6757.toInt()
                burst(fx,fy,0xFFFF9E72.toInt(),28)
            } else {
                slicedFruit = true
                if (halves.size >= 24) repeat(2) { halves.removeAt(0) }
                for (side in listOf(-1,1)) halves.add(Half(hit.kind,fx,fy,hit.angle,side,vertical,elapsed))
                burst(fx,fy,colors[hit.kind],10)
            }
        }
        if (slicedBomb) {
            sound.playFruitBomb()
        } else if (slicedFruit) {
            sound.playFruitSlice(game.combo)
        }
        if (game.score > scoreBefore) {
            val fruit = hits.last { !it.bomb }
            scorePop = ScorePop("+${game.score - scoreBefore}  x${game.multiplier}",
                (fruit.x * 1000f).coerceIn(135f, 865f), fruit.y * 1000f, elapsed)
        }
        if (hits.isNotEmpty()) onProgress?.invoke()
        lastX=x
        lastY=y
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!acceptsInput || !arena.contains(event.x,event.y)) return false
                pointerId=event.getPointerId(0)
                lastX=(event.x-arena.left)/arena.width()
                lastY=(event.y-arena.top)/arena.height()
                swipe.clear()
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.findPointerIndex(pointerId)
                if (index >= 0) {
                    for (i in 0 until event.historySize) swipeTo(event.getHistoricalX(index,i),event.getHistoricalY(index,i))
                    swipeTo(event.getX(index),event.getY(index))
                    if (event.actionMasked == MotionEvent.ACTION_UP ||
                        (event.actionMasked == MotionEvent.ACTION_POINTER_UP && event.actionIndex == index)
                    ) pointerId=MotionEvent.INVALID_POINTER_ID
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
            MotionEvent.ACTION_CANCEL -> pointerId=MotionEvent.INVALID_POINTER_ID
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun drawArena(canvas: Canvas) {
        paint.shader=tint
        canvas.drawRoundRect(1f,1f,999f,999f,29f,29f,paint)
        paint.shader=null
        for (i in 0..5) {
            paint.color=0x22C06952
            paint.strokeWidth=3f
            canvas.drawLine((i*200).toFloat(),15f,(i*200).toFloat(),985f,paint)
            paint.color=0x22B7735D
            canvas.drawCircle(i*173f+30f,850f-(i%3)*140f,47f,paint)
        }
        val time=elapsed+endTime
        halves.removeAll { time-it.at > .65f }
        for (h in halves) {
            val age=time-h.at
            val x=h.x + h.side*age*(if (h.vertical) 175f else 130f)
            val y=h.y - 103f*age+420f*age*age + if (h.vertical) 0f else h.side*age*68f
            canvas.save()
            canvas.translate(x,y)
            canvas.rotate(h.angle+h.side*age*230f)
            paint.color=colors[h.kind]
            canvas.drawArc(-44f,-44f,44f,44f,if (h.side>0) -90f else 90f,180f,true,paint)
            paint.color=0xFFFFE8AA.toInt()
            paint.strokeWidth=5f
            canvas.drawLine(0f,-41f,0f,41f,paint)
            canvas.restore()
        }
        for (fruit in game.targets) drawFruit(canvas,fruit)
        while (swipe.isNotEmpty() && time-swipe.first().at > .16f) swipe.removeFirst()
        for (i in 1 until swipe.size) {
            val a=swipe[i-1]
            val b=swipe[i]
            val life=(1f-(time-b.at)/.17f).coerceIn(0f,1f)
            paint.strokeWidth=7f+8f*life
            paint.strokeCap=Paint.Cap.ROUND
            paint.color=0xFFFAFFFF.toInt()
            paint.alpha=(life*230).toInt()
            canvas.drawLine(a.x*1000f,a.y*1000f,b.x*1000f,b.y*1000f,paint)
        }
        val impact=(time-flashAt)/.39f
        if (impact in 0f..1f) {
            paint.color=flashColor
            paint.alpha=((1f-impact)*170).toInt()
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=8f
            canvas.drawCircle(flashX,flashY,42f+impact*300f,paint)
            paint.style=Paint.Style.FILL
        }
        scorePop?.let { pop ->
            val age = time - pop.at
            if (age < .54f) {
                val y = (pop.y - 50f - age * 105f).coerceAtLeast(58f)
                val alpha = ((1f - age / .54f).coerceIn(0f, 1f) * 255).toInt()
                paint.textSize = 48f
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.strokeWidth = 9f
                paint.style = Paint.Style.STROKE
                paint.color = 0xFF432945.toInt()
                paint.alpha = alpha
                canvas.drawText(pop.text, pop.x, y, paint)
                paint.style = Paint.Style.FILL
                paint.color = 0xFFFFF2BD.toInt()
                paint.alpha = alpha
                canvas.drawText(pop.text, pop.x, y, paint)
            }
        }
        paint.alpha=255
    }

    private fun drawFruit(canvas: Canvas, f: AirFruit) {
        canvas.save()
        canvas.translate(f.x*1000f,f.y*1000f)
        canvas.rotate(f.angle)
        paint.color=0xFF624345.toInt()
        canvas.drawCircle(2f,5f,47f,paint)
        paint.color=if (f.bomb) 0xFF363946.toInt() else colors[f.kind]
        when (f.kind) {
            0 -> {
                canvas.drawOval(-43f,-35f,9f,41f,paint)
                canvas.drawOval(-10f,-35f,43f,41f,paint)
            }
            2 -> canvas.drawOval(-40f,-44f,40f,44f,paint)
            else -> canvas.drawCircle(0f,0f,44f,paint)
        }
        if (f.bomb) {
            paint.strokeWidth=8f
            paint.color=0xFFA48370.toInt()
            canvas.drawLine(12f,-36f,32f,-65f,paint)
            paint.color=0xFFFFAB63.toInt()
            canvas.drawCircle(33f,-65f,7f+abs(kotlin.math.sin(elapsed*22f))*6f,paint)
        } else {
            paint.color=0xFF5F9E70.toInt()
            canvas.drawPath(leaf,paint)
            paint.color=0xAFFFF4CB.toInt()
            canvas.drawOval(-27f,-25f,-10f,-13f,paint)
            if (f.kind == 1) {
                paint.color=0xFFE8974E.toInt()
                for (i in 0..3) canvas.drawCircle(i*8f+2f,16f+(i%2)*8f,2.5f,paint)
            }
        }
        canvas.restore()
    }

    private data class SwipePoint(val x: Float,val y: Float,val at: Float)
    private data class ScorePop(val text: String, val x: Float, val y: Float, val at: Float)
    private data class Half(val kind: Int,val x: Float,val y: Float,val angle: Float,val side: Int,
                            val vertical: Boolean,val at: Float)
}
