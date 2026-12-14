package com.ryan.minigames.game.marbleorbit

import com.ryan.minigames.ui.common.ArcadeResult

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.exp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

internal data class OrbitPoint(val x: Float, val y: Float) {
    operator fun plus(other: OrbitPoint) = OrbitPoint(x + other.x, y + other.y)
    operator fun minus(other: OrbitPoint) = OrbitPoint(x - other.x, y - other.y)
    operator fun times(scale: Float) = OrbitPoint(x * scale, y * scale)
    fun dot(other: OrbitPoint) = x * other.x + y * other.y
    fun magnitude() = hypot(x, y)
}

internal class OrbitTrack(points: List<OrbitPoint>) {
    val samples = buildList {
        for (i in 0 until points.lastIndex) {
            val a = points[(i - 1).coerceAtLeast(0)]
            val b = points[i]
            val c = points[i + 1]
            val d = points[(i + 2).coerceAtMost(points.lastIndex)]
            for (part in 0 until 9) {
                val t = part / 9f
                add((b * 2f + (c - a) * t + (a * 2f - b * 5f + c * 4f - d) * (t * t) +
                    (b * 3f - a - c * 3f + d) * (t * t * t)) * 0.5f)
            }
        }
        add(points.last())
    }
    private val distances = FloatArray(samples.size).apply {
        for (i in 1 until size) this[i] = this[i - 1] + (samples[i] - samples[i - 1]).magnitude()
    }
    val length = distances.last()

    fun at(distance: Float): OrbitPoint {
        if (distance <= 0f) return samples.first()
        if (distance >= length) return samples.last()
        val found = distances.binarySearch(distance)
        if (found >= 0) return samples[found]
        val next = -found - 1
        val fraction = (distance - distances[next - 1]) / (distances[next] - distances[next - 1])
        return samples[next - 1] + (samples[next] - samples[next - 1]) * fraction
    }
}

internal data class OrbitMap(val cannon: OrbitPoint, val tracks: List<OrbitTrack>)

internal fun orbitMap(
    stage: Int,
    entrances: Int,
    seed: Long = stage.toLong(),
    isSpiralBoss: Boolean = false
): OrbitMap {
    val random = Random(seed)
    val fullTurn = (2 * PI).toFloat()
    val center = if (isSpiralBoss) {
        OrbitPoint(0.50f, 0.50f)
    } else {
        OrbitPoint(.47f + random.nextFloat() * .06f, .47f + random.nextFloat() * .06f)
    }
    val rotation = random.nextFloat() * fullTurn
    val tracks = List(entrances) { lane ->
        if (isSpiralBoss) {
            // Winding double-spiral track: coils smoothly inward from outer rim toward center jet while staying clear of jet
            val from = rotation + fullTurn * lane / entrances
            val sweep = 0.90f + (stage / 100f) * 0.20f // 0.92..1.10 full turns per lane!
            val lobes = 2 + (stage / 30)
            val phase = random.nextFloat() * fullTurn
            val pointCount = 19
            val points = List(pointCount) { index ->
                val t = index / (pointCount - 1f)
                val angle = from + sweep * fullTurn * t
                val baseRadius = 0.435f - 0.195f * t // spirals from 0.435 down to 0.240
                val wave = sin(t * fullTurn * lobes + phase) * 0.016f
                val radius = (baseRadius + wave).coerceIn(0.225f, 0.445f)
                center + OrbitPoint(cos(angle), sin(angle)) * radius
            }
            OrbitTrack(points)
        } else {
            val from = rotation + fullTurn * lane / entrances
            val sweep = if (entrances == 1) .76f + random.nextFloat() * .10f
                else .437f + random.nextFloat() * .022f
            val phase = random.nextFloat() * fullTurn
            val lobes = random.nextInt(1, 4)
            val amplitude = .016f + random.nextFloat() * .037f
            val depth = .345f + random.nextFloat() * .028f
            val points = List(13) { index ->
                val t = index / 12f
                val angle = from + sweep * fullTurn * t
                val radius = (depth + sin(t * fullTurn * lobes + phase) * amplitude +
                    (random.nextFloat() - .5f) * .016f).coerceIn(.31f, .412f)
                center + OrbitPoint(cos(angle), sin(angle)) * radius
            }
            OrbitTrack(if (random.nextBoolean()) points else points.asReversed())
        }
    }
    return OrbitMap(center, tracks)
}

internal data class OrbitBall(
    val color: Int,
    var distance: Float,
    var slide: Float = 0f,
    val entry: OrbitPoint? = null,
    var entryTime: Float = 1f
) {
    fun position(track: OrbitTrack): OrbitPoint {
        val settled = track.at(distance + slide)
        val origin = entry ?: return settled
        val remaining = 1f - entryTime
        return settled + (origin - settled) * (remaining * remaining * remaining)
    }
}
internal data class OrbitLane(val track: OrbitTrack, val balls: MutableList<OrbitBall>)
internal data class OrbitShot(val color: Int, val velocity: OrbitPoint, var position: OrbitPoint)
internal data class OrbitPop(val point: OrbitPoint, val color: Int)

