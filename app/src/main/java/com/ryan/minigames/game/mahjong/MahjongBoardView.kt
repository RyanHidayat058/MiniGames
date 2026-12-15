package com.ryan.minigames.game.mahjong

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MahjongBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }

    private var boundStage: Int = -1

    var engine: MahjongEngine? = null
        set(value) {
            val isNewStage = (field !== value) || (value != null && value.currentRound != boundStage)
            field = value
            if (isNewStage) {
                boundStage = value?.currentRound ?: -1
                wobbleTiles.clear()
                mismatchTiles.clear()
                animatingMatch = null
                sparkleParticles.clear()
                updateGeometry()
            } else if (geometry == null) {
                updateGeometry()
            }
            invalidate()
        }

    var onTileMatchedListener: (() -> Unit)? = null

    private val boardRect = RectF()
    private val tileArea = RectF()
    private val face = RectF()
    private val depthRight = Path()
    private val depthBottom = Path()
    private val clipPath = Path()
    private var geometry: MahjongBoardGeometry? = null
    private val tileOrder = compareBy<MahjongTile>({ it.layer }, { it.row }, { it.col })

    // Animations
    private val wobbleTiles = mutableMapOf<Int, Float>()
    private val mismatchTiles = mutableSetOf<Int>()

    private data class AnimatingMatch(
        val sym: MahjongSymbol,
        val rect1: RectF,
        val rect2: RectF,
        var progress: Float = 0f
    )
    private var animatingMatch: AnimatingMatch? = null

    private data class SparkleParticle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val color: Int,
        var radius: Float
    )
    private val sparkleParticles = mutableListOf<SparkleParticle>()
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val animFacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private fun triggerTileWobble(tileIds: List<Int>, travel: Float, highlightMismatch: Boolean) {
        if (highlightMismatch) mismatchTiles.addAll(tileIds)
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                val offset = sin(f * 4 * PI.toFloat()) * travel * (1f - f)
                for (id in tileIds) wobbleTiles[id] = offset
                invalidate()
            }
            doOnEnd {
                for (id in tileIds) {
                    wobbleTiles.remove(id)
                    mismatchTiles.remove(id)
                }
                invalidate()
            }
            start()
        }
    }

    private fun triggerMatchAnim(sym: MahjongSymbol, r1: RectF, r2: RectF) {
        animatingMatch = AnimatingMatch(sym, RectF(r1), RectF(r2))
        sparkleParticles.clear()

        val dp = resources.displayMetrics.density
        val colors = intArrayOf(
            Color.rgb(255, 224, 96),
            Color.rgb(92, 232, 168),
            0xFFF9F4EA.toInt(),
            sym.ink
        )
        val centers = listOf(Pair(r1.centerX(), r1.centerY()), Pair(r2.centerX(), r2.centerY()))
        for (c in centers) {
            for (i in 0 until 12) {
                val angle = (i / 12f) * 2f * PI.toFloat() + Random.nextFloat() * 0.4f
                val speed = (Random.nextFloat() * 11f + 5f) * dp
                sparkleParticles.add(
                    SparkleParticle(
                        x = c.first,
                        y = c.second,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed - 2.5f * dp,
                        color = colors[i % colors.size],
                        radius = (Random.nextFloat() * 3.5f + 2.8f) * dp
                    )
                )
            }
        }

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                animatingMatch?.progress = f
                for (p in sparkleParticles) {
                    p.x += p.vx * 0.22f
                    p.y += p.vy * 0.22f
                    p.vy += 0.45f * dp
                    p.radius *= 0.955f
                }
                invalidate()
            }
            doOnEnd {
                animatingMatch = null
                sparkleParticles.clear()
                invalidate()
            }
            start()
        }
    }

    // Table & 3D Ivory/Jade Tile Paints
    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val boardRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.rgb(18, 56, 44)
    }
    private val boardInnerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(90, 168, 224, 198)
    }

    private val dropShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(72, 8, 28, 22)
    }
    private val jadeRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(38, 134, 96)
    }
    private val jadeBottomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(24, 98, 70)
    }
    private val ivoryFacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val tileBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.rgb(174, 158, 132)
    }
    private val blockedOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(82, 24, 38, 44)
    }
    private val stateStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tileIcons = MahjongTileIcons()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateGeometry()
    }

    private fun updateGeometry() {
        val eng = engine ?: return
        if (width <= 0 || height <= 0) return
        val dp = resources.displayMetrics.density
        // Use full available portrait space cleanly so large 72..108-tile Boss boards stay crisp & inside bounds
        val outerMargin = 4f * dp
        boardRect.set(outerMargin, outerMargin, width - outerMargin, height - outerMargin)
        tileArea.set(boardRect)
        tileArea.inset(12f * dp, 12f * dp)

        clipPath.reset()
        clipPath.addRoundRect(boardRect, 20f * dp, 20f * dp, Path.Direction.CW)

        boardPaint.shader = LinearGradient(
            boardRect.left, boardRect.top, boardRect.left, boardRect.bottom,
            Color.rgb(36, 102, 80),
            Color.rgb(23, 72, 56),
            Shader.TileMode.CLAMP
        )

        // Fit ALL tiles of the stage (so geometry never jumps when tiles are removed, including the last 2!)
        geometry = MahjongBoardGeometry.fit(eng.tiles, tileArea.width(), tileArea.height(), 68f * dp)
    }

    private fun getFaceRect(tile: MahjongTile, grid: MahjongBoardGeometry, out: RectF) {
        val selected = engine?.selectedTileId == tile.id
        val x = tileArea.left + grid.left(tile) + (wobbleTiles[tile.id] ?: 0f)
        val y = tileArea.top + grid.top(tile) - if (selected) grid.lift else 0f
        out.set(x, y, x + grid.tileWidth, y + grid.tileHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return
        val grid = geometry ?: return
        val dp = resources.displayMetrics.density
        val boardRadius = 20f * dp

        // 1. Emerald Mahjong Felt Table Frame
        canvas.drawRoundRect(boardRect, boardRadius, boardRadius, boardPaint)
        boardInnerRimPaint.strokeWidth = 1.5f * dp
        val innerFrame = RectF(boardRect).apply { inset(5f * dp, 5f * dp) }
        canvas.drawRoundRect(innerFrame, 16f * dp, 16f * dp, boardInnerRimPaint)
        boardRimPaint.strokeWidth = 2.5f * dp
        canvas.drawRoundRect(boardRect, boardRadius, boardRadius, boardRimPaint)

        // Clip inside boardRect so nothing can ever bleed outside the frame
        canvas.save()
        canvas.clipPath(clipPath)

        val tileRadius = (grid.tileWidth * 0.14f).coerceAtLeast(3f * dp)
        val d = grid.depth

        // 2. Draw remaining tiles sorted bottom-to-top by layer, row, col
        val activeTiles = eng.tiles.filterNot { it.isRemoved }.sortedWith(tileOrder)
        for (tile in activeTiles) {
            getFaceRect(tile, grid, face)
            val isFree = eng.isTileFree(tile)
            val isSelected = eng.selectedTileId == tile.id
            val isMismatch = tile.id in mismatchTiles
            val sym = MahjongSymbols.getSymbol(tile.symbolId)

            // Soft shadow beneath tile
            val shOff = d * (1.25f + tile.layer * 0.18f)
            canvas.drawRoundRect(
                face.left + shOff, face.top + shOff,
                face.right + shOff, face.bottom + shOff,
                tileRadius, tileRadius, dropShadowPaint
            )

            // 3D Jade-Green right & bottom backing bevel
            val backRight = face.right + d
            val backBottom = face.bottom + d
            depthRight.reset()
            depthRight.moveTo(face.right - tileRadius * 0.35f, face.top + tileRadius * 0.35f)
            depthRight.lineTo(backRight, face.top + d)
            depthRight.lineTo(backRight, backBottom - tileRadius * 0.5f)
            depthRight.lineTo(face.right - tileRadius * 0.2f, face.bottom - tileRadius * 0.2f)
            depthRight.close()
            canvas.drawPath(depthRight, jadeRightPaint)

            depthBottom.reset()
            depthBottom.moveTo(face.left + tileRadius * 0.35f, face.bottom - tileRadius * 0.35f)
            depthBottom.lineTo(face.right - tileRadius * 0.2f, face.bottom - tileRadius * 0.2f)
            depthBottom.lineTo(backRight - tileRadius * 0.25f, backBottom)
            depthBottom.lineTo(face.left + d, backBottom)
            depthBottom.close()
            canvas.drawPath(depthBottom, jadeBottomPaint)

            // Ivory/Cream tile face with subtle warm gradient
            val topCol = if (isSelected) Color.rgb(232, 250, 255) else Color.rgb(255, 253, 245)
            val botCol = if (isSelected) Color.rgb(198, 238, 248) else Color.rgb(241, 233, 214)
            ivoryFacePaint.shader = LinearGradient(
                face.left, face.top, face.left, face.bottom,
                topCol, botCol, Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(face, tileRadius, tileRadius, ivoryFacePaint)

            // Tile artwork
            tileIcons.drawTileFaceArt(canvas, sym, face)

            // Dim blocked tiles subtly so free tiles stand out immediately
            if (!isFree) {
                canvas.drawRoundRect(face, tileRadius, tileRadius, blockedOverlayPaint)
            }

            // Crisp border
            tileBorderPaint.strokeWidth = (grid.stroke * 0.65f).coerceAtLeast(1.1f * dp)
            canvas.drawRoundRect(face, tileRadius, tileRadius, tileBorderPaint)

            // Selection or Mismatch outline highlight
            if (isMismatch) {
                stateStrokePaint.color = Color.rgb(232, 68, 72)
                stateStrokePaint.strokeWidth = (grid.stroke * 1.15f).coerceAtLeast(2.2f * dp)
                canvas.drawRoundRect(face, tileRadius, tileRadius, stateStrokePaint)
            } else if (isSelected) {
                stateStrokePaint.color = Color.rgb(245, 180, 32)
                stateStrokePaint.strokeWidth = (grid.stroke * 1.2f).coerceAtLeast(2.4f * dp)
                canvas.drawRoundRect(face, tileRadius, tileRadius, stateStrokePaint)
            }
        }

        // 3. Rich Match Celebration Animation (energy beam + popping/fading tiles + sparkle burst)
        animatingMatch?.let { anim ->
            val p = anim.progress
            val beamAlpha = ((1f - p) * 235).toInt().coerceIn(0, 255)
            // Energy beam connecting the 2 matched tiles
            beamPaint.color = Color.argb(beamAlpha, 255, 232, 128)
            beamPaint.strokeWidth = (6.5f * dp * (1f - p * 0.6f)).coerceAtLeast(1.5f * dp)
            canvas.drawLine(
                anim.rect1.centerX(), anim.rect1.centerY(),
                anim.rect2.centerX(), anim.rect2.centerY(),
                beamPaint
            )

            // Pop-up (0..0.32) then shrink & fade out (0.32..1.0)
            val tileScale = if (p < 0.32f) {
                1f + 0.22f * sin((p / 0.32f) * (PI.toFloat() / 2f))
            } else {
                1.22f * (1f - ((p - 0.32f) / 0.68f) * 0.78f)
            }
            val liftDy = -16f * dp * p
            val tileAlpha = ((1f - (p * p)) * 255).toInt().coerceIn(0, 255)
            val ringScale = 1f + p * 0.42f
            val ringAlpha = ((1f - p) * 240).toInt().coerceIn(0, 255)

            for (r in listOf(anim.rect1, anim.rect2)) {
                // Expanding golden aura ring
                stateStrokePaint.color = Color.argb(ringAlpha, 255, 220, 96)
                stateStrokePaint.strokeWidth = 3.5f * dp * (1f - p * 0.5f)
                canvas.save()
                canvas.scale(ringScale, ringScale, r.centerX(), r.centerY())
                canvas.drawRoundRect(r, tileRadius, tileRadius, stateStrokePaint)
                canvas.restore()

                // Popping & fading matched tile itself
                if (tileAlpha > 8) {
                    canvas.saveLayerAlpha(
                        r.left - r.width() * 0.4f, r.top - r.height() * 0.5f,
                        r.right + r.width() * 0.4f, r.bottom + r.height() * 0.4f,
                        tileAlpha
                    )
                    canvas.translate(0f, liftDy)
                    canvas.scale(tileScale, tileScale, r.centerX(), r.centerY())
                    animFacePaint.color = Color.rgb(255, 252, 232)
                    canvas.drawRoundRect(r, tileRadius, tileRadius, animFacePaint)
                    tileIcons.drawTileFaceArt(canvas, anim.sym, r)
                    stateStrokePaint.color = Color.rgb(245, 188, 42)
                    stateStrokePaint.strokeWidth = 2.4f * dp
                    canvas.drawRoundRect(r, tileRadius, tileRadius, stateStrokePaint)
                    canvas.restore()
                }
            }
        }
        for (p in sparkleParticles) {
            if (p.radius > 0.5f) {
                particlePaint.color = p.color
                canvas.drawCircle(p.x, p.y, p.radius, particlePaint)
            }
        }

        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return super.onTouchEvent(event)
        val grid = geometry ?: return false
        if (eng.isWon) return false

        if (event.action == MotionEvent.ACTION_DOWN) {
            // Hit-test topmost tile first (reverse draw order)
            val activeTiles = eng.tiles.filterNot { it.isRemoved }.sortedWith(tileOrder).reversed()
            val tapped = activeTiles.firstOrNull { tile ->
                getFaceRect(tile, grid, face)
                face.contains(event.x, event.y)
            } ?: return false

            val prevSelectedId = eng.selectedTileId
            val prevTile = prevSelectedId?.let { id -> eng.tiles.firstOrNull { it.id == id } }
            val rect1 = prevTile?.let { t -> RectF().also { getFaceRect(t, grid, it) } }
            val rect2 = RectF().also { getFaceRect(tapped, grid, it) }

            eng.selectTile(tapped.id)
            when (eng.lastSelectOutcome) {
                MahjongSelectOutcome.BLOCKED -> {
                    sound.playMjBlocked()
                    triggerTileWobble(listOf(tapped.id), grid.wobble, highlightMismatch = false)
                }
                MahjongSelectOutcome.SELECTED, MahjongSelectOutcome.DESELECTED -> {
                    sound.playMjTap()
                    invalidate()
                }
                MahjongSelectOutcome.MISMATCH -> {
                    sound.playMjWrong()
                    val pair = eng.lastMismatchPair
                    val ids = if (pair != null) listOf(pair.first, pair.second) else listOf(tapped.id)
                    triggerTileWobble(ids, grid.wobble, highlightMismatch = true)
                }
                MahjongSelectOutcome.MATCHED -> {
                    if (eng.isWon) {
                        sound.playMjWin()
                    } else {
                        sound.playMjMatch()
                    }
                    if (rect1 != null) {
                        val sym = MahjongSymbols.getSymbol(tapped.symbolId)
                        triggerMatchAnim(sym, rect1, rect2)
                    }
                    invalidate()
                    onTileMatchedListener?.invoke()
                }
                MahjongSelectOutcome.NONE -> Unit
            }
            return true
        }
        return super.onTouchEvent(event)
    }
}
