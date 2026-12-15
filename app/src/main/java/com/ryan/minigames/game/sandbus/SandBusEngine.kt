package com.ryan.minigames.game.sandbus

import kotlin.math.max
import kotlin.math.min

class SandBusEngine(initialStage: Int = 1) {

    companion object {
        const val SUCTION_ROWS = 7
        const val ROAD_SPEED = 0.45f      // Normalized road widths per second (~2.2s across tank)
        const val SAFE_BUS_GAP = 0.022f   // Minimum normalized gap between buses on the 1-lane road
        const val PHYSICS_SUBSTEPS = 5    // 5 sub-steps/frame -> crisp 300 rows/sec fall speed at 256x256
    }

    var stageNumber: Int = normalizeStage(initialStage)
        private set
    lateinit var config: SandBusStageConfig
        private set
    private val paletteById = Array<SandColorSpec?>(8) { null }

    private fun normalizeStage(number: Int): Int =
        if (SandBusStages.isSpecialStage(number)) number else number.coerceIn(1, SandBusStages.TOTAL_STAGES)

    fun colorSpec(colorId: Byte): SandColorSpec =
        paletteById.getOrNull(colorId.toInt())
            ?: SandBusColor.fromId(colorId)?.toSpec()
            ?: SandBusColor.RED.toSpec()

    // Sand grid: index = y * gridW + x; y = 0 is top of upper buffer, y = totalH - 1 is bottom grate
    var sandGrid: ByteArray = ByteArray(0)
        private set
    var gridW: Int = SandBusStages.GRID_W
        private set
    var visibleH: Int = SandBusStages.VISIBLE_H
        private set
    var totalH: Int = SandBusStages.VISIBLE_H
        private set

    // O(1) physics & color tracking arrays (zero lag on 256x896 grids!)
    private var rowEmptyCount: IntArray = IntArray(0)
    private var highestEmptyY: Int = 0
    private val colorRemainingCounts = IntArray(8)
    private var rngState: Int = 0x5A17D3B5

    var initialSandCount: Int = 0
        private set
    var remainingSandCount: Int = 0
        private set

    val parkingBuses: MutableList<ParkingBus> = mutableListOf()

    // 5 + 1 (normal) or 5 + 2 (Special Stage) Active Road Capacity
    val maxDockCapacity: Int
        get() = if (::config.isInitialized) config.maxRoadSlots else 6
    var unlockedDockSlots: Int = 5
        private set

    // Buses actively driving Left -> Right on the 1-lane straight highway
    val roadBuses: MutableList<RoadBus> = mutableListOf()

    // Total slots currently occupied (buses on road + buses mid-drive exiting parking lot)
    val activeRoadBusCount: Int
        get() = roadBuses.size + parkingBuses.count { it.exiting && !it.removed }

    // Auto 3.5x Turbo Mode once no parked buses remain waiting in the lot (win is 100% guaranteed!)
    val isTurboMode: Boolean
        get() = !isWon && !isLost && parkingBuses.none { !it.removed && !it.exiting } && activeRoadBusCount > 0

    // Per-stage assist tracking (overwritten cleanly on win in GamePreferences!)
    var usedExtraSlot: Boolean = false
        private set
    var usedBooster: Boolean = false
        private set
    var magnetChargesLeft: Int = 1
        private set

    var isWon: Boolean = false
        private set
    var isLost: Boolean = false
        private set
    var movesCount: Int = 0
        private set

    // Active short-range sand droplets pouring from bottom grate into moving bus hoppers
    val suctionParticles: MutableList<SandSuctionParticle> = mutableListOf()

    private var suctionCooldownTicks = 0
    private var lossCheckStuckTicks = 0
    private var anySuctionThisTick = false

    val progressPercent: Int
        get() = if (initialSandCount <= 0) 100 else ((((initialSandCount - remainingSandCount).toLong() * 100L) / initialSandCount).toInt()).coerceIn(0, 100)

    val bufferSandCount: Int
        get() {
            val visibleTopY = totalH - visibleH
            if (visibleTopY <= 0) return 0
            val totalBufferCells = visibleTopY * gridW
            var emptyInBuffer = 0
            for (y in 0 until visibleTopY) {
                emptyInBuffer += rowEmptyCount[y]
            }
            return (totalBufferCells - emptyInBuffer).coerceAtLeast(0)
        }

    init {
        loadStage(stageNumber)
    }

