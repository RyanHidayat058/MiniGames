package com.ryan.minigames.game.dinorunner

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ActionBoard
import kotlin.math.sin

internal class DinoBoard(context: Context, private val game: DinoGame) : ActionBoard(context), HasCustomTouchSound {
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
        if (!game.airborne && !game.lost) {
            burst(DinoGame.DINO_X*1000f,DinoGame.GROUND*1000f,0xFFEABF99.toInt(),5)
            MiniGamesApplication.instance.soundManager.playDinoJump()
        }
        game.jump()
    }

    fun duck(pressed: Boolean) {
        if (!pressed || acceptsInput) {
            val wasDucking = game.ducking
            game.duck(pressed)
            if (pressed && !wasDucking && game.ducking && !game.lost) {
                MiniGamesApplication.instance.soundManager.playDinoDuck()
            }
        }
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

    override fun onImpact() {
        MiniGamesApplication.instance.soundManager.playDinoCrash()
        burst(DinoGame.DINO_X*1000f,game.feet*1000f-45f,0xFFFFC097.toInt(),22)
    }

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
                drawPterodactyl(canvas, x, y, w, bottom)
            } else {
                drawCactus(canvas, x, y, w, bottom)
            }
        }
        drawDino(canvas)
    }

    private fun drawPterodactyl(canvas: Canvas, x: Float, y: Float, w: Float, bottom: Float) {
        val midY = (y + bottom) * 0.52f
        val flap = sin(elapsed * 16f)
        val wingTipY = midY - 46f * flap

        // Far Wing (behind body)
        rock.rewind()
        rock.moveTo(x + w * 0.36f, midY - 4f)
        rock.lineTo(x + w * 0.62f, wingTipY - 12f * flap)
        rock.lineTo(x + w * 0.78f, midY + 2f)
        rock.close()
        paint.style = Paint.Style.FILL
        paint.color = 0xFF0F766E.toInt()
        canvas.drawPath(rock, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = hazardOutline
        canvas.drawPath(rock, paint)

        // Sleek Pterodactyl Body, Pointed Beak (facing left), Head Crest & Tail
        rock.rewind()
        rock.moveTo(x - 16f, midY + 2f)                // sharp beak tip
        rock.lineTo(x + w * 0.22f, midY - 14f)         // upper beak / forehead
        rock.lineTo(x + w * 0.44f, midY - 28f)         // swept-back head crest
        rock.lineTo(x + w * 0.36f, midY - 8f)          // neck
        rock.lineTo(x + w * 0.78f, midY - 8f)          // back
        rock.lineTo(x + w + 12f, midY + 4f)            // tail point
        rock.lineTo(x + w * 0.70f, midY + 14f)         // belly
        rock.lineTo(x + w * 0.24f, midY + 12f)         // jaw base
        rock.close()

        paint.style = Paint.Style.FILL
        paint.color = 0xFF5EEAD4.toInt()
        canvas.drawPath(rock, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 7f
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = hazardOutline
        canvas.drawPath(rock, paint)

        // Near Wing (flapping foreground triangular bat-wing)
        rock.rewind()
        rock.moveTo(x + w * 0.34f, midY)
        rock.lineTo(x + w * 0.52f, wingTipY)
        rock.lineTo(x + w * 0.84f, midY + 2f)
        rock.quadTo(x + w * 0.56f, midY + 8f - 10f * flap, x + w * 0.34f, midY)
        rock.close()
        paint.style = Paint.Style.FILL
        paint.color = 0xFF2DD4BF.toInt()
        canvas.drawPath(rock, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6.5f
        paint.color = hazardOutline
        canvas.drawPath(rock, paint)

        // Eye
        paint.style = Paint.Style.FILL
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(x + w * 0.22f, midY - 4f, 6.5f, paint)
        paint.color = hazardOutline
        canvas.drawCircle(x + w * 0.20f, midY - 4f, 3.2f, paint)
    }

    private fun drawCactus(canvas: Canvas, x: Float, y: Float, w: Float, bottom: Float) {
        val cx = x + w * 0.5f
        val trunkW = (w * 0.36f).coerceIn(22f, 34f)
        val halfT = trunkW * 0.5f
        val armW = trunkW * 0.58f
        val h = bottom - y

        // Outline pass (dark green-slate)
        paint.style = Paint.Style.FILL
        rect(canvas, cx - halfT - 4f, y - 4f, cx + halfT + 4f, bottom, halfT + 4f, hazardOutline)
        // Left cactus arm outline
        val leftArmY = y + h * 0.38f
        rect(canvas, x - 3f, leftArmY - 4f, cx - halfT + 4f, leftArmY + armW + 4f, 10f, hazardOutline)
        rect(canvas, x - 3f, leftArmY - h * 0.24f - 4f, x + armW + 4f, leftArmY + armW + 4f, armW * 0.55f, hazardOutline)
        // Right cactus arm outline
        val rightArmY = y + h * 0.26f
        rect(canvas, cx + halfT - 4f, rightArmY - 4f, x + w + 3f, rightArmY + armW + 4f, 10f, hazardOutline)
        rect(canvas, x + w - armW - 4f, rightArmY - h * 0.20f - 4f, x + w + 3f, rightArmY + armW + 4f, armW * 0.55f, hazardOutline)

        // Fill pass (vibrant desert cactus green)
        val cactusGreen = 0xFF22C55E.toInt()
        val cactusHighlight = 0xFF86EFAC.toInt()
        rect(canvas, cx - halfT, y, cx + halfT, bottom, halfT, cactusGreen)
        rect(canvas, x + 1f, leftArmY, cx - halfT + 2f, leftArmY + armW, 8f, cactusGreen)
        rect(canvas, x + 1f, leftArmY - h * 0.24f, x + armW, leftArmY + armW, armW * 0.5f, cactusGreen)
        rect(canvas, cx + halfT - 2f, rightArmY, x + w - 1f, rightArmY + armW, 8f, cactusGreen)
        rect(canvas, x + w - armW, rightArmY - h * 0.20f, x + w - 1f, rightArmY + armW, armW * 0.5f, cactusGreen)

        // Vertical sunlit rib highlight on trunk
        rect(canvas, cx - halfT * 0.45f, y + 12f, cx - halfT * 0.12f, bottom - 10f, 4f, cactusHighlight)
    }

    private fun drawDino(canvas: Canvas) {
        val x = DinoGame.DINO_X * 1000f
        val y = game.feet * 1000f
        val crouch = game.ducking
        val phase = sin(game.distance * 72f)
        val stride = if (game.airborne || lost) 0f else phase * 18f
        val dinoFill = 0xFF34D399.toInt()
        val dinoBelly = 0xFFA7F3D0.toInt()
        val dinoDark = 0xFF065F46.toInt()
        val outline = 0xFF0F2922.toInt()

        canvas.save()
        canvas.translate(x, y)
        if (lost) canvas.rotate((endTime * 110f).coerceAtMost(24f), 0f, -45f)

        // Animated muscular T-Rex legs (back leg darker, front leg main color)
        paint.style = Paint.Style.FILL
        // Back leg
        rect(canvas, -16f - stride * 0.7f, -40f, -2f - stride * 0.7f, -4f, 6f, dinoDark)
        rect(canvas, -16f - stride * 0.7f, -12f, 6f - stride * 0.7f, -2f, 5f, dinoDark)
        // Front leg
        rect(canvas, 4f + stride * 0.7f, -42f, 20f + stride * 0.7f, -4f, 6f, outline)
        rect(canvas, 6f + stride * 0.7f, -40f, 18f + stride * 0.7f, -5f, 5f, dinoFill)
        rect(canvas, 6f + stride * 0.7f, -13f, 28f + stride * 0.7f, -3f, 5f, outline)
        rect(canvas, 8f + stride * 0.7f, -11f, 26f + stride * 0.7f, -5f, 4f, dinoFill)

        runner.rewind()
        if (!crouch) {
            // Classic T-Rex Standing / Running Silhouette
            runner.moveTo(-76f, -74f)       // Tail tip (high & pointed)
            runner.lineTo(-34f, -64f)       // Upper tail
            runner.lineTo(-14f, -86f)       // Lower back
            runner.lineTo(-4f, -128f)       // Back of head
            runner.lineTo(4f, -138f)        // Crown of head
            runner.lineTo(52f, -138f)       // Top of snout
            runner.lineTo(58f, -130f)       // Nose tip
            runner.lineTo(58f, -106f)       // Upper jaw front
            runner.lineTo(30f, -106f)       // Mouth notch inside
            runner.lineTo(52f, -98f)        // Lower jaw front
            runner.lineTo(46f, -90f)        // Chin
            runner.lineTo(24f, -90f)        // Throat
            runner.lineTo(26f, -60f)        // Chest
            runner.lineTo(18f, -34f)        // Belly front
            runner.lineTo(-24f, -32f)       // Hip / belly back
            runner.lineTo(-50f, -48f)       // Under-tail
            runner.close()
        } else {
            // Classic T-Rex Ducking (stretched horizontally low)
            runner.moveTo(-84f, -56f)       // Tail tip
            runner.lineTo(-26f, -58f)       // Flat back
            runner.lineTo(22f, -62f)        // Neck/head top
            runner.lineTo(66f, -62f)        // Snout top
            runner.lineTo(72f, -54f)        // Nose
            runner.lineTo(72f, -36f)        // Upper jaw
            runner.lineTo(44f, -36f)        // Mouth notch
            runner.lineTo(64f, -29f)        // Lower jaw
            runner.lineTo(58f, -23f)        // Chin
            runner.lineTo(16f, -25f)        // Chest
            runner.lineTo(-32f, -26f)       // Belly
            runner.lineTo(-58f, -38f)       // Under-tail
            runner.close()
        }

        // Draw T-Rex body fill + crisp outline
        paint.style = Paint.Style.FILL
        paint.color = dinoFill
        canvas.drawPath(runner, paint)

        // Belly highlight strip
        if (!crouch) {
            rect(canvas, 6f, -84f, 22f, -40f, 8f, dinoBelly)
        } else {
            rect(canvas, -18f, -34f, 22f, -26f, 4f, dinoBelly)
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 7f
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = outline
        canvas.drawPath(runner, paint)

        // Tiny T-Rex Arm!
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 8f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = outline
        if (!crouch) {
            canvas.drawLine(24f, -72f, 40f, -68f, paint)
            canvas.drawLine(40f, -68f, 38f, -59f, paint)
            paint.strokeWidth = 4f
            paint.color = dinoFill
            canvas.drawLine(24f, -72f, 40f, -68f, paint)
        } else {
            canvas.drawLine(22f, -32f, 34f, -24f, paint)
        }

        // Back Dorsal Spikes
        paint.style = Paint.Style.FILL
        paint.color = dinoDark
        if (!crouch) {
            canvas.drawCircle(-14f, -94f, 6f, paint)
            canvas.drawCircle(-22f, -78f, 6f, paint)
            canvas.drawCircle(-36f, -68f, 5.5f, paint)
        }

        // T-Rex Eye (wide shocked eye when crashed)
        val eyeX = if (!crouch) 22f else 42f
        val eyeY = if (!crouch) -124f else -51f
        paint.style = Paint.Style.FILL
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(eyeX, eyeY, if (lost) 10f else 8f, paint)
        paint.color = outline
        if (lost) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3.5f
            canvas.drawLine(eyeX - 5f, eyeY - 5f, eyeX + 5f, eyeY + 5f, paint)
            canvas.drawLine(eyeX + 5f, eyeY - 5f, eyeX - 5f, eyeY + 5f, paint)
        } else {
            canvas.drawCircle(eyeX + 2.5f, eyeY, 4f, paint)
        }

        canvas.restore()
    }
}
