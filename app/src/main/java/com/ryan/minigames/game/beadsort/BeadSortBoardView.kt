package com.ryan.minigames.game.beadsort

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.*

class BeadSortBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    var engine: BeadSortEngine? = null
        set(value) {
            field = value
            activeFlights.clear()
            hiddenBoardCells.clear()
            hiddenTraySlots.clear()
            sparkleEffects.clear()
            colorCelebrateAnimator?.cancel()
            victoryCleanAnimator?.cancel()
            celebratingColor = 0
            colorCelebrateProgress = 0f
            victoryCleanProgress = 0f
            victoryAnimating = false
            computeLayout(width.toFloat(), height.toFloat())
            invalidate()
        }

    var onMoveListener: (() -> Unit)? = null
    var onVictoryListener: (() -> Unit)? = null
    var onDeadlockListener: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    // Paints
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.BLACK
        strokeWidth = dp(2.5f)
    }

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val stickerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(45, 0, 0, 0)
    }

    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = BeadColors.BRAND_CYAN
        strokeWidth = dp(4f)
    }

    private val cellBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val beadFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val beadStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.BLACK
        strokeWidth = dp(1.2f)
    }

    private val beadShinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // Layout geometry
    private val tray0Rect = RectF()
    private val tray1Rect = RectF()
    private var boardLeft = 0f
    private var boardTop = 0f
    private var cellSize = 0f

    // Animation state
    private data class FlyingBead(
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val radius: Float,
        val color: Int,
        val startTimeMs: Long,
        val durationMs: Long,
        val isLandingCorrect: Boolean,
        val destBoardPos: Pair<Int, Int>? = null,
        val destTraySlot: Pair<Int, Int>? = null,
        var landed: Boolean = false
    )

    private data class SparkleParticle(
        var x: Float,
        var y: Float,
        val vx: Float,
        val vy: Float,
        val color: Int,
        val baseSize: Float,
        var alpha: Float = 1f,
        var rotation: Float = 0f,
        val rotSpeed: Float = 0f
    )

    private data class SparkleEffect(
        val cx: Float,
        val cy: Float,
        val particles: List<SparkleParticle>,
        var progress: Float = 0f
    )

    private val activeFlights = mutableListOf<FlyingBead>()
    private val hiddenBoardCells = HashSet<Pair<Int, Int>>() // solved cells waiting for bead arrival
    private val hiddenTraySlots = HashSet<Pair<Int, Int>>()  // tray (trayIdx, slotIdx) waiting for arrival
    private val sparkleEffects = mutableListOf<SparkleEffect>()
    private var flightAnimator: ValueAnimator? = null
    private var colorCelebrateAnimator: ValueAnimator? = null
    private var victoryCleanAnimator: ValueAnimator? = null
    private var celebratingColor: Int = 0
    private var colorCelebrateProgress: Float = 0f
    private var victoryCleanProgress: Float = 0f
    private var victoryAnimating = false

    private val isAnimating: Boolean
        get() = activeFlights.isNotEmpty() || victoryAnimating

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeLayout(w.toFloat(), h.toFloat())
    }

    private fun computeLayout(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val padH = dp(12f)
        val padTop = dp(8f)
        val padBottom = dp(14f)

        val traySize = dp(104f).coerceAtMost(h * 0.23f)
        val trayY = h - padBottom - traySize
        val traySpacing = dp(24f)
        val totalTrayW = traySize * 2f + traySpacing
        val trayStartX = (w - totalTrayW) / 2f

        tray0Rect.set(trayStartX, trayY, trayStartX + traySize, trayY + traySize)
        tray1Rect.set(trayStartX + traySize + traySpacing, trayY, trayStartX + totalTrayW, trayY + traySize)

        val eng = engine ?: return
        val gw = eng.stage.gridWidth.coerceAtLeast(1)
        val gh = eng.stage.gridHeight.coerceAtLeast(1)

        val availW = w - padH * 2f
        val availH = if (eng.isShowcaseMode) {
            h - padTop - padBottom
        } else {
            trayY - padTop - dp(12f)
        }
        cellSize = min(availW / (gw + 0.8f), availH / (gh + 0.8f))

        val totalBoardW = gw * cellSize
        val totalBoardH = gh * cellSize
        boardLeft = (w - totalBoardW) / 2f
        boardTop = padTop + (availH - totalBoardH) / 2f
    }

    private fun cellCenter(row: Int, col: Int): Pair<Float, Float> {
        return (boardLeft + (col + 0.5f) * cellSize) to (boardTop + (row + 0.5f) * cellSize)
    }

    private fun traySlotCenter(trayIdx: Int, slotIdx: Int): Pair<Float, Float> {
        val rect = if (trayIdx == 0) tray0Rect else tray1Rect
        val pad = rect.width() * 0.08f
        val innerW = rect.width() - pad * 2f
        val innerH = rect.height() - pad * 2f
        val cw = innerW / 3f
        val ch = innerH / 3f
        val r = slotIdx / 3
        val c = slotIdx % 3
        return (rect.left + pad + (c + 0.5f) * cw) to (rect.top + pad + (r + 0.5f) * ch)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return
        if (cellSize <= 0f) computeLayout(width.toFloat(), height.toFloat())

        // 1. Draw White Die-Cut Sticker Backing around Pixel Art Silhouette
        drawStickerContour(canvas, eng)

        // 2. Draw Pixel Art Pegboard Cells
        drawBoardCells(canvas, eng)

        // 3. Draw Bottom 3x3 Trays (hidden in completed showcase mode)
        if (!eng.isShowcaseMode) {
            drawTray(canvas, tray0Rect, 0, eng)
            drawTray(canvas, tray1Rect, 1, eng)
        }

        // 4. Draw Flying Beads
        drawFlyingBeads(canvas)

        // 5. Draw Sparkles
        drawSparkles(canvas)
    }

    private fun drawStickerContour(canvas: Canvas, eng: BeadSortEngine) {
        val borderPad = cellSize * 0.28f
        val corner = cellSize * 0.35f
        val sh = dp(3f)

        // Shadow pass
        for (cell in eng.cells) {
            val l = boardLeft + cell.col * cellSize - borderPad + sh
            val t = boardTop + cell.row * cellSize - borderPad + sh
            val r = boardLeft + (cell.col + 1) * cellSize + borderPad + sh
            val b = boardTop + (cell.row + 1) * cellSize + borderPad + sh
            canvas.drawRoundRect(l, t, r, b, corner, corner, stickerShadowPaint)
        }

        // White sticker backing pass
        for (cell in eng.cells) {
            val l = boardLeft + cell.col * cellSize - borderPad
            val t = boardTop + cell.row * cellSize - borderPad
            val r = boardLeft + (cell.col + 1) * cellSize + borderPad
            val b = boardTop + (cell.row + 1) * cellSize + borderPad
            canvas.drawRoundRect(l, t, r, b, corner, corner, stickerPaint)
        }
    }

    private fun drawBoardCells(canvas: Canvas, eng: BeadSortEngine) {
        val beadR = cellSize * 0.41f
        val socketR = cellSize * 0.39f
        val activeHighlightColor = when {
            eng.selectedBoardCells.isNotEmpty() -> eng.selectedBoardColor
            eng.selectedTrayIndex in 0..1 -> eng.trays[eng.selectedTrayIndex].color
            else -> 0
        }
        val liftedSet = if (eng.selectedBoardCells.isEmpty()) emptySet() else eng.selectedBoardCells.toHashSet()

        for (cell in eng.cells) {
            val left = boardLeft + cell.col * cellSize
            val top = boardTop + cell.row * cellSize
            val right = left + cellSize
            val bottom = top + cellSize
            val cx = (left + right) / 2f
            val cy = (top + bottom) / 2f

            // Square tile base always tinted in targetColor
            cellBgPaint.color = cell.targetColor
            canvas.drawRect(left, top, right, bottom, cellBgPaint)

            val waitingForArrival = (cell.row to cell.col) in hiddenBoardCells
            if ((cell.row to cell.col) in liftedSet) {
                // Socket beneath lifted bead
                drawEmptySocket(canvas, cx, cy, socketR, cell.targetColor, false)
            } else if (cell.isEmpty || waitingForArrival) {
                drawEmptySocket(canvas, cx, cy, socketR, cell.targetColor, activeHighlightColor == cell.targetColor)
            } else if (cell.isSolved) {
                var extraScale = 1f
                var sheenAlpha = 0
                val maxDiag = (eng.stage.gridWidth + eng.stage.gridHeight - 2).coerceAtLeast(1).toFloat()
                val diagNorm = ((cell.row + cell.col) / maxDiag).coerceIn(0f, 1f)
                if (victoryAnimating) {
                    val waveCenter = victoryCleanProgress * 1.35f - 0.15f
                    val dist = abs(diagNorm - waveCenter)
                    if (dist < 0.24f) {
                        val local = 1f - dist / 0.24f
                        extraScale = 1f + sin(local * Math.PI.toFloat()) * 0.24f
                        sheenAlpha = (local * 200f).toInt().coerceIn(0, 220)
                    }
                } else if (celebratingColor != 0 && cell.targetColor == celebratingColor) {
                    val waveCenter = colorCelebrateProgress * 1.35f - 0.15f
                    val dist = abs(diagNorm - waveCenter)
                    if (dist < 0.28f) {
                        val local = 1f - dist / 0.28f
                        extraScale = 1f + sin(local * Math.PI.toFloat()) * 0.22f
                        sheenAlpha = (local * 185f).toInt().coerceIn(0, 200)
                    }
                }
                drawSolvedBead(canvas, cx, cy, beadR * extraScale, cell.targetColor, sheenAlpha)
            } else {
                val bc = cell.beadColor ?: cell.targetColor
                drawWrongBead(canvas, cx, cy, beadR, bc)
            }
        }

        // Draw lifted beads on top with a subtle offset so they stay centered on their cells
        if (liftedSet.isNotEmpty()) {
            val liftOffset = (cellSize * 0.08f).coerceAtMost(dp(2.2f))
            for ((r, c) in eng.selectedBoardCells) {
                val (cx, cy) = cellCenter(r, c)
                drawLiftedBead(canvas, cx, cy - liftOffset, beadR * 1.10f, eng.selectedBoardColor)
            }
        }
    }

    private fun drawEmptySocket(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        targetColor: Int,
        isHighlighted: Boolean
    ) {
        // Recessed pegboard hole (darker shade of targetColor)
        beadFillPaint.color = shadeColor(targetColor, 0.72f)
        canvas.drawCircle(cx, cy, radius, beadFillPaint)

        // Subtle inner rim highlight at bottom-right
        beadStrokePaint.color = Color.argb(65, 255, 255, 255)
        beadStrokePaint.strokeWidth = dp(1f)
        canvas.drawCircle(cx, cy, radius * 0.92f, beadStrokePaint)

        if (isHighlighted) {
            beadStrokePaint.color = Color.WHITE
            beadStrokePaint.strokeWidth = dp(2.2f)
            canvas.drawCircle(cx, cy, radius * 1.05f, beadStrokePaint)
        }
    }

    private fun drawWrongBead(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        // Subtle drop shadow
        beadFillPaint.color = Color.argb(70, 0, 0, 0)
        canvas.drawCircle(cx + dp(1f), cy + dp(1.5f), radius, beadFillPaint)

        // Protruding 3D bead fill
        beadFillPaint.color = color
        canvas.drawCircle(cx, cy, radius, beadFillPaint)

        // Glossy specular sheen top-left
        beadShinePaint.alpha = 185
        canvas.drawCircle(cx - radius * 0.30f, cy - radius * 0.30f, radius * 0.30f, beadShinePaint)

        // Crisp dark outline so wrong beads visually pop out against target square
        beadStrokePaint.color = Color.argb(210, 15, 23, 42)
        beadStrokePaint.strokeWidth = dp(1.1f)
        canvas.drawCircle(cx, cy, radius, beadStrokePaint)
    }

    private fun drawLiftedBead(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        // Elevated drop shadow underneath the lifted bead
        beadFillPaint.color = Color.argb(115, 0, 0, 0)
        canvas.drawCircle(cx + dp(2f), cy + dp(6f), radius * 0.96f, beadFillPaint)

        // Lifted 3D bead fill
        beadFillPaint.color = color
        canvas.drawCircle(cx, cy, radius, beadFillPaint)

        // Glossy specular sheen
        beadShinePaint.alpha = 210
        canvas.drawCircle(cx - radius * 0.30f, cy - radius * 0.30f, radius * 0.32f, beadShinePaint)

        // Bright white selection ring
        beadStrokePaint.color = Color.WHITE
        beadStrokePaint.strokeWidth = dp(2f)
        canvas.drawCircle(cx, cy, radius, beadStrokePaint)
    }

    private fun drawSolvedBead(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int, sheenAlpha: Int = 0) {
        // Flush, seamless glowing bead
        beadFillPaint.color = lightenColor(color, 0.08f)
        canvas.drawCircle(cx, cy, radius * 0.98f, beadFillPaint)

        // Soft glossy sheen
        beadShinePaint.alpha = 140
        canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.28f, radius * 0.26f, beadShinePaint)

        // Tiny crisp sparkle glint bottom-right (just like screenshot 3)
        beadShinePaint.alpha = 220
        canvas.drawCircle(cx + radius * 0.32f, cy + radius * 0.32f, radius * 0.14f, beadShinePaint)

        if (sheenAlpha > 0) {
            beadShinePaint.alpha = sheenAlpha
            canvas.drawCircle(cx, cy, radius * 0.96f, beadShinePaint)
        }
    }

    private fun drawTray(canvas: Canvas, rect: RectF, trayIdx: Int, eng: BeadSortEngine) {
        val corner = dp(12f)
        val sh = dp(3.5f)

        shadowPaint.color = Color.BLACK
        canvas.drawRoundRect(rect.left + sh, rect.top + sh, rect.right + sh, rect.bottom + sh, corner, corner, shadowPaint)

        fillPaint.color = Color.WHITE
        canvas.drawRoundRect(rect, corner, corner, fillPaint)

        val tray = eng.trays[trayIdx]
        val pad = rect.width() * 0.08f
        val innerCell = (rect.width() - pad * 2f) / 3f
        val slotR = innerCell * 0.38f

        for (slot in 0 until BeadTray.CAPACITY) {
            val (cx, cy) = traySlotCenter(trayIdx, slot)
            // Empty tray socket
            beadFillPaint.color = Color.parseColor("#E2E8F0")
            canvas.drawCircle(cx, cy, slotR, beadFillPaint)

            beadStrokePaint.color = Color.parseColor("#CBD5E1")
            beadStrokePaint.strokeWidth = dp(1f)
            canvas.drawCircle(cx, cy, slotR, beadStrokePaint)

            val waitingForArrival = (trayIdx to slot) in hiddenTraySlots
            if (slot < tray.count && !waitingForArrival) {
                drawWrongBead(canvas, cx, cy, slotR * 1.04f, tray.color)
            }
        }

        val canAcceptLifted = eng.selectedBoardCells.isNotEmpty() &&
            (tray.isEmpty || (tray.color == eng.selectedBoardColor && !tray.isFull))
        if (eng.selectedTrayIndex == trayIdx || canAcceptLifted) {
            highlightPaint.color = BeadColors.BRAND_CYAN
            highlightPaint.strokeWidth = dp(4f)
            canvas.drawRoundRect(rect, corner, corner, highlightPaint)
        }

        strokePaint.color = Color.BLACK
        strokePaint.strokeWidth = dp(2.5f)
        canvas.drawRoundRect(rect, corner, corner, strokePaint)
    }

    private fun drawFlyingBeads(canvas: Canvas) {
        if (activeFlights.isEmpty()) return
        val now = System.currentTimeMillis()
        for (fb in activeFlights) {
            if (fb.landed) continue
            val elapsed = (now - fb.startTimeMs).toFloat()
            if (elapsed < 0f) {
                // Waiting for its stagger delay: draw at start pos
                drawWrongBead(canvas, fb.startX, fb.startY, fb.radius, fb.color)
                continue
            }
            val t = (elapsed / fb.durationMs.toFloat()).coerceIn(0f, 1f)
            val arc = sin(t * Math.PI.toFloat()) * dp(32f)
            val cx = fb.startX + (fb.endX - fb.startX) * t
            val cy = fb.startY + (fb.endY - fb.startY) * t - arc
            val scale = 1f + sin(t * Math.PI.toFloat()) * 0.25f

            drawWrongBead(canvas, cx, cy, fb.radius * scale, fb.color)
        }
    }

    private fun drawSparkles(canvas: Canvas) {
        val iterator = sparkleEffects.iterator()
        while (iterator.hasNext()) {
            val effect = iterator.next()
            for (p in effect.particles) {
                sparklePaint.color = p.color
                sparklePaint.alpha = (p.alpha * 255).toInt().coerceIn(0, 255)

                canvas.save()
                canvas.translate(p.x, p.y)
                canvas.rotate(p.rotation)
                val s = p.baseSize * (1f - effect.progress * 0.3f)

                val path = Path().apply {
                    moveTo(0f, -s)
                    quadTo(s * 0.18f, -s * 0.18f, s, 0f)
                    quadTo(s * 0.18f, s * 0.18f, 0f, s)
                    quadTo(-s * 0.18f, s * 0.18f, -s, 0f)
                    quadTo(-s * 0.18f, -s * 0.18f, 0f, -s)
                    close()
                }
                canvas.drawPath(path, sparklePaint)
                canvas.restore()
            }
        }
    }

    private var downX = 0f
    private var downY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isAnimating) return true
        val eng = engine ?: return false
        if (eng.isShowcaseMode) return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = abs(event.x - downX)
                val dy = abs(event.y - downY)
                if (dx < dp(16f) && dy < dp(16f)) {
                    handleTap(event.x, event.y, eng)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleTap(x: Float, y: Float, eng: BeadSortEngine) {
        if (tray0Rect.contains(x, y)) {
            processMoveResult(eng.onTrayTapped(0), eng)
            return
        }
        if (tray1Rect.contains(x, y)) {
            processMoveResult(eng.onTrayTapped(1), eng)
            return
        }

        if (cellSize > 0f) {
            val col = ((x - boardLeft) / cellSize).toInt()
            val row = ((y - boardTop) / cellSize).toInt()
            if (row in 0 until eng.stage.gridHeight && col in 0 until eng.stage.gridWidth) {
                if (eng.getCellAt(row, col) != null) {
                    processMoveResult(eng.onCellTapped(row, col), eng)
                }
            }
        }
    }

    private fun processMoveResult(result: BeadMoveResult, eng: BeadSortEngine) {
        when (result) {
            is BeadMoveResult.BoardToTray -> {
                val now = System.currentTimeMillis()
                val traySlotR = (tray0Rect.width() * 0.84f / 3f) * 0.38f
                result.fromCells.forEachIndexed { idx, (r, c) ->
                    val (sx, sy) = cellCenter(r, c)
                    val slotIdx = result.startTraySlot + idx
                    val (ex, ey) = traySlotCenter(result.trayIndex, slotIdx)
                    hiddenTraySlots.add(result.trayIndex to slotIdx)
                    activeFlights.add(
                        FlyingBead(
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            radius = cellSize * 0.41f,
                            color = result.color,
                            startTimeMs = now + idx * 24L,
                            durationMs = 220L,
                            isLandingCorrect = false,
                            destTraySlot = result.trayIndex to slotIdx
                        )
                    )
                    // Keep traySlotR referenced cleanly
                    if (traySlotR < 0) Unit
                }
                startFlightLoop(eng)
                MiniGamesApplication.instance.soundManager.playBeadTray()
                onMoveListener?.invoke()
            }
            is BeadMoveResult.BoardToBoard -> {
                val now = System.currentTimeMillis()
                result.fromCells.forEachIndexed { idx, (fr, fc) ->
                    val (tr, tc) = result.toCells[idx]
                    val (sx, sy) = cellCenter(fr, fc)
                    val (ex, ey) = cellCenter(tr, tc)
                    hiddenBoardCells.add(tr to tc)
                    activeFlights.add(
                        FlyingBead(
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            radius = cellSize * 0.41f,
                            color = result.color,
                            startTimeMs = now + idx * 24L,
                            durationMs = 250L,
                            isLandingCorrect = true,
                            destBoardPos = tr to tc
                        )
                    )
                }
                startFlightLoop(eng, result.color)
                onMoveListener?.invoke()
            }
            is BeadMoveResult.TrayToBoard -> {
                val now = System.currentTimeMillis()
                result.toCells.forEachIndexed { idx, (tr, tc) ->
                    val slotIdx = (result.startTraySlot - idx).coerceAtLeast(0)
                    val (sx, sy) = traySlotCenter(result.trayIndex, slotIdx)
                    val (ex, ey) = cellCenter(tr, tc)
                    hiddenBoardCells.add(tr to tc)
                    activeFlights.add(
                        FlyingBead(
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            radius = cellSize * 0.41f,
                            color = result.color,
                            startTimeMs = now + idx * 24L,
                            durationMs = 240L,
                            isLandingCorrect = true,
                            destBoardPos = tr to tc
                        )
                    )
                }
                startFlightLoop(eng, result.color)
                onMoveListener?.invoke()
            }
            is BeadMoveResult.TrayTransfer -> {
                val now = System.currentTimeMillis()
                for (idx in 0 until result.movedCount) {
                    val fromSlot = (result.startFromSlot - idx).coerceAtLeast(0)
                    val toSlot = result.startToSlot + idx
                    val (sx, sy) = traySlotCenter(result.fromTrayIndex, fromSlot)
                    val (ex, ey) = traySlotCenter(result.toTrayIndex, toSlot)
                    hiddenTraySlots.add(result.toTrayIndex to toSlot)
                    activeFlights.add(
                        FlyingBead(
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            radius = (tray0Rect.width() * 0.84f / 3f) * 0.38f,
                            color = result.color,
                            startTimeMs = now + idx * 20L,
                            durationMs = 200L,
                            isLandingCorrect = false,
                            destTraySlot = result.toTrayIndex to toSlot
                        )
                    )
                }
                startFlightLoop(eng)
                MiniGamesApplication.instance.soundManager.playBeadTray()
                onMoveListener?.invoke()
            }
            BeadMoveResult.SelectionChanged -> {
                if (eng.selectedBoardCells.isNotEmpty() || eng.selectedTrayIndex != -1) {
                    MiniGamesApplication.instance.soundManager.playBeadSelect()
                }
                invalidate()
            }
            BeadMoveResult.Invalid -> invalidate()
        }
    }

    private fun startFlightLoop(eng: BeadSortEngine, landedTargetColor: Int? = null) {
        flightAnimator?.cancel()
        val maxEndTime = activeFlights.maxOfOrNull { it.startTimeMs + it.durationMs } ?: System.currentTimeMillis()
        val totalDur = (maxEndTime - System.currentTimeMillis() + 30L).coerceAtLeast(150L)

        var landedSoundStep = 0
        var lastLandSoundMs = 0L

        flightAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = totalDur
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                val now = System.currentTimeMillis()
                for (fb in activeFlights) {
                    if (!fb.landed && now >= fb.startTimeMs + fb.durationMs) {
                        fb.landed = true
                        fb.destBoardPos?.let { hiddenBoardCells.remove(it) }
                        fb.destTraySlot?.let { hiddenTraySlots.remove(it) }
                        if (fb.isLandingCorrect) {
                            triggerSparkle(fb.endX, fb.endY, fb.color)
                            if (now - lastLandSoundMs >= 36L) {
                                MiniGamesApplication.instance.soundManager.playBeadPlace(landedSoundStep++)
                                lastLandSoundMs = now
                            }
                        }
                    }
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    for (fb in activeFlights) {
                        if (!fb.landed) {
                            fb.landed = true
                            fb.destBoardPos?.let { hiddenBoardCells.remove(it) }
                            fb.destTraySlot?.let { hiddenTraySlots.remove(it) }
                            if (fb.isLandingCorrect) {
                                triggerSparkle(fb.endX, fb.endY, fb.color)
                                if (landedSoundStep == 0) {
                                    MiniGamesApplication.instance.soundManager.playBeadPlace(landedSoundStep++)
                                }
                            }
                        }
                    }
                    activeFlights.clear()
                    hiddenBoardCells.clear()
                    hiddenTraySlots.clear()
                    invalidate()

                    if (eng.isWon) {
                        playVictoryCleanWave(eng)
                    } else {
                        if (landedTargetColor != null && eng.isColorCompleted(landedTargetColor)) {
                            playColorCompleteAnimation(eng, landedTargetColor)
                        }
                        if (!eng.hasAnyValidMove()) {
                            onDeadlockListener?.invoke()
                        }
                    }
                }
            })
            start()
        }
    }

    private fun playColorCompleteAnimation(eng: BeadSortEngine, color: Int) {
        colorCelebrateAnimator?.cancel()
        MiniGamesApplication.instance.soundManager.playColorComplete()
        celebratingColor = color
        colorCelebrateProgress = 0f

        val colorCells = eng.cells.filter { it.targetColor == color }
        val step = (colorCells.size / 8).coerceAtLeast(1)
        colorCells.filterIndexed { i, _ -> i % step == 0 }.take(8).forEachIndexed { idx, c ->
            postDelayed({
                if (isAttachedToWindow) {
                    val (cx, cy) = cellCenter(c.row, c.col)
                    triggerSparkle(cx, cy, color)
                }
            }, idx * 40L)
        }

        colorCelebrateAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 680L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                colorCelebrateProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    celebratingColor = 0
                    colorCelebrateProgress = 0f
                    invalidate()
                }
            })
            start()
        }
    }

    private fun playVictoryCleanWave(eng: BeadSortEngine) {
        victoryCleanAnimator?.cancel()
        colorCelebrateAnimator?.cancel()
        MiniGamesApplication.instance.soundManager.playStageClean()
        celebratingColor = 0
        victoryAnimating = true
        victoryCleanProgress = 0f

        val maxDiag = (eng.stage.gridWidth + eng.stage.gridHeight - 2).coerceAtLeast(1).toFloat()
        val sampleCells = eng.cells.filterIndexed { i, _ -> i % 6 == 0 }.take(26)
        for (c in sampleCells) {
            val delay = (((c.row + c.col) / maxDiag) * 750L).toLong().coerceAtLeast(0L)
            postDelayed({
                if (isAttachedToWindow) {
                    val (cx, cy) = cellCenter(c.row, c.col)
                    triggerSparkle(cx, cy, c.targetColor)
                }
            }, delay)
        }

        victoryCleanAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                victoryCleanProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    victoryAnimating = false
                    victoryCleanProgress = 0f
                    invalidate()
                    if (isAttachedToWindow) {
                        onVictoryListener?.invoke()
                    }
                }
            })
            start()
        }
    }

    fun triggerSparkle(cx: Float, cy: Float, accentColor: Int = BeadColors.GOLD) {
        val rng = java.util.Random()
        val particles = mutableListOf<SparkleParticle>()
        val colors = intArrayOf(
            BeadColors.BRAND_CYAN,
            BeadColors.GOLD,
            BeadColors.WHITE,
            accentColor
        )

        for (i in 0 until 8) {
            val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
            val speed = dp(35f + rng.nextFloat() * 55f)
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val color = colors[rng.nextInt(colors.size)]
            val size = dp(3.5f + rng.nextFloat() * 4f)
            val rot = rng.nextFloat() * 360f
            val rotSpeed = -180f + rng.nextFloat() * 360f
            particles.add(SparkleParticle(cx, cy, vx, vy, color, size, 1f, rot, rotSpeed))
        }

        val effect = SparkleEffect(cx, cy, particles)
        sparkleEffects.add(effect)

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                effect.progress = f
                val dt = 0.016f
                for (p in effect.particles) {
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.rotation += p.rotSpeed * dt
                    p.alpha = (1f - f).coerceIn(0f, 1f)
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    sparkleEffects.remove(effect)
                    invalidate()
                }
            })
            start()
        }
    }

    private fun shadeColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun lightenColor(color: Int, amount: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * amount).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * amount).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
