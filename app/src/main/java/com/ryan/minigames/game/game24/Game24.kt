package com.ryan.minigames.game.game24

import com.ryan.minigames.ui.common.toIntArray
import com.ryan.minigames.ui.common.toJsonArray
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.random.Random

internal data class Fraction private constructor(val numerator: Long, val denominator: Long) {
    companion object {
        fun of(n: Long, d: Long = 1): Fraction {
            require(d != 0L)
            var a = abs(n)
            var b = abs(d)
            while (b > 0) {
                val rest = a % b
                a = b
                b = rest
            }
            val sign = if (d < 0) -1 else 1
            return Fraction(n / a * sign, abs(d) / a)
        }
    }
    override fun toString() = if (denominator == 1L) numerator.toString() else "$numerator/$denominator"
}

internal enum class Operation(val symbol: String) {
    ADD("+"), SUBTRACT("\u2212"), MULTIPLY("\u00D7"), DIVIDE("\u00F7");
    fun apply(left: Fraction, right: Fraction): Fraction? {
        val (a, b) = left
        val (c, d) = right
        return when (this) {
            ADD -> Fraction.of(a * d + b * c, b * d)
            SUBTRACT -> Fraction.of(a * d - b * c, b * d)
            MULTIPLY -> Fraction.of(a * c, b * d)
            DIVIDE -> if (c == 0L) null else Fraction.of(a * d, b * c)
        }
    }
}

/**
 * Grouping patterns for 4 numbers (A, B, C, D) with 3 operators.
 * Covers flat precedence plus all 5 Catalan binary trees so every classic 24 puzzle is solvable.
 */
internal enum class BracketPattern(
    val label: String,
    val openBefore: IntArray,   // number of '(' drawn before number slot 0..3
    val closeAfter: IntArray    // number of ')' drawn after number slot 0..3
) {
    NONE("Tanpa Kurung", intArrayOf(0, 0, 0, 0), intArrayOf(0, 0, 0, 0)),
    FRONT("(A \u25A1 B) \u25A1 C \u25A1 D", intArrayOf(1, 0, 0, 0), intArrayOf(0, 1, 0, 0)),
    MIDDLE("A \u25A1 (B \u25A1 C) \u25A1 D", intArrayOf(0, 1, 0, 0), intArrayOf(0, 0, 1, 0)),
    BACK("A \u25A1 B \u25A1 (C \u25A1 D)", intArrayOf(0, 0, 1, 0), intArrayOf(0, 0, 0, 1)),
    TWO_GROUPS("(A \u25A1 B) \u25A1 (C \u25A1 D)", intArrayOf(1, 0, 1, 0), intArrayOf(0, 1, 0, 1)),
    NESTED_LEFT("((A \u25A1 B) \u25A1 C) \u25A1 D", intArrayOf(2, 0, 0, 0), intArrayOf(0, 1, 1, 0)),
    NESTED_RIGHT("A \u25A1 (B \u25A1 (C \u25A1 D))", intArrayOf(0, 1, 1, 0), intArrayOf(0, 0, 0, 2)),
    LEFT_INNER("(A \u25A1 (B \u25A1 C)) \u25A1 D", intArrayOf(1, 1, 0, 0), intArrayOf(0, 0, 2, 0)),
    RIGHT_INNER("A \u25A1 ((B \u25A1 C) \u25A1 D)", intArrayOf(0, 2, 0, 0), intArrayOf(0, 0, 1, 1));
}

/**
 * Evaluates a flat expression (no parentheses) using standard operator precedence:
 * MULTIPLY / DIVIDE left-to-right first, then ADD / SUBTRACT left-to-right.
 */
internal fun evaluateFlat(nums: List<Fraction>, ops: List<Operation>): Fraction? {
    require(nums.size == ops.size + 1 && nums.isNotEmpty())
    val reducedNums = mutableListOf(nums[0])
    val reducedOps = mutableListOf<Operation>()
    for (i in ops.indices) {
        val op = ops[i]
        val next = nums[i + 1]
        if (op == Operation.MULTIPLY || op == Operation.DIVIDE) {
            val combined = op.apply(reducedNums.last(), next) ?: return null
            reducedNums[reducedNums.lastIndex] = combined
        } else {
            reducedOps.add(op)
            reducedNums.add(next)
        }
    }
    var acc = reducedNums[0]
    for (i in reducedOps.indices) {
        acc = reducedOps[i].apply(acc, reducedNums[i + 1]) ?: return null
    }
    return acc
}

