package com.ryan.minigames.game.hashi

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

class HashiEngine(initialDifficulty: HashiDifficulty = HashiDifficulty.MEDIUM) {

    var difficulty: HashiDifficulty = initialDifficulty
        private set

    var boardIndex: Int = 0
        private set

    var stageNumber: Int = 1
        private set

    var isShowcaseMode: Boolean = false
        private set

    lateinit var level: HashiLevel
        private set

    // Normalized bridge key: Pair(min(id1, id2), max(id1, id2)) -> count (1 or 2)
    val bridges = mutableMapOf<Pair<Int, Int>, Int>()

    var isWon: Boolean = false
        private set

    private val undoStack = mutableListOf<Map<Pair<Int, Int>, Int>>()

    init {
        loadNewGame(initialDifficulty)
    }

    fun loadNewGame(diff: HashiDifficulty, excludeIndex: Int = -1) {
        difficulty = diff
        level = HashiGenerator.generate(diff)
        boardIndex = -1
        isShowcaseMode = false
        bridges.clear()
        isWon = false
        undoStack.clear()
    }

    fun loadStage(stage: Int, showcase: Boolean = false) {
        val def = HashiStages.getStage(stage)
        stageNumber = def.stageNumber
        difficulty = def.difficulty
        level = def.level
        boardIndex = def.stageNumber
        isShowcaseMode = showcase
        bridges.clear()
        undoStack.clear()
        if (showcase) {
            bridges.putAll(def.solutionBridges)
            isWon = true
        } else {
            isWon = false
        }
    }

    fun loadSpecificBoard(diff: HashiDifficulty, index: Int) {
        difficulty = diff
        val (idx, lvl) = HashiLevels.getPuzzle(diff, index = index)
        boardIndex = idx
        level = lvl
        bridges.clear()
        isWon = false
        undoStack.clear()
    }

    fun restart() {
        bridges.clear()
        isWon = false
        undoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty() && !isWon

    fun undo(): Boolean {
        if (!canUndo()) return false
        val prev = undoStack.removeAt(undoStack.size - 1)
        bridges.clear()
        bridges.putAll(prev)
        isWon = checkWinCondition()
        return true
    }

    fun getIsland(id: Int): HashiIsland? = level.islands.firstOrNull { it.id == id }

    fun getConnectedBridgesCount(islandId: Int): Int {
        var count = 0
        for ((pair, bCount) in bridges) {
            if (pair.first == islandId || pair.second == islandId) {
                count += bCount
            }
        }
        return count
    }

    fun canConnect(id1: Int, id2: Int): Boolean {
        if (id1 == id2) return false
        val i1 = getIsland(id1) ?: return false
        val i2 = getIsland(id2) ?: return false

        val isHorizontal = (i1.row == i2.row)
        val isVertical = (i1.col == i2.col)
        if (!isHorizontal && !isVertical) return false

        // Check if any intermediate island blocks line of sight
        if (isHorizontal) {
            val r = i1.row
            val minC = min(i1.col, i2.col)
            val maxC = max(i1.col, i2.col)
            if (level.islands.any { it.id != id1 && it.id != id2 && it.row == r && it.col in (minC + 1) until maxC }) {
                return false
            }

            // Check if any vertical bridge crosses this horizontal span
            for ((pair, _) in bridges) {
                if (pair.first == id1 && pair.second == id2) continue
                val b1 = getIsland(pair.first) ?: continue
                val b2 = getIsland(pair.second) ?: continue
                if (b1.col == b2.col) { // Vertical bridge
                    val bCol = b1.col
                    val bMinR = min(b1.row, b2.row)
                    val bMaxR = max(b1.row, b2.row)
                    if (bCol in (minC + 1) until maxC && r in (bMinR + 1) until bMaxR) {
                        return false // Crosses!
                    }
                }
            }
        } else {
            val c = i1.col
            val minR = min(i1.row, i2.row)
            val maxR = max(i1.row, i2.row)
            if (level.islands.any { it.id != id1 && it.id != id2 && it.col == c && it.row in (minR + 1) until maxR }) {
                return false
            }

            // Check if any horizontal bridge crosses this vertical span
            for ((pair, _) in bridges) {
                if (pair.first == id1 && pair.second == id2) continue
                val b1 = getIsland(pair.first) ?: continue
                val b2 = getIsland(pair.second) ?: continue
                if (b1.row == b2.row) { // Horizontal bridge
                    val bRow = b1.row
                    val bMinC = min(b1.col, b2.col)
                    val bMaxC = max(b1.col, b2.col)
                    if (bRow in (minR + 1) until maxR && c in (bMinC + 1) until bMaxC) {
                        return false // Crosses!
                    }
                }
            }
        }
        return true
    }

    fun toggleBridge(id1: Int, id2: Int): Boolean {
        if (isWon) return false
        val key = Pair(min(id1, id2), max(id1, id2))
        val currentCount = bridges[key] ?: 0

        if (currentCount == 0) {
            if (!canConnect(id1, id2)) return false
            saveSnapshot()
            bridges[key] = 1
        } else if (currentCount == 1) {
            saveSnapshot()
            bridges[key] = 2
        } else {
            saveSnapshot()
            bridges.remove(key)
        }

        isWon = checkWinCondition()
        return true
    }

    fun checkWinCondition(): Boolean {
        // 1. Every island must have exact required bridges
        for (isl in level.islands) {
            if (getConnectedBridgesCount(isl.id) != isl.requiredBridges) {
                return false
            }
        }

        // 2. All islands must form a single connected component
        if (level.islands.isEmpty()) return false
        val visited = mutableSetOf<Int>()
        val queue = ArrayDeque<Int>()
        queue.add(level.islands[0].id)
        visited.add(level.islands[0].id)

        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            for ((pair, count) in bridges) {
                if (count > 0) {
                    val neighbor = if (pair.first == curr) pair.second else if (pair.second == curr) pair.first else null
                    if (neighbor != null && visited.add(neighbor)) {
                        queue.add(neighbor)
                    }
                }
            }
        }

        return visited.size == level.islands.size
    }