internal class OrbitGame(
    val stage: Int,
    val entrances: Int,
    private val random: Random = Random.Default,
    val mapSeed: Long = random.nextLong(),
    val stageConfig: OrbitStageConfig? = null
) {
    companion object {
        const val SPACING = .063f
        const val RADIUS = .028f
        private const val CONTACT = SPACING + .009f
        const val COLORS = 4

        fun forStage(stageNumber: Int, random: Random = Random.Default): OrbitGame {
            val cfg = OrbitStages.getStage(stageNumber)
            return OrbitGame(
                stage = cfg.stageNumber,
                entrances = cfg.entrances,
                random = random,
                mapSeed = cfg.mapSeed,
                stageConfig = cfg
            )
        }
    }

    val map = orbitMap(stage, entrances, mapSeed, isSpiralBoss = stageConfig?.isSpiralBoss == true)
    val lanes = map.tracks.map { OrbitLane(it, initialChain()) }
    val ballsLeft: Int get() = lanes.sumOf { it.balls.size }
    var shot: OrbitShot? = null
        private set
    var result = ArcadeResult.PLAYING
        private set
    var popped = 0
        private set
    var score = 0
        private set
    var bestCombo = 0
        private set
    private var combo = 0
    val currentCombo: Int get() = combo
    var lastStepInserted: Boolean = false
        private set
    var ammo = chooseColor()
        private set
    var nextAmmo = chooseColor()
        private set

    fun swap() {
        if (result != ArcadeResult.PLAYING || shot != null) return
        val current = ammo
        ammo = nextAmmo
        nextAmmo = current
    }

    fun fire(aim: OrbitPoint): Boolean {
        if (result != ArcadeResult.PLAYING || shot != null) return false
        val direction = aim - map.cannon
        val size = direction.magnitude()
        if (size < .04f) return false
        shot = OrbitShot(ammo, direction * (1.65f / size), map.cannon)
        combo = 0
        return true
    }

    fun advance(dt: Float): List<OrbitPop> {
        lastStepInserted = false
        if (result != ArcadeResult.PLAYING || dt <= 0f) return emptyList()
        val pops = mutableListOf<OrbitPop>()
        val speed = stageConfig?.speed ?: (.034f + minOf(stage, 8) * .002f)
        for (lane in lanes) {
            val balls = lane.balls
            for (ball in balls) {
                ball.distance += speed * dt
                ball.slide *= exp(-18f * dt)
                if (ball.entryTime < 1f) ball.entryTime = (ball.entryTime + dt / .19f).coerceAtMost(1f)
            }
            val first = balls.firstOrNull()
            if (first != null && first.distance < 0f) {
                first.distance = minOf(0f, first.distance + dt * .6f)
            }
            for (i in 1 until balls.size) {
                val back = balls[i]
                val gap = balls[i - 1].distance - back.distance
                if (gap <= SPACING + .001f) continue
                back.distance += minOf(gap - SPACING, dt * .57f)
                if (back.distance >= 0f && gap > CONTACT &&
                    balls[i - 1].distance - back.distance <= CONTACT &&
                    balls[i - 1].color == back.color &&
                    clearMatch(lane, i, pops)
                ) break
            }
        }

        shot?.let { flying ->
            val start = flying.position
            val step = flying.velocity * dt
            val end = start + step
            var firstTime = Float.POSITIVE_INFINITY
            var hitLane: OrbitLane? = null
            var hitIndex = -1
            for (lane in lanes) for ((index, ball) in lane.balls.withIndex()) {
                if (ball.distance < 0f) continue
                val center = ball.position(lane.track)
                val closest = ((center - start).dot(step) / step.dot(step)).coerceIn(0f, 1f)
                if ((center - (start + step * closest)).magnitude() <= RADIUS * 2f && closest < firstTime) {
                    firstTime = closest
                    hitLane = lane
                    hitIndex = index
                }
            }
            val lane = hitLane
            if (lane != null) {
                insert(lane, hitIndex, flying.color, start + step * firstTime, pops)
                lastStepInserted = true
                finishShot()
            } else if (end.x !in -.05f..1.05f || end.y !in -.05f..1.05f) {
                finishShot()
            } else {
                flying.position = end
            }
        }

        result = when {
            ballsLeft == 0 -> ArcadeResult.WON
            lanes.any { (it.balls.firstOrNull()?.distance ?: -1f) >= it.track.length } -> ArcadeResult.LOST
            else -> ArcadeResult.PLAYING
        }
        if (shot == null && pops.isNotEmpty()) refreshAmmo()
        return pops
    }

    private fun insert(lane: OrbitLane, hitIndex: Int, color: Int, point: OrbitPoint, pops: MutableList<OrbitPop>) {
        val balls = lane.balls
        val origin = balls[hitIndex].distance
        val center = lane.track.at(origin)
        val tangent = lane.track.at(origin + .012f) - lane.track.at(origin - .012f)
        val ahead = (point - center).dot(tangent) > 0f
        val index = if (ahead) hitIndex else hitIndex + 1
        val gap = if (ahead) SPACING else -SPACING
        balls.add(index, OrbitBall(color, origin + gap, entry = point, entryTime = 0f))
        for (i in index - 1 downTo 0) {
            val ball = balls[i]
            val next = maxOf(ball.distance, balls[i + 1].distance + SPACING)
            ball.slide += ball.distance - next
            ball.distance = next
        }
        for (i in index + 1 until balls.size) {
            val ball = balls[i]
            val next = minOf(ball.distance, balls[i - 1].distance - SPACING)
            ball.slide += ball.distance - next
            ball.distance = next
        }
        clearMatch(lane, index, pops)
    }

    private fun clearMatch(lane: OrbitLane, index: Int, pops: MutableList<OrbitPop>): Boolean {
        val balls = lane.balls
        val color = balls[index].color
        var first = index
        var last = index
        while (first > 0 && balls[first - 1].color == color &&
            balls[first - 1].distance - balls[first].distance <= CONTACT
        ) first--
        while (last < balls.lastIndex && balls[last + 1].color == color &&
            balls[last].distance - balls[last + 1].distance <= CONTACT
        ) last++
        val count = last - first + 1
        if (count < 3) return false
        repeat(count) {
            val removed = balls.removeAt(first)
            if (removed.distance >= 0f) pops.add(OrbitPop(removed.position(lane.track), color))
        }
        combo++
        bestCombo = maxOf(bestCombo, combo)
        popped += count
        score += count * 100 * combo
        return true
    }

    private fun finishShot() {
        shot = null
        ammo = nextAmmo
        nextAmmo = chooseColor()
        refreshAmmo()
    }

    private fun refreshAmmo() {
        val colors = lanes.flatMap { it.balls }.map { it.color }.toSet()
        if (colors.isEmpty()) return
        if (ammo !in colors) ammo = chooseColor()
        if (nextAmmo !in colors) nextAmmo = chooseColor()
    }

    private fun chooseColor(): Int {
        val visible = lanes.flatMap { lane -> lane.balls.filter { it.distance >= 0f }.map { it.color } }
        val remainder = lanes.flatMap { it.balls }.map { it.color }
        return visible.randomOrNull(random) ?: remainder.randomOrNull(random) ?: 0
    }

    fun snapshot(): JSONObject = JSONObject()
        .put("seed", mapSeed)
        .put("popped", popped)
        .put("score", score)
        .put("bestCombo", bestCombo)
        .put("combo", combo)
        .put("ammo", ammo)
        .put("nextAmmo", nextAmmo)
        .put("lanes", JSONArray().apply {
            lanes.forEach { lane ->
                put(JSONArray().apply {
                    lane.balls.forEach { ball -> put(JSONArray().put(ball.color).put(ball.distance.toDouble())) }
                })
            }
        })
        .apply {
            shot?.let {
                put("shot", JSONArray().put(it.color).put(it.velocity.x.toDouble())
                    .put(it.velocity.y.toDouble()).put(it.position.x.toDouble()).put(it.position.y.toDouble()))
            }
        }

    fun restore(state: JSONObject) {
        val savedLanes = state.getJSONArray("lanes")
        require(savedLanes.length() == lanes.size)
        lanes.forEachIndexed { index, lane ->
            val saved = savedLanes.getJSONArray(index)
            require(saved.length() <= 100)
            val balls = List(saved.length()) { i ->
                val ball = saved.getJSONArray(i)
                OrbitBall(ball.getInt(0), ball.getDouble(1).toFloat()).also {
                    require(it.color in 0 until COLORS && it.distance.isFinite())
                }
            }
            require(balls.firstOrNull()?.distance?.let { it < lane.track.length } ?: true)
            require(balls.zipWithNext().all { (front, back) -> front.distance >= back.distance })
            lane.balls.clear()
            lane.balls.addAll(balls)
        }
        require(ballsLeft > 0)
        popped = state.getInt("popped")
        score = state.getInt("score")
        bestCombo = state.getInt("bestCombo")
        combo = state.getInt("combo")
        ammo = state.getInt("ammo")
        nextAmmo = state.getInt("nextAmmo")
        require(ammo in 0 until COLORS && nextAmmo in 0 until COLORS)
        shot = state.optJSONArray("shot")?.let {
            OrbitShot(it.getInt(0), OrbitPoint(it.getDouble(1).toFloat(), it.getDouble(2).toFloat()),
                OrbitPoint(it.getDouble(3).toFloat(), it.getDouble(4).toFloat())).also { projectile ->
                require(projectile.color in 0 until COLORS && projectile.velocity.magnitude() in 1.6f..1.7f &&
                    projectile.position.magnitude().isFinite())
            }
        }
    }

    private fun initialChain(): MutableList<OrbitBall> {
        val count = stageConfig?.ballsPerLane ?: (if (entrances == 2) 13 + minOf(stage, 5) else 21 + minOf(stage, 5))
        return buildList {
            var color = -1
            while (size < count) {
                color = (0 until COLORS).filter { it != color }.random(random)
                val groupSize = random.nextInt(2, 5)
                repeat(minOf(groupSize, count - size)) {
                    add(OrbitBall(color, SPACING * (4 - size)))
                }
            }
        }.toMutableList()
    }
}
