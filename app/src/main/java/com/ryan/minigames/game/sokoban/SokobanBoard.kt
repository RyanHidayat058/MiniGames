package com.ryan.minigames.game.sokoban

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard
import kotlin.math.abs
import kotlin.math.sin

internal class SokobanBoard(
    context: Context,
    private val game: SokobanGame
) : PuzzleGridBoard(context, game.size), HasCustomTouchSound {

    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = 0.93f

    private val size = game.size
    private val wall = BooleanArray(size * size).apply { game.walls.forEach { this[it] = true } }
    private val goal = BooleanArray(size * size).apply { game.goals.forEach { this[it] = true } }

    private var from = game.player
    private var beforeBoxes = game.boxes.copyOf()
    private var movedAt = -1f
    private var blockedAt = -1f
    private var heldDirection: Int? = null
    private var repeatIn = 0f

    private enum class Facing { UP, DOWN, LEFT, RIGHT }

    // 3D Stickman animation state
    private var facing = Facing.DOWN
    private var lastPushed = false
    private var stepParity = 1f

    private val limbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    init {
        contentDescription = "Papan Sokoban. Dorong peti ke target."
    }

    override fun advance(dt: Float) {
        val direction = heldDirection ?: return
        repeatIn -= dt
        if (repeatIn <= 0f) {
            repeatIn += 0.14f
            steer(direction)
        }
    }

    fun holdDirection(direction: Int?) {
        heldDirection = direction?.takeIf { acceptsInput }
        val pressed = heldDirection ?: return
        repeatIn = 0.26f
        steer(pressed)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) holdDirection(null)
    }

    fun steer(delta: Int) {
        if (!acceptsInput || (movedAt >= 0f && elapsed - movedAt < 0.092f)) return
        // Always turn Stickman to match user's 4-way movement direction
        facing = when (delta) {
            1 -> Facing.RIGHT
            -1 -> Facing.LEFT
            -size -> Facing.UP
            size -> Facing.DOWN
            else -> facing
        }

        val oldPlayer = game.player
        val oldBoxes = game.boxes.copyOf()
        val outcome = game.moveDetailed(delta)
        if (!outcome.moved) {
            blockedAt = elapsed
            invalidate()
            return
        }

        from = oldPlayer
        beforeBoxes = oldBoxes
        movedAt = elapsed
        lastPushed = outcome.pushedBox
        stepParity = -stepParity

        val sound = MiniGamesApplication.instance.soundManager
        // Play footstep AND crate push simultaneously when pushing a box!
        sound.playSbStep(game.moves)
        if (outcome.pushedBox) {
            sound.playSbPush()
        }

        if (outcome.won) {
            sound.playSbWin()
            for (position in game.goals) {
                val b = tileRect(position)
                burst(b.centerX(), b.centerY(), 0xFFFFCF81.toInt(), 10)
            }
        } else if (outcome.boxEnteredGoal && outcome.boxDestination >= 0) {
            sound.playSbGoal()
            val b = tileRect(outcome.boxDestination)
            burst(b.centerX(), b.centerY(), 0xFF8BE2A2.toInt(), 10)
        }

        onProgress?.invoke()
    }

    fun performUndo(): Boolean {
        if (!acceptsInput) return false
        holdDirection(null)
        val oldPlayer = game.player
        val oldBoxes = game.boxes.copyOf()
        if (game.undo()) {
            from = oldPlayer
            beforeBoxes = oldBoxes
            movedAt = elapsed
            lastPushed = false
            MiniGamesApplication.instance.soundManager.playSbStep(game.moves)
            onProgress?.invoke()
            return true
        }
        return false
    }

    fun restart() {
        if (!acceptsInput) return
        holdDirection(null)
        game.restart()
        from = game.player
        beforeBoxes = game.boxes.copyOf()
        movedAt = -1f
        lastPushed = false
        onProgress?.invoke()
    }

    override fun tapCell(index: Int) {
        val dx = index % size - game.player % size
        val dy = index / size - game.player / size
        if (abs(dx) + abs(dy) == 1) steer(dx + dy * size)
    }

    override fun releaseSelection(start: Int, end: Int) {
        if (start == end) {
            tapCell(end)
            return
        }
        val dx = end % size - start % size
        val dy = end / size - start % size
        steer(
            if (abs(dx) >= abs(dy)) {
                if (dx > 0) 1 else -1
            } else if (dy > 0) size else -size
        )
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 0f, 0f, 1000f, 1000f, 30f, 0xFF1E2231.toInt())
        rect(canvas, 8f, 8f, 992f, 992f, 24f, 0xFF293748.toInt())
        for (i in wall.indices) {
            val b = tileRect(i, 2f)
            val base = when {
                wall[i] -> 0xFF536675.toInt()
                (i / size + i % size) % 2 == 0 -> 0xFFE4D1B0.toInt()
                else -> 0xFFD8C2A2.toInt()
            }
            rect(canvas, b.left, b.top, b.right, b.bottom, 9f, base)
            if (wall[i]) rect(canvas, b.left + 9f, b.top + 10f, b.right - 9f, b.top + 18f, 3f, 0xFF7E909D.toInt())
            if (goal[i]) {
                paint.color = 0xFF457B66.toInt()
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 7f
                canvas.drawCircle(b.centerX(), b.centerY(), tile * 0.275f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(b.centerX(), b.centerY(), tile * 0.077f, paint)
            }
        }

        val phase = ((elapsed + endTime - movedAt) / 0.13f).coerceIn(0f, 1f)
        val t = 1f - (1f - phase) * (1f - phase)

        // Draw wooden crates
        for (index in game.boxes.indices) {
            val where = game.boxes[index]
            val old = tileRect(beforeBoxes[index])
            val now = tileRect(where)
            val x = old.centerX() + (now.centerX() - old.centerX()) * t
            val y = old.centerY() + (now.centerY() - old.centerY()) * t
            val wave = if (game.won) pulse(endTime - index * 0.073f, 0.36f) else 0f
            val half = tile * (0.39f + wave * 0.06f)
            rect(canvas, x - half, y - half + 5f, x + half, y + half + 5f, 12f, 0xFF45352E.toInt())
            val color = if (goal[where]) {
                ColorUtils.blendARGB(0xFF7DBE8F.toInt(), 0xFFD9F0B1.toInt(), wave)
            } else {
                0xFFCE8753.toInt()
            }
            rect(canvas, x - half, y - half, x + half, y + half, 12f, color)
            paint.color = 0xFF694231.toInt()
            paint.strokeWidth = 6f
            canvas.drawLine(x - half * 0.66f, y + half * 0.66f, x + half * 0.66f, y - half * 0.66f, paint)
        }

        // Draw 3D Stickman character
        val a = tileRect(from)
        val b = tileRect(game.player)
        val px = a.centerX() + (b.centerX() - a.centerX()) * t
        val py = a.centerY() + (b.centerY() - a.centerY()) * t
        draw3DStickman(canvas, px, py, phase)
    }

    private fun draw3DStickman(canvas: Canvas, cx: Float, cy: Float, movePhase: Float) {
        val walkSwing = if (movedAt >= 0f && movePhase < 1f) {
            sin(movePhase * Math.PI.toFloat()) * stepParity
        } else 0f
        val bob = abs(walkSwing) * tile * 0.045f
        val pushing = lastPushed && movedAt >= 0f && movePhase < 0.95f
        val blocked = pulse(elapsed - blockedAt, 0.21f)

        val coreDark = ColorUtils.blendARGB(0xFF1F2B3D.toInt(), 0xFFB83232.toInt(), blocked)
        val coreMid = ColorUtils.blendARGB(0xFF3A4F6B.toInt(), 0xFFE05A5A.toInt(), blocked)
        val coreHighlight = ColorUtils.blendARGB(0xFF8CA8CC.toInt(), 0xFFFFB4B4.toInt(), blocked)

        val limbW = tile * 0.095f
        val highlightW = limbW * 0.34f
        val footY = cy + tile * 0.36f
        val hipY = cy + tile * 0.09f - bob
        val headR = tile * 0.145f

        // 1. Soft elliptical ground shadow
        paint.color = 0x45000000
        canvas.drawOval(
            cx - tile * 0.24f,
            footY - tile * 0.04f,
            cx + tile * 0.24f,
            footY + tile * 0.08f,
            paint
        )

        fun draw3DLimb(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = limbW, hlDir: Float = 1f) {
            limbPaint.color = coreDark
            limbPaint.strokeWidth = w
            canvas.drawLine(x1, y1, x2, y2, limbPaint)
            limbPaint.color = coreMid
            limbPaint.strokeWidth = w * 0.72f
            canvas.drawLine(x1 - hlDir * 1.2f, y1 - 1.2f, x2 - hlDir * 1.2f, y2 - 1.2f, limbPaint)
            limbPaint.color = coreHighlight
            limbPaint.strokeWidth = highlightW
            canvas.drawLine(x1 + hlDir * 1.6f, y1 - 2.0f, x2 + hlDir * 1.6f, y2 - 2.0f, limbPaint)
        }

        when (facing) {
            Facing.LEFT, Facing.RIGHT -> {
                val dir = if (facing == Facing.RIGHT) 1f else -1f
                val lean = (if (pushing) 0.14f else 0.04f) * dir * tile
                val shoulderX = cx + lean
                val shoulderY = cy - tile * 0.13f - bob
                val headX = shoulderX + dir * tile * 0.02f
                val headY = shoulderY - tile * 0.15f

                val stride = tile * 0.16f * walkSwing
                val backFootX = cx - dir * tile * 0.07f - stride
                val frontFootX = cx + dir * tile * 0.08f + stride
                val backKneeX = (cx + backFootX) * 0.5f + dir * tile * 0.03f
                val backKneeY = (hipY + footY) * 0.5f
                draw3DLimb(cx, hipY, backKneeX, backKneeY, limbW, dir)
                draw3DLimb(backKneeX, backKneeY, backFootX, footY, limbW, dir)

                if (pushing) {
                    draw3DLimb(shoulderX, shoulderY, shoulderX + dir * tile * 0.30f, shoulderY + tile * 0.02f, limbW * 0.88f, dir)
                } else {
                    val backHandX = shoulderX - dir * tile * 0.10f + stride * 0.8f
                    val backHandY = shoulderY + tile * 0.19f
                    draw3DLimb(shoulderX, shoulderY, backHandX, backHandY, limbW * 0.86f, dir)
                }

                draw3DLimb(cx, hipY, shoulderX, shoulderY, limbW * 1.28f, dir)

                val frontKneeX = (cx + frontFootX) * 0.5f + dir * tile * 0.04f
                val frontKneeY = (hipY + footY) * 0.5f - abs(walkSwing) * tile * 0.03f
                draw3DLimb(cx, hipY, frontKneeX, frontKneeY, limbW, dir)
                draw3DLimb(frontKneeX, frontKneeY, frontFootX, footY, limbW, dir)

                if (pushing) {
                    draw3DLimb(shoulderX, shoulderY + tile * 0.02f, shoulderX + dir * tile * 0.32f, shoulderY + tile * 0.07f, limbW * 0.90f, dir)
                } else {
                    val frontHandX = shoulderX + dir * tile * 0.12f - stride * 0.8f
                    val frontHandY = shoulderY + tile * 0.18f
                    draw3DLimb(shoulderX, shoulderY, frontHandX, frontHandY, limbW * 0.88f, dir)
                }

                // Side-view 3D glossy head
                paint.color = coreDark
                canvas.drawCircle(headX, headY, headR, paint)
                paint.color = coreMid
                canvas.drawCircle(headX + dir * headR * 0.08f, headY - headR * 0.08f, headR * 0.82f, paint)
                paint.color = coreHighlight
                canvas.drawCircle(headX + dir * headR * 0.24f, headY - headR * 0.30f, headR * 0.32f, paint)
                paint.color = 0xFFF9F4EA.toInt()
                canvas.drawCircle(headX + dir * headR * 0.44f, headY - headR * 0.04f, headR * 0.22f, paint)
                paint.color = 0xFF101820.toInt()
                canvas.drawCircle(headX + dir * headR * 0.50f, headY - headR * 0.04f, headR * 0.10f, paint)
            }

            Facing.DOWN -> {
                // Front-facing 3D Stickman (looking toward player / moving down)
                val shoulderY = cy - tile * (if (pushing) 0.10f else 0.13f) - bob
                val headY = shoulderY - tile * 0.15f
                val hipSpan = tile * 0.075f
                val shoulderSpan = tile * 0.12f
                val leftFootY = footY - walkSwing * tile * 0.075f
                val rightFootY = footY + walkSwing * tile * 0.075f

                // Legs
                draw3DLimb(cx - hipSpan, hipY, cx - hipSpan * 1.15f, leftFootY)
                draw3DLimb(cx + hipSpan, hipY, cx + hipSpan * 1.15f, rightFootY)

                // Torso & shoulder bar
                draw3DLimb(cx, hipY, cx, shoulderY, limbW * 1.32f)
                draw3DLimb(cx - shoulderSpan, shoulderY, cx + shoulderSpan, shoulderY, limbW * 0.92f)

                // Front-view 3D head with 2 eyes facing forward
                paint.color = coreDark
                canvas.drawCircle(cx, headY, headR, paint)
                paint.color = coreMid
                canvas.drawCircle(cx, headY - headR * 0.08f, headR * 0.84f, paint)
                paint.color = coreHighlight
                canvas.drawCircle(cx - headR * 0.22f, headY - headR * 0.34f, headR * 0.30f, paint)
                for (side in -1..1 step 2) {
                    val ex = cx + side * headR * 0.32f
                    val ey = headY + headR * 0.02f
                    paint.color = 0xFFF9F4EA.toInt()
                    canvas.drawCircle(ex, ey, headR * 0.21f, paint)
                    paint.color = 0xFF101820.toInt()
                    canvas.drawCircle(ex, ey + headR * 0.05f, headR * 0.10f, paint)
                }

                // Arms (drawn in front when pushing downward!)
                if (pushing) {
                    draw3DLimb(cx - shoulderSpan, shoulderY, cx - tile * 0.14f, cy + tile * 0.28f, limbW * 0.90f)
                    draw3DLimb(cx + shoulderSpan, shoulderY, cx + tile * 0.14f, cy + tile * 0.28f, limbW * 0.90f)
                } else {
                    val lSwing = walkSwing * tile * 0.07f
                    draw3DLimb(cx - shoulderSpan, shoulderY, cx - tile * 0.18f, shoulderY + tile * 0.18f + lSwing, limbW * 0.86f)
                    draw3DLimb(cx + shoulderSpan, shoulderY, cx + tile * 0.18f, shoulderY + tile * 0.18f - lSwing, limbW * 0.86f)
                }
            }

            Facing.UP -> {
                // Back-facing 3D Stickman (facing away from player / moving up)
                val shoulderY = cy - tile * (if (pushing) 0.15f else 0.13f) - bob
                val headY = shoulderY - tile * 0.14f
                val hipSpan = tile * 0.075f
                val shoulderSpan = tile * 0.12f
                val leftFootY = footY + walkSwing * tile * 0.075f
                val rightFootY = footY - walkSwing * tile * 0.075f

                // Arms drawn behind torso/head when reaching upward to push crate!
                if (pushing) {
                    draw3DLimb(cx - shoulderSpan, shoulderY, cx - tile * 0.14f, shoulderY - tile * 0.26f, limbW * 0.90f)
                    draw3DLimb(cx + shoulderSpan, shoulderY, cx + tile * 0.14f, shoulderY - tile * 0.26f, limbW * 0.90f)
                } else {
                    val lSwing = walkSwing * tile * 0.07f
                    draw3DLimb(cx - shoulderSpan, shoulderY, cx - tile * 0.18f, shoulderY + tile * 0.17f - lSwing, limbW * 0.86f)
                    draw3DLimb(cx + shoulderSpan, shoulderY, cx + tile * 0.18f, shoulderY + tile * 0.17f + lSwing, limbW * 0.86f)
                }

                // Legs
                draw3DLimb(cx - hipSpan, hipY, cx - hipSpan * 1.15f, leftFootY)
                draw3DLimb(cx + hipSpan, hipY, cx + hipSpan * 1.15f, rightFootY)

                // Back torso & shoulder bar
                draw3DLimb(cx, hipY, cx, shoulderY, limbW * 1.32f)
                draw3DLimb(cx - shoulderSpan, shoulderY, cx + shoulderSpan, shoulderY, limbW * 0.92f)

                // Back-view 3D head (no eyes, smooth back-of-head shading)
                paint.color = coreDark
                canvas.drawCircle(cx, headY, headR, paint)
                paint.color = coreMid
                canvas.drawCircle(cx, headY - headR * 0.06f, headR * 0.80f, paint)
                paint.color = coreHighlight
                canvas.drawCircle(cx, headY - headR * 0.36f, headR * 0.28f, paint)
            }
        }
    }
}
