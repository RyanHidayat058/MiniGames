package com.ryan.minigames.game.mahjong

internal class MahjongBoardGeometry private constructor(
    private val originX: Float,
    private val originY: Float,
    val tileWidth: Float
) {
    val tileHeight = tileWidth * TILE_HEIGHT
    val depth = tileWidth * DEPTH
    val lift = tileWidth * LIFT
    val wobble = tileWidth * WOBBLE
    val stroke = tileWidth * STROKE

    fun left(tile: MahjongTile) = originX + x(tile) * tileWidth
    fun top(tile: MahjongTile) = originY + y(tile) * tileWidth

    companion object {
        private const val TILE_HEIGHT = 1.30f
        private const val COLUMN_PITCH = 1.06f
        private const val ROW_PITCH = 1.36f
        private const val LAYER_OFFSET = 0.095f
        private const val DEPTH = 0.095f
        private const val LIFT = 0.12f
        private const val WOBBLE = 0.09f
        private const val STROKE = 0.05f

        private fun x(tile: MahjongTile) = tile.col * COLUMN_PITCH - tile.layer * LAYER_OFFSET
        private fun y(tile: MahjongTile) = tile.row * ROW_PITCH - tile.layer * LAYER_OFFSET

        fun fit(tiles: List<MahjongTile>, width: Float, height: Float, maxTileWidth: Float): MahjongBoardGeometry? {
            if (tiles.isEmpty() || width <= 0f || height <= 0f || maxTileWidth <= 0f) return null

            val left = tiles.minOf(::x) - WOBBLE - STROKE / 2
            val right = tiles.maxOf(::x) + 1f + DEPTH + WOBBLE + STROKE / 2
            val top = tiles.minOf(::y) - LIFT - STROKE / 2
            val bottom = tiles.maxOf(::y) + TILE_HEIGHT + DEPTH + STROKE / 2
            val tileWidth = minOf(width / (right - left), height / (bottom - top), maxTileWidth)

            return MahjongBoardGeometry(
                originX = (width - (left + right) * tileWidth) / 2,
                originY = (height - (top + bottom) * tileWidth) / 2,
                tileWidth = tileWidth
            )
        }
    }
}
