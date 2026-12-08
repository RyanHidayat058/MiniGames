package com.ryan.minigames.game.dinorunner

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

internal data class RunnerObstacle(var x: Float, val width: Float, val top: Float, val bottom: Float,
                                   val flying: Boolean, var passed: Boolean = false)

internal class DinoGame(private val hard: Boolean, private val random: Random = Random.Default,
                        saved: JSONObject? = null) {
    companion object {
        const val GROUND = .78f
        const val DINO_X = .235f
        const val STANDING_HEIGHT = .134f
        const val DUCK_HEIGHT = .061f
    }
    var feet = saved?.getDouble("feet")?.toFloat() ?: GROUND
        private set
    var velocity = saved?.getDouble("velocity")?.toFloat() ?: 0f
        private set
    var distance = saved?.getDouble("distance")?.toFloat() ?: 0f
        private set
    var passed = saved?.getInt("passed") ?: 0
        private set
    var lost = false
        private set
    private var held = false
    private var duckRemaining = saved?.optDouble("duck", 0.0)?.toFloat() ?: 0f
    val airborne get() = feet < GROUND
    val ducking get() = !airborne && (held || duckRemaining > 0f)
    val score get() = (distance * 100).toInt()
    // Starts at a comfortable pace and accelerates smoothly and gradually as distance grows
    val speed get() = (if (hard) .48f else .43f) + (distance * .0055f).coerceAtMost(.48f)

    private val obstacles = mutableListOf<RunnerObstacle>()
    val course: List<RunnerObstacle> get() = obstacles

    init {
        require(feet in .25f..GROUND && abs(velocity) <= 2f && distance in 0f..1_000_000f && passed >= 0 &&
            duckRemaining in 0f.. .33f)
        val stored = saved?.getJSONArray("obstacles")
        if (stored == null) {
            obstacles.add(RunnerObstacle(1.04f,.072f,GROUND-.105f,GROUND,false))
        } else {
            require(stored.length() in 1..8)
            for (i in 0 until stored.length()) {
                val row = stored.getJSONArray(i)
                val x = row.getDouble(0).toFloat()
                val width = row.getDouble(1).toFloat()
                val top = row.getDouble(2).toFloat()
                val bottom = row.getDouble(3).toFloat()
                require(x in -.3f..1.8f && width in .04f.. .17f && top in .50f.. .73f && bottom in top..GROUND)
                obstacles.add(RunnerObstacle(x,width,top,bottom,row.getBoolean(4),row.getBoolean(5)))
            }
        }
    }

    fun jump() {
        if (!lost && !airborne) {
            feet -= .001f
            velocity = -1.43f
            duckRemaining = 0f
        }
    }

    fun duck(pressed: Boolean) {
        held = pressed && !lost
        if (held) duckRemaining = .33f
    }

    fun advance(dt: Float) {
        if (lost || dt <= 0f) return
        if (airborne) {
            velocity += 3.18f * dt
            feet += velocity * dt
            if (feet >= GROUND) {
                feet = GROUND
                velocity = 0f
            }
        }
        duckRemaining = (duckRemaining - dt).coerceAtLeast(0f)
        val movement = speed * dt
        distance += movement
        val height = if (ducking) DUCK_HEIGHT else STANDING_HEIGHT
        val halfWidth = if (ducking) .047f else .036f
        for (obstacle in obstacles) {
            obstacle.x -= movement
            if (obstacle.x < DINO_X + halfWidth && obstacle.x + obstacle.width > DINO_X - halfWidth &&
                feet - height < obstacle.bottom && feet - .005f > obstacle.top
            ) {
                lost = true
                return
            }
            if (!obstacle.passed && obstacle.x + obstacle.width < DINO_X - halfWidth) {
                obstacle.passed = true
                passed++
            }
        }
        val last = obstacles.last()
        if (last.x < .35f) {
            val nextX = maxOf(1.02f,last.x + speed * (1.12f + random.nextFloat() * .32f))
            val flying = passed > 0 && random.nextInt(5) < if (hard) 3 else 2
            obstacles.add(if (flying) RunnerObstacle(nextX,.107f,GROUND-.232f,GROUND-.096f,true)
                else RunnerObstacle(nextX,.061f + random.nextFloat() * .047f,
                    GROUND-.090f-random.nextFloat() * .073f,GROUND,false))
        }
        obstacles.removeAll { it.x < -.18f }
    }

    fun snapshot(): JSONObject = JSONObject().put("feet",feet.toDouble()).put("velocity",velocity.toDouble())
        .put("distance",distance.toDouble()).put("passed",passed)
        .put("duck",if (held) .33f.toDouble() else duckRemaining.toDouble()).put("obstacles",JSONArray().apply {
            for (o in obstacles) put(JSONArray().put(o.x.toDouble()).put(o.width.toDouble()).put(o.top.toDouble())
                .put(o.bottom.toDouble()).put(o.flying).put(o.passed))
        })
}