internal fun evaluateWithPattern(
    nums: List<Fraction>,
    ops: List<Operation>,
    pattern: BracketPattern
): Fraction? {
    require(nums.size == 4 && ops.size == 3)
    val (a, b, c, d) = nums
    val (o0, o1, o2) = ops
    return when (pattern) {
        BracketPattern.NONE -> evaluateFlat(nums, ops)
        BracketPattern.FRONT -> {
            val ab = o0.apply(a, b) ?: return null
            evaluateFlat(listOf(ab, c, d), listOf(o1, o2))
        }
        BracketPattern.MIDDLE -> {
            val bc = o1.apply(b, c) ?: return null
            evaluateFlat(listOf(a, bc, d), listOf(o0, o2))
        }
        BracketPattern.BACK -> {
            val cd = o2.apply(c, d) ?: return null
            evaluateFlat(listOf(a, b, cd), listOf(o0, o1))
        }
        BracketPattern.TWO_GROUPS -> {
            val ab = o0.apply(a, b) ?: return null
            val cd = o2.apply(c, d) ?: return null
            o1.apply(ab, cd)
        }
        BracketPattern.NESTED_LEFT -> {
            val ab = o0.apply(a, b) ?: return null
            val abc = o1.apply(ab, c) ?: return null
            o2.apply(abc, d)
        }
        BracketPattern.NESTED_RIGHT -> {
            val cd = o2.apply(c, d) ?: return null
            val bcd = o1.apply(b, cd) ?: return null
            o0.apply(a, bcd)
        }
        BracketPattern.LEFT_INNER -> {
            val bc = o1.apply(b, c) ?: return null
            val abc = o0.apply(a, bc) ?: return null
            o2.apply(abc, d)
        }
        BracketPattern.RIGHT_INNER -> {
            val bc = o1.apply(b, c) ?: return null
            val bcd = o2.apply(bc, d) ?: return null
            o0.apply(a, bcd)
        }
    }
}

internal fun canMake24(values: List<Fraction>): Boolean {
    if (values.size == 1) return values[0] == Fraction.of(24)
    for (a in values.indices) for (b in values.indices) {
        if (a == b) continue
        val rest = values.filterIndexed { index, _ -> index != a && index != b }
        for (operation in Operation.entries) {
            if (a > b && (operation == Operation.ADD || operation == Operation.MULTIPLY)) continue
            val result = operation.apply(values[a], values[b]) ?: continue
            if (canMake24(rest + result)) return true
        }
    }
    return false
}

