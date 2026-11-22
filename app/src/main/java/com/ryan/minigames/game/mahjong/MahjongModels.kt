package com.ryan.minigames.game.mahjong

data class MahjongTile(
    val id: Int,
    val symbolId: Int, // Tile identity (must match to pair)
    val layer: Int,    // 0 = bottom, 1 = middle, 2 = top
    val row: Float,    // Y coordinate in tile units (supports half-steps)
    val col: Float,    // X coordinate in tile units (supports half-steps)
    var isRemoved: Boolean = false
) {
    fun copy(): MahjongTile = MahjongTile(id, symbolId, layer, row, col, isRemoved)
}

enum class MahjongSuit(val ink: Int, val face: Int) {
    BAMBOO(0xFF14573C.toInt(), 0xFFBEEACB.toInt()),
    CIRCLE(0xFF234ABA.toInt(), 0xFFCDDBFF.toInt()),
    CHAR(0xFF6C2D93.toInt(), 0xFFE8CBF5.toInt()),
    WIND(0xFF7D4312.toInt(), 0xFFFFDC92.toInt()),
    DRAGON(0xFF99243E.toInt(), 0xFFFFBEC7.toInt())
}

data class MahjongSymbol(
    val id: Int,
    val suit: MahjongSuit,
    val valueStr: String,
    val ink: Int = suit.ink,
    val face: Int = suit.face
)

object MahjongSymbols {
    val SYMBOLS: List<MahjongSymbol> = listOf(
        // Bamboo 1..5
        MahjongSymbol(0, MahjongSuit.BAMBOO, "1"),
        MahjongSymbol(1, MahjongSuit.BAMBOO, "2"),
        MahjongSymbol(2, MahjongSuit.BAMBOO, "3"),
        MahjongSymbol(3, MahjongSuit.BAMBOO, "4"),
        MahjongSymbol(4, MahjongSuit.BAMBOO, "5"),

        // Circles 1..5
        MahjongSymbol(5, MahjongSuit.CIRCLE, "1"),
        MahjongSymbol(6, MahjongSuit.CIRCLE, "2"),
        MahjongSymbol(7, MahjongSuit.CIRCLE, "3"),
        MahjongSymbol(8, MahjongSuit.CIRCLE, "4"),
        MahjongSymbol(9, MahjongSuit.CIRCLE, "5"),

        // Characters 1..4
        MahjongSymbol(10, MahjongSuit.CHAR, "1"),
        MahjongSymbol(11, MahjongSuit.CHAR, "2"),
        MahjongSymbol(12, MahjongSuit.CHAR, "3"),
        MahjongSymbol(13, MahjongSuit.CHAR, "4"),

        // Winds
        MahjongSymbol(14, MahjongSuit.WIND, "E"),
        MahjongSymbol(15, MahjongSuit.WIND, "S"),
        MahjongSymbol(16, MahjongSuit.WIND, "W"),
        MahjongSymbol(17, MahjongSuit.WIND, "N"),

        // Dragons
        MahjongSymbol(18, MahjongSuit.DRAGON, "R"),
        MahjongSymbol(19, MahjongSuit.DRAGON, "G", ink = 0xFF115955.toInt(), face = 0xFFACE7DB.toInt())
    )

    fun getSymbol(id: Int): MahjongSymbol {
        return SYMBOLS.firstOrNull { it.id == id } ?: SYMBOLS[0]
    }
}
