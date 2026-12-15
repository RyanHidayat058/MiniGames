package com.ryan.minigames.game.marbleorbit

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeBoard
import com.ryan.minigames.ui.common.ArcadeResult
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

internal class OrbitBoard(context: Context, val game: OrbitGame) : ArcadeBoard(context), HasCustomTouchSound {
    override val result get() = game.result
    override val boardRatio = 1f
    override val resultDelay get() = if (result == ArcadeResult.LOST) ORBIT_LOSS_REVEAL_SECONDS else 0.75f

    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }

    private val planetAccentColors = intArrayOf(
        0xFFFF6B57.toInt(), // 0: Mars (Red-Orange)
        0xFF3FA9F5.toInt(), // 1: Earth (Ocean Blue)
        0xFF42E3A4.toInt(), // 2: Neptune/Uranus (Teal-Mint)
        0xFFFFCA52.toInt()  // 3: Saturn (Gold)
    )
    private val bgTopColors = intArrayOf(0xFF0E1528.toInt(), 0xFF19122E.toInt(), 0xFF0D202C.toInt())
    private val bgBotColors = intArrayOf(0xFF1B2845.toInt(), 0xFF281C44.toInt(), 0xFF173444.toInt())
    private val bgShader = LinearGradient(
        0f, 0f, 0f, 1000f,
        bgTopColors[game.stage % 3],
        bgBotColors[game.stage % 3],
        Shader.TileMode.CLAMP
    )

    private val tracks = game.map.tracks.map { track ->
        Path().apply {
            moveTo(track.samples.first().x * 1000f, track.samples.first().y * 1000f)
            track.samples.drop(1).forEach { lineTo(it.x * 1000f, it.y * 1000f) }
        }
    }
    private val stars = Random(760 + game.stage).run {
        List(80) {
            Star(
                x = nextFloat() * 966f + 17f,
                y = nextFloat() * 966f + 17f,
                r = if (it % 5 == 0) 3.4f else 1.8f + nextFloat() * 1.1f,
                phase = nextFloat() * 6.28f
            )
        }
    }
    private data class Star(val x: Float, val y: Float, val r: Float, val phase: Float)

    private data class PlanetExplosion(
        val x: Float,
        val y: Float,
        val color: Int,
        var age: Float = 0f,
        val duration: Float = 0.42f
    )
    private val explosions = mutableListOf<PlanetExplosion>()

    private val clip = Path().apply { addRoundRect(RectF(7f, 7f, 993f, 993f), 28f, 28f, Path.Direction.CW) }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val planetBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; alpha = 255 }
    private val planetDetailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val hullPath = Path()
    private val wingPath = Path()
    private val detailPath = Path()
    private val ringRect = RectF()

    private var aim = game.map.cannon + OrbitPoint(0f, -1f)
    private var aiming = false
    private var recoilAt = -10f
    private var prevResult = ArcadeResult.PLAYING

    init {
        contentDescription = "Papan Marble Orbit. Bidik dan lepas untuk menembakkan planet dari pesawat luar angkasa."
    }

    fun swap() {
        if (acceptsInput) {
            game.swap()
            sound.playMoInsert()
            invalidate()
        }
    }

    override fun advance(dt: Float) {
        val before = game.ballsLeft
        var remaining = dt
        var anyPopped = false
        var anyInserted = false
        while (remaining > 0f) {
            val step = minOf(remaining, .0125f)
            val pops = game.advance(step)
            if (game.lastStepInserted) anyInserted = true
            if (pops.isNotEmpty()) {
                anyPopped = true
                for (pop in pops) {
                    val px = pop.point.x * 1000f
                    val py = pop.point.y * 1000f
                    explosions.add(PlanetExplosion(px, py, pop.color))
                    burst(px, py, planetAccentColors[pop.color], 11)
                    burst(px, py, 0xFFFFF4C2.toInt(), 5)
                }
            }
            remaining -= step
        }

        // Advance active planet explosions
        for (ex in explosions) ex.age += dt
        explosions.removeAll { it.age >= it.duration }

        // Play SFX cleanly (one primary sound per step)
        if (prevResult == ArcadeResult.PLAYING && result != ArcadeResult.PLAYING) {
            prevResult = result
            if (result == ArcadeResult.WON) {
                sound.playMoWin()
                for ((index, color) in planetAccentColors.withIndex()) {
                    burst(260f + index * 160f, 480f, color, 20)
                }
            } else if (result == ArcadeResult.LOST) {
                sound.playMoBlackHole()
            }
        } else if (anyPopped) {
            sound.playMoExplode(game.currentCombo.coerceAtLeast(1))
        } else if (anyInserted) {
            sound.playMoInsert()
        }

        if (before != game.ballsLeft || result != ArcadeResult.PLAYING) onProgress?.invoke()
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 0f, 0f, 1000f, 1000f, 34f, 0xFF231E1A.toInt())
        canvas.save()
        canvas.clipPath(clip)

        // 1. Deep Space Gradient + Twinkling Starfield
        fxPaint.alpha = 255
        fxPaint.shader = bgShader
        canvas.drawRoundRect(7f, 7f, 993f, 993f, 28f, 28f, fxPaint)
        fxPaint.shader = null

        val time = elapsed + endTime
        for (star in stars) {
            val twinkle = 0.55f + 0.45f * sin(time * 2.4f + star.phase)
            fxPaint.color = Color.argb((twinkle * 210).toInt().coerceIn(50, 235), 210, 228, 255)
            canvas.drawCircle(star.x, star.y, star.r, fxPaint)
        }

        // 2. Orbital Tracks
        for ((index, path) in tracks.withIndex()) {
            ringPaint.strokeWidth = 66f
            ringPaint.color = 0xAA0A0F1A.toInt()
            canvas.drawPath(path, ringPaint)
            ringPaint.strokeWidth = 50f
            ringPaint.color = if (index == 0) 0xFF314C6E.toInt() else 0xFF473E72.toInt()
            canvas.drawPath(path, ringPaint)
            ringPaint.strokeWidth = 30f
            ringPaint.color = 0xFF1A253B.toInt()
            canvas.drawPath(path, ringPaint)
        }

        // 3. White Holes (animated entry), Planets on Track, and Black Holes (animated exit)
        for (lane in game.lanes) {
            val entry = lane.track.samples.first()
            val exit = lane.track.samples.last()
            drawWhiteHole(canvas, entry.x * 1000f, entry.y * 1000f, time)
            drawBlackHole(canvas, exit.x * 1000f, exit.y * 1000f, time)

            for (index in lane.balls.lastIndex downTo 0) {
                val ball = lane.balls[index]
                if (result == ArcadeResult.LOST) {
                    drawDrainingPlanet(canvas, lane, ball, index)
                } else if (ball.distance + ball.slide >= 0f || ball.entryTime < 1f) {
                    val point = ball.position(lane.track)
                    drawPlanet(canvas, point.x * 1000f, point.y * 1000f, 28f, ball.color)
                }
            }
        }

        // 4. Planet Explosion Shockwaves & Core Flashes
        for (ex in explosions) {
            val p = (ex.age / ex.duration).coerceIn(0f, 1f)
            val baseCol = planetAccentColors[ex.color]
            // Core flash
            if (p < 0.35f) {
                val fp = 1f - p / 0.35f
                fxPaint.color = Color.argb((fp * 240).toInt(), 255, 250, 220)
                canvas.drawCircle(ex.x, ex.y, 26f * (0.6f + 0.8f * (1f - fp)), fxPaint)
            }
            // Expanding shockwave ring
            val ringR = 24f + p * 74f
            ringPaint.color = Color.argb(((1f - p) * 235).toInt(), Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
            ringPaint.strokeWidth = (12f * (1f - p)).coerceAtLeast(1.5f)
            canvas.drawCircle(ex.x, ex.y, ringR, ringPaint)
        }

        // 5. Aim Guide Line, Flying Planet Shot, and 1-Seat 3D Space Fighter Jet
        val cannon = game.map.cannon
        val cx = cannon.x * 1000f
        val cy = cannon.y * 1000f
        if (aiming && result == ArcadeResult.PLAYING) {
            val direction = aim - cannon
            val norm = direction.magnitude().coerceAtLeast(.001f)
            for (i in 3..16) {
                val part = i * .036f
                val alpha = (215 - i * 10).coerceAtLeast(50)
                fxPaint.color = Color.argb(alpha, 165, 236, 255)
                canvas.drawCircle(cx + direction.x / norm * part * 1000f, cy + direction.y / norm * part * 1000f, 4.2f, fxPaint)
            }
        }
        if (result == ArcadeResult.PLAYING) {
            game.shot?.let { drawPlanet(canvas, it.position.x * 1000f, it.position.y * 1000f, 25f, it.color) }
        }
        drawSpaceJet(canvas, cx, cy, aim - cannon, time)
        canvas.restore()
    }

    private fun drawDrainingPlanet(canvas: Canvas, lane: OrbitLane, ball: OrbitBall, index: Int) {
        val start = ball.distance + ball.slide
        val drained = drainBall(start, lane.track.length, index, endTime)
        if (drained.distance < 0f || drained.scale < .09f) return
        var point = lane.track.at(drained.distance)
        if (ball.entryTime < 1f) {
            val offset = ball.position(lane.track) - lane.track.at(start)
            point += offset * (1f - endTime / .15f).coerceIn(0f, 1f)
        }
        drawPlanet(canvas, point.x * 1000f, point.y * 1000f, 28f * drained.scale, ball.color)
    }

    private fun drawWhiteHole(canvas: Canvas, x: Float, y: Float, time: Float) {
        // Outer luminous cyan-white glow
        fxPaint.alpha = 255
        fxPaint.shader = RadialGradient(
            x, y, 66f,
            intArrayOf(0xFFF9F4EA.toInt(), 0xCC9AF6FF.toInt(), 0x4444C8FF.toInt(), 0x00000000),
            floatArrayOf(0f, 0.35f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, 66f, fxPaint)
        fxPaint.shader = null

        // Expanding outward energy ripples (2 staggered waves)
        for (k in 0..1) {
            val phase = (time * 0.95f + k * 0.5f) % 1f
            val r = 20f + phase * 44f
            ringPaint.color = Color.argb(((1f - phase) * 210).toInt(), 210, 252, 255)
            ringPaint.strokeWidth = 4.5f * (1f - phase * 0.6f)
            canvas.drawCircle(x, y, r, ringPaint)
        }

        // Rotating bright rays
        canvas.save()
        canvas.rotate(time * 55f, x, y)
        ringPaint.color = 0xAAFFFFFF.toInt()
        ringPaint.strokeWidth = 3.2f
        for (i in 0 until 6) {
            val ang = i * (PI / 3.0).toFloat()
            canvas.drawLine(
                x + cos(ang) * 16f, y + sin(ang) * 16f,
                x + cos(ang) * 38f, y + sin(ang) * 38f,
                ringPaint
            )
        }
        canvas.restore()

        // Pure white glowing center
        val coreR = 17f + sin(time * 5.2f) * 2.5f
        fxPaint.color = 0xFFF9F4EA.toInt()
        canvas.drawCircle(x, y, coreR, fxPaint)
    }

    private fun drawBlackHole(canvas: Canvas, x: Float, y: Float, time: Float) {
        val dangerBoost = if (result == ArcadeResult.LOST) 1.25f else 1f

        // Outer cosmic purple-orange accretion halo
        fxPaint.alpha = 255
        fxPaint.shader = RadialGradient(
            x, y, 68f * dangerBoost,
            intArrayOf(0xFF231E1A.toInt(), 0xEE5E24A8.toInt(), 0xAAFF7B2E.toInt(), 0x00000000),
            floatArrayOf(0.32f, 0.52f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, 68f * dangerBoost, fxPaint)
        fxPaint.shader = null

        // Continuously rotating swirling accretion disk arcs
        canvas.save()
        canvas.rotate(-time * 135f, x, y)
        val rOuter = 44f * dangerBoost
        ringRect.set(x - rOuter, y - rOuter, x + rOuter, y + rOuter)
        ringPaint.strokeWidth = 7.5f
        ringPaint.color = 0xEEFF9A3C.toInt()
        canvas.drawArc(ringRect, 0f, 105f, false, ringPaint)
        canvas.drawArc(ringRect, 180f, 105f, false, ringPaint)

        val rInner = 34f * dangerBoost
        ringRect.set(x - rInner, y - rInner, x + rInner, y + rInner)
        ringPaint.strokeWidth = 5.5f
        ringPaint.color = 0xDD9E5BFF.toInt()
        canvas.drawArc(ringRect, 75f, 110f, false, ringPaint)
        canvas.drawArc(ringRect, 255f, 110f, false, ringPaint)
        canvas.restore()

        // Inward-falling gravity particles spiraling into event horizon
        for (i in 0 until 6) {
            val phase = (time * 1.15f + i / 6f) % 1f
            val dist = (1f - phase) * 58f + 16f
            val ang = i * 1.05f - phase * 3.4f - time * 1.4f
            fxPaint.color = Color.argb((phase * 220).toInt().coerceIn(40, 220), 255, 195, 120)
            canvas.drawCircle(x + cos(ang) * dist, y + sin(ang) * dist, 3.2f * (1f - phase * 0.5f), fxPaint)
        }

        // Event horizon core (pitch black) + thin photon ring
        fxPaint.color = 0xFF04050B.toInt()
        canvas.drawCircle(x, y, 25f * dangerBoost, fxPaint)
        ringPaint.color = 0xEEFFD28A.toInt()
        ringPaint.strokeWidth = 3f
        canvas.drawCircle(x, y, 26.5f * dangerBoost, ringPaint)
    }

    private fun drawPlanet(canvas: Canvas, x: Float, y: Float, r: Float, colorIndex: Int) {
        if (r < 2f) return

        // Soft drop shadow on track
        planetDetailPaint.color = 0x66040812
        canvas.drawCircle(x + 2.5f, y + 4.5f, r * 1.05f, planetDetailPaint)

        // Saturn back ring (behind planet body)
        if (colorIndex == 3) {
            drawSaturnRing(canvas, x, y, r, isFront = false)
        }

        // 100% SOLID opaque base sphere (alpha locked to 255)
        val baseColor = when (colorIndex) {
            0 -> 0xFFD94832.toInt() // Mars terracotta red
            1 -> 0xFF1A78D4.toInt() // Earth ocean blue
            2 -> 0xFF1EB884.toInt() // Neptune/Uranus emerald-teal
            else -> 0xFFEAA936.toInt() // Saturn golden amber
        }
        planetBasePaint.shader = null
        planetBasePaint.color = baseColor
        planetBasePaint.alpha = 255
        canvas.drawCircle(x, y, r, planetBasePaint)

        // Surface details clipped strictly inside the solid planet sphere
        canvas.save()
        hullPath.reset()
        hullPath.addCircle(x, y, r, Path.Direction.CW)
        canvas.clipPath(hullPath)

        when (colorIndex) {
            0 -> { // MARS: dark rust terrain patches, crisp craters, polar ice cap
                planetDetailPaint.color = 0xFFA82B1E.toInt()
                canvas.drawOval(x - r * 0.78f, y - r * 0.12f, x + r * 0.12f, y + r * 0.56f, planetDetailPaint)
                canvas.drawOval(x + r * 0.10f, y - r * 0.62f, x + r * 0.92f, y + r * 0.14f, planetDetailPaint)
                // Shaded craters
                planetDetailPaint.color = 0xFF7D1B13.toInt()
                canvas.drawCircle(x + r * 0.28f, y + r * 0.26f, r * 0.23f, planetDetailPaint)
                canvas.drawCircle(x - r * 0.30f, y - r * 0.26f, r * 0.17f, planetDetailPaint)
                canvas.drawCircle(x - r * 0.12f, y + r * 0.44f, r * 0.13f, planetDetailPaint)
                planetDetailPaint.color = 0xFFF28868.toInt()
                canvas.drawCircle(x + r * 0.24f, y + r * 0.22f, r * 0.14f, planetDetailPaint)
                // North polar ice cap
                planetDetailPaint.color = 0xFFFFEFE6.toInt()
                canvas.drawOval(x - r * 0.44f, y - r * 1.06f, x + r * 0.44f, y - r * 0.68f, planetDetailPaint)
            }
            1 -> { // EARTH: vivid solid green continents + bright white cloud wisps
                planetDetailPaint.color = 0xFF34C766.toInt()
                // Western continent (Americas-like landmass)
                detailPath.reset()
                detailPath.moveTo(x - r * 0.72f, y - r * 0.52f)
                detailPath.lineTo(x - r * 0.22f, y - r * 0.46f)
                detailPath.lineTo(x - r * 0.10f, y - r * 0.08f)
                detailPath.lineTo(x - r * 0.28f, y + r * 0.16f)
                detailPath.lineTo(x - r * 0.14f, y + r * 0.58f)
                detailPath.lineTo(x - r * 0.48f, y + r * 0.66f)
                detailPath.lineTo(x - r * 0.70f, y + r * 0.12f)
                detailPath.close()
                canvas.drawPath(detailPath, planetDetailPaint)

                // Eastern continent (Eurasia/Africa-like landmass)
                detailPath.reset()
                detailPath.moveTo(x + r * 0.14f, y - r * 0.62f)
                detailPath.lineTo(x + r * 0.80f, y - r * 0.36f)
                detailPath.lineTo(x + r * 0.76f, y + r * 0.20f)
                detailPath.lineTo(x + r * 0.38f, y + r * 0.56f)
                detailPath.lineTo(x + r * 0.16f, y + r * 0.18f)
                detailPath.lineTo(x + r * 0.26f, y - r * 0.14f)
                detailPath.close()
                canvas.drawPath(detailPath, planetDetailPaint)

                // Deeper green highland accents
                planetDetailPaint.color = 0xFF21964A.toInt()
                canvas.drawCircle(x - r * 0.40f, y - r * 0.20f, r * 0.16f, planetDetailPaint)
                canvas.drawCircle(x + r * 0.46f, y + r * 0.06f, r * 0.18f, planetDetailPaint)

                // Crisp white cloud wisps
                planetDetailPaint.color = 0xDDFFFFFF.toInt()
                canvas.drawRoundRect(x - r * 0.38f, y - r * 0.66f, x + r * 0.36f, y - r * 0.48f, r * 0.1f, r * 0.1f, planetDetailPaint)
                canvas.drawRoundRect(x - r * 0.16f, y + r * 0.28f, x + r * 0.58f, y + r * 0.44f, r * 0.1f, r * 0.1f, planetDetailPaint)
            }
            2 -> { // NEPTUNE / URANUS: bold emerald-mint atmospheric bands & storm eye
                planetDetailPaint.color = 0xFF5CF2BD.toInt()
                canvas.drawOval(x - r * 1.1f, y - r * 0.64f, x + r * 1.1f, y - r * 0.24f, planetDetailPaint)
                planetDetailPaint.color = 0xFF0E7C5A.toInt()
                canvas.drawOval(x - r * 1.1f, y - r * 0.02f, x + r * 1.1f, y + r * 0.34f, planetDetailPaint)
                planetDetailPaint.color = 0xFF0A563E.toInt()
                canvas.drawOval(x - r * 1.1f, y + r * 0.50f, x + r * 1.1f, y + r * 0.95f, planetDetailPaint)
                // Bright storm eye
                planetDetailPaint.color = 0xFFC7FFEA.toInt()
                canvas.drawOval(x + r * 0.04f, y - r * 0.16f, x + r * 0.52f, y + r * 0.10f, planetDetailPaint)
            }
            else -> { // SATURN: crisp multi-tone golden-ochre gas bands
                planetDetailPaint.color = 0xFFFFE594.toInt()
                canvas.drawRect(x - r, y - r * 0.62f, x + r, y - r * 0.26f, planetDetailPaint)
                planetDetailPaint.color = 0xFFC27A1A.toInt()
                canvas.drawRect(x - r, y - r * 0.06f, x + r, y + r * 0.22f, planetDetailPaint)
                planetDetailPaint.color = 0xFFFAD064.toInt()
                canvas.drawRect(x - r, y + r * 0.22f, x + r, y + r * 0.46f, planetDetailPaint)
                planetDetailPaint.color = 0xFF9C5C0E.toInt()
                canvas.drawRect(x - r, y + r * 0.52f, x + r, y + r, planetDetailPaint)
            }
        }

        // 3D Spherical lighting overlay (bright top-left highlight + deep shadow on bottom-right)
        planetBasePaint.alpha = 255
        planetBasePaint.shader = RadialGradient(
            x - r * 0.34f, y - r * 0.34f, r * 1.38f,
            intArrayOf(0x44FFFFFF, 0x00000000, 0x88040814.toInt()),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, r, planetBasePaint)
        planetBasePaint.shader = null
        canvas.restore()

        // Crisp subtle rim + top-left specular gloss
        ringPaint.color = 0x55FFFFFF
        ringPaint.strokeWidth = 1.6f
        canvas.drawCircle(x, y, r - 0.8f, ringPaint)

        planetDetailPaint.color = 0xAAFFFFFF.toInt()
        canvas.drawOval(x - r * 0.48f, y - r * 0.56f, x - r * 0.14f, y - r * 0.30f, planetDetailPaint)

        // Saturn front ring (overlapping front of planet)
        if (colorIndex == 3) {
            drawSaturnRing(canvas, x, y, r, isFront = true)
        }
    }

    private fun drawSaturnRing(canvas: Canvas, x: Float, y: Float, r: Float, isFront: Boolean) {
        canvas.save()
        canvas.rotate(-22f, x, y)
        ringRect.set(x - r * 1.64f, y - r * 0.44f, x + r * 1.64f, y + r * 0.44f)
        ringPaint.color = if (isFront) 0xFFFFE28A.toInt() else 0xFFD19638.toInt()
        ringPaint.strokeWidth = (r * 0.22f).coerceAtLeast(2.4f)
        canvas.drawArc(ringRect, if (isFront) 0f else 180f, 180f, false, ringPaint)
        canvas.restore()
    }

    private fun drawSpaceJet(canvas: Canvas, x: Float, y: Float, heading: OrbitPoint, time: Float) {
        val angleDeg = Math.toDegrees(atan2(heading.y.toDouble(), heading.x.toDouble())).toFloat()
        val recoilDt = elapsed - recoilAt
        val recoil = if (recoilDt in 0f..0.18f) -14f * sin((recoilDt / 0.18f) * PI.toFloat()) * exp(-recoilDt * 6f) else 0f

        // Subtle landing pad / orbital stabilizer ring under jet
        ringPaint.color = 0x337CE4FF
        ringPaint.strokeWidth = 3f
        canvas.drawCircle(x, y, 54f, ringPaint)

        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(angleDeg)
        canvas.translate(recoil, 0f)

        // 1. Animated Thruster Flame at rear (-x)
        val flameLen = 30f + sin(time * 36f) * 8f
        hullPath.reset()
        hullPath.moveTo(-42f, -12f)
        hullPath.lineTo(-42f - flameLen, 0f)
        hullPath.lineTo(-42f, 12f)
        hullPath.close()
        fxPaint.color = 0xDD3CC8FF.toInt()
        canvas.drawPath(hullPath, fxPaint)

        hullPath.reset()
        hullPath.moveTo(-40f, -6f)
        hullPath.lineTo(-40f - flameLen * 0.6f, 0f)
        hullPath.lineTo(-40f, 6f)
        hullPath.close()
        fxPaint.color = 0xFFF9F4EA.toInt()
        canvas.drawPath(hullPath, fxPaint)

        // 2. Soft drop shadow beneath jet
        fxPaint.color = 0x55050A14
        canvas.drawOval(-42f, -34f + 8f, 52f, 34f + 8f, fxPaint)

        // 3. Swept Delta Wings (3D shaded top/bottom halves)
        wingPath.reset()
        wingPath.moveTo(14f, -12f)
        wingPath.lineTo(-34f, -52f)
        wingPath.lineTo(-44f, -44f)
        wingPath.lineTo(-34f, -14f)
        wingPath.close()
        fxPaint.color = 0xFFD9E6F2.toInt()
        canvas.drawPath(wingPath, fxPaint)

        wingPath.reset()
        wingPath.moveTo(14f, 12f)
        wingPath.lineTo(-34f, 52f)
        wingPath.lineTo(-44f, 44f)
        wingPath.lineTo(-34f, 14f)
        wingPath.close()
        fxPaint.color = 0xFF9EB5CC.toInt()
        canvas.drawPath(wingPath, fxPaint)

        // Cyan tactical wing stripes
        ringPaint.color = 0xFF36BFFA.toInt()
        ringPaint.strokeWidth = 5f
        canvas.drawLine(-10f, -24f, -33f, -42f, ringPaint)
        canvas.drawLine(-10f, 24f, -33f, 42f, ringPaint)

        // 4. Engine Nozzle Housing
        fxPaint.color = 0xFF2F3E56.toInt()
        canvas.drawRoundRect(-46f, -15f, -30f, 15f, 5f, 5f, fxPaint)

        // 5. Sleek 3D Fuselage (top lit silver-white, bottom shaded steel-blue)
        hullPath.reset()
        hullPath.moveTo(58f, 0f)
        hullPath.lineTo(18f, -18f)
        hullPath.lineTo(-36f, -16f)
        hullPath.lineTo(-36f, 0f)
        hullPath.close()
        fxPaint.color = 0xFFF5F8FC.toInt()
        canvas.drawPath(hullPath, fxPaint)

        hullPath.reset()
        hullPath.moveTo(58f, 0f)
        hullPath.lineTo(18f, 18f)
        hullPath.lineTo(-36f, 16f)
        hullPath.lineTo(-36f, 0f)
        hullPath.close()
        fxPaint.color = 0xFFBACADE.toInt()
        canvas.drawPath(hullPath, fxPaint)

        // 6. Single-Seat Glossy Blue Glass Cockpit Canopy
        fxPaint.alpha = 255
        fxPaint.shader = LinearGradient(
            -10f, -11f, 20f, 11f,
            0xFF9CF0FF.toInt(), 0xFF14569C.toInt(), Shader.TileMode.CLAMP
        )
        canvas.drawOval(-14f, -10.5f, 24f, 10.5f, fxPaint)
        fxPaint.shader = null
        ringPaint.color = 0xFF1A2A42.toInt()
        ringPaint.strokeWidth = 2.6f
        canvas.drawOval(-14f, -10.5f, 24f, 10.5f, ringPaint)
        // Canopy highlight glint
        fxPaint.color = 0xAAFFFFFF.toInt()
        canvas.drawOval(-4f, -7.5f, 14f, -2.5f, fxPaint)

        // 7. Loaded Planet Ammo cradled at the front nose launcher
        if (game.shot == null && result == ArcadeResult.PLAYING) {
            drawPlanet(canvas, 50f, 0f, 20f, game.ammo)
        }
        canvas.restore()

        // 8. Mini Next-Ammo Planet orbiting gently near the jet
        if (result == ArcadeResult.PLAYING) {
            drawPlanet(canvas, x - 56f, y + 54f, 13f, game.nextAmmo)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val point = OrbitPoint((event.x - arena.left) / arena.width(), (event.y - arena.top) / arena.height())
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!acceptsInput || !arena.contains(event.x, event.y)) return false
                aim = point
                aiming = true
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> aim = point
            MotionEvent.ACTION_UP -> {
                performClick()
                aiming = false
                if (acceptsInput) {
                    if (game.fire(point)) {
                        recoilAt = elapsed
                        sound.playMoShoot()
                    } else if ((point - game.map.cannon).magnitude() < .055f) {
                        swap()
                    }
                }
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