    fun loadStage(number: Int) {
        stageNumber = normalizeStage(number)
        config = SandBusStages.generateStage(stageNumber)
        paletteById.fill(null)
        for (spec in config.colorPalette) {
            val idx = spec.id.toInt()
            if (idx in paletteById.indices) paletteById[idx] = spec
        }
        gridW = config.gridWidth
        visibleH = config.visibleHeight
        totalH = config.totalHeight
        sandGrid = config.sandGrid.copyOf()

        rowEmptyCount = IntArray(totalH)
        colorRemainingCounts.fill(0)
        highestEmptyY = totalH
        var totalFilled = 0

        for (y in 0 until totalH) {
            val off = y * gridW
            var empties = 0
            for (x in 0 until gridW) {
                val c = sandGrid[off + x].toInt()
                if (c <= 0) {
                    empties++
                } else {
                    totalFilled++
                    if (c in colorRemainingCounts.indices) colorRemainingCounts[c]++
                }
            }
            rowEmptyCount[y] = empties
            if (empties > 0 && y < highestEmptyY) highestEmptyY = y
        }

        initialSandCount = totalFilled
        remainingSandCount = totalFilled
        rngState = 0x3C6EF372 xor (stageNumber * 7919)

        parkingBuses.clear()
        parkingBuses.addAll(config.buses.map {
            it.copy(removed = false, exiting = false, exitOffsetCells = 0f, exitTargetCells = 0f)
        })
        roadBuses.clear()
        suctionParticles.clear()

        unlockedDockSlots = config.initialRoadSlots
        usedExtraSlot = false
        usedBooster = false
        magnetChargesLeft = 1
        isWon = false
        isLost = false
        movesCount = 0
        lossCheckStuckTicks = 0
    }

    fun unlockExtraDockSlot(): Boolean {
        if (isWon || isLost || unlockedDockSlots >= maxDockCapacity) return false
        unlockedDockSlots++
        usedExtraSlot = true
        lossCheckStuckTicks = 0
        return true
    }

    private fun buildParkingOccupancyGrid(): Array<IntArray> {
        val grid = Array(config.parkingRows) { IntArray(config.parkingCols) }
        for (b in parkingBuses) {
            if (!b.removed && !b.exiting) {
                for ((r, c) in b.occupiedCells()) {
                    if (r in 0 until config.parkingRows && c in 0 until config.parkingCols) {
                        grid[r][c] = b.id
                    }
                }
            }
        }
        return grid
    }

    fun canBusExit(bus: ParkingBus): Boolean {
        if (bus.removed || bus.exiting) return false
        val grid = buildParkingOccupancyGrid()
        return SandBusStages.findBlockingBus(bus, grid, config.parkingRows, config.parkingCols) == null
    }

    fun inspectBusBlock(bus: ParkingBus): BlockedCrashInfo? {
        if (bus.removed || bus.exiting) return null
        val grid = buildParkingOccupancyGrid()
        return SandBusStages.findBlockingBus(bus, grid, config.parkingRows, config.parkingCols)
    }

    /**
     * Taps a parked bus:
     * - If blocked by another bus -> returns BlockedCrash with exact travel cells & blockerId!
     * - If unobstructed but road is at max capacity -> returns RoadFull!
     * - If unobstructed & road has room -> starts smooth exit drive onto the 1-lane highway!
     */
    fun tapBus(busId: Int): SandBusTapOutcome {
        if (isWon || isLost) return SandBusTapOutcome.Ignored
        val bus = parkingBuses.firstOrNull { it.id == busId && !it.removed && !it.exiting }
            ?: return SandBusTapOutcome.Ignored

        val crash = inspectBusBlock(bus)
        if (crash != null) {
            return SandBusTapOutcome.BlockedCrash(crash)
        }

        if (activeRoadBusCount >= unlockedDockSlots) {
            return SandBusTapOutcome.RoadFull
        }

        bus.exiting = true
        bus.exitOffsetCells = 0f
        bus.exitTargetCells = when (bus.dir) {
            BusDir.UP -> (bus.row + bus.length + 0.4f)
            BusDir.DOWN -> ((config.parkingRows - bus.row) + 0.4f)
            BusDir.LEFT -> (bus.col + bus.length + 0.4f)
            BusDir.RIGHT -> ((config.parkingCols - bus.col) + 0.4f)
        }.coerceAtLeast(1.2f)

        movesCount++
        lossCheckStuckTicks = 0
        return SandBusTapOutcome.Launched(bus.id)
    }

