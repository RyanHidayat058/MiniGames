package com.ryan.minigames.game.sandbus

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class SandBusBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    var engine: SandBusEngine? = null
        set(value) {
            field = value
            if (value != null) {
                prepareSandBitmap(value.gridW, value.visibleH)
                computeLayout(width.toFloat(), height.toFloat())
            }
            activeCrash = null
            recoilBusId = -1
            recoilTime = 0f
            impactBurstTime = -1f
            roadFullShakeTime = 0f
            wonNotified = false
            lostNotified = false
            invalidate()
        }

    var onStateUpdated: (() -> Unit)? = null
    var onStageWon: (() -> Unit)? = null
    var onStageLost: (() -> Unit)? = null
    var onMagnetRequested: (() -> Unit)? = null
    var onRestartRequested: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    // Warm Tactile Editorial chrome palette
    private val ivory = 0xFFF9F4EA.toInt()
    private val oatSand = 0xFFE3D9C6.toInt()
    private val ink = 0xFF231E1A.toInt()
    private val umber = 0xFF5B5147.toInt()
    private val terracotta = 0xFFC45A3D.toInt()
    private val forest = 0xFF3A6E53.toInt()
    private val ochre = 0xFFD9A64C.toInt()
    private val asphaltDark = 0xFF332D28.toInt()
    private val asphaltMid = 0xFF433C36.toInt()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ink
    }
    private val bitmapPaint = Paint().apply {
        isFilterBitmap = false
        isDither = false
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    }

    // Reusable paths & rects (zero GC allocations during 60 FPS draw!)
    private val clipPath = Path()
    private val glassGlarePath = Path()
    private val chevronPath = Path()
    private val tmpRect = RectF()
    private val baseRect = RectF()
    private val roofRect = RectF()
    private val hopperRect = RectF()

    // 3 Vertical Zones
    private val sandTankRect = RectF()
    private val sandInnerRect = RectF()
    private val roadRect = RectF()
    private val statusRowRect = RectF()
    private val roadCountPillRect = RectF()
    private val extraSlotBtnRect = RectF()
    private val magnetBtnRect = RectF()
    private val restartBtnRect = RectF()
    private val parkingRect = RectF()
    private var parkCellSize = 0f
    private var parkLeft = 0f
    private var parkTop = 0f
    private val busStallPad: Float
        get() = if (parkCellSize > 0f) (parkCellSize * 0.105f).coerceIn(dp(1.6f), dp(3.6f)) else dp(3.4f)

    // 60 FPS 256x256 Fine-Dot Sand Pixel Buffer
    private var sandBitmap: Bitmap? = null
    private var pixelBuffer: IntArray = IntArray(0)
    private var pixelNoiseMask: ByteArray = ByteArray(0)

    // Real Drive-To-Blocker Collision & Recoil State
    private data class ActiveCrashAnim(
        val busId: Int,
        val blockerId: Int,
        val dir: BusDir,
        val contactDistPx: Float,
        val forwardDur: Float,
        val reverseDur: Float,
        val contactPxX: Float,
        val contactPxY: Float,
        var elapsed: Float = 0f,
        var hitTriggered: Boolean = false
    )

    private var activeCrash: ActiveCrashAnim? = null
    private var recoilBusId = -1
    private var recoilDir: BusDir = BusDir.UP
    private var recoilTime = 0f
    private var impactX = 0f
    private var impactY = 0f
    private var impactBurstTime = -1f
    private var roadFullShakeTime = 0f

    private var running = false
    private var lastFrameMs = 0L
    private var wonNotified = false
    private var lostNotified = false

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val now = System.currentTimeMillis()
            val dt = if (lastFrameMs == 0L) 0.016f else ((now - lastFrameMs) / 1000f).coerceIn(0.004f, 0.045f)
            lastFrameMs = now

            val eng = engine
            if (eng != null) {
                val (suctionSfx, fullSfx) = eng.stepSimulation(dt)
                if (suctionSfx) MiniGamesApplication.instance.soundManager.playSandBusSuction()
                if (fullSfx) MiniGamesApplication.instance.soundManager.playSandBusFull()

                stepAnimations(dt)
                onStateUpdated?.invoke()

                if (eng.isWon && !wonNotified) {
                    wonNotified = true
                    MiniGamesApplication.instance.soundManager.playSandBusWin()
                    onStageWon?.invoke()
                } else if (eng.isLost && !lostNotified) {
                    lostNotified = true
                    MiniGamesApplication.instance.soundManager.playSandBusLose()
                    onStageLost?.invoke()
                }
            }
            invalidate()
            postOnAnimation(this)
        }
    }

    private fun stepAnimations(dt: Float) {
        val crash = activeCrash
        if (crash != null) {
            crash.elapsed += dt
            if (!crash.hitTriggered && crash.elapsed >= crash.forwardDur) {
                crash.hitTriggered = true
                MiniGamesApplication.instance.soundManager.playSandBusBump()
                recoilBusId = crash.blockerId
                recoilDir = crash.dir
                recoilTime = 0.001f
                impactX = crash.contactPxX
                impactY = crash.contactPxY
                impactBurstTime = 0.001f
            }
            if (crash.elapsed >= crash.forwardDur + crash.reverseDur) {
                activeCrash = null
            }
        }

        if (recoilBusId >= 0) {
            recoilTime += dt
            if (recoilTime >= 0.24f) {
                recoilBusId = -1
                recoilTime = 0f
            }
        }

        if (impactBurstTime >= 0f) {
            impactBurstTime += dt
            if (impactBurstTime >= 0.22f) {
                impactBurstTime = -1f
            }
        }

        if (roadFullShakeTime > 0f) {
            roadFullShakeTime = (roadFullShakeTime - dt).coerceAtLeast(0f)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    fun startLoop() {
        if (running) return
        running = true
        lastFrameMs = System.currentTimeMillis()
        postOnAnimation(frameRunnable)
    }

    fun stopLoop() {
        running = false
        removeCallbacks(frameRunnable)
    }

    private fun prepareSandBitmap(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        if (sandBitmap?.width == w && sandBitmap?.height == h) return
        sandBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        pixelBuffer = IntArray(w * h)
        // 5-tone fine kinetic-sand micro-shimmer mask (0=base, 1=light, 2=shade, 3=sparkle, 4=deep)
        pixelNoiseMask = ByteArray(w * h) { idx ->
            var z = idx * 0x45D9F3B
            z = ((z ushr 16) xor z) * 0x45D9F3B
            z = (z ushr 16) xor z
            when (z and 15) {
                0, 1, 2 -> 1.toByte()
                3, 4, 5 -> 2.toByte()
                6 -> 3.toByte()
                7 -> 4.toByte()
                else -> 0.toByte()
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeLayout(w.toFloat(), h.toFloat())
    }

    private fun computeLayout(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val padH = dp(8f)
        val availW = w - padH * 2f

        // Fixed slim heights for the 1-Lane Straight Road + Status Strip (saves tons of vertical space!)
        val roadH = dp(46f)
        val statusH = dp(28f)
        val gapsH = dp(22f)

        // Split remaining vertical space generously between Sand Aquarium (square!) and Parking Grid
        val remainingH = (h - roadH - statusH - gapsH).coerceAtLeast(dp(220f))
        val tankSize = min(availW * 0.94f, remainingH * 0.46f)
        val tankLeft = (w - tankSize) * 0.5f
        val tankTop = dp(2f)
        sandTankRect.set(tankLeft, tankTop, tankLeft + tankSize, tankTop + tankSize)
        val tankPad = dp(4.5f)
        sandInnerRect.set(
            sandTankRect.left + tankPad,
            sandTankRect.top + tankPad,
            sandTankRect.right - tankPad,
            sandTankRect.bottom - tankPad
        )

        // Zone 2: 1-Lane Straight Highway hugging right below the Sand Aquarium bottom grate!
        val roadTop = sandTankRect.bottom + dp(6f)
        roadRect.set(sandTankRect.left, roadTop, sandTankRect.right, roadTop + roadH)

        // Slim Status Strip: [ Jalanan: X/5 ]  [ +1 SLOT ]  [ Magnet Icon ]  [ ↻ Restart Icon ]
        val statusTop = roadRect.bottom + dp(5f)
        statusRowRect.set(sandTankRect.left, statusTop, sandTankRect.right, statusTop + statusH)
        val gap = dp(5f)
        val iconBtnW = dp(32f)
        val slotBtnW = dp(68f)
        restartBtnRect.set(statusRowRect.right - iconBtnW, statusTop, statusRowRect.right, statusTop + statusH)
        magnetBtnRect.set(restartBtnRect.left - gap - iconBtnW, statusTop, restartBtnRect.left - gap, statusTop + statusH)
        extraSlotBtnRect.set(magnetBtnRect.left - gap - slotBtnW, statusTop, magnetBtnRect.left - gap, statusTop + statusH)
        roadCountPillRect.set(statusRowRect.left, statusTop, extraSlotBtnRect.left - gap, statusTop + statusH)

        // Zone 3: Spacious Parking Lot Grid
        val parkTopY = statusRowRect.bottom + dp(6f)
        val parkBottomY = h - dp(4f)
        parkingRect.set(padH, parkTopY, w - padH, parkBottomY)

        val eng = engine ?: return
        val rows = eng.config.parkingRows.coerceAtLeast(1)
        val cols = eng.config.parkingCols.coerceAtLeast(1)
        val innerPad = dp(10f)
        parkCellSize = min(
            (parkingRect.width() - innerPad * 2f) / cols,
            (parkingRect.height() - innerPad * 2f) / rows
        )
        parkLeft = parkingRect.centerX() - (cols * parkCellSize) * 0.5f
        parkTop = parkingRect.centerY() - (rows * parkCellSize) * 0.5f + dp(2f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return
        if (sandTankRect.isEmpty) computeLayout(width.toFloat(), height.toFloat())
        prepareSandBitmap(eng.gridW, eng.visibleH)

        drawSandTank(canvas, eng)
        drawStraightHighwayAndBuses(canvas, eng)
        drawSuctionStreams(canvas, eng)
        drawRoadStatusStrip(canvas, eng)
        drawParkingZone(canvas, eng)
    }

    // =========================================================================
    // ZONE 1: 256x256 FINE-DOT SAND AQUARIUM
    // =========================================================================
    private fun drawSandTank(canvas: Canvas, eng: SandBusEngine) {
        val r = dp(12f)
        // Hard offset shadow
        fillPaint.color = ink
        tmpRect.set(sandTankRect.left, sandTankRect.top + dp(3f), sandTankRect.right, sandTankRect.bottom + dp(3f))
        canvas.drawRoundRect(tmpRect, r, r, fillPaint)

        // Warm deep inner backdrop (visible once cavities open!)
        fillPaint.color = 0xFF2B2520.toInt()
        canvas.drawRoundRect(sandTankRect, r, r, fillPaint)

        // Render 256x256 fine sand grains to Bitmap via IntArray
        val bmp = sandBitmap
        if (bmp != null) {
            val w = eng.gridW
            val vh = eng.visibleH
            val topY = eng.totalH - vh
            val grid = eng.sandGrid
            val buf = pixelBuffer
            val noise = pixelNoiseMask

            for (vy in 0 until vh) {
                val srcOff = (topY + vy) * w
                val dstOff = vy * w
                for (x in 0 until w) {
                    val cId = grid[srcOff + x]
                    if (cId <= 0) {
                        buf[dstOff + x] = 0xFF2B2520.toInt()
                    } else {
                        val col = eng.colorSpec(cId)
                        buf[dstOff + x] = col.tone(noise[dstOff + x].toInt())
                    }
                }
            }
            bmp.setPixels(buf, 0, w, 0, 0, w, vh)

            canvas.save()
            clipPath.reset()
            clipPath.addRoundRect(sandInnerRect, dp(8f), dp(8f), Path.Direction.CW)
            canvas.clipPath(clipPath)
            canvas.drawBitmap(bmp, null, sandInnerRect, bitmapPaint)
            canvas.restore()
        }

        // Bottom dispenser grate teeth along the bottom lip of the aquarium
        fillPaint.color = ink
        val teethCount = 18
        val toothStep = sandInnerRect.width() / teethCount
        for (i in 0 until teethCount) {
            val tx = sandInnerRect.left + i * toothStep + toothStep * 0.35f
            canvas.drawRect(tx, sandTankRect.bottom - dp(3.5f), tx + toothStep * 0.30f, sandTankRect.bottom + dp(2f), fillPaint)
        }

        // Upper Buffer Stack indicator badge
        val bufCount = eng.bufferSandCount
        if (bufCount > 0) {
            val totalBufMax = ((eng.totalH - eng.visibleH).coerceAtLeast(1)) * eng.gridW
            val bufPct = ((bufCount * 100L) / totalBufMax).toInt().coerceIn(1, 100)
            val pillW = dp(112f)
            val pillH = dp(18f)
            val px = sandTankRect.right - pillW - dp(8f)
            val py = sandTankRect.top + dp(7f)
            fillPaint.color = ivory
            tmpRect.set(px, py, px + pillW, py + pillH)
            canvas.drawRoundRect(tmpRect, dp(9f), dp(9f), fillPaint)
            strokePaint.color = ink
            strokePaint.strokeWidth = dp(1.3f)
            canvas.drawRoundRect(tmpRect, dp(9f), dp(9f), strokePaint)
            textPaint.color = ink
            textPaint.textSize = dp(9f)
            canvas.drawText("▲ Cadangan Atas $bufPct%", tmpRect.centerX(), py + dp(12.5f), textPaint)
        }

        // Crisp Editorial Tank Frame
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(2.2f)
        canvas.drawRoundRect(sandTankRect, r, r, strokePaint)
    }

    // =========================================================================
    // ZONE 2: 1-LANE STRAIGHT HIGHWAY (LEFT -> RIGHT WRAP-AROUND)
    // =========================================================================
    private fun drawStraightHighwayAndBuses(canvas: Canvas, eng: SandBusEngine) {
        val r = dp(10f)
        // Shadow
        fillPaint.color = ink
        tmpRect.set(roadRect.left, roadRect.top + dp(2.5f), roadRect.right, roadRect.bottom + dp(2.5f))
        canvas.drawRoundRect(tmpRect, r, r, fillPaint)

        // Asphalt surface
        fillPaint.color = asphaltDark
        canvas.drawRoundRect(roadRect, r, r, fillPaint)

        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(roadRect, r, r, Path.Direction.CW)
        canvas.clipPath(clipPath)

        // Upper & lower road shoulder curbs
        fillPaint.color = asphaltMid
        canvas.drawRect(roadRect.left, roadRect.top, roadRect.right, roadRect.top + dp(4f), fillPaint)
        canvas.drawRect(roadRect.left, roadRect.bottom - dp(4f), roadRect.right, roadRect.bottom, fillPaint)

        // Dashed center highway markings + subtle right-pointing flow chevrons
        val dashW = dp(14f)
        val dashGap = dp(12f)
        var dx = roadRect.left + dp(8f)
        val midY = roadRect.centerY()
        fillPaint.color = 0x88E3C67A.toInt()
        while (dx < roadRect.right - dp(6f)) {
            canvas.drawRoundRect(dx, midY - dp(1.3f), min(dx + dashW, roadRect.right - dp(6f)), midY + dp(1.3f), dp(1f), dp(1f), fillPaint)
            dx += dashW + dashGap
        }

        // Draw compact, sleek 3D miniature buses driving Left -> Right!
        val roadW = roadRect.width()
        val busH = if (eng.maxDockCapacity >= 7) dp(14.5f) else dp(15.5f)
        val extrude = dp(4.2f)
        val busTop = roadRect.centerY() - busH * 0.5f + extrude * 0.45f
        for (rb in eng.roadBuses) {
            if (rb.frontX <= 0f || rb.rearX >= 1f) continue
            val bl = roadRect.left + rb.rearX * roadW
            val br = roadRect.left + rb.frontX * roadW
            draw3DBus(
                canvas = canvas,
                left = bl,
                top = busTop,
                right = br,
                bottom = busTop + busH,
                col = eng.colorSpec(rb.colorId),
                dir = BusDir.RIGHT,
                size = rb.size,
                fillRatio = rb.fillRatio,
                extrudePx = extrude,
                isOnRoad = true
            )
        }

        // Portal arch shadows on far left & far right edges of the highway
        fillPaint.color = 0x551A1613
        canvas.drawRect(roadRect.left, roadRect.top, roadRect.left + dp(6f), roadRect.bottom, fillPaint)
        canvas.drawRect(roadRect.right - dp(6f), roadRect.top, roadRect.right, roadRect.bottom, fillPaint)

        canvas.restore()

        // Road crisp border
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.8f)
        canvas.drawRoundRect(roadRect, r, r, strokePaint)
    }

    private fun drawSuctionStreams(canvas: Canvas, eng: SandBusEngine) {
        if (eng.suctionParticles.isEmpty()) return
        val roadW = roadRect.width()
        for (p in eng.suctionParticles) {
            val col = eng.colorSpec(p.colorId)
            val targetBus = eng.roadBuses.firstOrNull { it.busId == p.targetBusId }
            val targetNormX = (targetBus?.centerX ?: p.fallbackXNorm).coerceIn(0.03f, 0.97f)

            val sx = sandInnerRect.left + p.startXNorm * sandInnerRect.width()
            val sy = sandInnerRect.top + p.startYNorm * sandInnerRect.height()
            val ex = roadRect.left + targetNormX * roadW
            val ey = roadRect.centerY() - dp(3f) // straight into the compact 3D recessed roof hopper!

            val t = p.progress.coerceIn(0f, 1f)
            val px = sx + (ex - sx) * t
            val py = sy + (ey - sy) * (t * t)

            fillPaint.color = col.lightHex
            val rad = dp(2.1f) * (1.1f - 0.25f * t)
            canvas.drawCircle(px, py, rad, fillPaint)
            fillPaint.color = col.baseHex
            canvas.drawCircle(px, py - dp(1.5f), rad * 0.8f, fillPaint)
        }
    }

    private fun drawRoadStatusStrip(canvas: Canvas, eng: SandBusEngine) {
        val corner = dp(9f)
        val shakeX = if (roadFullShakeTime > 0f) sin(roadFullShakeTime * 55f) * dp(4f) else 0f

        // 1. Active Road Capacity Pill [ Jalanan: X / 5 Bus ] (turns Forest Green when 3.5x Auto Turbo kicks in!)
        val turbo = eng.isTurboMode
        val isFullCap = eng.activeRoadBusCount >= eng.unlockedDockSlots
        tmpRect.set(roadCountPillRect.left + shakeX, roadCountPillRect.top, roadCountPillRect.right + shakeX, roadCountPillRect.bottom)
        fillPaint.color = ink
        canvas.drawRoundRect(tmpRect.left, tmpRect.top + dp(2f), tmpRect.right, tmpRect.bottom + dp(2f), corner, corner, fillPaint)
        fillPaint.color = when {
            roadFullShakeTime > 0f -> terracotta
            turbo -> forest
            else -> ivory
        }
        canvas.drawRoundRect(tmpRect, corner, corner, fillPaint)
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.4f)
        canvas.drawRoundRect(tmpRect, corner, corner, strokePaint)

        textPaint.color = when {
            roadFullShakeTime > 0f || turbo -> ivory
            isFullCap -> terracotta
            else -> ink
        }
        textPaint.textSize = dp(10.5f)
        val statusText = if (turbo) {
            "⚡ Dipercepat 3.5× (${eng.activeRoadBusCount} Bus)"
        } else {
            "Jalanan: ${eng.activeRoadBusCount} / ${eng.unlockedDockSlots} Bus"
        }
        canvas.drawText(
            statusText,
            tmpRect.centerX(),
            tmpRect.centerY() + dp(3.8f),
            textPaint
        )

        // 2. [+1 SLOT] Button (supports 5+1 normal or 5+2 Special Stage!)
        val remainingExtra = (eng.maxDockCapacity - eng.unlockedDockSlots).coerceAtLeast(0)
        val locked = remainingExtra > 0
        fillPaint.color = ink
        canvas.drawRoundRect(extraSlotBtnRect.left, extraSlotBtnRect.top + dp(2f), extraSlotBtnRect.right, extraSlotBtnRect.bottom + dp(2f), corner, corner, fillPaint)
        fillPaint.color = if (locked) terracotta else oatSand
        canvas.drawRoundRect(extraSlotBtnRect, corner, corner, fillPaint)
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.4f)
        canvas.drawRoundRect(extraSlotBtnRect, corner, corner, strokePaint)

        textPaint.color = if (locked) ivory else umber
        textPaint.textSize = dp(9.2f)
        val slotBtnLabel = when {
            remainingExtra >= 2 -> "+1 SLOT ($remainingExtra)"
            remainingExtra == 1 -> "+1 SLOT"
            else -> "MAX ✓"
        }
        canvas.drawText(
            slotBtnLabel,
            extraSlotBtnRect.centerX(),
            extraSlotBtnRect.centerY() + dp(3.4f),
            textPaint
        )

        // 3. [Magnet Icon] compact button right next to [+1 SLOT]
        val magnetAvail = eng.magnetChargesLeft > 0 && !eng.isWon && !eng.isLost
        fillPaint.color = ink
        canvas.drawRoundRect(magnetBtnRect.left, magnetBtnRect.top + dp(2f), magnetBtnRect.right, magnetBtnRect.bottom + dp(2f), corner, corner, fillPaint)
        fillPaint.color = if (magnetAvail) terracotta else oatSand
        canvas.drawRoundRect(magnetBtnRect, corner, corner, fillPaint)
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.4f)
        canvas.drawRoundRect(magnetBtnRect, corner, corner, strokePaint)
        drawMagnetIcon(canvas, magnetBtnRect.centerX(), magnetBtnRect.centerY(), dp(6.8f), active = magnetAvail)

        // 4. [↻ Restart Icon] compact button on the far right (opens confirmation dialog!)
        fillPaint.color = ink
        canvas.drawRoundRect(restartBtnRect.left, restartBtnRect.top + dp(2f), restartBtnRect.right, restartBtnRect.bottom + dp(2f), corner, corner, fillPaint)
        fillPaint.color = ivory
        canvas.drawRoundRect(restartBtnRect, corner, corner, fillPaint)
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.4f)
        canvas.drawRoundRect(restartBtnRect, corner, corner, strokePaint)
        textPaint.color = ink
        textPaint.textSize = dp(14.5f)
        canvas.drawText("↻", restartBtnRect.centerX(), restartBtnRect.centerY() + dp(5f), textPaint)
    }

    private fun drawMagnetIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, active: Boolean) {
        val bodyCol = if (active) ivory else umber
        val tipCol = if (active) ochre else 0xFFB8AC9A.toInt()
        strokePaint.color = bodyCol
        strokePaint.strokeWidth = dp(2.7f)
        strokePaint.strokeCap = Paint.Cap.BUTT
        tmpRect.set(cx - r * 0.72f, cy - r * 0.55f, cx + r * 0.72f, cy + r * 0.85f)
        // U-arc opening upward
        canvas.drawArc(tmpRect, 0f, 180f, false, strokePaint)
        // Left & right vertical arms
        val lx = tmpRect.left
        val rx = tmpRect.right
        val midY = tmpRect.centerY()
        val topY = cy - r * 0.78f
        canvas.drawLine(lx, midY, lx, topY, strokePaint)
        canvas.drawLine(rx, midY, rx, topY, strokePaint)
        // Distinct magnetic pole tips at the top of both arms
        strokePaint.color = tipCol
        canvas.drawLine(lx, topY, lx, topY + r * 0.42f, strokePaint)
        canvas.drawLine(rx, topY, rx, topY + r * 0.42f, strokePaint)
    }

    // =========================================================================
    // ZONE 3: PARKING JAM LOT WITH 3D BUSES & REAL COLLISION / EXIT PHYSICS
    // =========================================================================
    private fun drawParkingZone(canvas: Canvas, eng: SandBusEngine) {
        val r = dp(14f)
        // Shadow
        fillPaint.color = ink
        tmpRect.set(parkingRect.left, parkingRect.top + dp(3f), parkingRect.right, parkingRect.bottom + dp(3f))
        canvas.drawRoundRect(tmpRect, r, r, fillPaint)

        // Warm asphalt-tinted parking deck
        fillPaint.color = oatSand
        canvas.drawRoundRect(parkingRect, r, r, fillPaint)

        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(parkingRect, r, r, Path.Direction.CW)
        canvas.clipPath(clipPath)

        val rows = eng.config.parkingRows
        val cols = eng.config.parkingCols
        // Crisp parking stall markings
        strokePaint.color = 0xFFC7BAA4.toInt()
        strokePaint.strokeWidth = dp(1f)
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val l = parkLeft + col * parkCellSize + dp(1.8f)
                val t = parkTop + row * parkCellSize + dp(1.8f)
                canvas.drawRoundRect(l, t, l + parkCellSize - dp(3.6f), t + parkCellSize - dp(3.6f), dp(5f), dp(5f), strokePaint)
            }
        }

        // Sort parked buses top-to-bottom (painter's order!) so 2.5D 3D roofs overlap naturally!
        val sortedBuses = eng.parkingBuses
            .filter { !it.removed }
            .sortedBy { it.row * 100 + it.col }

        for (bus in sortedBuses) {
            drawParkedOrMovingBus(canvas, eng, bus)
        }

        // Tactile collision shockwave ring right at the bumper contact point!
        if (impactBurstTime >= 0f) {
            val t = (impactBurstTime / 0.22f).coerceIn(0f, 1f)
            val rad = dp(6f) + t * dp(15f)
            strokePaint.color = Color.argb(((1f - t) * 230).toInt(), 0xF9, 0xF4, 0xEA)
            strokePaint.strokeWidth = dp(2.4f * (1f - t * 0.5f))
            canvas.drawCircle(impactX, impactY, rad, strokePaint)
        }

        canvas.restore()

        strokePaint.color = ink
        strokePaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(parkingRect, r, r, strokePaint)
    }

    private fun drawParkedOrMovingBus(canvas: Canvas, eng: SandBusEngine, bus: ParkingBus) {
        val pad = busStallPad
        var l = parkLeft + bus.col * parkCellSize + pad
        var t = parkTop + bus.row * parkCellSize + pad
        var r = parkLeft + (bus.col + if (bus.dir.isHorizontal) bus.length else 1) * parkCellSize - pad
        var b = parkTop + (bus.row + if (bus.dir.isHorizontal) 1 else bus.length) * parkCellSize - pad

        var shiftX = 0f
        var shiftY = 0f

        // 1. Exiting drive out of the parking lot onto the highway
        if (bus.exiting) {
            val px = bus.exitOffsetCells * parkCellSize
            shiftX += bus.dir.dc * px
            shiftY += bus.dir.dr * px
        }

        // 2. Active blocked bus driving forward until touching the blocking bus, then reversing back!
        val crash = activeCrash
        if (crash != null && crash.busId == bus.id) {
            val dist = if (crash.elapsed <= crash.forwardDur) {
                val u = (crash.elapsed / crash.forwardDur).coerceIn(0f, 1f)
                // Fast lunge into contact (ease-in)
                val eased = u * (1.35f - 0.35f * u)
                crash.contactDistPx * eased.coerceIn(0f, 1f)
            } else {
                val u = ((crash.elapsed - crash.forwardDur) / crash.reverseDur).coerceIn(0f, 1f)
                // Smooth ease-out reverse back to stall
                val inv = 1f - u
                crash.contactDistPx * (inv * inv)
            }
            shiftX += crash.dir.dc * dist
            shiftY += crash.dir.dr * dist
        }

        // 3. Blocking bus recoil jolt right when hit!
        if (bus.id == recoilBusId && recoilTime > 0f) {
            val u = (recoilTime / 0.24f).coerceIn(0f, 1f)
            val jolt = sin(u * Math.PI.toFloat()) * (1f - u * 0.4f) * dp(5f)
            shiftX += recoilDir.dc * jolt
            shiftY += recoilDir.dr * jolt
        }

        l += shiftX; r += shiftX
        t += shiftY; b += shiftY

        val extrude = (parkCellSize * 0.16f).coerceIn(dp(3.0f), dp(5.2f))
        draw3DBus(
            canvas = canvas,
            left = l,
            top = t,
            right = r,
            bottom = b,
            col = eng.colorSpec(bus.colorId),
            dir = bus.dir,
            size = bus.size,
            fillRatio = 0f,
            extrudePx = extrude,
            isOnRoad = false
        )
    }

    // =========================================================================
    // 2.5D / 3D EXTRUDED PERSPECTIVE BUS RENDERER (3 SIZES x 4 DIRECTIONS)
    // =========================================================================
    private fun draw3DBus(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        col: SandColorSpec,
        dir: BusDir,
        size: BusSize,
        fillRatio: Float,
        extrudePx: Float,
        isOnRoad: Boolean
    ) {
        baseRect.set(left, top, right, bottom)
        roofRect.set(left, top - extrudePx, right, bottom - extrudePx)
        val bw = baseRect.width()
        val bh = baseRect.height()
        if (bw <= 2f || bh <= 2f) return
        val rad = (min(bw, bh) * 0.22f).coerceIn(dp(4f), dp(9f))

        // 1. Ground contact shadow on asphalt
        fillPaint.color = 0x4A18130F
        tmpRect.set(baseRect.left + dp(1.5f), baseRect.top + dp(2.5f), baseRect.right + dp(1.5f), baseRect.bottom + dp(3.2f))
        canvas.drawRoundRect(tmpRect, rad, rad, fillPaint)

        // 2. Protruding Tires for Vertical Buses (UP / DOWN)
        if (!dir.isHorizontal) {
            val wheelCount = size.wheelPairs
            val wThick = dp(2.6f)
            val wLen = (bh / (wheelCount * 2.1f)).coerceIn(dp(6f), dp(12f))
            for (i in 0 until wheelCount) {
                val frac = (i + 0.5f) / wheelCount
                val wy = baseRect.top + bh * (0.16f + frac * 0.68f) - wLen * 0.5f
                fillPaint.color = 0xFF1E1B18.toInt()
                canvas.drawRoundRect(baseRect.left - wThick, wy, baseRect.left + dp(1f), wy + wLen, dp(2f), dp(2f), fillPaint)
                canvas.drawRoundRect(baseRect.right - dp(1f), wy, baseRect.right + wThick, wy + wLen, dp(2f), dp(2f), fillPaint)
            }
        } else {
            // Far-side tire tips peeking slightly above top edge
            val wheelCount = size.wheelPairs
            val wRad = (bh * 0.22f).coerceIn(dp(3.5f), dp(6.5f))
            fillPaint.color = 0xFF1E1B18.toInt()
            for (i in 0 until wheelCount) {
                val wx = wheelXForHorizontal(baseRect, dir, size, i)
                canvas.drawCircle(wx, roofRect.top + dp(1f), wRad * 0.7f, fillPaint)
            }
        }

        // 3. 3D Extruded Vertical Side / Front / Rear Hull Wall (connecting roofRect down to baseRect)
        tmpRect.set(baseRect.left, roofRect.top, baseRect.right, baseRect.bottom)
        fillPaint.color = col.deepHex
        canvas.drawRoundRect(tmpRect, rad, rad, fillPaint)

        // Mid-tone 3D wall shading band
        fillPaint.color = col.shadeHex
        canvas.drawRoundRect(baseRect.left, roofRect.top + rad * 0.5f, baseRect.right, baseRect.bottom - dp(2.2f), rad * 0.8f, rad * 0.8f, fillPaint)

        // 4. Direction-Specific 3D Side Windows, Bumpers, Grilles, Headlights & Taillights on the 3D Wall!
        when (dir) {
            BusDir.RIGHT, BusDir.LEFT -> {
                val facingRight = dir == BusDir.RIGHT
                // Side passenger window strip along the visible 3D side wall!
                val winTop = roofRect.bottom - extrudePx * 0.35f
                val winBot = baseRect.bottom - extrudePx * 0.35f
                if (winBot - winTop > dp(2.5f)) {
                    val winCount = size.gridCells + 1
                    val startPad = if (facingRight) bw * 0.10f else bw * 0.16f
                    val endPad = if (facingRight) bw * 0.16f else bw * 0.10f
                    val span = (bw - startPad - endPad).coerceAtLeast(dp(8f))
                    val gap = dp(2f)
                    val paneW = ((span - gap * (winCount - 1)) / winCount).coerceAtLeast(dp(3f))
                    for (wIdx in 0 until winCount) {
                        val wl = baseRect.left + startPad + wIdx * (paneW + gap)
                        fillPaint.color = 0xFF23303D.toInt()
                        canvas.drawRoundRect(wl, winTop, wl + paneW, winBot, dp(1.5f), dp(1.5f), fillPaint)
                    }
                }
                // Glowing Front Headlight & Red Rear Taillight on the lower corners
                val frontX = if (facingRight) baseRect.right - dp(3.5f) else baseRect.left + dp(0.8f)
                val rearX = if (facingRight) baseRect.left + dp(0.8f) else baseRect.right - dp(3.5f)
                fillPaint.color = 0xFFFFF0A8.toInt()
                canvas.drawRoundRect(frontX, baseRect.bottom - extrudePx * 0.95f, frontX + dp(2.8f), baseRect.bottom - dp(1.2f), dp(1.2f), dp(1.2f), fillPaint)
                fillPaint.color = 0xFFFF3B30.toInt()
                canvas.drawRoundRect(rearX, baseRect.bottom - extrudePx * 0.95f, rearX + dp(2.5f), baseRect.bottom - dp(1.2f), dp(1.2f), dp(1.2f), fillPaint)

                // Near-side 3D Wheels + Silver Wheel Rims on the asphalt!
                val wRad = (extrudePx * 0.72f + bh * 0.08f).coerceIn(dp(3.8f), dp(6.8f))
                val wy = baseRect.bottom - wRad * 0.42f
                for (i in 0 until size.wheelPairs) {
                    val wx = wheelXForHorizontal(baseRect, dir, size, i)
                    // Dark wheel arch housing
                    fillPaint.color = 0xFF161311.toInt()
                    canvas.drawCircle(wx, wy - dp(0.5f), wRad + dp(1.1f), fillPaint)
                    // Rubber tire
                    fillPaint.color = 0xFF24201D.toInt()
                    canvas.drawCircle(wx, wy, wRad, fillPaint)
                    // Metallic silver rim
                    fillPaint.color = 0xFFDCD5C7.toInt()
                    canvas.drawCircle(wx, wy, wRad * 0.52f, fillPaint)
                    // Center axle hub
                    fillPaint.color = 0xFF3A342F.toInt()
                    canvas.drawCircle(wx, wy, wRad * 0.20f, fillPaint)
                }
            }
            BusDir.DOWN -> {
                // 3D Front Cab Face at bottom wall: Chrome bumper + dark grille + 2 glowing headlights!
                val faceTop = roofRect.bottom - dp(1f)
                val faceBot = baseRect.bottom
                fillPaint.color = 0xFFD8D0C2.toInt()
                canvas.drawRoundRect(baseRect.left + bw * 0.12f, faceBot - dp(2.2f), baseRect.right - bw * 0.12f, faceBot - dp(0.5f), dp(1f), dp(1f), fillPaint)
                fillPaint.color = 0xFF221E1B.toInt()
                canvas.drawRoundRect(baseRect.left + bw * 0.28f, faceTop + dp(1.2f), baseRect.right - bw * 0.28f, faceBot - dp(2.2f), dp(1.2f), dp(1.2f), fillPaint)
                // Left & Right Glowing Headlights
                fillPaint.color = 0xFFFFF0A8.toInt()
                val hlW = (bw * 0.18f).coerceAtLeast(dp(3.5f))
                canvas.drawRoundRect(baseRect.left + bw * 0.08f, faceTop + dp(1f), baseRect.left + bw * 0.08f + hlW, faceBot - dp(2f), dp(1.5f), dp(1.5f), fillPaint)
                canvas.drawRoundRect(baseRect.right - bw * 0.08f - hlW, faceTop + dp(1f), baseRect.right - bw * 0.08f, faceBot - dp(2f), dp(1.5f), dp(1.5f), fillPaint)
            }
            BusDir.UP -> {
                // 3D Rear Face at bottom wall: Engine louvers + 2 bright red brake taillights!
                val faceTop = roofRect.bottom - dp(1f)
                val faceBot = baseRect.bottom
                fillPaint.color = 0xFF2A2420.toInt()
                canvas.drawRoundRect(baseRect.left + bw * 0.26f, faceTop + dp(1.2f), baseRect.right - bw * 0.26f, faceBot - dp(1.8f), dp(1f), dp(1f), fillPaint)
                fillPaint.color = 0xFFFF3B30.toInt()
                val tlW = (bw * 0.18f).coerceAtLeast(dp(3.5f))
                canvas.drawRoundRect(baseRect.left + bw * 0.08f, faceTop + dp(1.2f), baseRect.left + bw * 0.08f + tlW, faceBot - dp(1.8f), dp(1.4f), dp(1.4f), fillPaint)
                canvas.drawRoundRect(baseRect.right - bw * 0.08f - tlW, faceTop + dp(1.2f), baseRect.right - bw * 0.08f, faceBot - dp(1.8f), dp(1.4f), dp(1.4f), fillPaint)
            }
        }

        // Crisp outer contour around the entire 3D extruded hull
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.5f)
        tmpRect.set(baseRect.left, roofRect.top, baseRect.right, baseRect.bottom)
        canvas.drawRoundRect(tmpRect, rad, rad, strokePaint)

        // 5. Elevated 3D Roof Deck + Top Specular Paint Highlight
        fillPaint.color = col.baseHex
        canvas.drawRoundRect(roofRect, rad, rad, fillPaint)
        fillPaint.color = col.lightHex
        canvas.drawRoundRect(
            roofRect.left + dp(2f),
            roofRect.top + dp(1.5f),
            roofRect.right - dp(2f),
            roofRect.top + roofRect.height() * 0.36f,
            rad * 0.75f,
            rad * 0.75f,
            fillPaint
        )

        // Side Mirrors protruding from front cab corners
        fillPaint.color = col.deepHex
        val mirSize = dp(2.4f)
        when (dir) {
            BusDir.DOWN -> {
                val my = roofRect.bottom - bh * 0.20f
                canvas.drawRoundRect(roofRect.left - mirSize, my, roofRect.left + dp(0.5f), my + dp(3.5f), dp(1f), dp(1f), fillPaint)
                canvas.drawRoundRect(roofRect.right - dp(0.5f), my, roofRect.right + mirSize, my + dp(3.5f), dp(1f), dp(1f), fillPaint)
            }
            BusDir.UP -> {
                val my = roofRect.top + bh * 0.14f
                canvas.drawRoundRect(roofRect.left - mirSize, my, roofRect.left + dp(0.5f), my + dp(3.5f), dp(1f), dp(1f), fillPaint)
                canvas.drawRoundRect(roofRect.right - dp(0.5f), my, roofRect.right + mirSize, my + dp(3.5f), dp(1f), dp(1f), fillPaint)
            }
            BusDir.RIGHT -> {
                val mx = roofRect.right - bw * 0.16f
                canvas.drawRoundRect(mx, roofRect.top - mirSize * 0.8f, mx + dp(3.2f), roofRect.top + dp(0.5f), dp(1f), dp(1f), fillPaint)
            }
            BusDir.LEFT -> {
                val mx = roofRect.left + bw * 0.16f - dp(3.2f)
                canvas.drawRoundRect(mx, roofRect.top - mirSize * 0.8f, mx + dp(3.2f), roofRect.top + dp(0.5f), dp(1f), dp(1f), fillPaint)
            }
        }

        // 6. Wrap-Around Tinted Glass Windshield + Diagonal Sky Glare
        val wsRect = tmpRect
        when (dir) {
            BusDir.UP -> wsRect.set(roofRect.left + bw * 0.13f, roofRect.top + dp(2.5f), roofRect.right - bw * 0.13f, roofRect.top + bh * 0.18f)
            BusDir.DOWN -> wsRect.set(roofRect.left + bw * 0.12f, roofRect.bottom - bh * 0.21f, roofRect.right - bw * 0.12f, roofRect.bottom - dp(2.2f))
            BusDir.LEFT -> wsRect.set(roofRect.left + dp(2.2f), roofRect.top + bh * 0.13f, roofRect.left + bw * 0.20f, roofRect.bottom - bh * 0.13f)
            BusDir.RIGHT -> wsRect.set(roofRect.right - bw * 0.20f, roofRect.top + bh * 0.13f, roofRect.right - dp(2.2f), roofRect.bottom - bh * 0.13f)
        }
        fillPaint.color = 0xFF233240.toInt()
        canvas.drawRoundRect(wsRect, dp(3f), dp(3f), fillPaint)
        // Specular diagonal glass sheen
        fillPaint.color = 0x66D6ECFA
        glassGlarePath.reset()
        glassGlarePath.moveTo(wsRect.left + wsRect.width() * 0.15f, wsRect.top + dp(1f))
        glassGlarePath.lineTo(wsRect.left + wsRect.width() * 0.48f, wsRect.top + dp(1f))
        glassGlarePath.lineTo(wsRect.left + wsRect.width() * 0.28f, wsRect.bottom - dp(1f))
        glassGlarePath.lineTo(wsRect.left + wsRect.width() * 0.05f, wsRect.bottom - dp(1f))
        glassGlarePath.close()
        canvas.drawPath(glassGlarePath, fillPaint)

        // 7. Deep 3D Recessed Sand Cargo Bay on the Roof!
        when (dir) {
            BusDir.RIGHT -> hopperRect.set(roofRect.left + bw * 0.12f, roofRect.top + bh * 0.18f, roofRect.right - bw * 0.26f, roofRect.bottom - bh * 0.18f)
            BusDir.LEFT -> hopperRect.set(roofRect.left + bw * 0.26f, roofRect.top + bh * 0.18f, roofRect.right - bw * 0.12f, roofRect.bottom - bh * 0.18f)
            BusDir.UP -> hopperRect.set(roofRect.left + bw * 0.18f, roofRect.top + bh * 0.24f, roofRect.right - bw * 0.18f, roofRect.bottom - bh * 0.12f)
            BusDir.DOWN -> hopperRect.set(roofRect.left + bw * 0.18f, roofRect.top + bh * 0.12f, roofRect.right - bw * 0.18f, roofRect.bottom - bh * 0.26f)
        }

        if (hopperRect.width() > dp(5f) && hopperRect.height() > dp(5f)) {
            val hRad = dp(3.5f)
            // Deep recessed dark floor
            fillPaint.color = 0xFF28221D.toInt()
            canvas.drawRoundRect(hopperRect, hRad, hRad, fillPaint)
            // Inner top-wall 3D shadow rim (creates unmistakable sunken depth!)
            fillPaint.color = 0xFF171310.toInt()
            canvas.drawRoundRect(hopperRect.left, hopperRect.top, hopperRect.right, min(hopperRect.bottom, hopperRect.top + dp(3f)), hRad, hRad, fillPaint)

            // Live 3D Mounded Sand Filling inside the recessed cargo bay!
            if (fillRatio > 0.01f) {
                canvas.save()
                clipPath.reset()
                clipPath.addRoundRect(hopperRect, hRad, hRad, Path.Direction.CW)
                canvas.clipPath(clipPath)

                val fillW = hopperRect.width() * fillRatio.coerceIn(0f, 1f)
                fillPaint.color = col.baseHex
                canvas.drawRect(hopperRect.left, hopperRect.top, hopperRect.left + fillW, hopperRect.bottom, fillPaint)
                // Bright sand dune crest & sparkle granules inside the cargo bay
                fillPaint.color = col.sparkleHex
                canvas.drawRoundRect(
                    hopperRect.left + dp(1f),
                    hopperRect.centerY() - hopperRect.height() * 0.26f,
                    hopperRect.left + fillW - dp(1f),
                    hopperRect.centerY() + hopperRect.height() * 0.18f,
                    dp(2f),
                    dp(2f),
                    fillPaint
                )
                canvas.restore()
            } else if (!isOnRoad) {
                // Sleek directional chevron inside/near cab so player reads parked direction effortlessly
                val cx = hopperRect.centerX()
                val cy = hopperRect.centerY()
                val cs = (min(hopperRect.width(), hopperRect.height()) * 0.34f).coerceIn(dp(3.2f), dp(6f))
                chevronPath.reset()
                when (dir) {
                    BusDir.UP -> {
                        chevronPath.moveTo(cx, cy - cs)
                        chevronPath.lineTo(cx + cs, cy + cs * 0.6f)
                        chevronPath.lineTo(cx - cs, cy + cs * 0.6f)
                    }
                    BusDir.DOWN -> {
                        chevronPath.moveTo(cx, cy + cs)
                        chevronPath.lineTo(cx + cs, cy - cs * 0.6f)
                        chevronPath.lineTo(cx - cs, cy - cs * 0.6f)
                    }
                    BusDir.LEFT -> {
                        chevronPath.moveTo(cx - cs, cy)
                        chevronPath.lineTo(cx + cs * 0.6f, cy - cs)
                        chevronPath.lineTo(cx + cs * 0.6f, cy + cs)
                    }
                    BusDir.RIGHT -> {
                        chevronPath.moveTo(cx + cs, cy)
                        chevronPath.lineTo(cx - cs * 0.6f, cy - cs)
                        chevronPath.lineTo(cx - cs * 0.6f, cy + cs)
                    }
                }
                chevronPath.close()
                fillPaint.color = ivory
                canvas.drawPath(chevronPath, fillPaint)
            }

            // Recessed hopper rim bevel
            strokePaint.color = ink
            strokePaint.strokeWidth = dp(1f)
            canvas.drawRoundRect(hopperRect, hRad, hRad, strokePaint)
        }

        // Crisp 3D roof outline
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.2f)
        canvas.drawRoundRect(roofRect, rad, rad, strokePaint)
    }

    private fun wheelXForHorizontal(rect: RectF, dir: BusDir, size: BusSize, index: Int): Float {
        val w = rect.width()
        val facingRight = dir == BusDir.RIGHT
        return if (size == BusSize.LARGE) {
            // 3 axles: 1 front steering axle + twin rear dual-axles!
            val relFromRear = when (index) {
                0 -> 0.16f
                1 -> 0.31f
                else -> 0.80f
            }
            if (facingRight) rect.left + w * relFromRear else rect.right - w * relFromRear
        } else {
            val relFromRear = if (index == 0) 0.21f else 0.78f
            if (facingRight) rect.left + w * relFromRear else rect.right - w * relFromRear
        }
    }

    // =========================================================================
    // TOUCH INPUT & EXACT COLLISION LAUNCHER
    // =========================================================================
    private var downX = 0f
    private var downY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (abs(event.x - downX) < dp(18f) && abs(event.y - downY) < dp(18f)) {
                    handleTap(event.x, event.y, eng)
                }
                return true
            }
        }
        return true
    }

    private fun handleTap(x: Float, y: Float, eng: SandBusEngine) {
        // 1. Tap [+1 SLOT], [Magnet], or [↻ Restart] on the road status strip
        if (eng.unlockedDockSlots < eng.maxDockCapacity && extraSlotBtnRect.contains(x, y)) {
            if (eng.unlockExtraDockSlot()) {
                MiniGamesApplication.instance.soundManager.playSandBusFull()
                onStateUpdated?.invoke()
                invalidate()
            }
            return
        }
        if (magnetBtnRect.contains(x, y)) {
            onMagnetRequested?.invoke()
            return
        }
        if (restartBtnRect.contains(x, y)) {
            onRestartRequested?.invoke()
            return
        }

        // 2. Tap a bus in the Parking Jam grid
        if (parkingRect.contains(x, y) && parkCellSize > 0f) {
            // Ignore tapping a bus if a crash animation is already playing on that exact bus
            val col = ((x - parkLeft) / parkCellSize).toInt()
            val row = ((y - parkTop) / parkCellSize).toInt()
            val tappedBus = eng.parkingBuses.firstOrNull {
                !it.removed && !it.exiting && (row to col) in it.occupiedCells()
            } ?: return

            if (activeCrash?.busId == tappedBus.id) return

            when (val outcome = eng.tapBus(tappedBus.id)) {
                is SandBusTapOutcome.Launched -> {
                    MiniGamesApplication.instance.soundManager.playSandBusTap()
                    onStateUpdated?.invoke()
                    invalidate()
                }
                is SandBusTapOutcome.BlockedCrash -> {
                    val info = outcome.crash
                    // Exact pixel distance from tappedBus's front bumper to blocker's body wall!
                    val contactDistPx = info.freeCells * parkCellSize + busStallPad * 2f
                    val fwdDur = (0.085f + info.freeCells * 0.042f).coerceIn(0.085f, 0.30f)
                    val revDur = (fwdDur * 1.15f).coerceIn(0.10f, 0.34f)
                    val cx = parkLeft + info.contactGridCol * parkCellSize
                    val cy = parkTop + info.contactGridRow * parkCellSize - dp(2.5f)
                    activeCrash = ActiveCrashAnim(
                        busId = info.busId,
                        blockerId = info.blockerId,
                        dir = info.dir,
                        contactDistPx = contactDistPx,
                        forwardDur = fwdDur,
                        reverseDur = revDur,
                        contactPxX = cx,
                        contactPxY = cy
                    )
                    invalidate()
                }
                SandBusTapOutcome.RoadFull -> {
                    roadFullShakeTime = 0.35f
                    MiniGamesApplication.instance.soundManager.playSandBusBump()
                    invalidate()
                }
                SandBusTapOutcome.Ignored -> Unit
            }
        }
    }
}
