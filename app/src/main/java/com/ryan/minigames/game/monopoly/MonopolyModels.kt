package com.ryan.minigames.game.monopoly

enum class TileType {
    GO,
    PROPERTY,
    STATION,
    UTILITY,
    TAX,
    CHANCE,
    COMMUNITY,
    JAIL,
    FREE_PARKING,
    GO_TO_JAIL
}

enum class ColorGroup(val label: String, val colorHex: Int) {
    NONE("", 0xFFE3D9C6.toInt()),
    BROWN("Sumatera Utara", 0xFF7B4B36.toInt()),
    LIGHT_BLUE("Sumatera Selatan", 0xFF5D92B1.toInt()),
    PINK("Jawa Barat", 0xFFA64D79.toInt()),
    ORANGE("Jawa Tengah & DIY", 0xFFD97D2B.toInt()),
    RED("Jawa Timur", 0xFFC44237.toInt()),
    YELLOW("Bali & Nusa Tenggara", 0xFFD6A428.toInt()),
    GREEN("Sulawesi & Kalimantan", 0xFF3A7D56.toInt()),
    DARK_BLUE("Ibu Kota", 0xFF2B4C7E.toInt())
}

enum class PawnColor(val label: String, val colorInt: Int) {
    RED("Merah", 0xFFC45A3D.toInt()),
    BLUE("Biru", 0xFF395575.toInt()),
    GREEN("Hijau", 0xFF3A6E53.toInt()),
    YELLOW("Kuning", 0xFFC98C32.toInt());

    companion object {
        fun fromIndex(index: Int): PawnColor = entries[index.coerceIn(0, entries.lastIndex)]
    }
}

enum class TurnPhase {
    WAITING_ROLL,
    AWAITING_BUY,
    AWAITING_DEBT,
    TURN_ENDED,
    GAME_OVER
}

enum class MonopolySoundEvent {
    DICE,
    STEP,
    BUY,
    RENT,
    BUILD,
    CARD,
    JAIL,
    BANKRUPT,
    WIN
}

data class MonopolyTile(
    val index: Int,
    val name: String,
    val shortName: String,
    val type: TileType,
    val group: ColorGroup = ColorGroup.NONE,
    val price: Int = 0,
    val rents: List<Int> = emptyList(), // [base, 1h, 2h, 3h, 4h, hotel]
    val houseCost: Int = 0
)

data class PropertyState(
    val ownerId: String? = null,
    val houses: Int = 0, // 0..4 houses, 5 = hotel
    val isMortgaged: Boolean = false
)

data class MonopolyPlayer(
    val id: String,
    val name: String,
    val isBot: Boolean,
    val pawnColor: PawnColor,
    val position: Int = 0,
    val cash: Int = 1500,
    val inJail: Boolean = false,
    val jailTurns: Int = 0,
    val jailFreeCards: Int = 0,
    val isBankrupt: Boolean = false,
    val hasLeft: Boolean = false
)

data class MonopolyTradeOffer(
    val offerId: String,
    val fromPlayerId: String,
    val toPlayerId: String,
    val offeredTiles: List<Int>,
    val requestedTiles: List<Int>,
    val offeredCash: Int,
    val requestedCash: Int
)

data class MonopolyCard(
    val title: String,
    val description: String,
    val cashDelta: Int = 0,
    val moveTo: Int? = null,
    val moveDelta: Int = 0,
    val goToJail: Boolean = false,
    val jailFreeCard: Boolean = false,
    val collectFromEach: Int = 0,
    val perHouseCost: Int = 0
)

data class MonopolyActionFeedback(
    val message: String,
    val sound: MonopolySoundEvent? = null,
    val movedFrom: Int? = null,
    val movedTo: Int? = null,
    val moverId: String? = null,
    val cardTileIndex: Int? = null,
    val cardTitle: String? = null,
    val cardBody: String? = null
)

object MonopolyBoardData {
    const val STARTING_CASH = 1500
    const val GO_SALARY = 200
    const val JAIL_FINE = 50
    const val JAIL_INDEX = 10

