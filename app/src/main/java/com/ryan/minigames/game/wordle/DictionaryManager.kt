package com.ryan.minigames.game.wordle

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.random.Random

class DictionaryManager(private val context: Context) {

    private val wordSets = mutableMapOf<String, HashSet<String>>()
    private val wordLists = mutableMapOf<String, List<String>>()

    init {
        loadDictionary("id", 4)
        loadDictionary("id", 5)
        loadDictionary("id", 6)
        loadDictionary("en", 4)
        loadDictionary("en", 5)
        loadDictionary("en", 6)
    }

    private fun loadDictionary(lang: String, length: Int) {
        val key = "${lang}_$length"
        val filename = "dictionaries/${key}.txt"
        val words = mutableListOf<String>()

        try {
            context.assets.open(filename).use { inputStream ->
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).useLines { lines ->
                    lines.forEach { line ->
                        val trimmed = line.trim().uppercase()
                        if (trimmed.length == length && trimmed.all { it in 'A'..'Z' }) {
                            words.add(trimmed)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        wordSets[key] = HashSet(words)
        wordLists[key] = words
    }

    fun isValidWord(word: String, lang: String, length: Int): Boolean {
        val key = "${lang}_$length"
        val set = wordSets[key] ?: return false
        return set.contains(word.uppercase())
    }

    fun getRandomWord(lang: String, length: Int): String {
        val key = "${lang}_$length"
        val list = wordLists[key]
        if (list.isNullOrEmpty()) {
            return when (length) {
                4 -> if (lang == "id") "KOTA" else "GAME"
                5 -> if (lang == "id") "RUMAH" else "HOUSE"
                else -> if (lang == "id") "BANGUN" else "PLANET"
            }
        }
                val targetPool = when (length) {
            4 -> minOf(list.size, 1000)
            5 -> minOf(list.size, if (lang == "id") 1752 else 2315)
            else -> minOf(list.size, 1500)
        }
        return list[Random.nextInt(targetPool)]
    }
}
