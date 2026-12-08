package com.ryan.minigames.game.hashi

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object HashiGenerator {

    data class PotentialEdge(
        val id: Int,
        val island1: HashiIsland,
        val island2: HashiIsland,
        val isHorizontal: Boolean
    ) {
        val minR = min(island1.row, island2.row)
        val maxR = max(island1.row, island2.row)
        val minC = min(island1.col, island2.col)
        val maxC = max(island1.col, island2.col)

        fun crosses(other: PotentialEdge): Boolean {
            if (isHorizontal == other.isHorizontal) return false
            val hEdge = if (isHorizontal) this else other
            val vEdge = if (isHorizontal) other else this
            return (vEdge.island1.col in (hEdge.minC + 1) until hEdge.maxC) &&
                    (hEdge.island1.row in (vEdge.minR + 1) until vEdge.maxR)
        }
    }

    /**
     * Generates a procedurally randomized, 100% solvable Hashi puzzle
     * guaranteed to have a unique solution.
     */
    fun generate(difficulty: HashiDifficulty, maxAttempts: Int = 30): HashiLevel {
        val (rows, cols, minIslands, maxIslands, minExtra, maxExtra) = when (difficulty) {
            HashiDifficulty.EASY -> GenerationConfig(5, 5, 4, 6, 1, 2)
            HashiDifficulty.MEDIUM -> GenerationConfig(7, 7, 7, 9, 2, 4)
            HashiDifficulty.HARD -> GenerationConfig(9, 9, 10, 13, 3, 5)
            HashiDifficulty.EXTREME -> GenerationConfig(12, 9, 16, 22, 5, 8)
        }

        for (attempt in 1..maxAttempts) {
            val targetIslands = Random.nextInt(minIslands, maxIslands + 1)
            val candidate = tryGeneratePuzzle(rows, cols, targetIslands, minExtra, maxExtra) ?: continue

            // Verify unique solvability
            val solutions = countSolutions(candidate.first, candidate.second, maxCount = 2)
            if (solutions == 1) {
                return candidate.first
            }
        }

        // Fallback to static verified pools if generator exceeds attempts
        val (_, fallback) = HashiLevels.getPuzzle(difficulty)
        return fallback
    }

    private data class GenerationConfig(
        val rows: Int,
        val cols: Int,
        val minIslands: Int,
        val maxIslands: Int,
        val minExtraBridges: Int,
        val maxExtraBridges: Int
    )

    private fun tryGeneratePuzzle(
        rows: Int,
        cols: Int,
        targetIslands: Int,
        minExtra: Int,
        maxExtra: Int
    ): Pair<HashiLevel, Map<Pair<Int, Int>, Int>>? {
        val placedCoords = mutableListOf<Pair<Int, Int>>()
        // Bridge representation in solution: normalized Pair(min(id1, id2), max(id1, id2)) -> count (1 or 2)
        val solutionBridges = mutableMapOf<Pair<Int, Int>, Int>()

        // 1. Pick starting island in central region
        val r0 = Random.nextInt(1, max(2, rows - 1))
        val c0 = Random.nextInt(1, max(2, cols - 1))
        placedCoords.add(Pair(r0, c0))

        val directions = listOf(Pair(-1, 0), Pair(1, 0), Pair(0, -1), Pair(0, 1))

        // 2. Grow tree
        var failedTries = 0
        while (placedCoords.size < targetIslands && failedTries < 60) {
            val existingIdx = Random.nextInt(placedCoords.size)
            val fromCoord = placedCoords[existingIdx]
            val dir = directions.random()
            val distance = Random.nextInt(2, 5) // At least 2 cells away to allow bridge segment

            val targetR = fromCoord.first + dir.first * distance
            val targetC = fromCoord.second + dir.second * distance

            if (targetR !in 0 until rows || targetC !in 0 until cols) {
                failedTries++
                continue
            }

            val newCoord = Pair(targetR, targetC)
            if (placedCoords.contains(newCoord)) {
                failedTries++
                continue
            }

            // Do not place adjacent (distance 1) to any existing island
            val hasAdjacentNeighbor = placedCoords.any { other ->
                val dr = kotlin.math.abs(other.first - newCoord.first)
                val dc = kotlin.math.abs(other.second - newCoord.second)
                (dr == 1 && dc == 0) || (dr == 0 && dc == 1)
            }
            if (hasAdjacentNeighbor) {
                failedTries++
                continue
            }

            // Check if any existing island is on the line segment
            val isHorizontal = (fromCoord.first == targetR)
            val lineBlockedByIsland = if (isHorizontal) {
                val minC = min(fromCoord.second, targetC)
                val maxC = max(fromCoord.second, targetC)
                placedCoords.any { it.first == targetR && it.second in (minC + 1) until maxC }
            } else {
                val minR = min(fromCoord.first, targetR)
                val maxR = max(fromCoord.first, targetR)
                placedCoords.any { it.second == targetC && it.first in (minR + 1) until maxR }
            }
            if (lineBlockedByIsland) {
                failedTries++
                continue
            }

            // Check if the new bridge crosses any already placed bridge
            val newIdx = placedCoords.size
            val crossesExistingBridge = crossesExisting(
                fromCoord, newCoord, solutionBridges, placedCoords
            )
            if (crossesExistingBridge) {
                failedTries++
                continue
            }

            // Successfully connect
            placedCoords.add(newCoord)
            val key = Pair(min(existingIdx, newIdx), max(existingIdx, newIdx))
            val weight = if (Random.nextFloat() < 0.45f) 2 else 1
            solutionBridges[key] = weight
            failedTries = 0
        }

        if (placedCoords.size < targetIslands) {
            return null
        }

        // 3. Add extra edges (cycles) between existing islands
        val extraTarget = Random.nextInt(minExtra, maxExtra + 1)
        var extraAdded = 0
        val islandIndices = placedCoords.indices.toList().shuffled()

        for (u in islandIndices) {
            if (extraAdded >= extraTarget) break
            for (v in islandIndices) {
                if (u >= v) continue
                if (extraAdded >= extraTarget) break

                val cu = placedCoords[u]
                val cv = placedCoords[v]
                if (cu.first != cv.first && cu.second != cv.second) continue

                val key = Pair(u, v)
                val currentWeight = solutionBridges[key] ?: 0
                if (currentWeight >= 2) continue

                // Check line of sight
                val isHoriz = (cu.first == cv.first)
                val blocked = if (isHoriz) {
                    val minC = min(cu.second, cv.second)
                    val maxC = max(cu.second, cv.second)
                    placedCoords.any { it.first == cu.first && it.second in (minC + 1) until maxC }
                } else {
                    val minR = min(cu.first, cv.first)
                    val maxR = max(cu.first, cv.first)
                    placedCoords.any { it.second == cu.second && it.first in (minR + 1) until maxR }
                }
                if (blocked) continue

                if (currentWeight == 0) {
                    if (crossesExisting(cu, cv, solutionBridges, placedCoords)) continue
                }

                // Check current degree of u and v
                val degU = getBridgeDegree(u, solutionBridges)
                val degV = getBridgeDegree(v, solutionBridges)
                if (degU + 1 > 8 || degV + 1 > 8) continue

                solutionBridges[key] = currentWeight + 1
                extraAdded++
            }
        }

        // 4. Build islands with computed requiredBridges
        val islands = placedCoords.mapIndexed { id, coord ->
            val degree = getBridgeDegree(id, solutionBridges)
            HashiIsland(
                id = id,
                row = coord.first,
                col = coord.second,
                requiredBridges = degree
            )
        }

        // Validation: Every island must have at least 1 bridge and at most 8
        if (islands.any { it.requiredBridges < 1 || it.requiredBridges > 8 }) {
            return null
        }

        val level = HashiLevel(
            levelNumber = 1,
            rows = rows,
            cols = cols,
            islands = islands
        )
        return Pair(level, solutionBridges)
    }

    private fun crossesExisting(
        p1: Pair<Int, Int>,
        p2: Pair<Int, Int>,
        bridges: Map<Pair<Int, Int>, Int>,
        coords: List<Pair<Int, Int>>
    ): Boolean {
        val isHoriz = (p1.first == p2.first)
        val minR = min(p1.first, p2.first)
        val maxR = max(p1.first, p2.first)
        val minC = min(p1.second, p2.second)
        val maxC = max(p1.second, p2.second)

        for ((pair, count) in bridges) {
            if (count <= 0) continue
            val b1 = coords[pair.first]
            val b2 = coords[pair.second]
            val bIsHoriz = (b1.first == b2.first)
            if (isHoriz == bIsHoriz) continue

            val hMinC = if (isHoriz) minC else min(b1.second, b2.second)
            val hMaxC = if (isHoriz) maxC else max(b1.second, b2.second)
            val hRow = if (isHoriz) p1.first else b1.first

            val vMinR = if (isHoriz) min(b1.first, b2.first) else minR
            val vMaxR = if (isHoriz) max(b1.first, b2.first) else maxR
            val vCol = if (isHoriz) b1.second else p1.second

            if (vCol in (hMinC + 1) until hMaxC && hRow in (vMinR + 1) until vMaxR) {
                return true
            }
        }
        return false
    }

    private fun getBridgeDegree(islandId: Int, bridges: Map<Pair<Int, Int>, Int>): Int {
        var sum = 0
        for ((pair, count) in bridges) {
            if (pair.first == islandId || pair.second == islandId) {
                sum += count
            }
        }
        return sum
    }

    /**
     * Fast backtracking solver to count valid solutions.
     * Stops as soon as maxCount is reached.
     */
    fun countSolutions(
        level: HashiLevel,
        knownSolution: Map<Pair<Int, Int>, Int>? = null,
        maxCount: Int = 2
    ): Int {
        val islands = level.islands
        val potentialEdges = mutableListOf<PotentialEdge>()

        // 1. Find all possible orthogonal edges between islands with clear line-of-sight
        var edgeId = 0
        for (i in islands.indices) {
            for (j in (i + 1) until islands.size) {
                val isl1 = islands[i]
                val isl2 = islands[j]
                val isHoriz = (isl1.row == isl2.row)
                val isVert = (isl1.col == isl2.col)
                if (!isHoriz && !isVert) continue

                val blocked = if (isHoriz) {
                    val minC = min(isl1.col, isl2.col)
                    val maxC = max(isl1.col, isl2.col)
                    islands.any { it.id != isl1.id && it.id != isl2.id && it.row == isl1.row && it.col in (minC + 1) until maxC }
                } else {
                    val minR = min(isl1.row, isl2.row)
                    val maxR = max(isl1.row, isl2.row)
                    islands.any { it.id != isl1.id && it.id != isl2.id && it.col == isl1.col && it.row in (minR + 1) until maxR }
                }

                if (!blocked) {
                    potentialEdges.add(PotentialEdge(edgeId++, isl1, isl2, isHoriz))
                }
            }
        }

        // Precompute edge crossings
        val crossingMatrix = Array(potentialEdges.size) { BooleanArray(potentialEdges.size) }
        for (a in potentialEdges.indices) {
            for (b in (a + 1) until potentialEdges.size) {
                if (potentialEdges[a].crosses(potentialEdges[b])) {
                    crossingMatrix[a][b] = true
                    crossingMatrix[b][a] = true
                }
            }
        }

        val islandIncidentEdges = Array(islands.size) { mutableListOf<Int>() }
        for (edge in potentialEdges) {
            islandIncidentEdges[edge.island1.id].add(edge.id)
            islandIncidentEdges[edge.island2.id].add(edge.id)
        }

        // Check if any island cannot possibly reach its required bridges even with 2 on all incident edges
        for (isl in islands) {
            val maxPossible = islandIncidentEdges[isl.id].size * 2
            if (maxPossible < isl.requiredBridges) {
                return 0
            }
        }

        val assignedCounts = IntArray(potentialEdges.size) { -1 }
        val currentIslandDegrees = IntArray(islands.size) { 0 }
        var solutionCount = 0

        fun canPlace(edgeIdx: Int, count: Int): Boolean {
            if (count == 0) return true
            val edge = potentialEdges[edgeIdx]
            val i1 = edge.island1.id
            val i2 = edge.island2.id

            if (currentIslandDegrees[i1] + count > islands[i1].requiredBridges) return false
            if (currentIslandDegrees[i2] + count > islands[i2].requiredBridges) return false

            // Check crossing conflicts
            for (otherIdx in potentialEdges.indices) {
                if (crossingMatrix[edgeIdx][otherIdx] && assignedCounts[otherIdx] > 0) {
                    return false
                }
            }
            return true
        }

        fun backtrack(edgeIdx: Int) {
            if (solutionCount >= maxCount) return

            if (edgeIdx == potentialEdges.size) {
                // Verify all island requirements
                for (isl in islands) {
                    if (currentIslandDegrees[isl.id] != isl.requiredBridges) return
                }

                // Check connectivity
                if (isConnected(islands, potentialEdges, assignedCounts)) {
                    solutionCount++
                }
                return
            }

            val edge = potentialEdges[edgeIdx]
            val i1 = edge.island1.id
            val i2 = edge.island2.id

            // Values to try: 2, 1, 0
            val values = intArrayOf(2, 1, 0)
            for (c in values) {
                if (canPlace(edgeIdx, c)) {
                    assignedCounts[edgeIdx] = c
                    currentIslandDegrees[i1] += c
                    currentIslandDegrees[i2] += c

                    // Forward pruning: check if any incident island can still meet its degree
                    var feasible = true
                    for (islId in listOf(i1, i2)) {
                        var remainingMax = 0
                        for (incEdge in islandIncidentEdges[islId]) {
                            if (incEdge > edgeIdx) {
                                remainingMax += 2
                            }
                        }
                        if (currentIslandDegrees[islId] + remainingMax < islands[islId].requiredBridges) {
                            feasible = false
                            break
                        }
                    }

                    if (feasible) {
                        backtrack(edgeIdx + 1)
                    }

                    currentIslandDegrees[i1] -= c
                    currentIslandDegrees[i2] -= c
                    assignedCounts[edgeIdx] = -1

                    if (solutionCount >= maxCount) return
                }
            }
        }

        backtrack(0)
        return solutionCount
    }

    private fun isConnected(
        islands: List<HashiIsland>,
        edges: List<PotentialEdge>,
        counts: IntArray
    ): Boolean {
        if (islands.isEmpty()) return true
        val visited = BooleanArray(islands.size)
        val queue = ArrayDeque<Int>()

        queue.add(0)
        visited[0] = true
        var visitedCount = 1

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            for (edgeIdx in edges.indices) {
                if (counts[edgeIdx] > 0) {
                    val edge = edges[edgeIdx]
                    val neighbor = if (edge.island1.id == curr) edge.island2.id
                    else if (edge.island2.id == curr) edge.island1.id
                    else -1

                    if (neighbor != -1 && !visited[neighbor]) {
                        visited[neighbor] = true
                        visitedCount++
                        queue.add(neighbor)
                    }
                }
            }
        }

        return visitedCount == islands.size
    }
}

