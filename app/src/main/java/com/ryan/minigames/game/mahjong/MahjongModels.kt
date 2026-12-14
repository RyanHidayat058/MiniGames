package com.ryan.minigames.game.mahjong

data class MahjongTile(
    val id: Int,
    val symbolId: Int, // Tile identity (must match to pair)
    val layer: Int,    // 0 = bottom, 1 = middle, 2+ = upper
    val row: Float,    // Y coordinate in tile units (supports half-steps)
    val col: Float,    // X coordinate in tile units (supports half-steps)
    var isRemoved: Boolean = false
) {
    fun copy(): MahjongTile = MahjongTile(id, symbolId, layer, row, col, isRemoved)
}

enum class MahjongSuit(val ink: Int, val face: Int) {
    BAMBOO(0xFF1A6B41.toInt(), 0xFFFFFBF0.toInt()),
    CIRCLE(0xFF1F4E9E.toInt(), 0xFFFFFBF0.toInt()),
    CHAR(0xFFB32626.toInt(), 0xFFFFFBF0.toInt()),
    WIND(0xFF1D3557.toInt(), 0xFFFFFBF0.toInt()),
    DRAGON(0xFFC41E3A.toInt(), 0xFFFFFBF0.toInt())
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
        // Bamboo 1..9 (0..8)
        MahjongSymbol(0, MahjongSuit.BAMBOO, "1"),
        MahjongSymbol(1, MahjongSuit.BAMBOO, "2"),
        MahjongSymbol(2, MahjongSuit.BAMBOO, "3"),
        MahjongSymbol(3, MahjongSuit.BAMBOO, "4"),
        MahjongSymbol(4, MahjongSuit.BAMBOO, "5"),
        MahjongSymbol(5, MahjongSuit.BAMBOO, "6"),
        MahjongSymbol(6, MahjongSuit.BAMBOO, "7"),
        MahjongSymbol(7, MahjongSuit.BAMBOO, "8"),
        MahjongSymbol(8, MahjongSuit.BAMBOO, "9"),

        // Circles 1..9 (9..17)
        MahjongSymbol(9, MahjongSuit.CIRCLE, "1"),
        MahjongSymbol(10, MahjongSuit.CIRCLE, "2"),
        MahjongSymbol(11, MahjongSuit.CIRCLE, "3"),
        MahjongSymbol(12, MahjongSuit.CIRCLE, "4"),
        MahjongSymbol(13, MahjongSuit.CIRCLE, "5"),
        MahjongSymbol(14, MahjongSuit.CIRCLE, "6"),
        MahjongSymbol(15, MahjongSuit.CIRCLE, "7"),
        MahjongSymbol(16, MahjongSuit.CIRCLE, "8"),
        MahjongSymbol(17, MahjongSuit.CIRCLE, "9"),

        // Characters 1..9 (18..26)
        MahjongSymbol(18, MahjongSuit.CHAR, "1"),
        MahjongSymbol(19, MahjongSuit.CHAR, "2"),
        MahjongSymbol(20, MahjongSuit.CHAR, "3"),
        MahjongSymbol(21, MahjongSuit.CHAR, "4"),
        MahjongSymbol(22, MahjongSuit.CHAR, "5"),
        MahjongSymbol(23, MahjongSuit.CHAR, "6"),
        MahjongSymbol(24, MahjongSuit.CHAR, "7"),
        MahjongSymbol(25, MahjongSuit.CHAR, "8"),
        MahjongSymbol(26, MahjongSuit.CHAR, "9"),

        // Winds E, S, W, N (27..30)
        MahjongSymbol(27, MahjongSuit.WIND, "E"),
        MahjongSymbol(28, MahjongSuit.WIND, "S"),
        MahjongSymbol(29, MahjongSuit.WIND, "W"),
        MahjongSymbol(30, MahjongSuit.WIND, "N"),

        // Dragons Red, Green, White (31..33)
        MahjongSymbol(31, MahjongSuit.DRAGON, "R", ink = 0xFFC41E3A.toInt()),
        MahjongSymbol(32, MahjongSuit.DRAGON, "G", ink = 0xFF157A46.toInt()),
        MahjongSymbol(33, MahjongSuit.DRAGON, "W", ink = 0xFF1D4ED8.toInt())
    )

    fun getSymbol(id: Int): MahjongSymbol {
        return SYMBOLS.firstOrNull { it.id == id } ?: SYMBOLS[0]
    }
}