    val tiles: List<MonopolyTile> = listOf(
        MonopolyTile(0, "MULAI (GO)", "MULAI", TileType.GO),
        MonopolyTile(1, "Banda Aceh", "Aceh", TileType.PROPERTY, ColorGroup.BROWN, 60, listOf(2, 10, 30, 90, 160, 250), 50),
        MonopolyTile(2, "Dana Umum", "Dana Umum", TileType.COMMUNITY),
        MonopolyTile(3, "Padang", "Padang", TileType.PROPERTY, ColorGroup.BROWN, 60, listOf(4, 20, 60, 180, 320, 450), 50),
        MonopolyTile(4, "Pajak Penghasilan", "Pajak 200", TileType.TAX, price = 200),
        MonopolyTile(5, "Stasiun Gambir", "Gambir", TileType.STATION, price = 200),
        MonopolyTile(6, "Palembang", "Palembang", TileType.PROPERTY, ColorGroup.LIGHT_BLUE, 100, listOf(6, 30, 90, 270, 400, 550), 50),
        MonopolyTile(7, "Kesempatan", "Kesempatan", TileType.CHANCE),
        MonopolyTile(8, "Lampung", "Lampung", TileType.PROPERTY, ColorGroup.LIGHT_BLUE, 100, listOf(6, 30, 90, 270, 400, 550), 50),
        MonopolyTile(9, "Bengkulu", "Bengkulu", TileType.PROPERTY, ColorGroup.LIGHT_BLUE, 120, listOf(8, 40, 100, 300, 450, 600), 50),

        MonopolyTile(10, "Penjara / Lewat", "PENJARA", TileType.JAIL),
        MonopolyTile(11, "Bandung", "Bandung", TileType.PROPERTY, ColorGroup.PINK, 140, listOf(10, 50, 150, 450, 625, 750), 100),
        MonopolyTile(12, "PLN Listrik", "PLN", TileType.UTILITY, price = 150),
        MonopolyTile(13, "Bogor", "Bogor", TileType.PROPERTY, ColorGroup.PINK, 140, listOf(10, 50, 150, 450, 625, 750), 100),
        MonopolyTile(14, "Cirebon", "Cirebon", TileType.PROPERTY, ColorGroup.PINK, 160, listOf(12, 60, 180, 500, 700, 900), 100),
        MonopolyTile(15, "Pelabuhan Priok", "Tj. Priok", TileType.STATION, price = 200),
        MonopolyTile(16, "Semarang", "Semarang", TileType.PROPERTY, ColorGroup.ORANGE, 180, listOf(14, 70, 200, 550, 750, 950), 100),
        MonopolyTile(17, "Dana Umum", "Dana Umum", TileType.COMMUNITY),
        MonopolyTile(18, "Solo", "Solo", TileType.PROPERTY, ColorGroup.ORANGE, 180, listOf(14, 70, 200, 550, 750, 950), 100),
        MonopolyTile(19, "Yogyakarta", "Jogja", TileType.PROPERTY, ColorGroup.ORANGE, 200, listOf(16, 80, 220, 600, 800, 1000), 100),

        MonopolyTile(20, "Parkir Bebas", "PARKIR", TileType.FREE_PARKING),
        MonopolyTile(21, "Surabaya", "Surabaya", TileType.PROPERTY, ColorGroup.RED, 220, listOf(18, 90, 250, 700, 875, 1050), 150),
        MonopolyTile(22, "Kesempatan", "Kesempatan", TileType.CHANCE),
        MonopolyTile(23, "Malang", "Malang", TileType.PROPERTY, ColorGroup.RED, 220, listOf(18, 90, 250, 700, 875, 1050), 150),
        MonopolyTile(24, "Batu", "Batu", TileType.PROPERTY, ColorGroup.RED, 240, listOf(20, 100, 300, 750, 925, 1100), 150),
        MonopolyTile(25, "Bandara Soetta", "Soetta", TileType.STATION, price = 200),
        MonopolyTile(26, "Denpasar", "Denpasar", TileType.PROPERTY, ColorGroup.YELLOW, 260, listOf(22, 110, 330, 800, 975, 1150), 150),
        MonopolyTile(27, "Ubud", "Ubud", TileType.PROPERTY, ColorGroup.YELLOW, 260, listOf(22, 110, 330, 800, 975, 1150), 150),
        MonopolyTile(28, "PDAM Air", "PDAM", TileType.UTILITY, price = 150),
        MonopolyTile(29, "Lombok", "Lombok", TileType.PROPERTY, ColorGroup.YELLOW, 280, listOf(24, 120, 360, 850, 1025, 1200), 150),

        MonopolyTile(30, "Masuk Penjara", "KE PENJARA", TileType.GO_TO_JAIL),
        MonopolyTile(31, "Makassar", "Makassar", TileType.PROPERTY, ColorGroup.GREEN, 300, listOf(26, 130, 390, 900, 1100, 1275), 200),
        MonopolyTile(32, "Manado", "Manado", TileType.PROPERTY, ColorGroup.GREEN, 300, listOf(26, 130, 390, 900, 1100, 1275), 200),
        MonopolyTile(33, "Dana Umum", "Dana Umum", TileType.COMMUNITY),
        MonopolyTile(34, "Balikpapan", "Balikpapan", TileType.PROPERTY, ColorGroup.GREEN, 320, listOf(28, 150, 450, 1000, 1200, 1400), 200),
        MonopolyTile(35, "Pel. Bakauheni", "Bakauheni", TileType.STATION, price = 200),
        MonopolyTile(36, "Kesempatan", "Kesempatan", TileType.CHANCE),
        MonopolyTile(37, "Jakarta Pusat", "Jakarta", TileType.PROPERTY, ColorGroup.DARK_BLUE, 350, listOf(35, 175, 500, 1100, 1300, 1500), 200),
        MonopolyTile(38, "Pajak Mewah", "Pajak 100", TileType.TAX, price = 100),
        MonopolyTile(39, "IKN Nusantara", "IKN", TileType.PROPERTY, ColorGroup.DARK_BLUE, 400, listOf(50, 200, 600, 1400, 1700, 2000), 200)
    )

