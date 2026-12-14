package com.ryan.minigames.game.sandsort

import java.util.ArrayDeque

data class SandBottle(
    val id: Int,
    val layers: MutableList<Int> = mutableListOf(),
    val capacity: Int = 4
) {
    fun isFull(): Boolean = layers.size >= capacity
    fun isEmpty(): Boolean = layers.isEmpty()
    fun topColor(): Int? = layers.lastOrNull()
    fun isCompleted(): Boolean = layers.size == capacity && layers.all { it == layers[0] }

    fun copy(): SandBottle = SandBottle(id, layers.toMutableList(), capacity)
}

class SandSortEngine(var totalBottles: Int = 7) {

    companion object {
        const val CAPACITY = 4
        const val EMPTY_BUFFER_BOTTLES = 2
    }

    var bottles: MutableList<SandBottle> = mutableListOf()
    private var initialBottlesSnapshot: List<SandBottle> = emptyList()
    private val undoStack = ArrayDeque<List<SandBottle>>()

    var currentStage: Int = 1
    var movesCount: Int = 0
    var isWon: Boolean = false
    var selectedBottleIndex: Int = -1

    init {
        startNewGame(totalBottles)
    }

    fun startStage(stage: Int) {
        val spec = SandSortStages.get(stage)
        currentStage = spec.stage
        totalBottles = spec.totalBottles
        bottles = spec.bottles.mapIndexed { idx, layers ->
            SandBottle(idx, layers.toMutableList(), CAPACITY)
        }.toMutableList()
        initialBottlesSnapshot = bottles.map { it.copy() }
        undoStack.clear()
        movesCount = 0
        isWon = false
        selectedBottleIndex = -1
    }

    fun startNewGame(bottleCount: Int = totalBottles) {
        totalBottles = bottleCount.coerceIn(5, 11)
        val colorCount = totalBottles - EMPTY_BUFFER_BOTTLES

        // Generate guaranteed solvable puzzle
        bottles = generateSolvableLevel(colorCount, totalBottles)
        initialBottlesSnapshot = bottles.map { it.copy() }
        undoStack.clear()
        movesCount = 0
        isWon = false
        selectedBottleIndex = -1
    }

    fun restartCurrentLevel() {
        bottles = initialBottlesSnapshot.map { it.copy() }.toMutableList()
        undoStack.clear()
        movesCount = 0
        isWon = false
        selectedBottleIndex = -1
    }

    fun toJson(): String {
        val json = org.json.JSONObject()
        json.put("stage", currentStage)
        json.put("totalBottles", totalBottles)
        json.put("movesCount", movesCount)
        json.put("isWon", isWon)

        val bottlesArr = org.json.JSONArray()
        for (b in bottles) {
            val bObj = org.json.JSONObject()
            bObj.put("id", b.id)
            val layersArr = org.json.JSONArray()
            for (color in b.layers) {
                layersArr.put(color)
            }
            bObj.put("layers", layersArr)
            bottlesArr.put(bObj)
        }
        json.put("bottles", bottlesArr)

        val initArr = org.json.JSONArray()
        for (b in initialBottlesSnapshot) {
            val bObj = org.json.JSONObject()
            bObj.put("id", b.id)
            val layersArr = org.json.JSONArray()
            for (color in b.layers) {
                layersArr.put(color)
            }
            bObj.put("layers", layersArr)
            initArr.put(bObj)
        }
        json.put("initialBottles", initArr)

        return json.toString()
    }