    private fun spawnBusOnRoad(bus: ParkingBus) {
        val widthScale = if (maxDockCapacity >= 7) 0.85f else 1f
        val halfW = bus.size.roadWidthNorm * widthScale * 0.5f
        val leftmostRear = roadBuses.minOfOrNull { it.rearX } ?: Float.POSITIVE_INFINITY
        val entryCenterX = min(-halfW, leftmostRear - SAFE_BUS_GAP - halfW)
        roadBuses.add(
            RoadBus(
                busId = bus.id,
                colorId = bus.colorId,
                size = bus.size,
                capacity = bus.capacity,
                centerX = entryCenterX,
                widthScale = widthScale
            )
        )
    }

    /**
     * Magnet Booster (1x/stage): forcefully pulls matching sand from ANYWHERE in the visible
     * 256x256 tank into active road buses. Marks `usedBooster = true`.
     */
    fun useMagnetBooster(): Boolean {
        if (isWon || isLost || magnetChargesLeft <= 0) return false
        // Also flush any currently exiting buses onto the road immediately so Magnet can fill them if needed
        for (b in parkingBuses) {
            if (b.exiting && !b.removed) {
                b.removed = true
                b.exiting = false
                spawnBusOnRoad(b)
            }
        }
        val targets = roadBuses.filter { !it.isFull }
        if (targets.isEmpty()) return false

        var totalPulled = 0
        val visibleTopY = totalH - visibleH
        for (rb in targets) {
            var budget = min(rb.remaining, 5200 * rb.size.capacityWeight)
            outer@ for (y in totalH - 1 downTo visibleTopY) {
                val rowOff = y * gridW
                for (x in 0 until gridW) {
                    if (sandGrid[rowOff + x] == rb.colorId) {
                        removeGrainAt(x, y, rb.colorId)
                        rb.filled++
                        rb.grainsThisLap++
                        rb.dryLaps = 0
                        totalPulled++
                        budget--
                        if (totalPulled % 90 == 0 && suctionParticles.size < 80) {
                            suctionParticles.add(
                                SandSuctionParticle(
                                    startXNorm = (x + 0.5f) / gridW,
                                    startYNorm = ((y - visibleTopY) + 0.5f) / visibleH,
                                    targetBusId = rb.busId,
                                    fallbackXNorm = rb.centerX.coerceIn(0.08f, 0.92f),
                                    colorId = rb.colorId
                                )
                            )
                        }
                        if (budget <= 0 || rb.isFull) break@outer
                    }
                }
            }
        }

        if (totalPulled <= 0) return false
        magnetChargesLeft--
        usedBooster = true
        lossCheckStuckTicks = 0
        checkWinCondition()
        return true
    }

    private fun removeGrainAt(x: Int, y: Int, colorId: Byte) {
        sandGrid[y * gridW + x] = 0
        rowEmptyCount[y]++
        if (y < highestEmptyY) highestEmptyY = y
        remainingSandCount--
        val cid = colorId.toInt()
        if (cid in colorRemainingCounts.indices && colorRemainingCounts[cid] > 0) {
            colorRemainingCounts[cid]--
        }
    }

