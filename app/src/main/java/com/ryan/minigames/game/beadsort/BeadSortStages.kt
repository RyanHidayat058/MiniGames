package com.ryan.minigames.game.beadsort

import java.util.ArrayDeque
import java.util.Random

object BeadSortStages {

    const val TOTAL_STAGES = 100

    fun getDefaultSeed(stageNumber: Int): Int {
        val validStage = stageNumber.coerceIn(1, TOTAL_STAGES)
        val sprite = BeadSortSpriteBank1.sprites[validStage]
            ?: BeadSortSpriteBank2.sprites[validStage]
            ?: BeadSortSpriteBank1.sprites[1]!!
        return sprite.seed
    }

    fun pickRandomSeed(stageNumber: Int, excludeSeed: Int): Int {
        val defaultSeed = getDefaultSeed(stageNumber)
        val rng = Random(System.nanoTime() xor (stageNumber.toLong() * 31L) xor excludeSeed.toLong())
        var candidate = 100_000 + rng.nextInt(899_999)
        var tries = 0
        while ((candidate == excludeSeed || candidate == defaultSeed) && tries < 20) {
            candidate = 100_000 + rng.nextInt(899_999)
            tries++
        }
        return candidate
    }

    fun getCompletedShowcaseStage(stageNumber: Int): StageDefinition {
        val validStage = stageNumber.coerceIn(1, TOTAL_STAGES)
        val sprite = BeadSortSpriteBank1.sprites[validStage]
            ?: BeadSortSpriteBank2.sprites[validStage]
            ?: BeadSortSpriteBank1.sprites[1]!!

        val rows = sprite.rows
        val height = rows.size
        val width = rows.maxOfOrNull { it.length } ?: 16

        val cells = mutableListOf<BeadCell>()
        for (r in 0 until height) {
            val rowStr = rows[r]
            for (c in 0 until width) {
                val ch = rowStr.getOrNull(c) ?: '.'
                if (ch != '.') {
                    val colInt = BeadColors.fromChar(ch)
                    if (colInt != 0) {
                        cells.add(
                            BeadCell(
                                row = r,
                                col = c,
                                targetColor = colInt,
                                beadColor = colInt,
                                isLocked = true
                            )
                        )
                    }
                }
            }
        }

        return StageDefinition(
            stageNumber = validStage,
            title = sprite.title,
            gridWidth = width,
            gridHeight = height,
            cells = cells
        )
    }

    fun getStage(stageNumber: Int, customSeed: Int? = null): StageDefinition {
        val validStage = stageNumber.coerceIn(1, TOTAL_STAGES)
        val sprite = BeadSortSpriteBank1.sprites[validStage]
            ?: BeadSortSpriteBank2.sprites[validStage]
            ?: BeadSortSpriteBank1.sprites[1]!!

        val rows = sprite.rows
        val height = rows.size
        val width = rows.maxOfOrNull { it.length } ?: 16

        val activePositions = mutableListOf<Pair<Int, Int>>()
        val targetColors = mutableListOf<Int>()

        for (r in 0 until height) {
            val rowStr = rows[r]
            for (c in 0 until width) {
                val ch = rowStr.getOrNull(c) ?: '.'
                if (ch != '.') {
                    val colInt = BeadColors.fromChar(ch)
                    if (colInt != 0) {
                        activePositions.add(r to c)
                        targetColors.add(colInt)
                    }
                }
            }
        }

        val effectiveSeed = customSeed ?: sprite.seed
        val startBeads = createChunkyDerangement(activePositions, targetColors, effectiveSeed)
        val cells = activePositions.indices.map { i ->
            val (r, c) = activePositions[i]
            val target = targetColors[i]
            val start = startBeads[i]
            BeadCell(
                row = r,
                col = c,
                targetColor = target,
                beadColor = start,
                isLocked = (start == target)
            )
        }

        return StageDefinition(
            stageNumber = validStage,
            title = sprite.title,
            gridWidth = width,
            gridHeight = height,
            cells = cells
        )
    }

