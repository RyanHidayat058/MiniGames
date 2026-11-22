package com.ryan.minigames.game.mahjong

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

class MahjongEngine(initialRound: Int = 1, private val random: Random = Random.Default) {

    var currentRound: Int = initialRound
        private set

    val tiles = mutableListOf<MahjongTile>()

    var selectedTileId: Int? = null
        private set

    var hintPair: Pair<Int, Int>? = null
        private set

    var isWon: Boolean = false
        private set

    private val undoStack = mutableListOf<Pair<Int, Int>>() // records removed pairs (id1, id2)

    init {
        loadRound(initialRound)
    }

    fun loadRound(round: Int) {
        currentRound = round.coerceAtLeast(1)
        tiles.clear()
        tiles.addAll(MahjongRoundGenerator.generate(random))
        selectedTileId = null
        hintPair = null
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
        hintPair = null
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
        if (isWon) return false
        val tile = tiles.firstOrNull { it.id == tileId } ?: return false
        if (!isTileFree(tile)) return false

        hintPair = null

        val currentSelectedId = selectedTileId
        if (currentSelectedId == null) {
            selectedTileId = tileId
            return true
        } else if (currentSelectedId == tileId) {
            selectedTileId = null // Deselect
            return true
        } else {
            val first = tiles.firstOrNull { it.id == currentSelectedId }
            if (first != null && first.symbolId == tile.symbolId) {
                // MATCH! Remove both
                first.isRemoved = true
                tile.isRemoved = true
                undoStack.add(Pair(first.id, tile.id))
                selectedTileId = null
                isWon = tiles.all { it.isRemoved }
                return true
            } else {
                // Switch selection to new tile
                selectedTileId = tileId
                return true
            }
        }
    }

    fun showHint(): Boolean {
        if (isWon) return false
        val pairs = findAvailablePairs()
        if (pairs.isNotEmpty()) {
            val p = pairs.random()
            hintPair = Pair(p.first.id, p.second.id)
            selectedTileId = p.first.id
            return true
        }
        return false
    }

    fun shuffleRemaining(): Boolean {
        if (isWon) return false
        val remaining = tiles.filter { !it.isRemoved }
        if (remaining.isEmpty()) return false

        val pairSymbols = remaining.groupBy { it.symbolId }.flatMap { (symbol, group) ->
            List(group.size / 2) { symbol }
        }
        val dealt = MahjongRoundGenerator.dealPairs(remaining, pairSymbols.shuffled(random), random)
        val symbols = when {
            dealt != null -> dealt.map { it.symbolId }
            remaining.size == 2 -> List(2) { remaining.first().symbolId }
            else -> remaining.map { it.symbolId }.shuffled(random)
        }
        var nextSymbol = 0
        for ((index, tile) in tiles.withIndex()) {
            if (!tile.isRemoved) {
                tiles[index] = tile.copy(symbolId = symbols[nextSymbol++])
            }
        }
        selectedTileId = null
        hintPair = null
        return true
    }

    fun getRemainingTilesCount(): Int = tiles.count { !it.isRemoved }

    internal fun finalPairDisplay(): List<MahjongTile>? {
        val remaining = tiles.filterNot { it.isRemoved }
        if (remaining.size != 2) return null
        return remaining.sortedBy { it.id }.mapIndexed { index, tile ->
            tile.copy(layer = 0, row = 0f, col = index.toFloat())
        }
    }

    fun toJson(): String {
        val obj = JSONObject()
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
            if (obj.getBoolean("isWon")) return false
            val round = obj.optInt("level", 1).coerceAtLeast(1)
            val arr = obj.getJSONArray("tiles")
            val restored = List(arr.length()) { index ->
                val item = arr.getJSONObject(index)
                MahjongTile(
                    id = item.getInt("id"),
                    symbolId = item.getInt("sym"),
                    layer = item.getInt("layer"),
                    row = item.getDouble("r").toFloat(),
                    col = item.getDouble("c").toFloat(),
                    isRemoved = item.getBoolean("rem")
                )
            }
            if (restored.isEmpty() || restored.distinctBy { it.id }.size != restored.size) return false

            currentRound = round
            tiles.clear()
            tiles.addAll(restored)
            selectedTileId = null
            hintPair = null
            isWon = tiles.all { it.isRemoved }
            undoStack.clear()
            true
        } catch (e: Exception) {
            false
        }
    }
}

