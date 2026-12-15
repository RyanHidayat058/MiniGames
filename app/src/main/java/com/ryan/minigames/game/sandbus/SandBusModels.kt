package com.ryan.minigames.game.sandbus

data class SandColorSpec(
    val id: Byte,
    val label: String,
    val baseHex: Int,
    val lightHex: Int,
    val sparkleHex: Int,
    val shadeHex: Int,
    val deepHex: Int
) {
    fun tone(toneIdx: Int): Int = when (toneIdx) {
        1 -> lightHex
        2 -> shadeHex
        3 -> sparkleHex
        4 -> deepHex
        else -> baseHex
    }
}

enum class SandBusColor(
    val id: Byte,
    val label: String,
    val baseHex: Int,
    val lightHex: Int,
    val sparkleHex: Int,
    val shadeHex: Int,
    val deepHex: Int
) {
    RED(
        1, "Merah",
        0xFFE0453C.toInt(), 0xFFEE655C.toInt(), 0xFFF88880.toInt(),
        0xFFC6362E.toInt(), 0xFF9C251E.toInt()
    ),
    BLUE(
        2, "Biru",
        0xFF287FD6.toInt(), 0xFF4C9BE8.toInt(), 0xFF77B7F4.toInt(),
        0xFF1D67B1.toInt(), 0xFF144B85.toInt()
    ),
    YELLOW(
        3, "Kuning",
        0xFFF0B408.toInt(), 0xFFF8C93C.toInt(), 0xFFFFDC70.toInt(),
        0xFFD19A00.toInt(), 0xFFA47700.toInt()
    ),
    GREEN(
        4, "Hijau",
        0xFF2EA159.toInt(), 0xFF4EC078.toInt(), 0xFF76D698.toInt(),
        0xFF228145.toInt(), 0xFF176032.toInt()
    ),
    ORANGE(
        5, "Oranye",
        0xFFEE781F.toInt(), 0xFFF7964A.toInt(), 0xFFFFB478.toInt(),
        0xFFCC5F0E.toInt(), 0xFF9E4606.toInt()
    ),
    PURPLE(
        6, "Ungu",
        0xFF884BD1.toInt(), 0xFFA56EE6.toInt(), 0xFFC194F4.toInt(),
        0xFF6C35B0.toInt(), 0xFF502488.toInt()
    );

    fun toSpec(): SandColorSpec = SandColorSpec(id, label, baseHex, lightHex, sparkleHex, shadeHex, deepHex)

    fun tone(toneIdx: Int): Int = when (toneIdx) {
        1 -> lightHex
        2 -> shadeHex
        3 -> sparkleHex
        4 -> deepHex
        else -> baseHex
    }

    companion object {
        private val byId = Array<SandBusColor?>(8) { null }.apply {
            for (c in entries) this[c.id.toInt()] = c
        }
        fun fromId(id: Byte): SandBusColor? = byId.getOrNull(id.toInt())

        val STANDARD_PALETTE: List<SandColorSpec> = entries.map { it.toSpec() }

        // Hand-curated 6-color faithful portrait palette for Special Stage "My Girl"
        val MY_GIRL_PORTRAIT_PALETTE: List<SandColorSpec> = listOf(
            SandColorSpec(
                1, "Espresso",
                0xFF221817.toInt(), 0xFF332624.toInt(), 0xFF463532.toInt(),
                0xFF18100F.toInt(), 0xFF110B0A.toInt()
            ),
            SandColorSpec(
                2, "Coklat Kopi",
                0xFF6E4630.toInt(), 0xFF875A40.toInt(), 0xFFA17155.toInt(),
                0xFF553523.toInt(), 0xFF3D2417.toInt()
            ),
            SandColorSpec(
                3, "Marun Wine",
                0xFF7D243C.toInt(), 0xFF9C3550.toInt(), 0xFFBA4E6A.toInt(),
                0xFF61192C.toInt(), 0xFF47101F.toInt()
            ),
            SandColorSpec(
                4, "Karamel Kayu",
                0xFFC28B62.toInt(), 0xFFD6A27A.toInt(), 0xFFE8B994.toInt(),
                0xFFA3714C.toInt(), 0xFF825838.toInt()
            ),
            SandColorSpec(
                5, "Peach Kulit",
                0xFFF2C59E.toInt(), 0xFFFAD6B6.toInt(), 0xFFFFE5CE.toInt(),
                0xFFDBA981.toInt(), 0xFFBE8D66.toInt()
            ),
            SandColorSpec(
                6, "Putih Krem",
                0xFFFAF2E8.toInt(), 0xFFFFFBF5.toInt(), 0xFFFFFDF9.toInt(),
                0xFFE4D8CA.toInt(), 0xFFC7B8A7.toInt()
            )
        )

        // Hand-curated 6-color faithful portrait palette for Special Stage "Maomao"
        val MAOMAO_PORTRAIT_PALETTE: List<SandColorSpec> = listOf(
            SandColorSpec(
                1, "Biru Malam",
                0xFF0E1636.toInt(), 0xFF1A2654.toInt(), 0xFF293872.toInt(),
                0xFF090E24.toInt(), 0xFF050817.toInt()
            ),
            SandColorSpec(
                2, "Hijau Rambut",
                0xFF1B5240.toInt(), 0xFF286E58.toInt(), 0xFF3A8C72.toInt(),
                0xFF123B2D.toInt(), 0xFF0B271D.toInt()
            ),
            SandColorSpec(
                3, "Hijau Zaitun",
                0xFF76874E.toInt(), 0xFF90A364.toInt(), 0xFFACBF7E.toInt(),
                0xFF5D6C3B.toInt(), 0xFF45512A.toInt()
            ),
            SandColorSpec(
                4, "Kuning Emas",
                0xFFE6B655.toInt(), 0xFFF4CA74.toInt(), 0xFFFFDE96.toInt(),
                0xFFC7973A.toInt(), 0xFF9E7425.toInt()
            ),
            SandColorSpec(
                5, "Peach Kulit",
                0xFFF7D5AA.toInt(), 0xFFFFE3BF.toInt(), 0xFFFFF0D9.toInt(),
                0xFFDFB98B.toInt(), 0xFFC29B6C.toInt()
            ),
            SandColorSpec(
                6, "Merah Koral",
                0xFFCE4B46.toInt(), 0xFFE56862.toInt(), 0xFFF68A85.toInt(),
                0xFFAD3632.toInt(), 0xFF872421.toInt()
            )
        )

        private fun autoSpec(id: Byte, label: String, baseHex: Int): SandColorSpec {
            fun shift(rgb: Int, delta: Int): Int {
                val r = (((rgb ushr 16) and 0xFF) + delta).coerceIn(0, 255)
                val g = (((rgb ushr 8) and 0xFF) + delta).coerceIn(0, 255)
                val b = ((rgb and 0xFF) + delta).coerceIn(0, 255)
                return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            return SandColorSpec(
                id = id,
                label = label,
                baseHex = baseHex,
                lightHex = shift(baseHex, 20),
                sparkleHex = shift(baseHex, 38),
                shadeHex = shift(baseHex, -20),
                deepHex = shift(baseHex, -40)
            )
        }

        val CRIMSON_BLADE_PALETTE: List<SandColorSpec> = listOf(
            autoSpec(1, "Hitam Gelap", 0xFF1D1922.toInt()),
            autoSpec(2, "Merah Krimson", 0xFF8E2430.toInt()),
            autoSpec(3, "Abu Kabut", 0xFF6A626D.toInt()),
            autoSpec(4, "Mawar Kabut", 0xFFC87A7C.toInt()),
            autoSpec(5, "Emas Pedang", 0xFFC9A65B.toInt()),
            autoSpec(6, "Putih Kulit", 0xFFF4EBE1.toInt())
        )

        val LUNAR_FOX_PALETTE: List<SandColorSpec> = listOf(
            autoSpec(1, "Krem Kertas", 0xFFF5EDDC.toInt()),
            autoSpec(2, "Putih Bulu", 0xFFFDFBF6.toInt()),
            autoSpec(3, "Biru Bulan", 0xFF93AAB2.toInt()),
            autoSpec(4, "Hijau Daun", 0xFF8A9E7E.toInt()),
            autoSpec(5, "Tinta Gelap", 0xFF27323A.toInt())
        )

        val PHANTOM_MASK_PALETTE: List<SandColorSpec> = listOf(
            autoSpec(1, "Hitam Pekat", 0xFF141112.toInt()),
            autoSpec(2, "Merah Terang", 0xFFD91616.toInt()),
            autoSpec(3, "Merah Tua", 0xFF6E0C12.toInt()),
            autoSpec(4, "Putih Topeng", 0xFFF8F6F4.toInt())
        )

        val MARSHADOW_PALETTE: List<SandColorSpec> = listOf(
            autoSpec(1, "Krem Kertas", 0xFFF5EEDF.toInt()),
            autoSpec(2, "Abu Asap", 0xFF787E84.toInt()),
            autoSpec(3, "Ungu Gelap", 0xFF3A374E.toInt()),
            autoSpec(4, "Hitam Tinta", 0xFF1E222A.toInt()),
            autoSpec(5, "Oranye Mata", 0xFFDF753A.toInt())
        )

        val FROST_KNIGHT_PALETTE: List<SandColorSpec> = listOf(
            autoSpec(1, "Biru Jubah", 0xFF32527C.toInt()),
            autoSpec(2, "Biru Es", 0xFF8DB1CE.toInt()),
            autoSpec(3, "Abu Zirah", 0xFF787D85.toInt()),
            autoSpec(4, "Emas Rambut", 0xFFE5C26A.toInt()),
            autoSpec(5, "Peach Kulit", 0xFFF4D4B4.toInt()),
            autoSpec(6, "Putih Bulu", 0xFFF7F3EC.toInt())
        )

        val PINK_CAP_PALETTE: List<SandColorSpec> = listOf(
            autoSpec(1, "Krem Kertas", 0xFFF6EFE0.toInt()),
            autoSpec(2, "Pink Topi", 0xFFE6B2B6.toInt()),
            autoSpec(3, "Peach Wajah", 0xFFF0C8AE.toInt()),
            autoSpec(4, "Hijau Daun", 0xFF8EA484.toInt()),
            autoSpec(5, "Coklat Kepang", 0xFF5A463B.toInt()),
            autoSpec(6, "Hitam Baju", 0xFF20242A.toInt())
        )
    }
}

enum class BusDir(val dr: Int, val dc: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1);

    val isHorizontal: Boolean get() = dc != 0
}