    val chanceCards: List<MonopolyCard> = listOf(
        MonopolyCard("Maju ke MULAI", "Dapat gaji Rp 200rb!", moveTo = 0),
        MonopolyCard("Liburan ke Denpasar", "Maju ke Denpasar. Lewat Mulai dapat Rp 200rb.", moveTo = 26),
        MonopolyCard("Perjalanan ke Jakarta", "Maju ke Jakarta Pusat.", moveTo = 37),
        MonopolyCard("Naik Kereta Gambir", "Maju ke Stasiun Gambir. Lewat Mulai dapat Rp 200rb.", moveTo = 5),
        MonopolyCard("Dividen UMKM", "Bisnis lokal untung! Terima Rp 150rb.", cashDelta = 150),
        MonopolyCard("Tilang Ganjil-Genap", "Bayar denda lalu lintas Rp 50rb.", cashDelta = -50),
        MonopolyCard("Kartu Bebas Penjara", "Simpan kartu ini untuk keluar dari penjara gratis!", jailFreeCard = true),
        MonopolyCard("Mundur 3 Langkah", "Terlewat jalan tol! Mundur 3 petak.", moveDelta = -3),
        MonopolyCard("Renovasi Properti", "Bayar Rp 25rb per rumah yang kamu miliki.", perHouseCost = 25),
        MonopolyCard("Masuk Penjara!", "Langsung masuk penjara tanpa melewati Mulai.", goToJail = true),
        MonopolyCard("Bonus Kinerja", "Terima bonus Rp 100rb dari Bank Nusantara.", cashDelta = 100),
        MonopolyCard("Traktir Kopi", "Bayar Rp 40rb untuk traktir teman di warung kopi.", cashDelta = -40)
    )

    val communityCards: List<MonopolyCard> = listOf(
        MonopolyCard("THR Cair!", "Selamat! Terima THR sebesar Rp 200rb.", cashDelta = 200),
        MonopolyCard("Menang Arisan RT", "Terima Rp 50rb dari setiap pemain aktif!", collectFromEach = 50),
        MonopolyCard("Beasiswa Pendidikan", "Bayar iuran pendidikan Rp 75rb.", cashDelta = -75),
        MonopolyCard("Refund Pajak", "Kelebihan bayar pajak dikembalikan Rp 80rb.", cashDelta = 80),
        MonopolyCard("Kartu Bebas Penjara", "Bantuan hukum! Simpan untuk keluar dari penjara.", jailFreeCard = true),
        MonopolyCard("Biaya Rumah Sakit", "Bayar tagihan klinik Rp 100rb.", cashDelta = -100),
        MonopolyCard("Juara Lomba 17-an", "Hadiah lomba panjat pinang! Terima Rp 100rb.", cashDelta = 100),
        MonopolyCard("Donasi Bencana", "Berbagi untuk sesama. Bayar Rp 50rb.", cashDelta = -50),
        MonopolyCard("Maju ke MULAI", "Kembali ke petak MULAI dan ambil gaji Rp 200rb!", moveTo = 0),
        MonopolyCard("Masuk Penjara!", "Langsung masuk penjara tanpa melewati Mulai.", goToJail = true),
        MonopolyCard("Warisan Tanah", "Terima dana hibah keluarga Rp 150rb.", cashDelta = 150),
        MonopolyCard("Iuran Kebersihan", "Bayar iuran lingkungan Rp 30rb.", cashDelta = -30)
    )

    fun tilesInGroup(group: ColorGroup): List<MonopolyTile> =
        if (group == ColorGroup.NONE) emptyList() else tiles.filter { it.group == group }

    fun formatRp(amount: Int): String {
        if (amount == 0) return "Rp 0"
        val sign = if (amount < 0) "-" else ""
        val absVal = kotlin.math.abs(amount)
        return if (absVal >= 1000) {
            val millions = absVal / 1000
            val remainder = absVal % 1000
            if (remainder == 0) {
                "${sign}Rp ${millions}jt"
            } else {
                // Keep up to 2 significant decimal digits without trailing zeros (e.g., 1500 -> 1,5jt, 1250 -> 1,25jt)
                val dec = String.format(java.util.Locale.US, "%03d", remainder).trimEnd('0')
                "${sign}Rp $millions,${dec}jt"
            }
        } else {
            "${sign}Rp ${absVal}rb"
        }
    }
}
