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
        val (a,b) = left
        val (c,d) = right
        return when (this) {
            ADD -> Fraction.of(a*d+b*c,b*d)
            SUBTRACT -> Fraction.of(a*d-b*c,b*d)
            MULTIPLY -> Fraction.of(a*c,b*d)
            DIVIDE -> if (c == 0L) null else Fraction.of(a*d,b*c)
        }
    }
}

internal data class Term(val value: Fraction, val expression: String)

internal fun canMake24(values: List<Fraction>): Boolean {
    if (values.size == 1) return values[0] == Fraction.of(24)
    for (a in values.indices) for (b in values.indices) {
        if (a == b) continue
        val rest = values.filterIndexed { index, _ -> index != a && index != b }
        for (operation in Operation.entries) {
            if (a > b && (operation == Operation.ADD || operation == Operation.MULTIPLY)) continue
            val result = operation.apply(values[a],values[b]) ?: continue
            if (canMake24(rest + result)) return true
        }
    }
    return false
}

internal class Game24(val maxNumber: Int, random: Random = Random.Default, saved: JSONObject? = null) {
    val numbers = saved?.getJSONArray("numbers")?.toIntArray() ?: generate(random)
    private val slots = Array<Term?>(4) { index ->
        if (saved == null) original(index)
        else saved.getJSONArray("terms").optJSONArray(index)?.let {
            val n = it.getLong(0)
            val d = it.getLong(1)
            val expression = it.getString(2)
            require(n in -100000L..100000L && d in 1L..100000L && expression.length <= 40)
            Term(Fraction.of(n,d),expression)
        }
    }
    var moves = saved?.getInt("moves") ?: 0
        private set
    val terms: List<Term?> get() = slots.asList()
    val finalTerm get() = terms.filterNotNull().singleOrNull()
    val won get() = finalTerm?.value == Fraction.of(24)

    init {
        require(numbers.size == 4 && numbers.all { it in 1..maxNumber })
        require(slots.any { it != null } && moves >= 0)
    }

    fun combine(left: Int, right: Int, operation: Operation): Boolean {
        if (left == right) return false
        val a = slots.getOrNull(left) ?: return false
        val b = slots.getOrNull(right) ?: return false
        val value = operation.apply(a.value,b.value) ?: return false
        slots[left] = Term(value,"(${a.expression} ${operation.symbol} ${b.expression})")
        slots[right] = null
        moves++
        return true
    }

    fun restart() {
        for (i in slots.indices) slots[i] = original(i)
    }

    private fun original(index: Int) = Term(Fraction.of(numbers[index].toLong()),numbers[index].toString())

    private fun generate(random: Random): IntArray {
        repeat(100) {
            val numbers = IntArray(4) { random.nextInt(1,maxNumber+1) }
            if (canMake24(numbers.map { Fraction.of(it.toLong()) })) return numbers
        }
        return listOf(1,2,3,4).shuffled(random).toIntArray()
    }

    fun snapshot(): JSONObject = JSONObject().put("numbers",numbers.toJsonArray()).put("moves",moves)
        .put("terms", JSONArray().apply {
            for (term in slots) {
                put(term?.let { JSONArray().put(it.value.numerator).put(it.value.denominator).put(it.expression) }
                    ?: JSONObject.NULL)
            }
        })
}
