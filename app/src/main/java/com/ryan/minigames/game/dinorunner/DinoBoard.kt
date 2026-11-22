package com.ryan.minigames.game.dinorunner

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.ryan.minigames.ui.common.ActionBoard
import kotlin.math.sin

internal class DinoBoard(context: Context, private val game: DinoGame) : ActionBoard(context) {
    override val lost get() = game.lost
    private var displayedScore = game.score
    private var lastPassed = game.passed
    private val backdrop = LinearGradient(0f,0f,0f,790f,0xFF312B53.toInt(),0xFFD9818B.toInt(),Shader.TileMode.CLAMP)
    private val ridge = Path()
    private val runner = Path()
    private val rock = Path()
    private val hazardOutline = 0xFF242038.toInt()

    init { contentDescription = "Arena Dino Endless Runner. Gunakan tombol lompat dan menunduk." }

    fun jump() {
        if (!acceptsInput) return
        if (!game.airborne) burst(DinoGame.DINO_X*1000f,DinoGame.GROUND*1000f,0xFFEABF99.toInt(),5)
        game.jump()
    }

    fun duck(pressed: Boolean) {
        if (!pressed || acceptsInput) game.duck(pressed)
    }

    fun tapDuck() {
        duck(true)
        duck(false)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) game.duck(false)
    }

    override fun simulate(dt: Float) = game.advance(dt)

    override fun afterFrame() {
        if (lastPassed != game.passed || game.score - displayedScore >= 5 || lost) {
            lastPassed = game.passed
            displayedScore = game.score
            onProgress?.invoke()
        }
    }

    override fun onImpact() = burst(DinoGame.DINO_X*1000f,game.feet*1000f-45f,0xFFFFC097.toInt(),22)

    override fun drawArena(canvas: Canvas) {
        paint.shader = backdrop
        canvas.drawRoundRect(1f,1f,999f,999f,29f,29f,paint)
        paint.shader = null
        paint.color=0xFFFFBA98.toInt()
        canvas.drawCircle(785f,215f,110f,paint)
        ridge.rewind()
        ridge.moveTo(0f,788f)
        for (i in -1..8) {
            val x=i*187f - (game.distance*56f % 187f)
            ridge.lineTo(x,657f)
            ridge.lineTo(x+68f,545f + (i and 1)*43f)
            ridge.lineTo(x+141f,682f)
        }
        ridge.lineTo(1000f,788f)
        ridge.close()
        paint.color=0xFF675276.toInt()
        canvas.drawPath(ridge,paint)
        rect(canvas,0f,775f,1000f,1000f,17f,0xFF40334D.toInt())
        rect(canvas,0f,777f,1000f,791f,4f,0xFFE1AC8E.toInt())
        for (i in 0..8) {
            val x = ((i*151f-game.distance*1000f)%1359f+1359f)%1359f-100f
            rect(canvas,x,846f+(i%3)*29f,x+68f,853f+(i%3)*29f,4f,0xFF795C70.toInt())
        }
        for (o in game.course) {
            val x=o.x*1000f
            val y=o.top*1000f
            val w=o.width*1000f
            val bottom=o.bottom*1000f
            if (o.flying) {
                val flap=sin(elapsed*18f)
                drawWings(canvas,x,y,w,flap,hazardOutline,23f)
                drawWings(canvas,x,y,w,flap,0xFFCCF8FF.toInt(),10f)
                rect(canvas,x-6f,y+21f,x+w+6f,bottom-2f,28f,hazardOutline)
                rect(canvas,x+2f,y+29f,x+w-2f,bottom-10f,21f,0xFF9AE8F4.toInt())
                paint.color=hazardOutline
                canvas.drawCircle(x+w*.23f,y+51f,8f,paint)
            } else {
                rock.rewind()
                rock.moveTo(x,bottom)
                rock.lineTo(x+w*.08f,y+32f)
                rock.lineTo(x+w*.40f,y)
                rock.lineTo(x+w*.86f,y+14f)
                rock.lineTo(x+w,bottom)
                rock.close()
                paint.color=hazardOutline
                paint.style=Paint.Style.FILL_AND_STROKE
                paint.strokeJoin=Paint.Join.ROUND
                paint.strokeWidth=13f
                canvas.drawPath(rock,paint)
                paint.style=Paint.Style.FILL
                paint.color=0xFFFFD36F.toInt()
                canvas.drawPath(rock,paint)
                paint.strokeCap=Paint.Cap.ROUND
                paint.strokeWidth=7f
                paint.color=0xFFFFF3C0.toInt()
                canvas.drawLine(x+w*.20f,y+36f,x+w*.46f,y+14f,paint)
            }
        }
        drawDino(canvas)
    }

    private fun drawWings(canvas: Canvas,x: Float,y: Float,width: Float,flap: Float,color: Int,line: Float) {
        paint.color=color
        paint.strokeWidth=line
        paint.strokeCap=Paint.Cap.ROUND
        val jointX=x+width*.43f
        val jointY=y+15f*flap
        canvas.drawLine(x-8f,y+44f,jointX,jointY,paint)
        canvas.drawLine(jointX,jointY,x+width+13f,y+26f,paint)
    }

    private fun drawDino(canvas: Canvas) {
        val x=DinoGame.DINO_X*1000f
        val y=game.feet*1000f
        val crouch=game.ducking
        val phase=sin(game.distance*78f)
        val legs=if (game.airborne || lost) 0f else phase*23f
        canvas.save()
        canvas.translate(x,y)
        if (lost) canvas.rotate((endTime*150f).coerceAtMost(37f),0f,-39f)
        paint.color=0xFF273A48.toInt()
        paint.strokeWidth=14f
        paint.strokeCap=Paint.Cap.ROUND
        canvas.drawLine(-12f,-36f,-15f+legs,-6f,paint)
        canvas.drawLine(20f,-32f,20f-legs,-7f,paint)
        runner.rewind()
        runner.moveTo(-36f,-31f)
        runner.quadTo(-62f,-32f,-79f,-67f)
        runner.quadTo(-49f,-52f,-33f,-60f)
        runner.quadTo(-18f,-90f,15f,if (crouch) -45f else -84f)
        runner.quadTo(17f,if(crouch) -79f else -139f,49f,if(crouch) -70f else -128f)
        runner.quadTo(78f,if(crouch) -64f else -120f,58f,if(crouch) -42f else -94f)
        runner.lineTo(33f,-41f)
        runner.quadTo(18f,-12f,-36f,-31f)
        runner.close()
        paint.color=0xFF2D3C53.toInt()
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=8f
        canvas.drawPath(runner,paint)
        paint.style=Paint.Style.FILL
        paint.color=0xFF9FD9BA.toInt()
        canvas.drawPath(runner,paint)
        paint.color=0xFF2C3D54.toInt()
        canvas.drawCircle(49f,if (crouch) -61f else -113f,6f,paint)
        paint.color=0xFFE7F1CD.toInt()
        canvas.drawCircle(-14f,-49f,8f,paint)
        canvas.restore()
    }
}