    private fun saveSnapshot() {
        undoStack.add(bridges.toMap())
        if (undoStack.size > 40) undoStack.removeAt(0)
    }

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("stage", stageNumber)
        obj.put("difficulty", difficulty.name)
        obj.put("boardIndex", boardIndex)
        obj.put("isWon", isWon)

        // Save procedural level metadata
        val lvlObj = JSONObject()
        lvlObj.put("rows", level.rows)
        lvlObj.put("cols", level.cols)
        lvlObj.put("levelNumber", level.levelNumber)
        val islandsArr = JSONArray()
        for (isl in level.islands) {
            val iObj = JSONObject()
            iObj.put("id", isl.id)
            iObj.put("row", isl.row)
            iObj.put("col", isl.col)
            iObj.put("req", isl.requiredBridges)
            islandsArr.put(iObj)
        }
        lvlObj.put("islands", islandsArr)
        obj.put("level", lvlObj)

        val arr = JSONArray()
        for ((pair, count) in bridges) {
            val bObj = JSONObject()
            bObj.put("i1", pair.first)
            bObj.put("i2", pair.second)
            bObj.put("count", count)
            arr.put(bObj)
        }
        obj.put("bridges", arr)
        return obj.toString()
    }

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val obj = JSONObject(jsonStr)
            val won = obj.getBoolean("isWon")
            if (won) return false

            val diffName = obj.optString("difficulty", "MEDIUM")
            val diff = try {
                HashiDifficulty.valueOf(diffName)
            } catch (e: Exception) {
                HashiDifficulty.MEDIUM
            }
            difficulty = diff
            stageNumber = obj.optInt("stage", obj.optJSONObject("level")?.optInt("levelNumber", 1) ?: 1)
            isShowcaseMode = false

            if (obj.has("level")) {
                val lvlObj = obj.getJSONObject("level")
                val rows = lvlObj.getInt("rows")
                val cols = lvlObj.getInt("cols")
                val levelNum = lvlObj.optInt("levelNumber", 1)
                val islandsArr = lvlObj.getJSONArray("islands")
                val islandsList = mutableListOf<HashiIsland>()
                for (i in 0 until islandsArr.length()) {
                    val iObj = islandsArr.getJSONObject(i)
                    islandsList.add(
                        HashiIsland(
                            id = iObj.getInt("id"),
                            row = iObj.getInt("row"),
                            col = iObj.getInt("col"),
                            requiredBridges = iObj.getInt("req")
                        )
                    )
                }
                level = HashiLevel(levelNumber = levelNum, rows = rows, cols = cols, islands = islandsList)
                boardIndex = obj.optInt("boardIndex", -1)
                bridges.clear()
                isWon = false
                undoStack.clear()
            } else {
                val idx = obj.optInt("boardIndex", 0)
                loadSpecificBoard(diff, idx)
            }

            val arr = obj.getJSONArray("bridges")
            bridges.clear()
            for (i in 0 until arr.length()) {
                val bObj = arr.getJSONObject(i)
                val i1 = bObj.getInt("i1")
                val i2 = bObj.getInt("i2")
                val count = bObj.getInt("count")
                bridges[Pair(min(i1, i2), max(i1, i2))] = count
            }
            isWon = checkWinCondition()
            true
        } catch (e: Exception) {
            false
        }
    }
}
