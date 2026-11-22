package com.ryan.minigames.game.marbleorbit

import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.ArcadeBoard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.random.Random

internal class OrbitBoard(context: Context, val game: OrbitGame) : ArcadeBoard(context) {
    override val result get() = game.result
    override val boardRatio = 1f
    override val resultDelay get() = if (result == ArcadeResult.LOST) ORBIT_LOSS_REVEAL_SECONDS else 0f
    private val colors = intArrayOf(0xFFFF767C.toInt(), 0xFF65D6FE.toInt(), 0xFFB8EA77.toInt(), 0xFFFFCA65.toInt())
    private val base = intArrayOf(0xFF202941.toInt(),0xFF302543.toInt(),0xFF203943.toInt())[game.stage % 3]
    private val tracks = game.map.tracks.map { track ->
        Path().apply {
            moveTo(track.samples.first().x * 1000f, track.samples.first().y * 1000f)
            track.samples.drop(1).forEach { lineTo(it.x * 1000f, it.y * 1000f) }
        }
    }
    private val stars = Random(760 + game.stage).run {
        List(65) { OrbitPoint(nextFloat() * 966f + 17f, nextFloat() * 966f + 17f) }
    }
    private val clip = Path().apply { addRoundRect(RectF(7f,7f,993f,993f),28f,28f,Path.Direction.CW) }
    private var aim = game.map.cannon + OrbitPoint(0f,-1f)
    private var aiming = false

    init {
        contentDescription = "Papan Marble Orbit. Sentuh atau bidik lalu lepas untuk menembak."
    }

    fun swap() {
        if (acceptsInput) game.swap()
    }

    override fun advance(dt: Float) {
        val before = game.ballsLeft
        var remaining = dt
        while (remaining > 0f) {
            val step = minOf(remaining, .0125f)
            for (pop in game.advance(step)) burst(pop.point.x * 1000f, pop.point.y * 1000f, colors[pop.color], 6)
            remaining -= step
        }
        if (before != game.ballsLeft || result != ArcadeResult.PLAYING) onProgress?.invoke()
        if (result == ArcadeResult.WON) {
            for ((index, color) in colors.withIndex()) burst(300f + index * 130f, 490f, color, 17)
        }
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 0f, 0f, 1000f, 1000f, 34f, Color.BLACK)
        canvas.save()
        canvas.clipPath(clip)
        rect(canvas, 7f, 7f, 993f, 993f, 28f, base)
        for ((index, star) in stars.withIndex()) {
            paint.color = if (index % 4 == 0) 0xFF92A7C9.toInt() else 0xFF50627D.toInt()
            canvas.drawCircle(star.x, star.y, if (index % 4 == 0) 3.6f else 2.1f, paint)
        }

        for ((index, path) in tracks.withIndex()) {
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 69f
            paint.color = 0xFF111720.toInt()
            canvas.drawPath(path, paint)
            paint.strokeWidth = 55f
            paint.color = if (index == 0) 0xFF496682.toInt() else 0xFF5E5686.toInt()
            canvas.drawPath(path, paint)
            paint.strokeWidth = 34f
            paint.color = 0xFF2B364C.toInt()
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
        }
        for (lane in game.lanes) {
            val entry = lane.track.samples.first()
            val exit = lane.track.samples.last()
            drawPort(canvas, entry, true)
            for (index in lane.balls.lastIndex downTo 0) {
                val ball = lane.balls[index]
                if (result == ArcadeResult.LOST) {
                    drawDrainingBall(canvas, lane, ball, index)
                } else if (ball.distance + ball.slide >= 0f || ball.entryTime < 1f) {
                    val point = ball.position(lane.track)
                    drawBall(canvas, point.x * 1000f, point.y * 1000f, 28f, ball.color)
                }
            }
            drawPort(canvas, exit, false)
        }

