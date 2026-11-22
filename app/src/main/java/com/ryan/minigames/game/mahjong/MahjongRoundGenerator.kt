package com.ryan.minigames.game.mahjong

import kotlin.math.abs
import kotlin.random.Random

internal object MahjongRoundGenerator {
    fun generate(random: Random): List<MahjongTile> {
        val rowCount = random.nextInt(4, 6)
        val rowWidths = List(rowCount) { row ->
            if (row == 0 || row == rowCount - 1) {
                listOf(2, 4, 6).random(random)
            } else {
                listOf(4, 6).random(random)
            }
        }
        val tiles = mutableListOf<MahjongTile>()
        fun addTile(layer: Int, row: Int, col: Int) {
            tiles.add(MahjongTile(tiles.size, symbolId = 0, layer, row.toFloat(), col.toFloat()))
        }

        for ((row, width) in rowWidths.withIndex()) {
            val left = (6 - width) / 2
            for (col in left until left + width) addTile(0, row, col)
        }

        val middleRows = (1 until rowCount - 1).shuffled(random)
            .take(random.nextInt(2, rowCount - 1))
        for (row in middleRows) {
            val left = (6 - rowWidths[row]) / 2
            val col = random.nextInt(left + 1, left + rowWidths[row] - 2)
            addTile(1, row, col)
            addTile(1, row, col + 1)
        }
        if (random.nextBoolean()) {
            val topRow = middleRows.random(random)
            val supports = tiles.filter { it.layer == 1 && it.row == topRow.toFloat() }
            for (tile in supports) addTile(2, topRow, tile.col.toInt())
        }

        val symbols = MahjongSymbols.SYMBOLS.shuffled(random).take(tiles.size / 2).map { it.id }
        return checkNotNull(dealPairs(tiles, symbols, random))
    }

    fun dealPairs(tiles: List<MahjongTile>, symbols: List<Int>, random: Random): List<MahjongTile>? {
        if (tiles.size != symbols.size * 2) return null
        val remaining = tiles.toMutableList()
        val dealt = mutableMapOf<Int, Int>()

        for (symbol in symbols) {
            val free = remaining.filter { isMahjongTileFree(it, remaining, remaining.size) }.shuffled(random)
            if (free.size < 2) return null
            // Clear the highest playable layer first so covered positions become available.
            val (first, second) = free.sortedByDescending { it.layer }
            dealt[first.id] = symbol
            dealt[second.id] = symbol
            remaining.remove(first)
            remaining.remove(second)
        }
        return tiles.map { it.copy(symbolId = dealt.getValue(it.id)) }
    }
}

internal fun isMahjongTileFree(tile: MahjongTile, tiles: List<MahjongTile>, remaining: Int): Boolean {
    if (tile.isRemoved) return false
    // The final pair is displayed side by side, even if it was stacked.
    if (remaining == 2) return true

    var hasLeft = false
    var hasRight = false
    for (other in tiles) {
        if (other.isRemoved || other.id == tile.id || abs(other.row - tile.row) >= 0.85f) continue
        val offset = other.col - tile.col
        if (other.layer > tile.layer && abs(offset) < 0.85f) return false
        if (other.layer == tile.layer) {
            if (offset in -1.15f..-0.65f) hasLeft = true
            if (offset in 0.65f..1.15f) hasRight = true
        }
    }
    return !hasLeft || !hasRight
}