/**
 * 3 Distinct Bus Sizes with 1 : 2 : 3 proportional tank capacities.
 */
enum class BusSize(
    val gridCells: Int,
    val capacityWeight: Int,
    val roadWidthNorm: Float,
    val scoopHalfCols: Int,
    val wheelPairs: Int
) {
    SMALL(gridCells = 2, capacityWeight = 1, roadWidthNorm = 0.095f, scoopHalfCols = 6, wheelPairs = 2),
    MEDIUM(gridCells = 3, capacityWeight = 2, roadWidthNorm = 0.124f, scoopHalfCols = 9, wheelPairs = 2),
    LARGE(gridCells = 4, capacityWeight = 3, roadWidthNorm = 0.152f, scoopHalfCols = 13, wheelPairs = 3)
}

data class ParkingBus(
    val id: Int,
    val colorId: Byte,
    var row: Int,
    var col: Int,
    val size: BusSize,
    val dir: BusDir,
    val capacity: Int,
    var removed: Boolean = false,
    var exiting: Boolean = false,
    var exitOffsetCells: Float = 0f,
    var exitTargetCells: Float = 0f
) {
    val length: Int get() = size.gridCells

    fun occupiedCells(): List<Pair<Int, Int>> = List(length) { i ->
        if (dir.isHorizontal) row to (col + i) else (row + i) to col
    }
}