    fun restoreFromJson(jsonStr: String): Boolean {
        return try {
            val json = org.json.JSONObject(jsonStr)
            val won = json.getBoolean("isWon")
            if (won) return false

            currentStage = json.optInt("stage", 1).coerceIn(1, SandSortStages.TOTAL_STAGES)
            totalBottles = json.getInt("totalBottles")
            movesCount = json.getInt("movesCount")
            isWon = false
            selectedBottleIndex = -1

            val bottlesArr = json.getJSONArray("bottles")
            val restoredBottles = mutableListOf<SandBottle>()
            for (i in 0 until bottlesArr.length()) {
                val bObj = bottlesArr.getJSONObject(i)
                val id = bObj.getInt("id")
                val layersArr = bObj.getJSONArray("layers")
                val layers = mutableListOf<Int>()
                for (j in 0 until layersArr.length()) {
                    layers.add(layersArr.getInt(j))
                }
                restoredBottles.add(SandBottle(id, layers, CAPACITY))
            }
            bottles = restoredBottles

            val initArr = json.optJSONArray("initialBottles")
            if (initArr != null) {
                val restoredInit = mutableListOf<SandBottle>()
                for (i in 0 until initArr.length()) {
                    val bObj = initArr.getJSONObject(i)
                    val id = bObj.getInt("id")
                    val layersArr = bObj.getJSONArray("layers")
                    val layers = mutableListOf<Int>()
                    for (j in 0 until layersArr.length()) {
                        layers.add(layersArr.getInt(j))
                    }
                    restoredInit.add(SandBottle(id, layers, CAPACITY))
                }
                initialBottlesSnapshot = restoredInit
            } else {
                initialBottlesSnapshot = bottles.map { it.copy() }
            }
            undoStack.clear()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun canTransfer(fromIdx: Int, toIdx: Int): Boolean {
        if (fromIdx == toIdx) return false
        if (fromIdx !in bottles.indices || toIdx !in bottles.indices) return false

        val from = bottles[fromIdx]
        val to = bottles[toIdx]

        if (from.isEmpty() || to.isFull()) return false
        if (to.isEmpty()) return true
        return to.topColor() == from.topColor()
    }

    fun transfer(fromIdx: Int, toIdx: Int): Boolean {
        if (!canTransfer(fromIdx, toIdx)) return false

        val from = bottles[fromIdx]
        val to = bottles[toIdx]
        val targetColor = from.topColor() ?: return false

        // Save snapshot for undo
        undoStack.push(bottles.map { it.copy() })

        // Pour all contiguous top units that fit
        while (!from.isEmpty() && from.topColor() == targetColor && !to.isFull()) {
            val unit = from.layers.removeAt(from.layers.size - 1)
            to.layers.add(unit)
        }

        movesCount++
        checkWinCondition()
        return true
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        bottles = undoStack.pop().map { it.copy() }.toMutableList()
        movesCount = (movesCount - 1).coerceAtLeast(0)
        isWon = false
        selectedBottleIndex = -1
        return true
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()

    private fun checkWinCondition() {
        isWon = bottles.all { it.isEmpty() || it.isCompleted() }
    }

    private fun generateSolvableLevel(colorCount: Int, totalBottleCount: Int): MutableList<SandBottle> {
        val result = MutableList(totalBottleCount) { index ->
            SandBottle(index, if (index < colorCount) MutableList(CAPACITY) { index } else mutableListOf())
        }

        // These two reverse moves guarantee at least one mixed bottle.
        val colors = (0 until colorCount).shuffled()
        val buffer = result[colorCount]
        fun shift(from: SandBottle, to: SandBottle, amount: Int) {
            repeat(amount) { to.layers.add(from.layers.removeAt(from.layers.lastIndex)) }
        }
        shift(result[colors[0]], buffer, 1)
        shift(result[colors[1]], buffer, 1)

        repeat(8 + colorCount * 3) {
            val moves = mutableListOf<Triple<SandBottle, SandBottle, Int>>()
            for (from in result) {
                val color = from.topColor() ?: continue
                val run = from.layers.asReversed().takeWhile { it == color }.size
                val available = run - 1
                if (available <= 0) continue
                for (to in result) {
                    if (to == from || to.isFull() || to.topColor() == color) continue
                    val limit = minOf(available, CAPACITY - to.layers.size)
                    moves.add(Triple(from, to, limit))
                }
            }
            val (from, to, limit) = moves.randomOrNull() ?: return@repeat
            shift(from, to, kotlin.random.Random.nextInt(1, limit + 1))
        }
        return result.shuffled().mapIndexed { id, bottle -> bottle.copy(id = id) }.toMutableList()
    }
}
