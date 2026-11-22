package com.ryan.minigames.game.flappydodger

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

internal data class FlightGate(var x: Float, val center: Float, val gap: Float, var passed: Boolean = false)

internal class FlappyGame(private val hard: Boolean, private val random: Random = Random.Default,
                          saved: JSONObject? = null) {
    companion object {
        const val GLIDER_X = .24f
        const val GLIDER_RADIUS = .030f
        const val GATE_WIDTH = .145f
        const val FLOOR = .91f
    }
    var y = saved?.getDouble("y")?.toFloat() ?: .43f
        private set
    var velocity = saved?.getDouble("velocity")?.toFloat() ?: -.62f
        private set
    var score = saved?.getInt("score") ?: 0
        private set
    var lost = false
        private set
    private val gates = mutableListOf<FlightGate>()
    val obstacles: List<FlightGate> get() = gates

    init {
        require(y in 0f..FLOOR && abs(velocity) <= 1.5f && score >= 0)
        val stored = saved?.getJSONArray("gates")
        if (stored != null) {
            require(stored.length() in 1..8)
            for (i in 0 until stored.length()) {
                val gate = stored.getJSONArray(i)
                val x = gate.getDouble(0).toFloat()
                val center = gate.getDouble(1).toFloat()
                val gap = gate.getDouble(2).toFloat()
                require(x in -.3f..1.7f && center in .22f.. .70f && gap in .21f.. .38f)
                gates.add(FlightGate(x,center,gap,gate.getBoolean(3)))
            }
        } else {
            gates.add(FlightGate(.94f,.45f,if (hard) .29f else .34f))
        }
    }

    fun flap() {
        if (!lost) velocity = if (hard) -.79f else -.75f
    }

    fun advance(dt: Float) {
        if (lost || dt <= 0f) return
        velocity = (velocity + 2.12f * dt).coerceAtMost(1.28f)
        y += velocity * dt
        if (y - GLIDER_RADIUS < .02f || y + GLIDER_RADIUS > FLOOR) {
            y = y.coerceIn(.02f + GLIDER_RADIUS, FLOOR - GLIDER_RADIUS)
            lost = true
            return
        }
        val speed = (if (hard) .35f else .29f) + score.coerceAtMost(36) * .004f
        for (gate in gates) {
            gate.x -= speed * dt
            if (GLIDER_X + GLIDER_RADIUS > gate.x && GLIDER_X - GLIDER_RADIUS < gate.x + GATE_WIDTH &&
                (y - GLIDER_RADIUS < gate.center - gate.gap / 2f ||
                    y + GLIDER_RADIUS > gate.center + gate.gap / 2f)
            ) {
                lost = true
                return
            }
            if (!gate.passed && gate.x + GATE_WIDTH < GLIDER_X - GLIDER_RADIUS) {
                gate.passed = true
                score++
            }
        }
        val tail = gates.last()
        if (tail.x < .43f) {
            val center = (tail.center + (random.nextFloat() - .5f) * .32f).coerceIn(.24f,.68f)
            val gap = ((if (hard) .29f else .34f) - score * .0022f).coerceAtLeast(if (hard) .22f else .25f)
            gates.add(FlightGate(tail.x + .60f,center,gap))
        }
        gates.removeAll { it.x < -.19f }
    }

    fun snapshot(): JSONObject = JSONObject().put("y",y.toDouble()).put("velocity",velocity.toDouble())
        .put("score",score).put("gates",JSONArray().apply {
            for (gate in gates) put(JSONArray().put(gate.x.toDouble()).put(gate.center.toDouble())
                .put(gate.gap.toDouble()).put(gate.passed))
        })
}