    /**
     * Advances 1 frame (~16ms):
     * 1. Exiting parked buses drive out onto the 1-lane highway.
     * 2. 5 sub-steps of fast row-skipping 256x256 Falling Sand Cellular Automata.
     * 3. 1-Lane Left->Right convoy movement + Rear-Bumper Clear Wrap-Around / Departure.
     * 4. 7-Row Strict Bottom-Up Anti-Tembus Sand Suction directly above each bus's roof hopper.
     * Returns (playSuctionSound, playBusFullOrDepartSound).
     */
    fun stepSimulation(dtSec: Float): Pair<Boolean, Boolean> {
        if (isWon || isLost) return false to false
        val turbo = isTurboMode
        val speedMult = if (turbo) 3.5f else 1.0f

        // 1. Advance buses driving out of the parking lot
        for (b in parkingBuses) {
            if (b.exiting && !b.removed) {
                b.exitOffsetCells += dtSec * 16.5f * (if (turbo) 2.5f else 1f)
                if (b.exitOffsetCells >= b.exitTargetCells) {
                    b.removed = true
                    b.exiting = false
                    spawnBusOnRoad(b)
                }
            }
        }

        // 2. Fast 256x256 Falling Sand Cellular Automata (zero work when solid at t = 0!)
        val subSteps = if (turbo) PHYSICS_SUBSTEPS * 3 else PHYSICS_SUBSTEPS
        repeat(subSteps) { stepSandPhysicsFast() }

        // 3. Move Road Buses Left -> Right with safe spacing & Rear-Bumper Clear wrap/depart
        anySuctionThisTick = false
        var playFullSfx = false

        if (roadBuses.isNotEmpty()) {
            roadBuses.sortByDescending { it.centerX }
            val stepDist = ROAD_SPEED * speedMult * dtSec
            var aheadRearX = Float.POSITIVE_INFINITY

            val toRemove = mutableListOf<RoadBus>()
            val toWrap = mutableListOf<RoadBus>()

            for (rb in roadBuses) {
                val maxCenter = aheadRearX - SAFE_BUS_GAP - rb.halfW
                rb.centerX = min(rb.centerX + stepDist, maxCenter)

                // Suction while roof hopper is underneath the sand tank [0.0 .. 1.0]
                if (!rb.isFull && rb.frontX > 0.01f && rb.rearX < 0.99f) {
                    val pulled = suctionAboveBus(rb, turbo)
                    rb.isSucking = pulled > 0
                    if (pulled > 0) anySuctionThisTick = true
                    if (rb.isFull && !rb.fullSoundPlayed) {
                        rb.fullSoundPlayed = true
                        playFullSfx = true
                    }
                } else {
                    rb.isSucking = false
                }

                // Rear-Bumper Clear Rule: ONLY act after rear bumper has 100% cleared right edge (1.0f)!
                if (rb.rearX >= 1.0f) {
                    val noMoreOfColor = colorRemainingCounts[rb.colorId.toInt()] <= 0
                    if (rb.isFull || noMoreOfColor) {
                        if (!rb.fullSoundPlayed) {
                            rb.fullSoundPlayed = true
                            playFullSfx = true
                        }
                        toRemove.add(rb)
                    } else {
                        if (rb.grainsThisLap == 0) rb.dryLaps++ else rb.dryLaps = 0
                        rb.grainsThisLap = 0
                        toWrap.add(rb)
                    }
                } else {
                    aheadRearX = rb.rearX
                }
            }

            if (toRemove.isNotEmpty()) roadBuses.removeAll(toRemove)
            for (rb in toWrap) {
                val othersMinRear = roadBuses.filter { it !== rb }.minOfOrNull { it.rearX } ?: Float.POSITIVE_INFINITY
                rb.centerX = min(-rb.halfW, othersMinRear - SAFE_BUS_GAP - rb.halfW)
            }
        }

        // 4. Advance short falling sand stream particles
        val pit = suctionParticles.iterator()
        val particleRate = if (turbo) 14f else 5.8f
        while (pit.hasNext()) {
            val p = pit.next()
            p.progress += dtSec * particleRate
            if (p.progress >= 1f) pit.remove()
        }

        // 5. Win check
        checkWinCondition()

        // 6. Loss check: Road at max capacity, no exiting buses, no bus full/done, AND every bus on the
        //    road has completed at least 1 full dry lap across the bottom grate without sucking 1 grain!
        if (!isWon) {
            val anyExiting = parkingBuses.any { it.exiting && !it.removed }
            val roadFull = !anyExiting && roadBuses.size >= unlockedDockSlots
            val allStuckAfterFullPass = roadFull && roadBuses.all { rb ->
                !rb.isFull && colorRemainingCounts[rb.colorId.toInt()] > 0 && rb.dryLaps >= 1
            }
            if (allStuckAfterFullPass && !anySuctionThisTick) {
                lossCheckStuckTicks++
                if (lossCheckStuckTicks >= 45) {
                    isLost = true
                }
            } else {
                lossCheckStuckTicks = 0
            }
        }

        val playSuctionSfx = if (anySuctionThisTick) {
            suctionCooldownTicks++
            if (suctionCooldownTicks >= 9) {
                suctionCooldownTicks = 0
                true
            } else false
        } else {
            suctionCooldownTicks = 9
            false
        }

        return playSuctionSfx to playFullSfx
    }

