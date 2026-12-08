package com.ryan.minigames.game.fruitslicer

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

internal data class AirFruit(var x: Float, var y: Float, var dx: Float, var dy: Float, val kind: Int,
                             var angle: Float, val spin: Float) {
    val bomb get() = kind == 4
}

internal class FruitSlicerGame(private val hard: Boolean, private val random: Random = Random.Default,
                               saved: JSONObject? = null) {
    companion object {
        const val RADIUS = .047f
        const val MAX_LIVES = 3
        private const val MAX_MULTIPLIER = 5
        private const val POINTS_PER_FRUIT = 10
    }

    private val air = mutableListOf<AirFruit>()
    val targets: List<AirFruit> get() = air
    var sliced = saved?.getInt("sliced") ?: 0
        private set
    var missed = saved?.getInt("missed") ?: 0
        private set
    var score = saved?.getInt("score") ?: 0
        private set
    var bestCombo = saved?.getInt("bestCombo") ?: 0
        private set
    private var wait = saved?.getDouble("wait")?.toFloat() ?: .23f
    private var wave = saved?.getInt("wave") ?: 0
    var combo = saved?.optInt("combo") ?: 0
        private set
    var bombHits = saved?.optInt("bombHits") ?: 0
        private set
    val maxLives get() = if (hard) 1 else MAX_LIVES
    val lives get() = (maxLives - bombHits).coerceAtLeast(0)
    val multiplier get() = combo.coerceIn(1, MAX_MULTIPLIER)
    val lost get() = lives == 0

    init {
        require(sliced >= 0 && missed >= 0 && score >= 0 && bestCombo in 0..sliced &&
            combo in 0..bestCombo && bombHits in 0 until maxLives && wave >= 0 && wait in 0f..1.5f)
        saved?.getJSONArray("air")?.let {
            require(it.length() <= 20)
            for (i in 0 until it.length()) {
                val item = it.getJSONArray(i)
                val fruit = AirFruit(item.getDouble(0).toFloat(),item.getDouble(1).toFloat(),
                    item.getDouble(2).toFloat(),item.getDouble(3).toFloat(),item.getInt(4),
                    item.getDouble(5).toFloat(),item.getDouble(6).toFloat())
                require(fruit.kind in 0..4 && fruit.x in 0f..1f && fruit.y in -.6f..1.2f &&
                    fruit.dx in -.4f.. .4f && fruit.dy in -2.5f..2.5f &&
                    fruit.angle.isFinite() && fruit.spin in -300f..300f)
                air.add(fruit)
            }
        }
    }

    fun cut(ax: Float, ay: Float, bx: Float, by: Float): List<AirFruit> {
        if (lost) return emptyList()
        val vx = bx-ax
        val vy = by-ay
        val length = vx*vx+vy*vy
        if (length <= .000001f) return emptyList()

        val hit = mutableListOf<Pair<Float,AirFruit>>()
        for (fruit in air) {
            val t = (((fruit.x-ax)*vx+(fruit.y-ay)*vy)/length).coerceIn(0f,1f)
            val dx = fruit.x-(ax+vx*t)
            val dy = fruit.y-(ay+vy*t)
            if (dx*dx+dy*dy <= RADIUS*RADIUS) hit.add(t to fruit)
        }
        if (hit.isEmpty()) return emptyList()
        hit.sortBy { it.first }
        val effects = mutableListOf<AirFruit>()
        for ((_,fruit) in hit) {
            air.remove(fruit)
            effects.add(fruit)
            if (fruit.bomb) {
                bombHits++
                if (lost) break
                continue
            }
            combo++
            bestCombo = maxOf(bestCombo,combo)
            sliced++
            score += POINTS_PER_FRUIT * multiplier
        }
        return effects
    }

    fun advance(dt: Float) {
        if (lost || dt <= 0f) return
        for (i in air.lastIndex downTo 0) {
            val fruit = air[i]
            fruit.x += fruit.dx*dt
            if (fruit.x !in .07f.. .93f) {
                fruit.x = fruit.x.coerceIn(.07f,.93f)
                fruit.dx = -fruit.dx
            }
            fruit.dy += 1.86f*dt
            fruit.y += fruit.dy*dt
            fruit.angle += fruit.spin*dt
            if (fruit.y > 1.07f && fruit.dy > 0f) {
                air.removeAt(i)
                if (!fruit.bomb) {
                    missed++
                    combo = 0
                }
            }
        }
        wait -= dt
        if (wait <= 0f) {
            val count = if (wave < 1) 1 else random.nextInt(1,if (hard) 4 else 3)
            val positions = (0..3).shuffled(random)
            repeat(count) { i -> launch(positions[i],random.nextInt(4)) }
            if (wave > 1 && random.nextFloat() < if (hard) .52f else .32f) launch(positions[count],4)
            val ramp = (wave * .012f).coerceAtMost(.32f)
            wait = (if (hard) 1.01f else 1.16f) - ramp + random.nextFloat() * .25f
            wave++
        }
    }

    private fun launch(lane: Int, kind: Int) {
        val x = .15f + lane * .235f + (random.nextFloat()-.5f)*.07f
        air.add(AirFruit(x,1.045f,(random.nextFloat()-.5f)*.29f,
            -1.48f-random.nextFloat()*.38f,kind,0f,(random.nextFloat()-.5f)*210f))
    }

    fun snapshot(): JSONObject = JSONObject().put("sliced",sliced).put("missed",missed).put("score",score)
        .put("bestCombo",bestCombo).put("combo",combo).put("bombHits",bombHits)
        .put("wave",wave).put("wait",wait.toDouble()).put("air",JSONArray().apply {
            for (fruit in air) put(JSONArray().put(fruit.x.toDouble()).put(fruit.y.toDouble())
                .put(fruit.dx.toDouble()).put(fruit.dy.toDouble()).put(fruit.kind).put(fruit.angle.toDouble())
                .put(fruit.spin.toDouble()))
        })
}
