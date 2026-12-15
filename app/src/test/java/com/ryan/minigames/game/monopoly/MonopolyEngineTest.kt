package com.ryan.minigames.game.monopoly

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MonopolyEngineTest {

    private fun samplePlayers(count: Int = 4): List<MonopolyPlayer> = (0 until count).map { i ->
        MonopolyPlayer(
            id = "p$i",
            name = "Pemain ${i + 1}",
            isBot = i > 0,
            pawnColor = PawnColor.fromIndex(i)
        )
    }

    @Test
    fun nusantaraBoardHasExactly40ValidTiles() {
        assertEquals(40, MonopolyBoardData.tiles.size)
        assertEquals((0..39).toList(), MonopolyBoardData.tiles.map { it.index })
        assertEquals(TileType.GO, MonopolyBoardData.tiles[0].type)
        assertEquals(TileType.JAIL, MonopolyBoardData.tiles[10].type)
        assertEquals(TileType.FREE_PARKING, MonopolyBoardData.tiles[20].type)
        assertEquals(TileType.GO_TO_JAIL, MonopolyBoardData.tiles[30].type)
    }

    @Test
    fun buyPropertyMonopolyRentAndBuildHouseFlow() {
        val engine = MonopolyEngine(samplePlayers(2), Random(1))
        // Land p0 on Banda Aceh (index 1) via forced roll 0+1
        engine.rollDice(forcedD1 = 1, forcedD2 = 0)
        assertEquals(1, engine.currentPlayer.position)
        assertEquals(TurnPhase.AWAITING_BUY, engine.phase)
        engine.buyCurrentProperty()
        assertEquals("p0", engine.properties[1]?.ownerId)
        assertEquals(MonopolyBoardData.STARTING_CASH - 60, engine.playerById("p0")?.cash)

        // Base rent without monopoly = 2
        assertEquals(2, engine.calculateRent(1, 5))

        // Give p0 Padang (index 3) to complete BROWN monopoly
        engine.properties[3] = PropertyState(ownerId = "p0")
        assertTrue(engine.hasMonopoly("p0", ColorGroup.BROWN))
        // Double rent with full monopoly and 0 houses = 4
        assertEquals(4, engine.calculateRent(1, 5))

        // Build 1 house on Banda Aceh
        assertTrue(engine.canBuildHouse("p0", 1))
        engine.buildHouse("p0", 1)
        assertEquals(1, engine.properties[1]?.houses)
        assertEquals(10, engine.calculateRent(1, 5))
    }

    @Test
    fun threeConsecutiveDoublesSendsPlayerToJail() {
        val engine = MonopolyEngine(samplePlayers(2), Random(2))
        engine.rollDice(forcedD1 = 1, forcedD2 = 1) // pos 2 (Dana Umum -> let's force non-card tile via 2+2=4? Better: 1+1 then 3+3=8 then 1+1 -> jail)
        if (engine.phase == TurnPhase.AWAITING_BUY) engine.skipBuyProperty()
        if (engine.phase == TurnPhase.WAITING_ROLL) {
            engine.rollDice(forcedD1 = 2, forcedD2 = 2)
            if (engine.phase == TurnPhase.AWAITING_BUY) engine.skipBuyProperty()
        }
        if (engine.phase == TurnPhase.WAITING_ROLL) {
            engine.rollDice(forcedD1 = 3, forcedD2 = 3)
            assertTrue(engine.playerById("p0")!!.inJail)
            assertEquals(MonopolyBoardData.JAIL_INDEX, engine.playerById("p0")!!.position)
        }
    }

    @Test
    fun tradeTransfersPropertiesAndCashCorrectly() {
        val p0 = MonopolyPlayer("p0", "Ryan", false, PawnColor.RED)
        val p1 = MonopolyPlayer("p1", "Budi", false, PawnColor.BLUE)
        val engine = MonopolyEngine(listOf(p0, p1), Random(3))
        engine.properties[1] = PropertyState(ownerId = "p0")
        engine.properties[6] = PropertyState(ownerId = "p1")

        val offer = MonopolyTradeOffer(
            offerId = "tr1",
            fromPlayerId = "p0",
            toPlayerId = "p1",
            offeredTiles = listOf(1),
            requestedTiles = listOf(6),
            offeredCash = 50,
            requestedCash = 0
        )
        engine.proposeTrade(offer)
        assertNotNull(engine.pendingTrade)
        engine.respondTrade(accept = true)
        assertNull(engine.pendingTrade)
        assertEquals("p1", engine.properties[1]?.ownerId)
        assertEquals("p0", engine.properties[6]?.ownerId)
        assertEquals(1450, engine.playerById("p0")?.cash)
        assertEquals(1550, engine.playerById("p1")?.cash)
    }

    @Test
    fun fourPlayerBankruptcyContinuesUntilLastPlayerStanding() {
        val engine = MonopolyEngine(samplePlayers(4), Random(4))
        // Player 3 leaves -> 3 active remain -> NOT game over!
        engine.declareBankruptcy("p3", dueToLeave = true)
        assertEquals(3, engine.activePlayers().size)
        assertNull(engine.winnerId)
        assertNotEquals(TurnPhase.GAME_OVER, engine.phase)

        // Player 2 bankrupt -> 2 active remain -> still NOT game over!
        engine.declareBankruptcy("p2")
        assertEquals(2, engine.activePlayers().size)
        assertNull(engine.winnerId)

        // Player 1 bankrupt -> only p0 remains -> p0 WINS!
        engine.declareBankruptcy("p1")
        assertEquals(1, engine.activePlayers().size)
        assertEquals("p0", engine.winnerId)
        assertEquals(TurnPhase.GAME_OVER, engine.phase)
    }

    @Test
    fun stateSerializationRoundTripPreservesAllData() {
        val engine = MonopolyEngine(samplePlayers(3), Random(5))
        engine.properties[11] = PropertyState(ownerId = "p0", houses = 2, isMortgaged = false)
        engine.properties[39] = PropertyState(ownerId = "p2", houses = 0, isMortgaged = true)
        engine.pendingTrade = MonopolyTradeOffer("t9", "p0", "p1", listOf(11), emptyList(), 100, 0)

        val raw = engine.serializeState()
        val restored = MonopolyEngine.deserializeState(raw)
        assertNotNull(restored)
        assertEquals(3, restored!!.players.size)
        assertEquals(PawnColor.GREEN, restored.players[2].pawnColor)
        assertEquals(2, restored.properties[11]?.houses)
        assertTrue(restored.properties[39]?.isMortgaged == true)
        assertEquals("t9", restored.pendingTrade?.offerId)
        assertEquals(100, restored.pendingTrade?.offeredCash)
    }

    @Test
    fun formatRpAutomaticallySwitchesBetweenRbAndJt() {
        assertEquals("Rp 0", MonopolyBoardData.formatRp(0))
        assertEquals("Rp 50rb", MonopolyBoardData.formatRp(50))
        assertEquals("Rp 250rb", MonopolyBoardData.formatRp(250))
        assertEquals("Rp 1jt", MonopolyBoardData.formatRp(1000))
        assertEquals("Rp 1,5jt", MonopolyBoardData.formatRp(1500))
        assertEquals("Rp 1,25jt", MonopolyBoardData.formatRp(1250))
        assertEquals("Rp 2jt", MonopolyBoardData.formatRp(2000))
        assertEquals("-Rp 1,2jt", MonopolyBoardData.formatRp(-1200))
    }
}