        val cannon = game.map.cannon
        val x = cannon.x * 1000f
        val y = cannon.y * 1000f
        if (aiming && result == ArcadeResult.PLAYING) {
            val direction = aim - cannon
            val norm = direction.magnitude().coerceAtLeast(.001f)
            paint.color = 0xBBD8F3FF.toInt()
            for (i in 3..17) {
                val part = i * .036f
                canvas.drawCircle(x + direction.x / norm * part * 1000f, y + direction.y / norm * part * 1000f, 4f, paint)
            }
        }
        if (result == ArcadeResult.PLAYING) {
            game.shot?.let { drawBall(canvas, it.position.x * 1000f, it.position.y * 1000f, 24f, it.color) }
        }
        drawCannon(canvas, x, y, aim - cannon)
        canvas.restore()
    }

    private fun drawDrainingBall(canvas: Canvas, lane: OrbitLane, ball: OrbitBall, index: Int) {
        val start = ball.distance + ball.slide
        val drained = drainBall(start, lane.track.length, index, endTime)
        if (drained.distance < 0f || drained.scale < .09f) return
        var point = lane.track.at(drained.distance)
        if (ball.entryTime < 1f) {
            val offset = ball.position(lane.track) - lane.track.at(start)
            point += offset * (1f - endTime / .15f).coerceIn(0f, 1f)
        }
        drawBall(canvas, point.x * 1000f, point.y * 1000f, 28f * drained.scale, ball.color)
    }

    private fun drawPort(canvas: Canvas, point: OrbitPoint, entrance: Boolean) {
        val x = point.x * 1000f
        val y = point.y * 1000f
        paint.color = 0xFF111720.toInt()
        canvas.drawCircle(x, y, if (entrance) 41f else 44f, paint)
        paint.color = if (entrance) 0xFF79E4CC.toInt() else 0xFFFF824F.toInt()
        paint.strokeWidth = 6f
        paint.style = Paint.Style.STROKE
        canvas.drawCircle(x, y, if (entrance) 34f else 36f, paint)
        paint.style = Paint.Style.FILL
        if (!entrance) {
            if (result == ArcadeResult.LOST && endTime < resultDelay) {
                val phase = (endTime * 3.6f) % 1f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 7f
                paint.color = 0xFFFFAE77.toInt()
                paint.alpha = ((1f - phase) * 180).toInt()
                canvas.drawCircle(x, y, 37f + phase * 20f, paint)
                paint.style = Paint.Style.FILL
            }
            val radius = 13f + sin(elapsed * 7f) * 4f
            rect(canvas, x-radius, y-radius, x+radius, y+radius, 5f, 0xFFFF9972.toInt())
        }
    }

    private fun drawBall(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        paint.color = 0xFF0E1621.toInt()
        canvas.drawCircle(x, y + 3f, radius + 4f, paint)
        paint.color = colors[color]
        canvas.drawCircle(x, y, radius, paint)
        paint.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(x-radius*.36f, y-radius*.37f, radius*.24f, paint)
        paint.color = 0x5531364A
        when (color) {
            0 -> canvas.drawCircle(x+radius*.25f,y+radius*.23f,radius*.18f,paint)
            1 -> canvas.drawRect(x,y,x+radius*.45f,y+radius*.42f,paint)
            2 -> {
                canvas.drawCircle(x+radius*.18f,y+radius*.16f,radius*.11f,paint)
                canvas.drawCircle(x+radius*.48f,y+radius*.32f,radius*.11f,paint)
            }
            else -> canvas.drawOval(x-radius*.08f,y+radius*.10f,x+radius*.50f,y+radius*.25f,paint)
        }
    }

    private fun drawCannon(canvas: Canvas, x: Float, y: Float, heading: OrbitPoint) {
        paint.color = 0xFF101622.toInt()
        canvas.drawCircle(x, y+8f, 60f, paint)
        paint.color = 0xFF83AFC9.toInt()
        canvas.drawCircle(x, y, 54f, paint)
        paint.color = 0xFF24334B.toInt()
        canvas.drawCircle(x, y, 45f, paint)
        canvas.save()
        canvas.rotate(Math.toDegrees(atan2(heading.y,heading.x).toDouble()).toFloat(), x, y)
        rect(canvas, x+16f,y-22f,x+74f,y+22f,12f,0xFF101622.toInt())
        rect(canvas, x+20f,y-17f,x+69f,y+17f,9f,0xFFF3F4F2.toInt())
        rect(canvas, x+51f,y-12f,x+61f,y+12f,4f,0xFF6BA4C5.toInt())
        canvas.restore()
        if (game.shot == null && result == ArcadeResult.PLAYING) drawBall(canvas, x, y, 26f, game.ammo)
        if (result == ArcadeResult.PLAYING) drawBall(canvas, x-52f, y+54f, 12f, game.nextAmmo)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val point = OrbitPoint((event.x-arena.left)/arena.width(), (event.y-arena.top)/arena.height())
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!acceptsInput || !arena.contains(event.x,event.y)) return false
                aim = point
                aiming = true
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> aim = point
            MotionEvent.ACTION_UP -> {
                performClick()
                aiming = false
                if (acceptsInput && !game.fire(point) && (point-game.map.cannon).magnitude() < .04f) swap()
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                aiming = false
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