    private fun createChunkyDerangement(
        positions: List<Pair<Int, Int>>,
        targets: List<Int>,
        seed: Int
    ): IntArray {
        val n = positions.size
        if (n <= 1) return targets.toIntArray()

        val posToIndex = HashMap<Pair<Int, Int>, Int>(n * 2)
        for (i in 0 until n) posToIndex[positions[i]] = i

        val adj = Array(n) { mutableListOf<Int>() }
        val dirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        for (i in 0 until n) {
            val (r, c) = positions[i]
            for ((dr, dc) in dirs) {
                val nb = posToIndex[(r + dr) to (c + dc)]
                if (nb != null) adj[i].add(nb)
            }
        }

        val rng = Random(seed.toLong())

        // 1. Partition active cells into PURE-targetColor spatial patches of size 4..7
        //    so every patch has one targetColor and matches sizes cleanly for 2-tray solvability!
        val assigned = IntArray(n) { -1 }
        val purePatches = mutableListOf<List<Int>>()
        val order = (0 until n).toMutableList()
        order.shuffle(rng)

        for (startI in order) {
            if (assigned[startI] != -1) continue
            val tCol = targets[startI]
            val targetSz = 4 + rng.nextInt(4) // 4..7
            val q = ArrayDeque<Int>()
            val patch = mutableListOf<Int>()
            q.add(startI)
            assigned[startI] = purePatches.size
            while (q.isNotEmpty() && patch.size < targetSz) {
                val cur = q.removeFirst()
                patch.add(cur)
                val nbs = adj[cur].toMutableList()
                nbs.shuffle(rng)
                for (nb in nbs) {
                    if (assigned[nb] == -1 && targets[nb] == tCol && patch.size + q.size < targetSz) {
                        assigned[nb] = purePatches.size
                        q.add(nb)
                    }
                }
            }
            purePatches.add(patch)
        }

        // 2. Group patches by size; split any patch whose size has no different-targetColor partner
        val patchesBySize = HashMap<Int, MutableList<List<Int>>>()
        for (p in purePatches) {
            patchesBySize.getOrPut(p.size) { mutableListOf() }.add(p)
        }

        // Iteratively split orphan-sized patches (e.g., if all patches of size S share the same targetColor)
        var changed = true
        while (changed) {
            changed = false
            val sizes = patchesBySize.keys.sortedDescending()
            for (sz in sizes) {
                if (sz <= 1) continue
                val list = patchesBySize[sz] ?: continue
                val distinctColors = list.map { targets[it[0]] }.toSet()
                if (distinctColors.size <= 1) {
                    // Split largest patches of this size into (sz/2) and (sz - sz/2)
                    patchesBySize.remove(sz)
                    for (p in list) {
                        val half = sz / 2
                        patchesBySize.getOrPut(half) { mutableListOf() }.add(p.subList(0, half))
                        patchesBySize.getOrPut(sz - half) { mutableListOf() }.add(p.subList(half, sz))
                    }
                    changed = true
                    break
                }
            }
        }

        val startBeads = IntArray(n) { i -> targets[i] }

        // 3. Within each size bucket, derange targetColors across patches so beadColor != targetColor!
        for ((_, list) in patchesBySize) {
            val m = list.size
            if (m <= 1) continue
            val patchColors = list.map { targets[it[0]] }
            val distinct = patchColors.toSet()
            if (distinct.size <= 1) continue

            val cellToLocalPatch = HashMap<Int, Int>()
            list.forEachIndexed { idx, p -> for (c in p) cellToLocalPatch[c] = idx }

            val perm = (0 until m).toMutableList()
            var bestPerm = perm.toList()
            var bestConflicts = Int.MAX_VALUE
            for (attempt in 0 until 80) {
                perm.shuffle(rng)
                for (i in 0 until m) {
                    if (patchColors[perm[i]] == patchColors[i]) {
                        val j = (0 until m).firstOrNull { k ->
                            patchColors[perm[k]] != patchColors[i] && patchColors[perm[i]] != patchColors[k]
                        }
                        if (j != null) {
                            val tmp = perm[i]
                            perm[i] = perm[j]
                            perm[j] = tmp
                        }
                    }
                }
                if ((0 until m).all { patchColors[perm[it]] != patchColors[it] }) {
                    var conflicts = 0
                    for (i in 0 until m) {
                        val cI = patchColors[perm[i]]
                        for (cellIdx in list[i]) {
                            for (nb in adj[cellIdx]) {
                                val nbPatch = cellToLocalPatch[nb]
                                if (nbPatch != null && nbPatch != i && patchColors[perm[nbPatch]] == cI) {
                                    conflicts++
                                }
                            }
                        }
                    }
                    if (conflicts < bestConflicts) {
                        bestConflicts = conflicts
                        bestPerm = perm.toList()
                    }
                    if (conflicts == 0) break
                }
            }

            for (i in 0 until m) {
                for (cellIdx in list[i]) {
                    startBeads[cellIdx] = patchColors[bestPerm[i]]
                }
            }
        }

        // 3b. Global conflict-reduction pass: swap beadColors between same-size patches
        //     across the whole board to eliminate adjacent patches sharing the same beadColor!
        val allBuckets = patchesBySize.values.filter { it.size > 1 }.toList()
        val cellToGlobalPatch = IntArray(n) { -1 }
        val allPatches = mutableListOf<List<Int>>()
        val patchColorArr = mutableListOf<Int>()
        val patchTargetArr = mutableListOf<Int>()
        for (bucket in allBuckets) {
            for (p in bucket) {
                val gpId = allPatches.size
                allPatches.add(p)
                patchColorArr.add(startBeads[p[0]])
                patchTargetArr.add(targets[p[0]])
                for (cIdx in p) cellToGlobalPatch[cIdx] = gpId
            }
        }

        fun countPatchConflicts(gpId: Int, col: Int): Int {
            var cnt = 0
            for (cIdx in allPatches[gpId]) {
                for (nb in adj[cIdx]) {
                    val nbGp = cellToGlobalPatch[nb]
                    if (nbGp != -1 && nbGp != gpId && patchColorArr[nbGp] == col) cnt++
                }
            }
            return cnt
        }

        var bucketOffset = 0
        for (bucket in allBuckets) {
            val m = bucket.size
            for (pass in 0 until 4) {
                for (i in 0 until m) {
                    val gi = bucketOffset + i
                    if (countPatchConflicts(gi, patchColorArr[gi]) == 0) continue
                    for (j in 0 until m) {
                        if (i == j) continue
                        val gj = bucketOffset + j
                        val ci = patchColorArr[gi]
                        val cj = patchColorArr[gj]
                        if (ci == cj || ci == patchTargetArr[gj] || cj == patchTargetArr[gi]) continue
                        val before = countPatchConflicts(gi, ci) + countPatchConflicts(gj, cj)
                        val after = countPatchConflicts(gi, cj) + countPatchConflicts(gj, ci)
                        if (after < before) {
                            patchColorArr[gi] = cj
                            patchColorArr[gj] = ci
                            for (cIdx in allPatches[gi]) startBeads[cIdx] = cj
                            for (cIdx in allPatches[gj]) startBeads[cIdx] = ci
                            break
                        }
                    }
                }
            }
            bucketOffset += m
        }

        // 4. Final fallback cleanup for any tiny size-1 fixed points
        val bad = (0 until n).filter { startBeads[it] == targets[it] }
        for (i in bad) {
            if (startBeads[i] != targets[i]) continue
            val j = (0 until n).firstOrNull { k ->
                k != i && startBeads[k] != targets[i] && startBeads[i] != targets[k]
            }
            if (j != null) {
                val tmp = startBeads[i]
                startBeads[i] = startBeads[j]
                startBeads[j] = tmp
            }
        }

        return startBeads
    }
}
