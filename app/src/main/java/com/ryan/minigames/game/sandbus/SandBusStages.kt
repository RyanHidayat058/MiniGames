package com.ryan.minigames.game.sandbus

import kotlin.math.abs
import kotlin.random.Random

object SandBusStages {
    const val TOTAL_STAGES = 100
    const val SPECIAL_STAGE_MY_GIRL = 101
    const val SPECIAL_STAGE_MAOMAO = 102
    const val SPECIAL_STAGE_CRIMSON_BLADE = 103
    const val SPECIAL_STAGE_LUNAR_FOX = 104
    const val SPECIAL_STAGE_PHANTOM_MASK = 105
    const val SPECIAL_STAGE_MARSHADOW = 106
    const val SPECIAL_STAGE_FROST_KNIGHT = 107
    const val SPECIAL_STAGE_PINK_CAP = 108

    val SPECIAL_STAGE_IDS = listOf(
        SPECIAL_STAGE_MY_GIRL,
        SPECIAL_STAGE_MAOMAO,
        SPECIAL_STAGE_CRIMSON_BLADE,
        SPECIAL_STAGE_LUNAR_FOX,
        SPECIAL_STAGE_PHANTOM_MASK,
        SPECIAL_STAGE_MARSHADOW,
        SPECIAL_STAGE_FROST_KNIGHT,
        SPECIAL_STAGE_PINK_CAP
    )

    fun specialStageDisplayName(stageNumber: Int): String = when (stageNumber) {
        SPECIAL_STAGE_MY_GIRL -> "★ MY GIRL"
        SPECIAL_STAGE_MAOMAO -> "★ MAOMAO"
        SPECIAL_STAGE_CRIMSON_BLADE -> "★ CRIMSON BLADE"
        SPECIAL_STAGE_LUNAR_FOX -> "★ LUNAR FOX"
        SPECIAL_STAGE_PHANTOM_MASK -> "★ PHANTOM MASK"
        SPECIAL_STAGE_MARSHADOW -> "★ MARSHADOW"
        SPECIAL_STAGE_FROST_KNIGHT -> "★ FROST KNIGHT"
        SPECIAL_STAGE_PINK_CAP -> "★ PINK CAP"
        else -> "★ SPECIAL"
    }

    const val GRID_W = 256
    const val VISIBLE_H = 256

    fun isBossStage(stageNumber: Int): Boolean =
        stageNumber in 1..TOTAL_STAGES && stageNumber % 10 == 0

    fun isSpecialStage(stageNumber: Int): Boolean = stageNumber in SPECIAL_STAGE_IDS

