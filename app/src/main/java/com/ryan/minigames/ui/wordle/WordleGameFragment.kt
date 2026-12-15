package com.ryan.minigames.ui.wordle

import android.animation.ObjectAnimator
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.CycleInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentWordleGameBinding
import com.ryan.minigames.game.wordle.*
import com.ryan.minigames.ui.ViewModelFactory
import kotlinx.coroutines.launch

class WordleGameFragment : Fragment() {

    private var _binding: FragmentWordleGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: WordleViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var language: String = "id"
    private var wordLength: Int = 5
    private var continueExisting: Boolean = true
    private var activeDialog: Dialog? = null

    private val tileViews = mutableListOf<MutableList<TextView>>()
    private val keyViews = mutableMapOf<Char, TextView>()

    companion object {
        private const val ARG_LANG = "arg_lang"
        private const val ARG_LENGTH = "arg_length"
        private const val ARG_CONTINUE = "arg_continue"

        fun newInstance(lang: String, length: Int, continueExisting: Boolean = true): WordleGameFragment {
            val f = WordleGameFragment()
            val args = Bundle().apply {
                putString(ARG_LANG, lang)
                putInt(ARG_LENGTH, length)
                putBoolean(ARG_CONTINUE, continueExisting)
            }
            f.arguments = args
            return f
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            language = it.getString(ARG_LANG, "id")
            wordLength = it.getInt(ARG_LENGTH, 5)
            continueExisting = it.getBoolean(ARG_CONTINUE, true)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWordleGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.initGame(language, wordLength, continueExisting)

        setupGrid()
        setupKeyboard()

        binding.btnBack.setOnClickListener {
            handleBackNavigation()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.WORDLE
            )
        }

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBackNavigation()
            }
        })

        binding.btnRestart.setOnClickListener {
            viewModel.initGame(language, wordLength, continueExisting = false)
        }

        viewModel.timerText.observe(viewLifecycleOwner) { timeStr ->
            binding.tvTimer.text = timeStr
        }

        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            updateBoard(engine)
            updateKeyboard(engine)
            binding.tvAttempts.text = getString(R.string.wordle_attempts, engine.guesses.size)
        }

        viewModel.guessEvent.observe(viewLifecycleOwner) { result ->
            if (result == null) return@observe
            when (result) {
                is GuessResult.NotEnoughLetters -> {
                    MiniGamesApplication.instance.soundManager.playWordleError()
                    showNotice(getString(R.string.wordle_not_enough_letters))
                    shakeActiveRow()
                }
                is GuessResult.WordNotInDictionary -> {
                    MiniGamesApplication.instance.soundManager.playWordleError()
                    showNotice(getString(R.string.wordle_not_in_dictionary))
                    shakeActiveRow()
                }
                is GuessResult.Success -> {
                    val currentGuesses = viewModel.engine.guesses
                    val completedRow = currentGuesses.size - 1
                    val lastGuess = currentGuesses.getOrNull(completedRow) ?: ""
                    animateRowReveal(completedRow, lastGuess, result.evaluations, result.isWin) {
                        if (result.isWin) {
                            MiniGamesApplication.instance.soundManager.playWordleWin()
                            showResultDialog(isWin = true)
                        } else if (result.isGameOver) {
                            MiniGamesApplication.instance.soundManager.playWordleLose()
                            showResultDialog(isWin = false)
                        }
                    }
                }
                else -> {}
            }
            viewModel.clearGuessEvent()
        }
    }

    private fun setupGrid() {
        binding.gridContainer.removeAllViews()
        tileViews.clear()

        val density = resources.displayMetrics.density
        // Dynamic tile size based on word length to fit nicely on any screen
        val tileSize = when (wordLength) {
            4 -> (58 * density).toInt()
            5 -> (50 * density).toInt()
            else -> (44 * density).toInt()
        }
        val tileMargin = (3 * density).toInt()

        for (r in 0 until 6) {
            val rowLayout = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (4 * density).toInt()
                }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }

            val rowTiles = mutableListOf<TextView>()
            for (c in 0 until wordLength) {
                val tile = TextView(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(tileSize, tileSize).apply {
                        setMargins(tileMargin, tileMargin, tileMargin, tileMargin)
                    }
                    gravity = Gravity.CENTER
                    textSize = if (wordLength == 6) 20f else 24f
                    setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    background = ContextCompat.getDrawable(context, R.drawable.bg_wordle_tile)
                }
                rowLayout.addView(tile)
                rowTiles.add(tile)
            }
            binding.gridContainer.addView(rowLayout)
            tileViews.add(rowTiles)
        }
    }

    private fun setupKeyboard() {
        keyViews.clear()
        binding.rowKb1.removeAllViews()
        binding.rowKb2.removeAllViews()
        binding.rowKb3.removeAllViews()

        val row1 = "QWERTYUIOP"
        val row2 = "ASDFGHJKL"
        val row3 = "ZXCVBNM"

        // Row 1
        for (ch in row1) {
            val key = createKeyView(ch.toString(), 1f) { onLetterKeyPressed(ch) }
            binding.rowKb1.addView(key)
            keyViews[ch] = key
        }

        // Row 2
        for (ch in row2) {
            val key = createKeyView(ch.toString(), 1f) { onLetterKeyPressed(ch) }
            binding.rowKb2.addView(key)
            keyViews[ch] = key
        }

        // Row 3: ENTER + ZXCVBNM + BACKSPACE
        val enterKey = createKeyView("ENTER", 1.5f) { viewModel.submitGuess() }
        enterKey.textSize = 11f
        binding.rowKb3.addView(enterKey)

        for (ch in row3) {
            val key = createKeyView(ch.toString(), 1f) { onLetterKeyPressed(ch) }
            binding.rowKb3.addView(key)
            keyViews[ch] = key
        }

        val backKey = createKeyView("⌫", 1.5f) {
            MiniGamesApplication.instance.soundManager.playWordleKey(isDelete = true)
            viewModel.deleteLetter()
        }
        binding.rowKb3.addView(backKey)
    }

    private fun onLetterKeyPressed(ch: Char) {
        val eng = viewModel.engine
        val targetRow = eng.guesses.size
        val targetCol = eng.currentGuess.length
        MiniGamesApplication.instance.soundManager.playWordleKey(isDelete = false)
        viewModel.addLetter(ch)
        // Tactile pop animation on the newly typed tile
        val tile = tileViews.getOrNull(targetRow)?.getOrNull(targetCol) ?: return
        tile.animate().cancel()
        tile.scaleX = 1.12f
        tile.scaleY = 1.12f
        tile.animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
    }

    private fun createKeyView(text: String, weight: Float, onClick: () -> Unit): TextView {
        val density = resources.displayMetrics.density
        return TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply {
                setMargins((2 * density).toInt(), 0, (2 * density).toInt(), 0)
            }
            this.text = text
            gravity = Gravity.CENTER
            textSize = 14f
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = ContextCompat.getDrawable(context, R.drawable.bg_wordle_key)
            setOnClickListener { onClick() }
        }
    }

    private var animatingRowIndex: Int = -1

    private fun createTileDrawable(solidColor: Int): android.graphics.drawable.GradientDrawable {
        val density = resources.displayMetrics.density
        val strokeColor = ContextCompat.getColor(requireContext(), R.color.border_color)
        return android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            setColor(solidColor)
            setStroke((2.5f * density).toInt(), strokeColor)
            cornerRadius = 6f * density
        }
    }

    private fun createKeyDrawable(solidColor: Int): android.graphics.drawable.GradientDrawable {
        val density = resources.displayMetrics.density
        val strokeColor = ContextCompat.getColor(requireContext(), R.color.border_color)
        return android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            setColor(solidColor)
            setStroke((2f * density).toInt(), strokeColor)
            cornerRadius = 6f * density
        }
    }

    private fun updateBoard(engine: WordleEngine) {
        val greenColor = ContextCompat.getColor(requireContext(), R.color.wordle_correct)
        val yellowColor = ContextCompat.getColor(requireContext(), R.color.wordle_present)
        val greyColor = ContextCompat.getColor(requireContext(), R.color.wordle_absent)
        val emptyTileColor = ContextCompat.getColor(requireContext(), R.color.wordle_tile_empty)
        val filledTileColor = ContextCompat.getColor(requireContext(), R.color.wordle_tile_filled)
        val textPrimaryColor = ContextCompat.getColor(requireContext(), R.color.text_primary)

        for (r in 0 until 6) {
            if (r == animatingRowIndex) {
                // Currently playing flip reveal animation; do not overwrite abruptly
                continue
            }
            if (r < engine.guesses.size) {
                // Completed row
                val guess = engine.guesses[r]
                val evals = engine.evaluations[r]
                for (c in 0 until wordLength) {
                    val tile = tileViews[r][c]
                    tile.text = guess[c].toString()
                    val eval = evals[c]
                    val bgColor = when (eval) {
                        TileEvaluation.CORRECT -> greenColor
                        TileEvaluation.PRESENT -> yellowColor
                        TileEvaluation.ABSENT -> greyColor
                        else -> emptyTileColor
                    }
                    tile.background = createTileDrawable(bgColor)
                    tile.setTextColor(0xFFF9F4EA.toInt())
                }
            } else if (r == engine.guesses.size) {
                // Active typing row
                val currentText = engine.currentGuess.toString()
                for (c in 0 until wordLength) {
                    val tile = tileViews[r][c]
                    if (c < currentText.length) {
                        tile.text = currentText[c].toString()
                        tile.background = createTileDrawable(filledTileColor)
                        tile.setTextColor(0xFF231E1A.toInt())
                    } else {
                        tile.text = ""
                        tile.background = createTileDrawable(emptyTileColor)
                        tile.setTextColor(textPrimaryColor)
                    }
                }
            } else {
                // Future rows
                for (c in 0 until wordLength) {
                    val tile = tileViews[r][c]
                    tile.text = ""
                    tile.background = createTileDrawable(emptyTileColor)
                    tile.setTextColor(textPrimaryColor)
                }
            }
        }
    }

    private fun animateRowReveal(
        row: Int,
        guess: String,
        evals: List<TileEvaluation>,
        isWin: Boolean,
        onFinished: () -> Unit
    ) {
        if (row !in 0 until 6) {
            onFinished()
            return
        }
        animatingRowIndex = row

        val greenColor = ContextCompat.getColor(requireContext(), R.color.wordle_correct)
        val yellowColor = ContextCompat.getColor(requireContext(), R.color.wordle_present)
        val greyColor = ContextCompat.getColor(requireContext(), R.color.wordle_absent)

        val tiles = tileViews[row]
        val totalTiles = tiles.size.coerceAtMost(evals.size)

        for (c in 0 until totalTiles) {
            val tile = tiles[c]
            val eval = evals[c]
            val char = guess.getOrNull(c)?.toString() ?: ""
            val delay = c * 180L

            val bgColor = when (eval) {
                TileEvaluation.CORRECT -> greenColor
                TileEvaluation.PRESENT -> yellowColor
                TileEvaluation.ABSENT -> greyColor
                else -> ContextCompat.getColor(requireContext(), R.color.wordle_tile_empty)
            }
            val textColor = 0xFFF9F4EA.toInt()
            val matchType = when (eval) {
                TileEvaluation.CORRECT -> 2
                TileEvaluation.PRESENT -> 1
                else -> 0
            }

            tile.animate()
                .rotationX(90f)
                .setDuration(160)
                .setStartDelay(delay)
                .withEndAction {
                    MiniGamesApplication.instance.soundManager.playWordleFlip(matchType)
                    tile.text = char
                    tile.background = createTileDrawable(bgColor)
                    tile.setTextColor(textColor)
                    tile.rotationX = -90f

                    tile.animate()
                        .rotationX(0f)
                        .scaleX(1.10f)
                        .scaleY(1.10f)
                        .setDuration(160)
                        .setStartDelay(0)
                        .withEndAction {
                            tile.animate()
                                .scaleX(1.0f)
                                .scaleY(1.0f)
                                .setDuration(80)
                                .withEndAction {
                                    if (c == totalTiles - 1) {
                                        animatingRowIndex = -1
                                        if (isWin) {
                                            celebrateWinningRow(row, onFinished)
                                        } else {
                                            onFinished()
                                        }
                                    }
                                }
                                .start()
                        }
                        .start()
                }
                .start()
        }
    }

    private fun celebrateWinningRow(row: Int, onFinished: () -> Unit) {
        val tiles = tileViews.getOrNull(row) ?: run {
            onFinished()
            return
        }
        for (i in tiles.indices) {
            val tile = tiles[i]
            tile.animate()
                .translationY(-20f)
                .setDuration(140)
                .setStartDelay(i * 90L)
                .withEndAction {
                    tile.animate()
                        .translationY(0f)
                        .setDuration(140)
                        .withEndAction {
                            if (i == tiles.size - 1) {
                                onFinished()
                            }
                        }
                        .start()
                }
                .start()
        }
    }

    private fun updateKeyboard(engine: WordleEngine) {
        val greenColor = ContextCompat.getColor(requireContext(), R.color.wordle_correct)
        val yellowColor = ContextCompat.getColor(requireContext(), R.color.wordle_present)
        val greyColor = ContextCompat.getColor(requireContext(), R.color.wordle_absent)
        val surfaceColor = ContextCompat.getColor(requireContext(), R.color.surface)
        val textPrimaryColor = ContextCompat.getColor(requireContext(), R.color.text_primary)

        for ((ch, keyView) in keyViews) {
            val status = engine.keyboardStatus[ch] ?: KeyEvaluation.UNUSED
            when (status) {
                KeyEvaluation.CORRECT -> {
                    keyView.background = createKeyDrawable(greenColor)
                    keyView.setTextColor(0xFFF9F4EA.toInt())
                }
                KeyEvaluation.PRESENT -> {
                    keyView.background = createKeyDrawable(yellowColor)
                    keyView.setTextColor(0xFFF9F4EA.toInt())
                }
                KeyEvaluation.ABSENT -> {
                    keyView.background = createKeyDrawable(greyColor)
                    keyView.setTextColor(0xFFF9F4EA.toInt())
                }
                KeyEvaluation.UNUSED -> {
                    keyView.background = createKeyDrawable(surfaceColor)
                    keyView.setTextColor(textPrimaryColor)
                }
            }
        }
    }

    private fun showNotice(message: String) {
        binding.tvWordleNotice.text = message
        binding.tvWordleNotice.visibility = View.VISIBLE
        binding.tvWordleNotice.alpha = 1f
        binding.tvWordleNotice.animate()
            .alpha(0f)
            .setDuration(1600)
            .setStartDelay(1000)
            .withEndAction { binding.tvWordleNotice.visibility = View.INVISIBLE }
            .start()
    }

    private fun shakeActiveRow() {
        val activeRowIdx = viewModel.engine.guesses.size
        if (activeRowIdx in 0 until 6) {
            val rowView = binding.gridContainer.getChildAt(activeRowIdx) ?: return
            val animator = ObjectAnimator.ofFloat(rowView, "translationX", 0f, 15f)
            animator.interpolator = CycleInterpolator(3f)
            animator.duration = 400
            animator.start()
        }
    }

    private fun showResultDialog(isWin: Boolean) {
        if (!isAdded || isStateSaved) return
        activeDialog?.dismiss()
        activeDialog = null

        if (isWin) {
            (requireActivity().application as? MiniGamesApplication)?.let { app ->
                app.applicationScope.launch {
                    app.preferences.recordDailyCompletion()
                    app.authAndSocialRepository.syncCurrentStreakToCloud()
                }
            }
        }
        val dialog = Dialog(requireContext())
        activeDialog = dialog
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val title = dialog.findViewById<TextView>(R.id.dialog_title)
        val message = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        if (isWin) {
            title.text = getString(R.string.wordle_win_title)
            title.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_wordle))
            message.text = "Answer: ${viewModel.engine.answer}\nAttempts: ${viewModel.engine.guesses.size}/6\nTime: ${viewModel.timerText.value}"
            btnPrimary.text = getString(R.string.btn_play_again)
        } else {
            title.text = getString(R.string.wordle_lose_title)
            title.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_error))
            message.text = getString(R.string.wordle_answer_was, viewModel.engine.answer)
            btnPrimary.text = getString(R.string.btn_retry)
        }

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeDialog = null
            if (isWin) {
                parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
                parentFragmentManager.beginTransaction()
                    .setCustomAnimations(
                        android.R.anim.fade_in,
                        android.R.anim.fade_out,
                        android.R.anim.fade_in,
                        android.R.anim.fade_out
                    )
                    .replace(R.id.nav_host_fragment, WordleConfigFragment())
                    .addToBackStack(null)
                    .commit()
            } else {
                viewModel.initGame(language, wordLength, continueExisting = false)
            }
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeDialog = null
            parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }

        dialog.setOnDismissListener {
            if (activeDialog === dialog) {
                activeDialog = null
            }
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun handleBackNavigation() {
        activeDialog?.dismiss()
        activeDialog = null
        viewModel.pauseAndSaveSync()
        parentFragmentManager.popBackStack()
    }

    override fun onPause() {
        super.onPause()
        viewModel.pauseAndSaveSync()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeDialog?.dismiss()
        activeDialog = null
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        activeDialog?.dismiss()
        activeDialog = null
    }
}