    /**
     * 7-Row Strict Bottom-Up Anti-Tembus Suction:
     * Scans upward from y = totalH - 1 to totalH - SUCTION_ROWS directly above [rb]'s hopper.
     * The instant a column hits ANY non-matching grain, scanning stops for that column!
     */
    private fun suctionAboveBus(rb: RoadBus, turbo: Boolean = false): Int {
        val centerCol = (rb.centerX * gridW).toInt()
        val halfCols = rb.size.scoopHalfCols
        val minCol = max(0, centerCol - halfCols)
        val maxCol = min(gridW - 1, centerCol + halfCols)
        if (minCol > maxCol) return 0

        val baseMax = (halfCols * 4).coerceIn(22, 54)
        val maxGrainsThisFrame = if (turbo) baseMax * 4 else baseMax
        val visibleTopY = totalH - visibleH
        val topSuctionY = max(0, totalH - SUCTION_ROWS)
        var pulled = 0

        outer@ for (dx in 0..halfCols) {
            val c1 = centerCol + dx
            if (c1 in minCol..maxCol) {
                pulled += suctionSingleColumn(c1, topSuctionY, visibleTopY, rb, maxGrainsThisFrame - pulled)
                if (pulled >= maxGrainsThisFrame || rb.isFull) break@outer
            }
            if (dx > 0) {
                val c2 = centerCol - dx
                if (c2 in minCol..maxCol) {
                    pulled += suctionSingleColumn(c2, topSuctionY, visibleTopY, rb, maxGrainsThisFrame - pulled)
                    if (pulled >= maxGrainsThisFrame || rb.isFull) break@outer
                }
            }
        }
        return pulled
    }

    private fun suctionSingleColumn(
        col: Int,
        topSuctionY: Int,
        visibleTopY: Int,
        rb: RoadBus,
        budget: Int
    ): Int {
        if (budget <= 0 || rb.isFull) return 0
        var taken = 0
        for (y in totalH - 1 downTo topSuctionY) {
            val cell = sandGrid[y * gridW + col]
            if (cell != rb.colorId) {
                continue
            }
            removeGrainAt(col, y, rb.colorId)
            rb.filled++
            rb.grainsThisLap++
            rb.dryLaps = 0
            taken++
            if (taken == 1 && suctionParticles.size < 75 && (col + y) % 2 == 0) {
                suctionParticles.add(
                    SandSuctionParticle(
                        startXNorm = (col + 0.5f) / gridW,
                        startYNorm = ((y - visibleTopY).coerceAtLeast(0) + 0.5f) / visibleH,
                        targetBusId = rb.busId,
                        fallbackXNorm = rb.centerX,
                        colorId = rb.colorId
                    )
                )
            }
            if (taken >= budget || rb.isFull) break
        }
        return taken
    }

    private fun checkWinCondition() {
        if (remainingSandCount <= 0) {
            remainingSandCount = 0
            isWon = true
        }
    }

    /**
     * Ultra-fast row-skipping Cellular Automata for 256x896 sand grids:
     * - Does 0 iterations when packed solid (t = 0).
     * - Skips any row whose row directly below has 0 empty spaces.
     * - Uses inline xorshift bitmath instead of Random calls.
     */
    private fun stepSandPhysicsFast() {
        if (highestEmptyY >= totalH) return
        val w = gridW
        val h = totalH
        val grid = sandGrid
        val empties = rowEmptyCount
        val minY = (highestEmptyY - 1).coerceAtLeast(0)
        var newHighest = highestEmptyY
        var rng = rngState

        for (y in h - 2 downTo minY) {
            if (empties[y + 1] == 0) continue
            if (empties[y] == w) continue

            val rowOff = y * w
            val belowOff = (y + 1) * w
            rng = rng xor (rng shl 13)
            rng = rng xor (rng ushr 17)
            rng = rng xor (rng shl 5)
            val leftToRight = (rng and 1) == 0

            var movedInRow = 0
            for (i in 0 until w) {
                val x = if (leftToRight) i else (w - 1 - i)
                val c = grid[rowOff + x]
                if (c == 0.toByte()) continue

                if (grid[belowOff + x] == 0.toByte()) {
                    grid[belowOff + x] = c
                    grid[rowOff + x] = 0
                    movedInRow++
                } else {
                    val preferLeft = ((rng ushr (i and 15)) and 1) == 0
                    val d1 = if (preferLeft) -1 else 1
                    val x1 = x + d1
                    if (x1 in 0 until w && grid[belowOff + x1] == 0.toByte()) {
                        grid[belowOff + x1] = c
                        grid[rowOff + x] = 0
                        movedInRow++
                    } else {
                        val x2 = x - d1
                        if (x2 in 0 until w && grid[belowOff + x2] == 0.toByte()) {
                            grid[belowOff + x2] = c
                            grid[rowOff + x] = 0
                            movedInRow++
                        }
                    }
                }
            }
            if (movedInRow > 0) {
                empties[y] += movedInRow
                empties[y + 1] -= movedInRow
                if (y < newHighest) newHighest = y
            }
        }
        highestEmptyY = newHighest
        rngState = rng
    }
}
