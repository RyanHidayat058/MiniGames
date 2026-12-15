package com.ryan.minigames.game.hashi

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.animation.doOnEnd
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

class HashiBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }

    var engine: HashiEngine? = null
        set(value) {
            field = value
            selectedIslandId = null
            islandScales.clear()
            islandWobbles.clear()
            updateBoardGeometry()
            invalidate()
        }

    var onBridgeToggledListener: (() -> Unit)? = null

    private val boardRect = RectF()
    private var cellSize = 0f
    private var gridLeft = 0f
    private var gridTop = 0f

    private var selectedIslandId: Int? = null

    // Island Animations
    private val islandScales = mutableMapOf<Int, Float>()
    private val islandWobbles = mutableMapOf<Int, Float>()

    // Bridge Grow Animation
    private var lastToggledBridge: Pair<Int, Int>? = null
    private var bridgeGrowProgress: Float = 1f

    // Clean modern paints (no Neobrutalism hard black outlines/shadows)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val boardRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(120, 148, 194, 218)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(65, 92, 145, 178)
    }
    private val bridgeShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.argb(36, 18, 52, 78)
    }
    private val bridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val spherePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sphereRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(130, 255, 255, 255)
    }
    private val softShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val textBounds = Rect()

    private fun triggerIslandPop(islandId: Int) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 230L
            interpolator = OvershootInterpolator(2.0f)
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                islandScales[islandId] = 1f + 0.24f * sin(f * PI.toFloat())
                invalidate()
            }
            doOnEnd {
                islandScales.remove(islandId)
                invalidate()
            }
            start()
        }
    }

    private fun triggerIslandWobble(islandId: Int) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                islandWobbles[islandId] = sin(f * 4 * PI.toFloat()) * (4f * resources.displayMetrics.density) * (1f - f)
                invalidate()
            }
            doOnEnd {
                islandWobbles.remove(islandId)
                invalidate()
            }
            start()
        }
    }

    private fun triggerBridgeGrow(i1: Int, i2: Int) {
        lastToggledBridge = Pair(minOf(i1, i2), maxOf(i1, i2))
        bridgeGrowProgress = 0f
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 150L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                bridgeGrowProgress = anim.animatedFraction
                invalidate()
            }
            doOnEnd {
                lastToggledBridge = null
                bridgeGrowProgress = 1f
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateBoardGeometry()
    }

    private fun updateBoardGeometry() {
        cellSize = 0f
        val level = engine?.level ?: return
        if (width <= 0 || height <= 0 || level.rows <= 0 || level.cols <= 0) return

        val density = resources.displayMetrics.density
        val outerPad = 6f * density
        val innerPad = 8f * density
        val availW = (width - 2f * (outerPad + innerPad)).coerceAtLeast(1f)
        val availH = (height - 2f * (outerPad + innerPad)).coerceAtLeast(1f)

        // Rectangular portrait-friendly cell sizing uses full phone height for tall Extreme grids
        cellSize = min(availW / level.cols, availH / level.rows)

        val gridW = cellSize * level.cols
        val gridH = cellSize * level.rows
        val boardW = gridW + 2f * innerPad
        val boardH = gridH + 2f * innerPad
        val boardLeft = (width - boardW) / 2f
        val boardTop = (height - boardH) / 2f

        boardRect.set(boardLeft, boardTop, boardLeft + boardW, boardTop + boardH)
        gridLeft = boardLeft + innerPad
        gridTop = boardTop + innerPad

        bgPaint.shader = LinearGradient(
            boardRect.left, boardRect.top, boardRect.left, boardRect.bottom,
            Color.rgb(236, 247, 252),
            Color.rgb(216, 238, 248),
            Shader.TileMode.CLAMP
        )
    }

    private fun columnCenter(col: Int) = gridLeft + (col + 0.5f) * cellSize

    private fun rowCenter(row: Int) = gridTop + (row + 0.5f) * cellSize

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return
        if (cellSize <= 0f) return

        val density = resources.displayMetrics.density
        val cornerR = 22f * density

        // 1. Clean frosted ocean board background (no thick black border)
        canvas.drawRoundRect(boardRect, cornerR, cornerR, bgPaint)
        boardRimPaint.strokeWidth = 1.6f * density
        canvas.drawRoundRect(boardRect, cornerR, cornerR, boardRimPaint)

        // Subtle coordinate dots for visual alignment
        val dotR = (cellSize * 0.042f).coerceIn(1.2f * density, 2.5f * density)
        for (r in 0 until eng.level.rows) {
            val cy = rowCenter(r)
            for (c in 0 until eng.level.cols) {
                canvas.drawCircle(columnCenter(c), cy, dotR, dotPaint)
            }
        }

        // 2. Draw Bridges (proportional thickness & spacing for dense grids)
        val strokeW = (cellSize * 0.10f).coerceIn(2.2f * density, 4.4f * density)
        val bridgeSpacing = (cellSize * 0.145f).coerceIn(3.1f * density, 6.2f * density)
        bridgePaint.strokeWidth = strokeW
        bridgeShadowPaint.strokeWidth = strokeW + 1.5f * density
        val shadowDy = 1.8f * density

        for ((pair, count) in eng.bridges) {
            val i1 = eng.getIsland(pair.first) ?: continue
            val i2 = eng.getIsland(pair.second) ?: continue

            val x1 = columnCenter(i1.col)
            val y1 = rowCenter(i1.row)
            val fullX2 = columnCenter(i2.col)
            val fullY2 = rowCenter(i2.row)

            val isHorizontal = (i1.row == i2.row)
            val grow = if (lastToggledBridge == pair) bridgeGrowProgress else 1f
            val x2 = x1 + (fullX2 - x1) * grow
            val y2 = y1 + (fullY2 - y1) * grow

            val bothSat = eng.getConnectedBridgesCount(i1.id) == i1.requiredBridges &&
                    eng.getConnectedBridgesCount(i2.id) == i2.requiredBridges
            bridgePaint.color = if (bothSat) Color.rgb(44, 168, 104) else Color.rgb(45, 114, 178)

            if (count == 1) {
                canvas.drawLine(x1, y1 + shadowDy, x2, y2 + shadowDy, bridgeShadowPaint)
                canvas.drawLine(x1, y1, x2, y2, bridgePaint)
            } else if (count == 2) {
                if (isHorizontal) {
                    canvas.drawLine(x1, y1 - bridgeSpacing + shadowDy, x2, y2 - bridgeSpacing + shadowDy, bridgeShadowPaint)
                    canvas.drawLine(x1, y1 + bridgeSpacing + shadowDy, x2, y2 + bridgeSpacing + shadowDy, bridgeShadowPaint)
                    canvas.drawLine(x1, y1 - bridgeSpacing, x2, y2 - bridgeSpacing, bridgePaint)
                    canvas.drawLine(x1, y1 + bridgeSpacing, x2, y2 + bridgeSpacing, bridgePaint)
                } else {
                    canvas.drawLine(x1 - bridgeSpacing, y1 + shadowDy, x2 - bridgeSpacing, y2 + shadowDy, bridgeShadowPaint)
                    canvas.drawLine(x1 + bridgeSpacing, y1 + shadowDy, x2 + bridgeSpacing, y2 + shadowDy, bridgeShadowPaint)
                    canvas.drawLine(x1 - bridgeSpacing, y1, x2 - bridgeSpacing, y2, bridgePaint)
                    canvas.drawLine(x1 + bridgeSpacing, y1, x2 + bridgeSpacing, y2, bridgePaint)
                }
            }
        }

        // 3. Draw Islands as smooth 3D spheres (bola halus)
        val radiusFactor = if (maxOf(eng.level.rows, eng.level.cols) >= 11) 0.42f else 0.39f
        val islandRadius = cellSize * radiusFactor
        textPaint.textSize = islandRadius * 1.06f

        for (isl in eng.level.islands) {
            val baseCx = columnCenter(isl.col)
            val cy = rowCenter(isl.row)
            val currentBridges = eng.getConnectedBridgesCount(isl.id)
            val isSelected = (isl.id == selectedIslandId)

            val scale = islandScales[isl.id] ?: 1f
            val wobbleX = islandWobbles[isl.id] ?: 0f
            val cx = baseCx + wobbleX
            val r = islandRadius * scale

            // Soft ambient drop shadow below sphere
            val shY = cy + r * 0.22f
            softShadowPaint.shader = RadialGradient(
                cx, shY, r * 1.12f,
                intArrayOf(Color.argb(56, 20, 48, 72), Color.argb(0, 20, 48, 72)),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, shY, r * 1.12f, softShadowPaint)

            // Soft selection glow halo
            if (isSelected) {
                haloPaint.color = Color.argb(175, 56, 165, 240)
                haloPaint.strokeWidth = 3.5f * density
                canvas.drawCircle(cx, cy, r + 3.2f * density, haloPaint)
            }

            // Sphere 3D radial shading: Green = exact, Red = excess, Pearl-Blue = normal
            val (cLight, cMid, cDark, rimCol, txtCol) = when {
                currentBridges == isl.requiredBridges -> SphereColors(
                    Color.rgb(154, 245, 184),
                    Color.rgb(54, 198, 118),
                    Color.rgb(28, 146, 82),
                    Color.argb(140, 24, 126, 70),
                    0xFFF9F4EA.toInt()
                )
                currentBridges > isl.requiredBridges -> SphereColors(
                    Color.rgb(255, 166, 174),
                    Color.rgb(232, 72, 85),
                    Color.rgb(176, 36, 48),
                    Color.argb(140, 150, 28, 40),
                    0xFFF9F4EA.toInt()
                )
                else -> SphereColors(
                    Color.rgb(255, 255, 255),
                    Color.rgb(225, 240, 252),
                    Color.rgb(173, 204, 228),
                    Color.argb(135, 124, 162, 192),
                    Color.rgb(26, 48, 74)
                )
            }

            spherePaint.shader = RadialGradient(
                cx - r * 0.30f, cy - r * 0.32f, r * 1.32f,
                intArrayOf(cLight, cMid, cDark),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, spherePaint)

            // Subtle delicate sphere rim
            sphereRimPaint.color = rimCol
            sphereRimPaint.strokeWidth = 1.2f * density
            canvas.drawCircle(cx, cy, r - 0.6f * density, sphereRimPaint)

            // Specular glossy highlight dot at top-left
            canvas.drawOval(
                cx - r * 0.44f, cy - r * 0.60f,
                cx - r * 0.06f, cy - r * 0.34f,
                glossPaint
            )

            // Number centered on sphere
            val textStr = isl.requiredBridges.toString()
            textPaint.color = txtCol
            textPaint.getTextBounds(textStr, 0, textStr.length, textBounds)
            canvas.drawText(textStr, cx, cy + textBounds.height() / 2f, textPaint)
        }
    }

    private data class SphereColors(
        val light: Int,
        val mid: Int,
        val dark: Int,
        val rim: Int,
        val text: Int
    )

    private fun findNearestIsland(x: Float, y: Float): HashiIsland? {
        val eng = engine ?: return null
        val maxDist = cellSize * 0.68f
        var best: HashiIsland? = null
        var bestDist = maxDist
        for (isl in eng.level.islands) {
            val d = hypot(x - columnCenter(isl.col), y - rowCenter(isl.row))
            if (d < bestDist) {
                bestDist = d
                best = isl
            }
        }
        return best
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return super.onTouchEvent(event)
        if (eng.isWon || eng.isShowcaseMode) return false
        if (cellSize <= 0f) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val touchedIsland = findNearestIsland(event.x, event.y)
                if (touchedIsland != null) {
                    val prevId = selectedIslandId
                    if (prevId != null && prevId != touchedIsland.id) {
                        if (tryConnect(eng, prevId, touchedIsland.id)) {
                            selectedIslandId = null
                            return true
                        }
                    }
                    selectedIslandId = if (prevId == touchedIsland.id) null else touchedIsland.id
                    invalidate()
                } else {
                    selectedIslandId = null
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val startId = selectedIslandId ?: return true
                val hoveredIsland = findNearestIsland(event.x, event.y)
                if (hoveredIsland != null && hoveredIsland.id != startId) {
                    if (tryConnect(eng, startId, hoveredIsland.id)) {
                        selectedIslandId = null
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun tryConnect(eng: HashiEngine, id1: Int, id2: Int): Boolean {
        if (!eng.toggleBridge(id1, id2)) return false
        val key = Pair(minOf(id1, id2), maxOf(id1, id2))
        val newCount = eng.bridges[key] ?: 0
        if (newCount > 0) {
            triggerBridgeGrow(id1, id2)
        }
        var anySatisfied = false
        for (id in listOf(id1, id2)) {
            val isl = eng.getIsland(id) ?: continue
            val count = eng.getConnectedBridgesCount(id)
            if (count == isl.requiredBridges) {
                triggerIslandPop(id)
                anySatisfied = true
            } else if (count > isl.requiredBridges) {
                triggerIslandWobble(id)
            }
        }

        if (eng.isWon) {
            sound.playHashiWin()
        } else {
            sound.playHashiBridge(bridgeCount = newCount, islandSatisfied = anySatisfied)
        }
        invalidate()
        onBridgeToggledListener?.invoke()
        return true
    }
}