internal class Game24(
    val maxNumber: Int,
    random: Random = Random.Default,
    saved: JSONObject? = null,
    fixedNumbers: IntArray? = null,
    val stageNumber: Int = 1,
    val isShowcaseMode: Boolean = false
) {
    val numbers: IntArray = fixedNumbers?.copyOf() ?: saved?.optJSONArray("numbers")?.toIntArray() ?: generate(random)
    private val numSlots = IntArray(4) { -1 }
    private val opSlots = Array<Operation?>(3) { null }
    var bracketPattern: BracketPattern = BracketPattern.NONE
        private set
    var moves: Int = saved?.optInt("moves", 0) ?: 0
        private set

    init {
        require(numbers.size == 4 && numbers.all { it in 1..maxNumber })
        require(moves >= 0)
        if (saved != null && saved.has("numSlots") && saved.has("opSlots")) {
            val savedNums = saved.getJSONArray("numSlots")
            val savedOps = saved.getJSONArray("opSlots")
            if (savedNums.length() == 4 && savedOps.length() == 3) {
                val seen = BooleanArray(4)
                for (i in 0 until 4) {
                    val idx = savedNums.optInt(i, -1)
                    if (idx in 0..3 && !seen[idx]) {
                        numSlots[i] = idx
                        seen[idx] = true
                    }
                }
                for (i in 0 until 3) {
                    val ord = savedOps.optInt(i, -1)
                    opSlots[i] = Operation.entries.getOrNull(ord)
                }
            }
            val patOrd = saved.optInt("bracketPattern", 0)
            bracketPattern = BracketPattern.entries.getOrNull(patOrd) ?: BracketPattern.NONE
        }
    }

    fun numberCardInSlot(slot: Int): Int? = numSlots.getOrNull(slot)?.takeIf { it >= 0 }
    fun numberValueInSlot(slot: Int): Int? = numberCardInSlot(slot)?.let { numbers[it] }
    fun isCardPlaced(cardIdx: Int): Boolean = numSlots.contains(cardIdx)
    fun slotOfCard(cardIdx: Int): Int = numSlots.indexOf(cardIdx)
    fun opInSlot(slot: Int): Operation? = opSlots.getOrNull(slot)

    val isEquationComplete: Boolean
        get() = numSlots.all { it >= 0 } && opSlots.all { it != null }

    val evaluatedResult: Fraction?
        get() {
            if (!isEquationComplete) return null
            val nums = numSlots.map { Fraction.of(numbers[it].toLong()) }
            val ops = opSlots.map { it!! }
            return evaluateWithPattern(nums, ops, bracketPattern)
        }

    val divisionByZero: Boolean
        get() = isEquationComplete && evaluatedResult == null

    val won: Boolean
        get() = isEquationComplete && evaluatedResult == Fraction.of(24)

    val expressionString: String
        get() = buildString {
            for (i in 0 until 4) {
                repeat(bracketPattern.openBefore[i]) { append('(') }
                val v = numberValueInSlot(i)
                append(v?.toString() ?: "?")
                repeat(bracketPattern.closeAfter[i]) { append(')') }
                if (i < 3) {
                    append(' ')
                    append(opSlots[i]?.symbol ?: "\u25A1")
                    append(' ')
                }
            }
        }

    fun placeNumber(cardIdx: Int, targetSlot: Int): Boolean {
        if (cardIdx !in 0..3 || targetSlot !in 0..3) return false
        val oldSlot = numSlots.indexOf(cardIdx)
        if (oldSlot == targetSlot) return false
        val displaced = numSlots[targetSlot]
        numSlots[targetSlot] = cardIdx
        if (oldSlot >= 0) {
            numSlots[oldSlot] = displaced
        }
        moves++
        return true
    }

    fun removeNumberFromSlot(slot: Int): Boolean {
        if (slot !in 0..3 || numSlots[slot] < 0) return false
        numSlots[slot] = -1
        return true
    }

    fun placeOperator(op: Operation, targetSlot: Int, fromSlot: Int = -1): Boolean {
        if (targetSlot !in 0..2) return false
        if (fromSlot in 0..2) {
            if (fromSlot == targetSlot) return false
            val displaced = opSlots[targetSlot]
            opSlots[targetSlot] = op
            opSlots[fromSlot] = displaced
        } else {
            if (opSlots[targetSlot] == op) return false
            opSlots[targetSlot] = op
        }
        moves++
        return true
    }

    fun removeOperatorFromSlot(slot: Int): Boolean {
        if (slot !in 0..2 || opSlots[slot] == null) return false
        opSlots[slot] = null
        return true
    }

    fun setBracketPattern(pattern: BracketPattern): Boolean {
        if (bracketPattern == pattern) return false
        bracketPattern = pattern
        return true
    }

    fun cycleBracketPattern(delta: Int): BracketPattern {
        val entries = BracketPattern.entries
        val nextIdx = (bracketPattern.ordinal + delta).mod(entries.size)
        bracketPattern = entries[nextIdx]
        return bracketPattern
    }

    fun clearBrackets(): Boolean = setBracketPattern(BracketPattern.NONE)

    fun restart() {
        for (i in numSlots.indices) numSlots[i] = -1
        for (i in opSlots.indices) opSlots[i] = null
        bracketPattern = BracketPattern.NONE
    }

    private fun generate(random: Random): IntArray {
        repeat(120) {
            val candidate = IntArray(4) { random.nextInt(1, maxNumber + 1) }
            if (canMake24(candidate.map { Fraction.of(it.toLong()) })) return candidate
        }
        return listOf(1, 2, 3, 4).shuffled(random).toIntArray()
    }

    fun snapshot(): JSONObject = JSONObject()
        .put("version", 3)
        .put("stage", stageNumber)
        .put("numbers", numbers.toJsonArray())
        .put("moves", moves)
        .put("bracketPattern", bracketPattern.ordinal)
        .put("numSlots", numSlots.toJsonArray())
        .put("opSlots", JSONArray().apply {
            for (op in opSlots) put(op?.ordinal ?: -1)
        })

    companion object {
        fun forStage(stageNumber: Int, showcase: Boolean = false): Game24 {
            val def = Game24Stages.getStage(stageNumber)
            val maxNum = maxOf(13, def.numbers.maxOrNull() ?: 13)
            val game = Game24(
                maxNumber = maxNum,
                fixedNumbers = def.numbers,
                stageNumber = def.stageNumber,
                isShowcaseMode = showcase
            )
            if (showcase) {
                for (slot in 0 until 4) {
                    game.numSlots[slot] = def.solutionCardOrder[slot]
                }
                for (slot in 0 until 3) {
                    game.opSlots[slot] = def.solutionOps[slot]
                }
                game.bracketPattern = def.solutionPattern
            }
            return game
        }

        fun fromSavedJson(json: String): Game24? = try {
            val obj = JSONObject(json)
            val stageNum = obj.optInt("stage", 1).coerceIn(1, Game24Stages.TOTAL_STAGES)
            val def = Game24Stages.getStage(stageNum)
            Game24(
                maxNumber = maxOf(13, def.numbers.maxOrNull() ?: 13),
                saved = obj,
                stageNumber = stageNum,
                isShowcaseMode = false
            )
        } catch (_: Exception) {
            null
        }
    }
}