    fun generateStage(stageNumber: Int): SandBusStageConfig {
        return when (stageNumber) {
            SPECIAL_STAGE_MY_GIRL -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_MY_GIRL,
                title = "My Girl ★",
                resourcePath = "/sandbus/my_girl_256.bin",
                paletteSpec = SandBusColor.MY_GIRL_PORTRAIT_PALETTE,
                seed = 0x4D59_4749_524CL
            )
            SPECIAL_STAGE_MAOMAO -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_MAOMAO,
                title = "Maomao ★",
                resourcePath = "/sandbus/maomao_256.bin",
                paletteSpec = SandBusColor.MAOMAO_PORTRAIT_PALETTE,
                seed = 0x4D41_4F4D_414FL
            )
            SPECIAL_STAGE_CRIMSON_BLADE -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_CRIMSON_BLADE,
                title = "Crimson Blade ★",
                resourcePath = "/sandbus/crimson_blade_256.bin",
                paletteSpec = SandBusColor.CRIMSON_BLADE_PALETTE,
                seed = 0x4352_494D_534EL
            )
            SPECIAL_STAGE_LUNAR_FOX -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_LUNAR_FOX,
                title = "Lunar Fox ★",
                resourcePath = "/sandbus/lunar_fox_256.bin",
                paletteSpec = SandBusColor.LUNAR_FOX_PALETTE,
                seed = 0x4C55_4E41_5246L
            )
            SPECIAL_STAGE_PHANTOM_MASK -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_PHANTOM_MASK,
                title = "Phantom Mask ★",
                resourcePath = "/sandbus/phantom_mask_256.bin",
                paletteSpec = SandBusColor.PHANTOM_MASK_PALETTE,
                seed = 0x5048_414E_544DL
            )
            SPECIAL_STAGE_MARSHADOW -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_MARSHADOW,
                title = "Marshadow ★",
                resourcePath = "/sandbus/marshadow_256.bin",
                paletteSpec = SandBusColor.MARSHADOW_PALETTE,
                seed = 0x4D41_5253_4844L
            )
            SPECIAL_STAGE_FROST_KNIGHT -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_FROST_KNIGHT,
                title = "Frost Knight ★",
                resourcePath = "/sandbus/frost_knight_256.bin",
                paletteSpec = SandBusColor.FROST_KNIGHT_PALETTE,
                seed = 0x4652_4F53_544BL
            )
            SPECIAL_STAGE_PINK_CAP -> generatePortraitSpecialStage(
                stageId = SPECIAL_STAGE_PINK_CAP,
                title = "Pink Cap ★",
                resourcePath = "/sandbus/pink_cap_256.bin",
                paletteSpec = SandBusColor.PINK_CAP_PALETTE,
                seed = 0x5049_4E4B_4350L
            )
            else -> generateRegularStage(stageNumber)
        }
    }

    private fun generateRegularStage(stageNumber: Int): SandBusStageConfig {
        val stage = stageNumber.coerceIn(1, TOTAL_STAGES)
        val isBoss = isBossStage(stage)
        val rng = Random(0x53425553_256L + stage * 9137L)

        // Minimum 4 colors even on Stage 1 so foreground subjects & backgrounds ALWAYS contrast cleanly
        val colorCount = when {
            stage <= 18 -> 4
            stage <= 55 -> 5
            else -> 6
        }

        // Visible 256x256 main scene + stacked upper buffer layers above the screen
        val extraHalfLayers = when {
            isBoss && stage >= 50 -> 5 // 3.5x height (256 x 896 = 229,376 dots)
            isBoss -> 4                // 3.0x height (256 x 768 = 196,608 dots)
            stage <= 15 -> 2           // 2.0x height (256 x 512 = 131,072 dots)
            stage <= 45 -> 3           // 2.5x height (256 x 640 = 163,840 dots)
            stage <= 75 -> 4           // 3.0x height (256 x 768 = 196,608 dots)
            else -> 5                  // 3.5x height (256 x 896 = 229,376 dots)
        }
        val bufferH = (VISIBLE_H / 2) * extraHalfLayers
        val totalH = VISIBLE_H + bufferH
        val palette = SandBusColor.entries.shuffled(rng).take(colorCount).map { it.id }

        val sandGrid = ByteArray(GRID_W * totalH)

        // 1. Paint main 256x256 recognizable full-block illustration in the bottom visible tank
        val sceneIndex = (stage - 1) % SandBusArtScenes.SCENE_TITLES.size
        SandBusArtScenes.paintMainScene(
            grid = sandGrid,
            w = GRID_W,
            yOffset = bufferH,
            h = VISIBLE_H,
            sceneIndex = sceneIndex,
            palette = palette
        )

        // 2. Paint stacked upper buffer layers above the tank (100% solid, zero empty pixels)
        var curY = bufferH
        var layerIdx = 1
        while (curY > 0) {
            val sliceH = minOf(VISIBLE_H, curY)
            curY -= sliceH
            SandBusArtScenes.paintUpperBufferLayer(
                grid = sandGrid,
                w = GRID_W,
                yOffset = curY,
                h = sliceH,
                layerIndex = layerIdx,
                stageNumber = stage,
                palette = palette
            )
            layerIdx++
        }

        val fallbackColor = palette.first()
        for (i in sandGrid.indices) {
            if (sandGrid[i] <= 0) sandGrid[i] = fallbackColor
        }

        // 3. Count exact sand grains per color across visible tank + all upper buffer layers
        val colorCounts = linkedMapOf<Byte, Int>()
        for (v in sandGrid) {
            colorCounts[v] = (colorCounts[v] ?: 0) + 1
        }

        // 4. Dense Parking Grid Dimensions (7x7 -> 10x10, packed ~86%-94% full = 18 to 44 buses!)
        val parkingCols = when {
            isBoss && stage >= 40 -> 10
            isBoss -> 9
            stage <= 12 -> 7
            stage <= 38 -> 8
            stage <= 72 -> 9
            else -> 10
        }
        val parkingRows = when {
            isBoss && stage >= 40 -> 10
            isBoss -> 9
            stage <= 12 -> 7
            stage <= 38 -> 8
            stage <= 72 -> 9
            else -> 10
        }

        val buses = buildDenseReversePeelParking(
            colorCounts = colorCounts,
            rows = parkingRows,
            cols = parkingCols,
            rng = rng
        )

        val title = SandBusArtScenes.SCENE_TITLES[sceneIndex]
        return SandBusStageConfig(
            stageNumber = stage,
            title = title,
            isBoss = isBoss,
            gridWidth = GRID_W,
            visibleHeight = VISIBLE_H,
            totalHeight = totalH,
            sandGrid = sandGrid,
            parkingRows = parkingRows,
            parkingCols = parkingCols,
            buses = buses
        )
    }

    /**
     * Special Portrait Stage ("My Girl" 101 / "Maomao" 102):
     * - Bottom visible 256x256: faithful 6-color portrait baked from source photo
     * - Upper buffer (512 rows, total 256x768 = 196,608 sand grains): wavy portrait-colored layers
     * - 12x12 Mega-Packed Parking Lot (~55-65 deadlock-free 3D buses, zoomed-out cleanly)
     * - 6 + 1 Road Slots (initialRoadSlots = 6, maxRoadSlots = 7)
     */
    private fun generatePortraitSpecialStage(
        stageId: Int,
        title: String,
        resourcePath: String,
        paletteSpec: List<SandColorSpec>,
        seed: Long
    ): SandBusStageConfig {
        val rng = Random(seed)
        val paletteIds = paletteSpec.map { it.id }

        val bufferH = VISIBLE_H * 2 // 512 extra rows above -> total 768 rows (196,608 grains!)
        val totalH = VISIBLE_H + bufferH
        val sandGrid = ByteArray(GRID_W * totalH)

        // 1. Load baked 256x256 portrait into the visible bottom block [bufferH .. totalH)
        val stream = SandBusStages::class.java.getResourceAsStream(resourcePath)
        if (stream != null) {
            stream.use { input ->
                val raw = input.readBytes()
                val destOff = bufferH * GRID_W
                val copyLen = minOf(raw.size, GRID_W * VISIBLE_H)
                System.arraycopy(raw, 0, sandGrid, destOff, copyLen)
            }
        } else {
            SandBusArtScenes.paintMainScene(sandGrid, GRID_W, bufferH, VISIBLE_H, 2, paletteIds)
        }

        // 2. Paint 2 stacked upper buffer layers above the portrait using the exact same 6 portrait colors
        SandBusArtScenes.paintUpperBufferLayer(sandGrid, GRID_W, VISIBLE_H, VISIBLE_H, 2, stageId, paletteIds)
        SandBusArtScenes.paintUpperBufferLayer(sandGrid, GRID_W, 0, VISIBLE_H, 4, stageId + 1, paletteIds)

        val fallback = paletteIds.first()
        for (i in sandGrid.indices) {
            if (sandGrid[i] <= 0) sandGrid[i] = fallback
        }

        val colorCounts = linkedMapOf<Byte, Int>()
        for (v in sandGrid) {
            colorCounts[v] = (colorCounts[v] ?: 0) + 1
        }

        // 3. Mega-packed 12x12 parking lot (~55-65 deadlock-free 3D buses!)
        val rows = 12
        val cols = 12
        val buses = buildDenseReversePeelParking(colorCounts, rows, cols, rng)

        return SandBusStageConfig(
            stageNumber = stageId,
            title = title,
            isBoss = false,
            gridWidth = GRID_W,
            visibleHeight = VISIBLE_H,
            totalHeight = totalH,
            sandGrid = sandGrid,
            parkingRows = rows,
            parkingCols = cols,
            buses = buses,
            colorPalette = paletteSpec,
            initialRoadSlots = 6, // 6 + 1 slots for Special Stages!
            maxRoadSlots = 7,
            isSpecialStage = true
        )
    }

    /**
     * Reverse-Peel Center-Outward Dense Packing Algorithm:
     * Places buses from the center of the lot outward toward the 4 borders.
     * Every newly placed bus B_m MUST have a completely clear exit ray considering ONLY already-placed
     * buses {B_1 .. B_{m-1}}, while being allowed to sit in front of (and block!) earlier buses.
     * By mathematical induction, {B_k, B_{k-1}, ..., B_1} is 100% deadlock-free AND packs 85%-94% of
     * the parking grid solid (18 to 44 interlocking Small, Medium, and Large buses)!
     */
    private fun buildDenseReversePeelParking(
        colorCounts: Map<Byte, Int>,
        rows: Int,
        cols: Int,
        rng: Random
    ): List<ParkingBus> {
        val occupied = Array(rows) { IntArray(cols) }
        val geometries = mutableListOf<ParkingBus>()
        var nextId = 1

        val centerR = (rows - 1) * 0.5f
        val centerC = (cols - 1) * 0.5f

        // Sort anchor cells from center outward (with slight random jitter for organic layouts)
        val anchors = buildList {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val dist = abs(r - centerR) + abs(c - centerC) + rng.nextFloat() * 0.85f
                    add(Triple(r, c, dist))
                }
            }
        }.sortedBy { it.third }

        fun pickSizeOrder(): List<BusSize> {
            val roll = rng.nextFloat()
            return when {
                roll < 0.45f -> listOf(BusSize.SMALL, BusSize.MEDIUM, BusSize.LARGE)
                roll < 0.80f -> listOf(BusSize.MEDIUM, BusSize.SMALL, BusSize.LARGE)
                else -> listOf(BusSize.LARGE, BusSize.MEDIUM, BusSize.SMALL)
            }
        }

        // Preferred outward directions from (r, c) so exit rays shoot toward the still-empty borders!
        fun outwardDirs(r: Int, c: Int, len: Int): List<BusDir> {
            val dUp = r
            val dDown = (rows - 1) - (r + len - 1)
            val dLeft = c
            val dRight = (cols - 1) - (c + len - 1)
            return listOf(
                BusDir.UP to (dUp + rng.nextFloat() * 1.2f),
                BusDir.DOWN to (dDown + rng.nextFloat() * 1.2f),
                BusDir.LEFT to (dLeft + rng.nextFloat() * 1.2f),
                BusDir.RIGHT to (dRight + rng.nextFloat() * 1.2f)
            ).sortedBy { it.second }.map { it.first }
        }

        for ((ar, ac, _) in anchors) {
            if (occupied[ar][ac] != 0) continue
            val sizes = pickSizeOrder()
            var placedHere = false

            outer@ for (sz in sizes) {
                val len = sz.gridCells
                val dirs = outwardDirs(ar, ac, len)
                for (dir in dirs) {
                    // Try anchoring so (ar, ac) is any segment offset 0 until len of the bus
                    for (offset in 0 until len) {
                        val r = if (dir.isHorizontal) ar else ar - offset
                        val c = if (dir.isHorizontal) ac - offset else ac
                        val inBounds = if (dir.isHorizontal) {
                            r in 0 until rows && c >= 0 && c + len <= cols
                        } else {
                            c in 0 until cols && r >= 0 && r + len <= rows
                        }
                        if (!inBounds) continue

                        var cellsFree = true
                        for (i in 0 until len) {
                            val cr = if (dir.isHorizontal) r else r + i
                            val cc = if (dir.isHorizontal) c + i else c
                            if (occupied[cr][cc] != 0) {
                                cellsFree = false
                                break
                            }
                        }
                        if (!cellsFree) continue

                        val candidate = ParkingBus(
                            id = nextId,
                            colorId = 1,
                            row = r,
                            col = c,
                            size = sz,
                            dir = dir,
                            capacity = 0
                        )
                        // Fast O(rows) raycast check: ray to border must be clear of ALREADY placed buses!
                        if (canExitGrid(candidate, occupied, rows, cols)) {
                            for ((cr, cc) in candidate.occupiedCells()) occupied[cr][cc] = nextId
                            geometries.add(candidate)
                            nextId++
                            placedHere = true
                            break@outer
                        }
                    }
                }
            }
            if (!placedHere) Unit
        }

        // Assign colors across all packed buses proportional to sand grain counts
        val totalBuses = geometries.size.coerceAtLeast(colorCounts.size)
        val totalGrains = colorCounts.values.sum().coerceAtLeast(1)
        val colorPool = mutableListOf<Byte>()

        // 1 mandatory bus per color first
        for (colorId in colorCounts.keys) {
            colorPool.add(colorId)
        }
        // Remaining buses distributed proportionally by grain share
        val remainingSlots = (geometries.size - colorPool.size).coerceAtLeast(0)
        if (remainingSlots > 0) {
            val shares = colorCounts.entries.map { (cid, grains) ->
                val exact = (grains.toFloat() / totalGrains) * remainingSlots
                Triple(cid, exact.toInt(), exact - exact.toInt())
            }
            for ((cid, whole, _) in shares) {
                repeat(whole) { colorPool.add(cid) }
            }
            val shortfall = (geometries.size - colorPool.size).coerceAtLeast(0)
            shares.sortedByDescending { it.third }.take(shortfall).forEach { (cid, _, _) ->
                colorPool.add(cid)
            }
            while (colorPool.size < geometries.size) {
                colorPool.add(colorCounts.keys.first())
            }
        }
        colorPool.shuffle(rng)

        val coloredBuses = geometries.mapIndexed { idx, bus ->
            bus.copy(colorId = colorPool[idx % colorPool.size])
        }.toMutableList()

        // Assign 100% exact 1 : 2 : 3 proportional sand capacities per color!
        for ((colorId, totalColorGrains) in colorCounts) {
            val indices = coloredBuses.indices.filter { coloredBuses[it].colorId == colorId }
            if (indices.isEmpty()) continue
            val weightSum = indices.sumOf { coloredBuses[it].size.capacityWeight }.coerceAtLeast(1)
            var assignedSum = 0
            for (k in indices.indices) {
                val bIdx = indices[k]
                val bus = coloredBuses[bIdx]
                val cap = if (k == indices.lastIndex) {
                    (totalColorGrains - assignedSum).coerceAtLeast(1)
                } else {
                    val share = ((totalColorGrains.toLong() * bus.size.capacityWeight) / weightSum)
                        .toInt()
                        .coerceAtLeast(1)
                    assignedSum += share
                    share
                }
                coloredBuses[bIdx] = bus.copy(capacity = cap)
            }
        }

        // Verify totalBuses unused suppress
        if (totalBuses < 0) Unit
        return coloredBuses
    }

    fun canExitGrid(bus: ParkingBus, grid: Array<IntArray>, rows: Int, cols: Int): Boolean {
        return findBlockingBus(bus, grid, rows, cols) == null
    }

    fun findBlockingBus(bus: ParkingBus, grid: Array<IntArray>, rows: Int, cols: Int): BlockedCrashInfo? {
        var r = when (bus.dir) {
            BusDir.UP -> bus.row - 1
            BusDir.DOWN -> bus.row + bus.length
            else -> bus.row
        }
        var c = when (bus.dir) {
            BusDir.LEFT -> bus.col - 1
            BusDir.RIGHT -> bus.col + bus.length
            else -> bus.col
        }
        var freeCells = 0
        while (r in 0 until rows && c in 0 until cols) {
            val occId = grid[r][c]
            if (occId != 0 && occId != bus.id) {
                val contactRow = when (bus.dir) {
                    BusDir.UP -> r + 1f
                    BusDir.DOWN -> r.toFloat()
                    else -> r + 0.5f
                }
                val contactCol = when (bus.dir) {
                    BusDir.LEFT -> c + 1f
                    BusDir.RIGHT -> c.toFloat()
                    else -> c + 0.5f
                }
                return BlockedCrashInfo(
                    busId = bus.id,
                    blockerId = occId,
                    dir = bus.dir,
                    freeCells = freeCells,
                    contactGridRow = contactRow,
                    contactGridCol = contactCol
                )
            }
            freeCells++
            r += bus.dir.dr
            c += bus.dir.dc
        }
        return null
    }
}
