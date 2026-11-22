package com.ryan.minigames.game.wordle

import com.ryan.minigames.data.entity.WordleGameEntity

class WordleEngine(
    var language: String = "id",
    var wordLength: Int = 5,
    private val dictionaryManager: DictionaryManager
) {
    val maxAttempts = 6
    var answer: String = ""
        private set

    val guesses = mutableListOf<String>()
    val evaluations = mutableListOf<List<TileEvaluation>>()
    val currentGuess = StringBuilder()
    val keyboardStatus = mutableMapOf<Char, KeyEvaluation>()
    var status: WordleGameStatus = WordleGameStatus.IN_PROGRESS
        private set
    var elapsedTimeSeconds: Long = 0

    init {
        startNewGame(language, wordLength)
    }

    fun startNewGame(lang: String = language, length: Int = wordLength) {
        language = lang
        wordLength = length
        answer = dictionaryManager.getRandomWord(lang, length)
        guesses.clear()
        evaluations.clear()
        currentGuess.clear()
        keyboardStatus.clear()
        ('A'..'Z').forEach { keyboardStatus[it] = KeyEvaluation.UNUSED }
        status = WordleGameStatus.IN_PROGRESS
        elapsedTimeSeconds = 0
    }

    fun addLetter(char: Char): Boolean {
        if (status != WordleGameStatus.IN_PROGRESS) return false
        if (currentGuess.length >= wordLength) return false
        val upper = char.uppercaseChar()
        if (upper !in 'A'..'Z') return false

        currentGuess.append(upper)
        return true
    }

    fun deleteLetter(): Boolean {
        if (status != WordleGameStatus.IN_PROGRESS) return false
        if (currentGuess.isNotEmpty()) {
            currentGuess.deleteCharAt(currentGuess.length - 1)
            return true
        }
        return false
    }

    fun submitGuess(): GuessResult {
        if (status != WordleGameStatus.IN_PROGRESS) return GuessResult.AlreadyFinished
        if (currentGuess.length < wordLength) return GuessResult.NotEnoughLetters

        val guessStr = currentGuess.toString()
        if (!dictionaryManager.isValidWord(guessStr, language, wordLength)) {
            return GuessResult.WordNotInDictionary
        }

        val evals = WordleEvaluator.evaluate(guessStr, answer)
        guesses.add(guessStr)
        evaluations.add(evals)

        // Update keyboard statuses
        for (i in guessStr.indices) {
            val char = guessStr[i]
            val eval = evals[i]
            val currentKey = keyboardStatus[char] ?: KeyEvaluation.UNUSED
            keyboardStatus[char] = WordleEvaluator.updateKeyEvaluation(currentKey, eval)
        }

        currentGuess.clear()

        val isWin = evals.all { it == TileEvaluation.CORRECT }
        if (isWin) {
            status = WordleGameStatus.WON
            return GuessResult.Success(evals, isWin = true, isGameOver = true)
        } else if (guesses.size >= maxAttempts) {
            status = WordleGameStatus.LOST
            return GuessResult.Success(evals, isWin = false, isGameOver = true)
        }

        return GuessResult.Success(evals, isWin = false, isGameOver = false)
    }

    fun loadFromEntity(entity: WordleGameEntity) {
        language = entity.language
        wordLength = entity.wordLength
        answer = entity.answer
        guesses.clear()
        evaluations.clear()
        currentGuess.clear()
        keyboardStatus.clear()
        ('A'..'Z').forEach { keyboardStatus[it] = KeyEvaluation.UNUSED }
        elapsedTimeSeconds = entity.elapsedTimeSeconds

        entity.guesses.forEach { g ->
            guesses.add(g)
            val evals = WordleEvaluator.evaluate(g, answer)
            evaluations.add(evals)
            for (i in g.indices) {
                val char = g[i]
                val eval = evals[i]
                val current = keyboardStatus[char] ?: KeyEvaluation.UNUSED
                keyboardStatus[char] = WordleEvaluator.updateKeyEvaluation(current, eval)
            }
        }

        status = when (entity.status) {
            "WON" -> WordleGameStatus.WON
            "LOST" -> WordleGameStatus.LOST
            else -> WordleGameStatus.IN_PROGRESS
        }
    }

    fun toEntity(id: Long = 0, startedAt: Long, completedAt: Long? = null): WordleGameEntity {
        return WordleGameEntity(
            id = id,
            language = language,
            wordLength = wordLength,
            answer = answer,
            guesses = ArrayList(guesses),
            currentAttempt = guesses.size,
            elapsedTimeSeconds = elapsedTimeSeconds,
            status = status.name,
            startedAt = startedAt,
            completedAt = completedAt
        )
    }
}