/**
 * A bus actively cruising Left -> Right on the 1-lane straight highway underneath the Sand Aquarium.
 * Normalized road coordinate: 0.0f = left portal, 1.0f = right portal.
 * Enters at centerX = -halfW; wraps around (or permanently exits if full) ONLY once rearX >= 1.0f!
 */
data class RoadBus(
    val busId: Int,
    val colorId: Byte,
    val size: BusSize,
    val capacity: Int,
    var centerX: Float,
    val widthScale: Float = 1f,
    var filled: Int = 0,
    var isSucking: Boolean = false,
    var grainsThisLap: Int = 0,
    var dryLaps: Int = 0,
    var fullSoundPlayed: Boolean = false
) {
    val halfW: Float get() = size.roadWidthNorm * widthScale * 0.5f
    val rearX: Float get() = centerX - halfW
    val frontX: Float get() = centerX + halfW
    val isFull: Boolean get() = filled >= capacity
    val remaining: Int get() = (capacity - filled).coerceAtLeast(0)
    val fillRatio: Float get() = if (capacity <= 0) 1f else (filled.toFloat() / capacity).coerceIn(0f, 1f)
}

data class BlockedCrashInfo(
    val busId: Int,
    val blockerId: Int,
    val dir: BusDir,
    val freeCells: Int,
    val contactGridRow: Float,
    val contactGridCol: Float
)

data class SandSuctionParticle(
    val startXNorm: Float,
    val startYNorm: Float,
    val targetBusId: Int,
    val fallbackXNorm: Float,
    val colorId: Byte,
    var progress: Float = 0f
)

sealed class SandBusTapOutcome {
    data class Launched(val busId: Int) : SandBusTapOutcome()
    data class BlockedCrash(val crash: BlockedCrashInfo) : SandBusTapOutcome()
    data object RoadFull : SandBusTapOutcome()
    data object Ignored : SandBusTapOutcome()
}

data class SandBusStageConfig(
    val stageNumber: Int,
    val title: String,
    val isBoss: Boolean,
    val gridWidth: Int,
    val visibleHeight: Int,
    val totalHeight: Int,
    val sandGrid: ByteArray, // size = gridWidth * totalHeight; 100% filled (> 0) at start!
    val parkingRows: Int,
    val parkingCols: Int,
    val buses: List<ParkingBus>,
    val colorPalette: List<SandColorSpec> = SandBusColor.STANDARD_PALETTE,
    val initialRoadSlots: Int = 5,
    val maxRoadSlots: Int = 6,
    val isSpecialStage: Boolean = false
)
