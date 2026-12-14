package com.ryan.minigames.game.mahjong

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class MahjongSelectOutcome {
    NONE,
    BLOCKED,
    SELECTED,
    DESELECTED,
    MATCHED,
    MISMATCH
}

class MahjongEngine(initialStage: Int = 1, private val random: Random = Random.Default) {

    var currentRound: Int = initialStage.coerceIn(1, MahjongStages.TOTAL_STAGES)
        private set

    var difficulty: MahjongDifficulty = MahjongStages.getStage(currentRound).difficulty
        private set

    val tiles = mutableListOf<MahjongTile>()

    var selectedTileId: Int? = null
        private set

    var lastSelectOutcome: MahjongSelectOutcome = MahjongSelectOutcome.NONE
        private set

    var lastMismatchPair: Pair<Int, Int>? = null
        private set

    var isWon: Boolean = false
        private set

    private val undoStack = mutableListOf<Pair<Int, Int>>()

    init {
        loadStage(currentRound)
    }

    fun loadStage(stage: Int) {
        val def = MahjongStages.getStage(stage)
        currentRound = def.stageNumber
        difficulty = def.difficulty
        tiles.clear()
        tiles.addAll(def.tiles.map { it.copy() })
        selectedTileId = null
        lastSelectOutcome = MahjongSelectOutcome.NONE
        lastMismatchPair = null
        isWon = false
        undoStack.clear()
    }

    // Backwards-compatible alias
    fun loadRound(round: Int) = loadStage(round)

    fun restart() {
        for (t in tiles) t.isRemoved = false
        selectedTileId = null
        lastSelectOutcome = MahjongSelectOutcome.NONE
        lastMismatchPair = null
        isWon = false
        undoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty() && !isWon

    fun undo(): Boolean {
        if (!canUndo()) return false
        val (id1, id2) = undoStack.removeAt(undoStack.size - 1)
        tiles.firstOrNull { it.id == id1 }?.isRemoved = false
        tiles.firstOrNull { it.id == id2 }?.isRemoved = false
        selectedTileId = null
        lastSelectOutcome = MahjongSelectOutcome.NONE
        lastMismatchPair = null
        isWon = false
        return true
    }

    fun isTileFree(tile: MahjongTile): Boolean =
        isMahjongTileFree(tile, tiles, getRemainingTilesCount())

    fun findAvailablePairs(): List<Pair<MahjongTile, MahjongTile>> {
        val freeTiles = tiles.filter { isTileFree(it) }
        val pairs = mutableListOf<Pair<MahjongTile, MahjongTile>>()
        val grouped = freeTiles.groupBy { it.symbolId }
        for ((_, list) in grouped) {
            if (list.size >= 2) {
                pairs.add(Pair(list[0], list[1]))
            }
        }
        return pairs
    }

    fun selectTile(tileId: Int): Boolean {
        lastMismatchPair = null
        if (isWon) {
            lastSelectOutcome = MahjongSelectOutcome.NONE
            return false
        }
        val tile = tiles.firstOrNull { it.id == tileId } ?: run {
            lastSelectOutcome = MahjongSelectOutcome.NONE
            return false
        }
        if (!isTileFree(tile)) {
            lastSelectOutcome = MahjongSelectOutcome.BLOCKED
            return false
        }

        val currentSelectedId = selectedTileId
        if (currentSelectedId == null) {
            selectedTileId = tileId
            lastSelectOutcome = MahjongSelectOutcome.SELECTED
            return true
        } else if (currentSelectedId == tileId) {
            selectedTileId = null
            lastSelectOutcome = MahjongSelectOutcome.DESELECTED
            return true
        } else {
            val first = tiles.firstOrNull { it.id == currentSelectedId }
            if (first != null && first.symbolId == tile.symbolId) {
                first.isRemoved = true
                tile.isRemoved = true
                undoStack.add(Pair(first.id, tile.id))
                selectedTileId = null
                isWon = tiles.all { it.isRemoved }
                lastSelectOutcome = MahjongSelectOutcome.MATCHED
                return true
            } else {
                // Wrong pair: clear selection and report mismatch for wobble + wrong SFX
                lastMismatchPair = Pair(currentSelectedId, tileId)
                selectedTileId = null
                lastSelectOutcome = MahjongSelectOutcome.MISMATCH
                return true
            }
        }
    }

    fun getRemainingTilesCount(): Int = tiles.count { !it.isRemoved }

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("stage", currentRound)
        obj.put("level", currentRound)
        obj.put("isWon", isWon)
        val arr = JSONArray()
        for (t in tiles) {
            val tObj = JSONObject()
            tObj.put("id", t.id)
            tObj.put("sym", t.symbolId)
            tObj.put("layer", t.layer)
            tObj.put("r", t.row.toDouble())
            tObj.put("c", t.col.toDouble())
            tObj.put("rem", t.isRemoved)
            arr.put(tObj)
        }
        obj.put("tiles", arr)
        return obj.toString()
    }

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val obj = JSONObject(jsonStr)
            if (obj.optBoolean("isWon", false)) return false
            val stageNum = obj.optInt("stage", obj.optInt("level", 1)).coerceIn(1, MahjongStages.TOTAL_STAGES)
            currentRound = stageNum
            difficulty = MahjongStages.getStage(stageNum).difficulty
            val arr = obj.getJSONArray("tiles")
            tiles.clear()
            for (i in 0 until arr.length()) {
                val tObj = arr.getJSONObject(i)
                tiles.add(
                    MahjongTile(
                        id = tObj.getInt("id"),
                        symbolId = tObj.getInt("sym"),
                        layer = tObj.getInt("layer"),
                        row = tObj.getDouble("r").toFloat(),
                        col = tObj.getDouble("c").toFloat(),
                        isRemoved = tObj.getBoolean("rem")
                    )
                )
            }
            selectedTileId = null
            lastSelectOutcome = MahjongSelectOutcome.NONE
            lastMismatchPair = null
            isWon = tiles.all { it.isRemoved }
            undoStack.clear()
            true
        } catch (_: Exception) {
            false
        }
    }
}
