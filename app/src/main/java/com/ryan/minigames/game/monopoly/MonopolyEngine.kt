package com.ryan.minigames.game.monopoly

import kotlin.random.Random

class MonopolyEngine(
    initialPlayers: List<MonopolyPlayer>,
    private val rng: Random = Random.Default
) {
    val players: MutableList<MonopolyPlayer> = initialPlayers.toMutableList()
    val properties: MutableMap<Int, PropertyState> = mutableMapOf()
    var currentPlayerIndex: Int = 0
    var phase: TurnPhase = TurnPhase.WAITING_ROLL
    var lastDice1: Int = 1
    var lastDice2: Int = 1
    var consecutiveDoubles: Int = 0
    var rolledDoublesThisTurn: Boolean = false
    var pendingCreditorId: String? = null
    var pendingTrade: MonopolyTradeOffer? = null
    var winnerId: String? = null
    var lastLog: String = "Permainan Monopoli Nusantara dimulai!"
    var turnCount: Int = 1
    var revision: Long = 1L

    // Last move trace for smooth local + remote Online animations (dice -> walk -> card shuffle -> card move)
    var lastMoveSeq: Long = 0L
    var lastMoverId: String = ""
    var lastMoveFrom: Int = -1
    var lastIntermediateTile: Int = -1
    var lastCardTile: Int = -1
    var lastMoveTo: Int = -1
    var lastCardTitle: String = ""
    var lastCardBody: String = ""

    init {
        for (tile in MonopolyBoardData.tiles) {
            if (tile.type == TileType.PROPERTY || tile.type == TileType.STATION || tile.type == TileType.UTILITY) {
                properties[tile.index] = PropertyState()
            }
        }
        checkWinner()
    }

    val currentPlayer: MonopolyPlayer
        get() = players[currentPlayerIndex.coerceIn(0, players.lastIndex)]

    fun playerById(id: String): MonopolyPlayer? = players.firstOrNull { it.id == id }

    fun activePlayers(): List<MonopolyPlayer> = players.filter { !it.isBankrupt }

    fun hasMonopoly(playerId: String, group: ColorGroup): Boolean {
        if (group == ColorGroup.NONE) return false
        val groupTiles = MonopolyBoardData.tilesInGroup(group)
        return groupTiles.isNotEmpty() && groupTiles.all { properties[it.index]?.ownerId == playerId }
    }

    fun calculateRent(tileIndex: Int, diceTotal: Int): Int {
        val tile = MonopolyBoardData.tiles[tileIndex]
        val state = properties[tileIndex] ?: return 0
        val ownerId = state.ownerId ?: return 0
        if (state.isMortgaged) return 0

        return when (tile.type) {
            TileType.PROPERTY -> {
                val base = tile.rents.getOrElse(state.houses.coerceIn(0, 5)) { tile.rents.firstOrNull() ?: 0 }
                if (state.houses == 0 && hasMonopoly(ownerId, tile.group)) base * 2 else base
            }
            TileType.STATION -> {
                val ownedStations = MonopolyBoardData.tiles.count {
                    it.type == TileType.STATION && properties[it.index]?.ownerId == ownerId && properties[it.index]?.isMortgaged != true
                }
                when (ownedStations) {
                    1 -> 25
                    2 -> 50
                    3 -> 100
                    else -> 200
                }
            }
            TileType.UTILITY -> {
                val ownedUtilities = MonopolyBoardData.tiles.count {
                    it.type == TileType.UTILITY && properties[it.index]?.ownerId == ownerId && properties[it.index]?.isMortgaged != true
                }
                val mult = if (ownedUtilities >= 2) 10 else 4
                diceTotal * mult
            }
            else -> 0
        }
    }

    fun canBuildHouse(playerId: String, tileIndex: Int): Boolean {
        val p = playerById(playerId) ?: return false
        if (p.isBankrupt) return false
        val tile = MonopolyBoardData.tiles[tileIndex]
        if (tile.type != TileType.PROPERTY) return false
        val state = properties[tileIndex] ?: return false
        if (state.ownerId != playerId || state.isMortgaged || state.houses >= 5) return false
        if (!hasMonopoly(playerId, tile.group)) return false
        // None of the group's tiles may be mortgaged
        val groupTiles = MonopolyBoardData.tilesInGroup(tile.group)
        if (groupTiles.any { properties[it.index]?.isMortgaged == true }) return false
        // Even building rule: cannot exceed min houses in group by more than 0
        val minH = groupTiles.minOf { properties[it.index]?.houses ?: 0 }
        if (state.houses > minH) return false
        return p.cash >= tile.houseCost
    }

    fun buildHouse(playerId: String, tileIndex: Int): MonopolyActionFeedback {
        if (!canBuildHouse(playerId, tileIndex)) {
            return MonopolyActionFeedback("Belum bisa membangun di properti ini.")
        }
        val idx = players.indexOfFirst { it.id == playerId }
        val p = players[idx]
        val tile = MonopolyBoardData.tiles[tileIndex]
        val state = properties[tileIndex]!!
        val nextHouses = state.houses + 1
        players[idx] = p.copy(cash = p.cash - tile.houseCost)
        properties[tileIndex] = state.copy(houses = nextHouses)
        val label = if (nextHouses == 5) "Hotel" else "Rumah ke-$nextHouses"
        lastLog = "${p.name} membangun $label di ${tile.name} (${MonopolyBoardData.formatRp(tile.houseCost)})."
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.BUILD)
    }

    fun canSellHouse(playerId: String, tileIndex: Int): Boolean {
        val tile = MonopolyBoardData.tiles[tileIndex]
        if (tile.type != TileType.PROPERTY) return false
        val state = properties[tileIndex] ?: return false
        if (state.ownerId != playerId || state.houses <= 0) return false
        val groupTiles = MonopolyBoardData.tilesInGroup(tile.group)
        val maxH = groupTiles.maxOf { properties[it.index]?.houses ?: 0 }
        return state.houses == maxH
    }

    fun sellHouse(playerId: String, tileIndex: Int): MonopolyActionFeedback {
        if (!canSellHouse(playerId, tileIndex)) {
            return MonopolyActionFeedback("Tidak bisa menjual bangunan di petak ini.")
        }
        val idx = players.indexOfFirst { it.id == playerId }
        val p = players[idx]
        val tile = MonopolyBoardData.tiles[tileIndex]
        val state = properties[tileIndex]!!
        val refund = tile.houseCost / 2
        players[idx] = p.copy(cash = p.cash + refund)
        properties[tileIndex] = state.copy(houses = state.houses - 1)
        lastLog = "${p.name} menjual bangunan di ${tile.name} (+${MonopolyBoardData.formatRp(refund)})."
        resolveDebtIfSettled(idx)
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.BUY)
    }

    fun canMortgage(playerId: String, tileIndex: Int): Boolean {
        val tile = MonopolyBoardData.tiles[tileIndex]
        val state = properties[tileIndex] ?: return false
        if (state.ownerId != playerId || state.isMortgaged || state.houses > 0) return false
        if (tile.group != ColorGroup.NONE) {
            val groupTiles = MonopolyBoardData.tilesInGroup(tile.group)
            if (groupTiles.any { (properties[it.index]?.houses ?: 0) > 0 }) return false
        }
        return true
    }

    fun mortgageProperty(playerId: String, tileIndex: Int): MonopolyActionFeedback {
        if (!canMortgage(playerId, tileIndex)) {
            return MonopolyActionFeedback("Properti tidak bisa digadaikan.")
        }
        val idx = players.indexOfFirst { it.id == playerId }
        val p = players[idx]
        val tile = MonopolyBoardData.tiles[tileIndex]
        val loan = tile.price / 2
        players[idx] = p.copy(cash = p.cash + loan)
        properties[tileIndex] = properties[tileIndex]!!.copy(isMortgaged = true)
        lastLog = "${p.name} menggadaikan ${tile.name} (+${MonopolyBoardData.formatRp(loan)})."
        resolveDebtIfSettled(idx)
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.BUY)
    }

    fun canUnmortgage(playerId: String, tileIndex: Int): Boolean {
        val p = playerById(playerId) ?: return false
        val tile = MonopolyBoardData.tiles[tileIndex]
        val state = properties[tileIndex] ?: return false
        if (state.ownerId != playerId || !state.isMortgaged) return false
        val cost = ((tile.price / 2) * 1.1).toInt()
        return p.cash >= cost
    }

    fun unmortgageProperty(playerId: String, tileIndex: Int): MonopolyActionFeedback {
        if (!canUnmortgage(playerId, tileIndex)) {
            return MonopolyActionFeedback("Saldo belum cukup untuk menebus properti ini.")
        }
        val idx = players.indexOfFirst { it.id == playerId }
        val p = players[idx]
        val tile = MonopolyBoardData.tiles[tileIndex]
        val cost = ((tile.price / 2) * 1.1).toInt()
        players[idx] = p.copy(cash = p.cash - cost)
        properties[tileIndex] = properties[tileIndex]!!.copy(isMortgaged = false)
        lastLog = "${p.name} menebus ${tile.name} (${MonopolyBoardData.formatRp(cost)})."
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.BUY)
    }

    fun payJailFine(): MonopolyActionFeedback {
        if (phase != TurnPhase.WAITING_ROLL) return MonopolyActionFeedback("Belum waktunya.")
        val p = currentPlayer
        if (!p.inJail) return MonopolyActionFeedback("Kamu tidak di penjara.")
        if (p.cash < MonopolyBoardData.JAIL_FINE) {
            return MonopolyActionFeedback("Saldo tidak cukup untuk denda Rp 50rb.")
        }
        players[currentPlayerIndex] = p.copy(
            cash = p.cash - MonopolyBoardData.JAIL_FINE,
            inJail = false,
            jailTurns = 0
        )
        lastLog = "${p.name} membayar denda Rp 50rb dan bebas dari Penjara!"
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.RENT)
    }

    fun useJailFreeCard(): MonopolyActionFeedback {
        if (phase != TurnPhase.WAITING_ROLL) return MonopolyActionFeedback("Belum waktunya.")
        val p = currentPlayer
        if (!p.inJail || p.jailFreeCards <= 0) return MonopolyActionFeedback("Tidak punya kartu Bebas Penjara.")
        players[currentPlayerIndex] = p.copy(
            inJail = false,
            jailTurns = 0,
            jailFreeCards = p.jailFreeCards - 1
        )
        lastLog = "${p.name} memakai kartu Bebas Penjara!"
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.CARD)
    }

    fun rollDice(forcedD1: Int? = null, forcedD2: Int? = null): MonopolyActionFeedback {
        if (phase != TurnPhase.WAITING_ROLL) {
            return MonopolyActionFeedback("Tidak bisa mengocok dadu sekarang.")
        }
        val d1 = forcedD1 ?: rng.nextInt(1, 7)
        val d2 = forcedD2 ?: rng.nextInt(1, 7)
        lastDice1 = d1
        lastDice2 = d2
        val total = d1 + d2
        val isDouble = (d1 == d2)
        val p = currentPlayer
        val startPos = p.position

        // Reset card trace for this roll
        lastMoveSeq++
        lastMoverId = p.id
        lastMoveFrom = startPos
        lastIntermediateTile = -1
        lastCardTile = -1
        lastMoveTo = startPos
        lastCardTitle = ""
        lastCardBody = ""

        // Handle Jail roll
        if (p.inJail) {
            if (isDouble) {
                players[currentPlayerIndex] = p.copy(inJail = false, jailTurns = 0)
                rolledDoublesThisTurn = false
                consecutiveDoubles = 0
                val moveFeedback = moveCurrentPlayerBy(total, isDoubleRoll = false, prefix = "${p.name} dapat kembar ($d1+$d2) & bebas Penjara! ")
                lastMoveTo = players[currentPlayerIndex].position
                revision++
                return moveFeedback
            } else {
                val nextJailTurns = p.jailTurns + 1
                if (nextJailTurns >= 3) {
                    // 3rd failed roll: FREE exit from Jail with NO fine!
                    players[currentPlayerIndex] = p.copy(
                        inJail = false,
                        jailTurns = 0
                    )
                    val moveFeedback = moveCurrentPlayerBy(total, isDoubleRoll = false, prefix = "${p.name} selesai 3 giliran di Penjara & bebas GRATIS! Jalan $total. ")
                    lastMoveTo = players[currentPlayerIndex].position
                    revision++
                    return moveFeedback
                } else {
                    players[currentPlayerIndex] = p.copy(jailTurns = nextJailTurns)
                    phase = TurnPhase.TURN_ENDED
                    lastLog = "${p.name} kocok ($d1+$d2), belum kembar. Tetap di Penjara ($nextJailTurns/3)."
                    revision++
                    return MonopolyActionFeedback(lastLog, MonopolySoundEvent.JAIL)
                }
            }
        }

        // Normal roll: check 3 consecutive doubles -> Go To Jail!
        if (isDouble) {
            consecutiveDoubles++
            if (consecutiveDoubles >= 3) {
                sendCurrentPlayerToJail("${p.name} kocok kembar 3× berturut-turut! Langsung Masuk Penjara!")
                lastMoveTo = MonopolyBoardData.JAIL_INDEX
                revision++
                return MonopolyActionFeedback(lastLog, MonopolySoundEvent.JAIL, startPos, MonopolyBoardData.JAIL_INDEX, p.id)
            }
            rolledDoublesThisTurn = true
        } else {
            consecutiveDoubles = 0
            rolledDoublesThisTurn = false
        }

        val fb = moveCurrentPlayerBy(total, isDoubleRoll = isDouble, prefix = "${p.name} kocok ($d1+$d2=$total). ")
        lastMoveTo = players[currentPlayerIndex].position
        revision++
        return fb
    }

    private fun moveCurrentPlayerBy(steps: Int, isDoubleRoll: Boolean, prefix: String = ""): MonopolyActionFeedback {
        val p = currentPlayer
        val oldPos = p.position
        val rawNew = oldPos + steps
        val passedGo = rawNew >= 40
        val newPos = ((rawNew % 40) + 40) % 40
        var cash = p.cash
        var goNote = ""
        if (passedGo) {
            cash += MonopolyBoardData.GO_SALARY
            goNote = "Lewat MULAI (+Rp 200rb)! "
        }
        players[currentPlayerIndex] = p.copy(position = newPos, cash = cash)
        return resolveLanding(oldPos, newPos, isDoubleRoll, prefix + goNote)
    }

    private fun resolveLanding(
        fromPos: Int,
        tileIndex: Int,
        isDoubleRoll: Boolean,
        prefix: String
    ): MonopolyActionFeedback {
        val p = currentPlayer
        val tile = MonopolyBoardData.tiles[tileIndex]
        val nextBasePhase = if (isDoubleRoll) TurnPhase.WAITING_ROLL else TurnPhase.TURN_ENDED

        return when (tile.type) {
            TileType.GO, TileType.JAIL, TileType.FREE_PARKING -> {
                phase = nextBasePhase
                lastLog = "${prefix}Singgah di ${tile.name}."
                MonopolyActionFeedback(lastLog, MonopolySoundEvent.STEP, fromPos, tileIndex, p.id)
            }
            TileType.GO_TO_JAIL -> {
                lastIntermediateTile = tileIndex // Walk to tile 30 first, THEN move to Jail (10)!
                sendCurrentPlayerToJail("${prefix}Masuk Penjara!")
                MonopolyActionFeedback(lastLog, MonopolySoundEvent.JAIL, fromPos, MonopolyBoardData.JAIL_INDEX, p.id)
            }
            TileType.TAX -> {
                chargePlayer(currentPlayerIndex, tile.price, null, "${prefix}Bayar ${tile.name} (${MonopolyBoardData.formatRp(tile.price)}).", nextBasePhase)
                    .copy(movedFrom = fromPos, movedTo = tileIndex, moverId = p.id)
            }
            TileType.CHANCE -> {
                val card = MonopolyBoardData.chanceCards[rng.nextInt(MonopolyBoardData.chanceCards.size)]
                applyCard(card, "KESEMPATAN", fromPos, tileIndex, isDoubleRoll, prefix)
            }
            TileType.COMMUNITY -> {
                val card = MonopolyBoardData.communityCards[rng.nextInt(MonopolyBoardData.communityCards.size)]
                applyCard(card, "DANA UMUM", fromPos, tileIndex, isDoubleRoll, prefix)
            }
            TileType.PROPERTY, TileType.STATION, TileType.UTILITY -> {
                val prop = properties[tileIndex]!!
                when {
                    prop.ownerId == null -> {
                        // Always enter AWAITING_BUY even if cash is short so player can sell houses / mortgage assets first!
                        phase = TurnPhase.AWAITING_BUY
                        lastLog = if (p.cash >= tile.price) {
                            "${prefix}${tile.name} kosong (${MonopolyBoardData.formatRp(tile.price)}). Mau beli?"
                        } else {
                            "${prefix}${tile.name} kosong (${MonopolyBoardData.formatRp(tile.price)}). Jual rumah/gadai aset jika ingin membeli, atau Lewati."
                        }
                        MonopolyActionFeedback(lastLog, MonopolySoundEvent.STEP, fromPos, tileIndex, p.id)
                    }
                    prop.ownerId == p.id -> {
                        phase = nextBasePhase
                        lastLog = "${prefix}Singgah di properti sendiri (${tile.name})."
                        MonopolyActionFeedback(lastLog, MonopolySoundEvent.STEP, fromPos, tileIndex, p.id)
                    }
                    prop.isMortgaged -> {
                        phase = nextBasePhase
                        lastLog = "${prefix}${tile.name} sedang digadaikan, bebas sewa!"
                        MonopolyActionFeedback(lastLog, MonopolySoundEvent.STEP, fromPos, tileIndex, p.id)
                    }
                    else -> {
                        val rent = calculateRent(tileIndex, lastDice1 + lastDice2)
                        val ownerName = playerById(prop.ownerId)?.name ?: "Lawan"
                        chargePlayer(
                            currentPlayerIndex,
                            rent,
                            prop.ownerId,
                            "${prefix}Bayar sewa ${MonopolyBoardData.formatRp(rent)} ke $ownerName di ${tile.name}.",
                            nextBasePhase
                        ).copy(movedFrom = fromPos, movedTo = tileIndex, moverId = p.id)
                    }
                }
            }
        }
    }

    private fun applyCard(
        card: MonopolyCard,
        deckName: String,
        fromPos: Int,
        tileIndex: Int,
        isDoubleRoll: Boolean,
        prefix: String
    ): MonopolyActionFeedback {
        val p = currentPlayer
        val nextBasePhase = if (isDoubleRoll) TurnPhase.WAITING_ROLL else TurnPhase.TURN_ENDED
        lastCardTile = tileIndex
        lastCardTitle = "$deckName: ${card.title}"
        lastCardBody = card.description

        if (card.goToJail) {
            sendCurrentPlayerToJail("$deckName: ${card.title} — ${card.description}")
            return MonopolyActionFeedback(
                lastLog, MonopolySoundEvent.JAIL, fromPos, MonopolyBoardData.JAIL_INDEX, p.id,
                cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody
            )
        }
        if (card.jailFreeCard) {
            players[currentPlayerIndex] = p.copy(jailFreeCards = p.jailFreeCards + 1)
            phase = nextBasePhase
            lastLog = "$deckName: ${p.name} mendapat Kartu Bebas Penjara!"
            return MonopolyActionFeedback(
                lastLog, MonopolySoundEvent.CARD, fromPos, tileIndex, p.id,
                cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody
            )
        }
        if (card.moveTo != null) {
            val dest = card.moveTo
            val passedGo = dest < tileIndex || dest == 0
            val newCash = if (passedGo) p.cash + MonopolyBoardData.GO_SALARY else p.cash
            players[currentPlayerIndex] = p.copy(position = dest, cash = newCash)
            val fb = resolveLanding(fromPos, dest, isDoubleRoll, "$deckName (${card.title})! ")
            return fb.copy(cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody)
        }
        if (card.moveDelta != 0) {
            val dest = ((tileIndex + card.moveDelta) % 40 + 40) % 40
            players[currentPlayerIndex] = p.copy(position = dest)
            val fb = resolveLanding(fromPos, dest, isDoubleRoll, "$deckName (${card.title})! ")
            return fb.copy(cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody)
        }
        if (card.collectFromEach > 0) {
            var collected = 0
            for (i in players.indices) {
                if (i != currentPlayerIndex && !players[i].isBankrupt) {
                    val pay = card.collectFromEach.coerceAtMost(players[i].cash.coerceAtLeast(0))
                    players[i] = players[i].copy(cash = players[i].cash - pay)
                    collected += pay
                }
            }
            players[currentPlayerIndex] = players[currentPlayerIndex].copy(cash = players[currentPlayerIndex].cash + collected)
            phase = nextBasePhase
            lastLog = "$deckName: ${p.name} menerima ${MonopolyBoardData.formatRp(collected)} (${card.title})!"
            return MonopolyActionFeedback(
                lastLog, MonopolySoundEvent.BUY, fromPos, tileIndex, p.id,
                cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody
            )
        }
        if (card.perHouseCost > 0) {
            val totalHouses = properties.values.filter { it.ownerId == p.id }.sumOf { it.houses }
            val cost = totalHouses * card.perHouseCost
            return chargePlayer(
                currentPlayerIndex,
                cost,
                null,
                "$deckName: ${p.name} bayar renovasi ${MonopolyBoardData.formatRp(cost)}.",
                nextBasePhase
            ).copy(movedFrom = fromPos, movedTo = tileIndex, moverId = p.id, cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody)
        }
        if (card.cashDelta >= 0) {
            players[currentPlayerIndex] = p.copy(cash = p.cash + card.cashDelta)
            phase = nextBasePhase
            lastLog = "$deckName: ${p.name} +${MonopolyBoardData.formatRp(card.cashDelta)} (${card.title})."
            return MonopolyActionFeedback(
                lastLog, MonopolySoundEvent.BUY, fromPos, tileIndex, p.id,
                cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody
            )
        } else {
            return chargePlayer(
                currentPlayerIndex,
                -card.cashDelta,
                null,
                "$deckName: ${p.name} bayar ${MonopolyBoardData.formatRp(-card.cashDelta)} (${card.title}).",
                nextBasePhase
            ).copy(movedFrom = fromPos, movedTo = tileIndex, moverId = p.id, cardTileIndex = tileIndex, cardTitle = lastCardTitle, cardBody = lastCardBody)
        }
    }

    private fun chargePlayer(
        payerIdx: Int,
        amount: Int,
        creditorId: String?,
        msg: String,
        nextNormalPhase: TurnPhase
    ): MonopolyActionFeedback {
        val payer = players[payerIdx]
        val newCash = payer.cash - amount
        players[payerIdx] = payer.copy(cash = newCash)

        if (creditorId != null) {
            val cIdx = players.indexOfFirst { it.id == creditorId }
            if (cIdx >= 0 && !players[cIdx].isBankrupt) {
                players[cIdx] = players[cIdx].copy(cash = players[cIdx].cash + amount)
            }
        }

        return if (newCash < 0) {
            pendingCreditorId = creditorId
            phase = TurnPhase.AWAITING_DEBT
            lastLog = "$msg Saldo minus! Jual rumah/gadai properti atau nyatakan Bangkrut."
            MonopolyActionFeedback(lastLog, MonopolySoundEvent.RENT)
        } else {
            phase = nextNormalPhase
            lastLog = msg
            MonopolyActionFeedback(lastLog, MonopolySoundEvent.RENT)
        }
    }

    private fun resolveDebtIfSettled(playerIdx: Int) {
        if (phase == TurnPhase.AWAITING_DEBT && playerIdx == currentPlayerIndex && players[playerIdx].cash >= 0) {
            pendingCreditorId = null
            phase = if (rolledDoublesThisTurn) TurnPhase.WAITING_ROLL else TurnPhase.TURN_ENDED
            lastLog = "${players[playerIdx].name} berhasil melunasi utangnya!"
        }
    }

    private fun sendCurrentPlayerToJail(message: String) {
        val p = currentPlayer
        players[currentPlayerIndex] = p.copy(
            position = MonopolyBoardData.JAIL_INDEX,
            inJail = true,
            jailTurns = 0
        )
        consecutiveDoubles = 0
        rolledDoublesThisTurn = false
        phase = TurnPhase.TURN_ENDED
        lastLog = message
    }

    fun buyCurrentProperty(): MonopolyActionFeedback {
        if (phase != TurnPhase.AWAITING_BUY) return MonopolyActionFeedback("Tidak ada properti untuk dibeli.")
        val p = currentPlayer
        val tile = MonopolyBoardData.tiles[p.position]
        val state = properties[tile.index] ?: return MonopolyActionFeedback("Petak tidak bisa dibeli.")
        if (state.ownerId != null || p.cash < tile.price) return MonopolyActionFeedback("Tidak bisa membeli properti ini.")

        players[currentPlayerIndex] = p.copy(cash = p.cash - tile.price)
        properties[tile.index] = state.copy(ownerId = p.id)
        phase = if (rolledDoublesThisTurn) TurnPhase.WAITING_ROLL else TurnPhase.TURN_ENDED
        lastLog = "${p.name} membeli ${tile.name} seharga ${MonopolyBoardData.formatRp(tile.price)}!"
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.BUY)
    }

    fun skipBuyProperty(): MonopolyActionFeedback {
        if (phase != TurnPhase.AWAITING_BUY) return MonopolyActionFeedback("Tidak ada pembelian tertunda.")
        val p = currentPlayer
        val tile = MonopolyBoardData.tiles[p.position]
        phase = if (rolledDoublesThisTurn) TurnPhase.WAITING_ROLL else TurnPhase.TURN_ENDED
        lastLog = "${p.name} melewati pembelian ${tile.name}."
        revision++
        return MonopolyActionFeedback(lastLog)
    }

    fun declareBankruptcy(playerId: String = currentPlayer.id, dueToLeave: Boolean = false): MonopolyActionFeedback {
        val idx = players.indexOfFirst { it.id == playerId }
        if (idx < 0) return MonopolyActionFeedback("Pemain tidak ditemukan.")
        val p = players[idx]
        if (p.isBankrupt) return MonopolyActionFeedback("${p.name} sudah bangkrut.")

        val creditorId = if (idx == currentPlayerIndex) pendingCreditorId else null
        // Transfer or release all properties
        for ((tileIdx, st) in properties) {
            if (st.ownerId == p.id) {
                if (creditorId != null && !dueToLeave && playerById(creditorId)?.isBankrupt == false) {
                    properties[tileIdx] = st.copy(ownerId = creditorId, houses = 0)
                } else {
                    properties[tileIdx] = PropertyState()
                }
            }
        }
        players[idx] = p.copy(isBankrupt = true, hasLeft = dueToLeave, cash = 0)
        if (pendingTrade?.fromPlayerId == p.id || pendingTrade?.toPlayerId == p.id) {
            pendingTrade = null
        }

        val reason = if (dueToLeave) "${p.name} keluar dari permainan (dianggap Bangkrut)." else "${p.name} BANGKRUT dan tersingkir!"
        lastLog = reason

        if (checkWinner()) {
            val winnerName = winnerId?.let { playerById(it)?.name } ?: "Pemenang"
            lastLog = "$reason $winnerName MENANG!"
            revision++
            return MonopolyActionFeedback(lastLog, MonopolySoundEvent.WIN)
        }

        if (idx == currentPlayerIndex) {
            pendingCreditorId = null
            advanceToNextActivePlayer()
        }
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.BANKRUPT)
    }

    fun endTurn(): MonopolyActionFeedback {
        if (phase == TurnPhase.GAME_OVER) return MonopolyActionFeedback("Permainan sudah selesai.")
        if (phase == TurnPhase.AWAITING_DEBT) return MonopolyActionFeedback("Lunasi utang atau nyatakan Bangkrut terlebih dahulu.")
        if (phase == TurnPhase.AWAITING_BUY) skipBuyProperty()
        advanceToNextActivePlayer()
        lastLog = "Giliran ${currentPlayer.name} (Pion ${currentPlayer.pawnColor.label})."
        revision++
        return MonopolyActionFeedback(lastLog)
    }

    private fun advanceToNextActivePlayer() {
        consecutiveDoubles = 0
        rolledDoublesThisTurn = false
        pendingCreditorId = null
        val n = players.size
        for (step in 1..n) {
            val nextIdx = (currentPlayerIndex + step) % n
            if (!players[nextIdx].isBankrupt) {
                currentPlayerIndex = nextIdx
                break
            }
        }
        turnCount++
        phase = TurnPhase.WAITING_ROLL
    }

    private fun checkWinner(): Boolean {
        val alive = activePlayers()
        if (alive.size <= 1) {
            winnerId = alive.firstOrNull()?.id
            phase = TurnPhase.GAME_OVER
            return true
        }
        return false
    }

    // --- TRADE SYSTEM ---
    fun tradablePropertiesFor(playerId: String): List<MonopolyTile> {
        return MonopolyBoardData.tiles.filter { tile ->
            val st = properties[tile.index] ?: return@filter false
            if (st.ownerId != playerId || st.houses > 0) return@filter false
            // Color group must have zero houses anywhere to trade
            if (tile.group != ColorGroup.NONE) {
                val groupTiles = MonopolyBoardData.tilesInGroup(tile.group)
                if (groupTiles.any { (properties[it.index]?.houses ?: 0) > 0 }) return@filter false
            }
            true
        }
    }

    fun proposeTrade(offer: MonopolyTradeOffer): MonopolyActionFeedback {
        if (phase == TurnPhase.GAME_OVER) return MonopolyActionFeedback("Permainan sudah selesai.")
        val from = playerById(offer.fromPlayerId) ?: return MonopolyActionFeedback("Pengirim tidak valid.")
        val to = playerById(offer.toPlayerId) ?: return MonopolyActionFeedback("Penerima tidak valid.")
        if (from.isBankrupt || to.isBankrupt) return MonopolyActionFeedback("Pemain sudah bangkrut.")
        if (offer.offeredCash < 0 || offer.requestedCash < 0) return MonopolyActionFeedback("Jumlah uang tidak valid.")
        if (from.cash < offer.offeredCash || to.cash < offer.requestedCash) return MonopolyActionFeedback("Saldo tidak mencukupi untuk penawaran ini.")
        if (offer.offeredTiles.isEmpty() && offer.requestedTiles.isEmpty() && offer.offeredCash == 0 && offer.requestedCash == 0) {
            return MonopolyActionFeedback("Pilih minimal 1 properti atau uang untuk ditukar.")
        }
        val validFrom = tradablePropertiesFor(from.id).map { it.index }.toSet()
        val validTo = tradablePropertiesFor(to.id).map { it.index }.toSet()
        if (offer.offeredTiles.any { it !in validFrom } || offer.requestedTiles.any { it !in validTo }) {
            return MonopolyActionFeedback("Properti dengan bangunan tidak dapat ditukar.")
        }

        pendingTrade = offer
        if (to.isBot) {
            val accepted = evaluateBotTrade(offer)
            return if (accepted) {
                respondTrade(accept = true)
            } else {
                respondTrade(accept = false)
            }
        }
        lastLog = "${from.name} mengajukan penawaran tukar ke ${to.name}..."
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.CARD)
    }

    fun evaluateBotTrade(offer: MonopolyTradeOffer): Boolean {
        val botId = offer.toPlayerId
        var botGain = offer.offeredCash
        var botLoss = offer.requestedCash

        for (tIdx in offer.offeredTiles) {
            val tile = MonopolyBoardData.tiles[tIdx]
            val baseVal = if (properties[tIdx]?.isMortgaged == true) tile.price / 2 else tile.price
            // Bonus if this tile helps bot complete a monopoly!
            val groupTiles = MonopolyBoardData.tilesInGroup(tile.group)
            val alreadyOwned = groupTiles.count { properties[it.index]?.ownerId == botId }
            val bonus = if (groupTiles.isNotEmpty() && alreadyOwned == groupTiles.size - 1) 120 else 0
            botGain += baseVal + bonus
        }
        for (tIdx in offer.requestedTiles) {
            val tile = MonopolyBoardData.tiles[tIdx]
            val baseVal = if (properties[tIdx]?.isMortgaged == true) tile.price / 2 else tile.price
            val groupTiles = MonopolyBoardData.tilesInGroup(tile.group)
            val alreadyOwned = groupTiles.count { properties[it.index]?.ownerId == botId }
            // Bot strongly resists breaking its own monopoly
            val penalty = if (groupTiles.isNotEmpty() && alreadyOwned == groupTiles.size) 220 else 0
            botLoss += baseVal + penalty
        }
        return botGain >= (botLoss * 0.95).toInt()
    }

    fun respondTrade(accept: Boolean): MonopolyActionFeedback {
        val offer = pendingTrade ?: return MonopolyActionFeedback("Tidak ada penawaran aktif.")
        val fromIdx = players.indexOfFirst { it.id == offer.fromPlayerId }
        val toIdx = players.indexOfFirst { it.id == offer.toPlayerId }
        pendingTrade = null

        if (!accept || fromIdx < 0 || toIdx < 0) {
            val toName = players.getOrNull(toIdx)?.name ?: "Lawan"
            lastLog = "$toName menolak penawaran tukar."
            revision++
            return MonopolyActionFeedback(lastLog, MonopolySoundEvent.RENT)
        }

        val from = players[fromIdx]
        val to = players[toIdx]
        if (from.cash < offer.offeredCash || to.cash < offer.requestedCash) {
            lastLog = "Tukar dibatalkan karena saldo berubah."
            revision++
            return MonopolyActionFeedback(lastLog)
        }

        players[fromIdx] = from.copy(cash = from.cash - offer.offeredCash + offer.requestedCash)
        players[toIdx] = to.copy(cash = to.cash - offer.requestedCash + offer.offeredCash)

        for (tIdx in offer.offeredTiles) {
            properties[tIdx]?.let { properties[tIdx] = it.copy(ownerId = to.id) }
        }
        for (tIdx in offer.requestedTiles) {
            properties[tIdx]?.let { properties[tIdx] = it.copy(ownerId = from.id) }
        }

        lastLog = "Kesepakatan tercapai! ${from.name} & ${to.name} berhasil bertukar aset!"
        revision++
        return MonopolyActionFeedback(lastLog, MonopolySoundEvent.BUY)
    }

    // --- SMART AI BOT STEP (1 atomic action per tick for natural paced animations) ---
    fun executeBotStep(): MonopolyActionFeedback {
        val bot = currentPlayer
        if (!bot.isBot || phase == TurnPhase.GAME_OVER) return MonopolyActionFeedback("")

        return when (phase) {
            TurnPhase.WAITING_ROLL -> {
                if (bot.inJail) {
                    if (bot.jailFreeCards > 0) return useJailFreeCard()
                    if (bot.cash >= 350) return payJailFine()
                }
                rollDice()
            }
            TurnPhase.AWAITING_BUY -> {
                val tile = MonopolyBoardData.tiles[bot.position]
                val groupTiles = MonopolyBoardData.tilesInGroup(tile.group)
                val completesGroup = groupTiles.isNotEmpty() &&
                    groupTiles.count { properties[it.index]?.ownerId == bot.id } == groupTiles.size - 1
                if (bot.cash >= tile.price + 100 || (completesGroup && bot.cash >= tile.price)) {
                    buyCurrentProperty()
                } else {
                    skipBuyProperty()
                }
            }
            TurnPhase.AWAITING_DEBT -> {
                // First sell houses on any owned property
                val sellable = MonopolyBoardData.tiles.firstOrNull { canSellHouse(bot.id, it.index) }
                if (sellable != null) return sellHouse(bot.id, sellable.index)
                // Then mortgage unmortgaged properties
                val mortgagable = MonopolyBoardData.tiles.firstOrNull { canMortgage(bot.id, it.index) }
                if (mortgagable != null) return mortgageProperty(bot.id, mortgagable.index)
                // Otherwise declare bankruptcy
                declareBankruptcy(bot.id)
            }
            TurnPhase.TURN_ENDED -> {
                // Build a house if bot has plenty of spare cash
                val buildable = MonopolyBoardData.tiles.firstOrNull {
                    canBuildHouse(bot.id, it.index) && bot.cash >= it.houseCost + 250
                }
                if (buildable != null) return buildHouse(bot.id, buildable.index)
                // Unmortgage if rich
                val unmortgagable = MonopolyBoardData.tiles.firstOrNull {
                    canUnmortgage(bot.id, it.index) && bot.cash >= it.price + 200
                }
                if (unmortgagable != null) return unmortgageProperty(bot.id, unmortgagable.index)
                endTurn()
            }
            TurnPhase.GAME_OVER -> MonopolyActionFeedback("")
        }
    }

    // --- COMPACT PURE-KOTLIN SERIALIZATION FOR FIRESTORE ---
    fun serializeState(): String {
        val sb = StringBuilder()
        fun esc(s: String) = s.replace("|", "/").replace(";", ",").replace("\n", " ")
        sb.append("META|").append(currentPlayerIndex).append('|')
            .append(phase.name).append('|')
            .append(lastDice1).append('|')
            .append(lastDice2).append('|')
            .append(consecutiveDoubles).append('|')
            .append(if (rolledDoublesThisTurn) 1 else 0).append('|')
            .append(pendingCreditorId ?: "").append('|')
            .append(winnerId ?: "").append('|')
            .append(turnCount).append('|')
            .append(revision).append('|')
            .append(esc(lastLog)).append('\n')

        for (p in players) {
            sb.append("P|").append(esc(p.id)).append('|')
                .append(esc(p.name)).append('|')
                .append(if (p.isBot) 1 else 0).append('|')
                .append(p.pawnColor.ordinal).append('|')
                .append(p.position).append('|')
                .append(p.cash).append('|')
                .append(if (p.inJail) 1 else 0).append('|')
                .append(p.jailTurns).append('|')
                .append(p.jailFreeCards).append('|')
                .append(if (p.isBankrupt) 1 else 0).append('|')
                .append(if (p.hasLeft) 1 else 0).append('\n')
        }
        for ((idx, st) in properties) {
            if (st.ownerId != null) {
                sb.append("PROP|").append(idx).append('|')
                    .append(esc(st.ownerId)).append('|')
                    .append(st.houses).append('|')
                    .append(if (st.isMortgaged) 1 else 0).append('\n')
            }
        }
        pendingTrade?.let { tr ->
            sb.append("TRADE|").append(esc(tr.offerId)).append('|')
                .append(esc(tr.fromPlayerId)).append('|')
                .append(esc(tr.toPlayerId)).append('|')
                .append(tr.offeredTiles.joinToString(",")).append('|')
                .append(tr.requestedTiles.joinToString(",")).append('|')
                .append(tr.offeredCash).append('|')
                .append(tr.requestedCash).append('\n')
        }
        sb.append("MOVE|").append(lastMoveSeq).append('|')
            .append(esc(lastMoverId)).append('|')
            .append(lastMoveFrom).append('|')
            .append(lastCardTile).append('|')
            .append(lastMoveTo).append('|')
            .append(esc(lastCardTitle)).append('|')
            .append(esc(lastCardBody)).append('|')
            .append(lastIntermediateTile).append('\n')
        return sb.toString()
    }

    companion object {
        fun deserializeState(serialized: String): MonopolyEngine? {
            if (serialized.isBlank()) return null
            val lines = serialized.lines().filter { it.isNotBlank() }
            val players = mutableListOf<MonopolyPlayer>()
            val props = mutableMapOf<Int, PropertyState>()
            var metaParts: List<String>? = null
            var moveParts: List<String>? = null
            var trade: MonopolyTradeOffer? = null

            for (line in lines) {
                val parts = line.split('|')
                when (parts.firstOrNull()) {
                    "META" -> metaParts = parts
                    "MOVE" -> moveParts = parts
                    "P" -> if (parts.size >= 12) {
                        players.add(
                            MonopolyPlayer(
                                id = parts[1],
                                name = parts[2],
                                isBot = parts[3] == "1",
                                pawnColor = PawnColor.fromIndex(parts[4].toIntOrNull() ?: 0),
                                position = parts[5].toIntOrNull() ?: 0,
                                cash = parts[6].toIntOrNull() ?: MonopolyBoardData.STARTING_CASH,
                                inJail = parts[7] == "1",
                                jailTurns = parts[8].toIntOrNull() ?: 0,
                                jailFreeCards = parts[9].toIntOrNull() ?: 0,
                                isBankrupt = parts[10] == "1",
                                hasLeft = parts[11] == "1"
                            )
                        )
                    }
                    "PROP" -> if (parts.size >= 5) {
                        val idx = parts[1].toIntOrNull() ?: continue
                        props[idx] = PropertyState(
                            ownerId = parts[2].ifEmpty { null },
                            houses = parts[3].toIntOrNull() ?: 0,
                            isMortgaged = parts[4] == "1"
                        )
                    }
                    "TRADE" -> if (parts.size >= 8) {
                        val off = parts[4].split(',').mapNotNull { it.toIntOrNull() }
                        val req = parts[5].split(',').mapNotNull { it.toIntOrNull() }
                        trade = MonopolyTradeOffer(
                            offerId = parts[1],
                            fromPlayerId = parts[2],
                            toPlayerId = parts[3],
                            offeredTiles = off,
                            requestedTiles = req,
                            offeredCash = parts[6].toIntOrNull() ?: 0,
                            requestedCash = parts[7].toIntOrNull() ?: 0
                        )
                    }
                }
            }
            if (players.isEmpty() || metaParts == null || metaParts.size < 12) return null
            val engine = MonopolyEngine(players)
            for ((k, v) in props) engine.properties[k] = v
            engine.currentPlayerIndex = (metaParts[1].toIntOrNull() ?: 0).coerceIn(0, players.lastIndex)
            engine.phase = runCatching { TurnPhase.valueOf(metaParts[2]) }.getOrDefault(TurnPhase.WAITING_ROLL)
            engine.lastDice1 = metaParts[3].toIntOrNull() ?: 1
            engine.lastDice2 = metaParts[4].toIntOrNull() ?: 1
            engine.consecutiveDoubles = metaParts[5].toIntOrNull() ?: 0
            engine.rolledDoublesThisTurn = metaParts[6] == "1"
            engine.pendingCreditorId = metaParts[7].ifEmpty { null }
            engine.winnerId = metaParts[8].ifEmpty { null }
            engine.turnCount = metaParts[9].toIntOrNull() ?: 1
            engine.revision = metaParts[10].toLongOrNull() ?: 1L
            engine.lastLog = metaParts[11]
            engine.pendingTrade = trade
            if (moveParts != null && moveParts.size >= 8) {
                engine.lastMoveSeq = moveParts[1].toLongOrNull() ?: 0L
                engine.lastMoverId = moveParts[2]
                engine.lastMoveFrom = moveParts[3].toIntOrNull() ?: -1
                engine.lastCardTile = moveParts[4].toIntOrNull() ?: -1
                engine.lastMoveTo = moveParts[5].toIntOrNull() ?: -1
                engine.lastCardTitle = moveParts[6]
                engine.lastCardBody = moveParts[7]
                engine.lastIntermediateTile = moveParts.getOrNull(8)?.toIntOrNull() ?: -1
            }
            return engine
        }
    }
}
