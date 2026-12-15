package com.ryan.minigames.ui.dashboard

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.entity.BlockPuzzleGameEntity
import com.ryan.minigames.data.entity.SudokuGameEntity
import com.ryan.minigames.data.entity.WordleGameEntity
import com.ryan.minigames.data.preferences.StreakInfo
import com.ryan.minigames.databinding.FragmentDashboardBinding
import com.ryan.minigames.game.killersudoku.KillerSudokuDifficulty
import com.ryan.minigames.ui.ViewModelFactory
import com.ryan.minigames.ui.blockpuzzle.BlockPuzzleGameFragment
import com.ryan.minigames.ui.blockpuzzle.BlockPuzzleStatsFragment
import com.ryan.minigames.ui.killersudoku.KillerSudokuGameFragment
import com.ryan.minigames.ui.sudoku.SudokuDifficultyFragment
import com.ryan.minigames.ui.sudoku.SudokuGameFragment
import com.ryan.minigames.ui.sudoku.SudokuStatsFragment
import com.ryan.minigames.ui.wordle.WordleConfigFragment
import com.ryan.minigames.ui.wordle.WordleGameFragment
import com.ryan.minigames.ui.wordle.WordleStatsFragment
import com.ryan.minigames.ui.blockblast.BlockBlastGameFragment
import com.ryan.minigames.ui.sandsort.SandSortGameFragment
import com.ryan.minigames.ui.monopoly.MonopolyActivity
import com.ryan.minigames.ui.tictactoe.TicTacToeActivity
import com.ryan.minigames.ui.auth.AuthActivity
import android.content.Intent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DashboardViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private lateinit var gameAdapter: DashboardGameAdapter
    private var showMultiplayerTab = false

    private var activeWordleState: WordleGameEntity? = null
    private var activeSudokuState: SudokuGameEntity? = null
    private var activeBlockPuzzleState: BlockPuzzleGameEntity? = null
    private var hasActiveBlockBlast = false
    private var hasActiveSandSort = false
    private var hasActiveMinesweeper = false
    private var hasActiveUnblockMe = false
    private var hasActiveFlowFree = false
    private var hasActiveHashi = false
    private var hasActiveMahjong = false
    private var hasActiveKillerSudoku = false
    private var hasActiveBeadSort = false
    private var hasActiveCircuitRotate = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupModeTabs()
        setupStreakBanner()
        observeData()
        updateGameList()
    }

    override fun onResume() {
        super.onResume()
        val app = requireActivity().application as MiniGamesApplication
        // Unload in-game SFX from SoundPool whenever returning to Dashboard so memory never piles up
        app.soundManager.unloadGameSfx()
        val prefs = app.preferences
        lifecycleScope.launch {
            hasActiveBlockBlast = !prefs.blockBlastSavedState.firstOrNull().isNullOrEmpty()
            hasActiveSandSort = !prefs.sandSortSavedState.firstOrNull().isNullOrEmpty()
            hasActiveMinesweeper = !prefs.minesweeperSavedState.firstOrNull().isNullOrEmpty()
            hasActiveUnblockMe = !prefs.unblockMeSavedState.firstOrNull().isNullOrEmpty()
            hasActiveFlowFree = !prefs.flowFreeSavedState.firstOrNull().isNullOrEmpty()
            hasActiveHashi = !prefs.hashiSavedState.firstOrNull().isNullOrEmpty()
            hasActiveMahjong = !prefs.mahjongSavedState.firstOrNull().isNullOrEmpty()
            hasActiveKillerSudoku = !prefs.killerSudokuSavedState.firstOrNull().isNullOrEmpty()
            hasActiveBeadSort = !prefs.beadSortSavedState.firstOrNull().isNullOrEmpty()
            hasActiveCircuitRotate = !prefs.circuitSavedState.firstOrNull().isNullOrEmpty()
            updateGameList()
        }
    }

    private fun setupRecyclerView() {
        gameAdapter = DashboardGameAdapter()
        val spanCount = if (resources.configuration.smallestScreenWidthDp >= 600) 3 else 2
        binding.rvGamesGrid.apply {
            layoutManager = GridLayoutManager(requireContext(), spanCount)
            adapter = gameAdapter
            setHasFixedSize(true)
        }
    }

    private fun setupModeTabs() {
        binding.tabSolo.setOnClickListener {
            if (showMultiplayerTab) {
                showMultiplayerTab = false
                updateTabVisuals()
                updateGameList()
                binding.rvGamesGrid.scrollToPosition(0)
            }
        }
        binding.tabMultiplayer.setOnClickListener {
            if (!showMultiplayerTab) {
                showMultiplayerTab = true
                updateTabVisuals()
                updateGameList()
                binding.rvGamesGrid.scrollToPosition(0)
            }
        }
        updateTabVisuals()
    }

    private fun updateTabVisuals() {
        val ctx = requireContext()
        val activeText = ContextCompat.getColor(ctx, R.color.surface)
        val inactiveText = ContextCompat.getColor(ctx, R.color.text_primary)

        if (showMultiplayerTab) {
            binding.tabSolo.background = null
            binding.tabSolo.setTextColor(inactiveText)
            binding.tabMultiplayer.setBackgroundResource(R.drawable.bg_editorial_tab_active)
            binding.tabMultiplayer.setTextColor(activeText)
        } else {
            binding.tabSolo.setBackgroundResource(R.drawable.bg_editorial_tab_active)
            binding.tabSolo.setTextColor(activeText)
            binding.tabMultiplayer.background = null
            binding.tabMultiplayer.setTextColor(inactiveText)
        }
    }

    private fun setupStreakBanner() {
        binding.layoutStreakFlame.setOnClickListener {
            viewModel.streakInfo.value?.let(::showStreakDialog)
        }
    }

    private fun showStreakDialog(streak: StreakInfo) {
        val app = requireActivity().application as MiniGamesApplication
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val title = dialog.findViewById<TextView>(R.id.dialog_title)
        val message = dialog.findViewById<TextView>(R.id.dialog_message)
        val primary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val close = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)
        val canRestore = streak.recoveryCount > 0 && streak.restoresRemaining > 0

        title.text = "Streak Harian"
        val status = when {
            canRestore -> "Streak ${streak.recoveryCount} harimu bisa dipulihkan dalam 48 jam sejak padam."
            streak.recoveryCount > 0 -> "Jatah pemulihan bulan ini sudah habis."
            streak.isActiveToday -> "Api hari ini menyala. Streak kamu ${streak.count} hari."
            streak.count > 0 -> "Selesaikan satu game hari ini untuk menyalakan api."
            else -> "Selesaikan satu game untuk memulai streak."
        }
        message.text = "$status\n\nApi padam setelah dua hari penuh terlewat.\nJatah pemulihan bulan ini: ${streak.restoresRemaining}/${streak.restoreLimit}."
        primary.text = if (canRestore) "Pulihkan ${streak.recoveryCount} hari" else "Tutup"
        close.text = "Nanti"
        close.visibility = if (canRestore) View.VISIBLE else View.GONE
        close.setOnClickListener { dialog.dismiss() }
        primary.setOnClickListener {
            if (!canRestore) {
                dialog.dismiss()
                return@setOnClickListener
            }
            primary.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                val restored = app.preferences.restoreStreak()
                dialog.dismiss()
                if (restored) {
                    app.applicationScope.launch { app.authAndSocialRepository.syncCurrentStreakToCloud() }
                }
                val feedback = if (restored) "Streak dipulihkan." else "Pemulihan sudah tidak tersedia."
                context?.let { Toast.makeText(it, feedback, Toast.LENGTH_SHORT).show() }
            }
        }
        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.9f).toInt(), (420 * resources.displayMetrics.density).toInt())
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun observeData() {
        viewModel.streakInfo.observe(viewLifecycleOwner) { streak ->
            binding.tvStreakCount.text = "${streak.count} HARI"
            val flameColor = if (streak.isActiveToday) {
                ContextCompat.getColor(requireContext(), R.color.accent_terracotta)
            } else {
                ContextCompat.getColor(requireContext(), R.color.text_secondary)
            }
            binding.ivStreakFlame.imageTintList = ColorStateList.valueOf(flameColor)
            binding.layoutStreakFlame.contentDescription = when {
                streak.recoveryCount > 0 -> "Streak padam, pemulihan ${streak.recoveryCount} hari"
                streak.isActiveToday -> "Streak ${streak.count} hari, aktif hari ini"
                else -> "Streak ${streak.count} hari, belum aktif hari ini"
            }
        }

        viewModel.activeWordle.observe(viewLifecycleOwner) { active ->
            activeWordleState = active
            updateGameList()
        }

        viewModel.activeSudoku.observe(viewLifecycleOwner) { active ->
            activeSudokuState = active
            updateGameList()
        }

        viewModel.activeBlockPuzzle.observe(viewLifecycleOwner) { active ->
            activeBlockPuzzleState = active
            updateGameList()
        }
    }

    private fun updateGameList() {
        if (!isAdded) return
        val wordleActive = activeWordleState != null && activeWordleState?.status == "IN_PROGRESS"
        val sudokuActive = activeSudokuState != null && (activeSudokuState?.status == "IN_PROGRESS" || activeSudokuState?.status == "PAUSED")
        val bpActive = activeBlockPuzzleState != null && activeBlockPuzzleState?.status != "GAME_OVER"

        val games = listOf(
            // 0. Bead Sort
            DashboardGameItem(
                id = "bead_sort",
                title = "Bead Sort",
                bannerResId = R.drawable.banner_bead_sort,
                hasActiveGame = hasActiveBeadSort,
                onPlayClick = {
                    val prefs = (requireActivity().application as MiniGamesApplication).preferences
                    viewLifecycleOwner.lifecycleScope.launch {
                        val saved = prefs.beadSortSavedState.firstOrNull()
                        val hasSaved = !saved.isNullOrEmpty()
                        hasActiveBeadSort = hasSaved
                        if (hasSaved) {
                            showBeadSortResumeDialog(
                                title = "Bead Sort",
                                onResume = {
                                    navigateTo(com.ryan.minigames.ui.beadsort.BeadSortGameFragment.newInstance(continueExisting = true))
                                },
                                onSelectStage = {
                                    navigateTo(com.ryan.minigames.ui.beadsort.BeadSortStageSelectFragment.newInstance())
                                }
                            )
                        } else {
                            navigateTo(com.ryan.minigames.ui.beadsort.BeadSortStageSelectFragment.newInstance())
                        }
                    }
                }
            ),

            // 1. Block Blast
            DashboardGameItem(
                id = "block_blast",
                title = "Block Blast",
                bannerResId = R.drawable.banner_block_blast,
                hasActiveGame = hasActiveBlockBlast,
                onPlayClick = {
                    navigateTo(BlockBlastGameFragment.newInstance())
                }
            ),

            // 2. Block Puzzle
            DashboardGameItem(
                id = "block_puzzle",
                title = getString(R.string.block_puzzle_title),
                bannerResId = R.drawable.banner_block_puzzle,
                hasActiveGame = bpActive,
                onPlayClick = {
                    val active = activeBlockPuzzleState
                    if (active != null && active.status != "GAME_OVER") {
                        showResumeOrNewGameDialog(
                            title = getString(R.string.block_puzzle_title),
                            message = "Ditemukan permainan tersimpan (Skor: ${active.score}). Ingin melanjutkan atau mulai baru?",
                            onResume = {
                                navigateTo(BlockPuzzleGameFragment.newInstance(continueExisting = true))
                            },
                            onNewGame = {
                                navigateTo(BlockPuzzleGameFragment.newInstance(continueExisting = false))
                            }
                        )
                    } else {
                        navigateTo(BlockPuzzleGameFragment.newInstance(continueExisting = false))
                    }
                }
            ),

            // 3. Flow Free (Color Connect)
            DashboardGameItem(
                id = "flow_free",
                title = "Flow Free",
                bannerResId = R.drawable.banner_flow_free,
                hasActiveGame = hasActiveFlowFree,
                onPlayClick = {
                    val prefs = (requireActivity().application as MiniGamesApplication).preferences
                    viewLifecycleOwner.lifecycleScope.launch {
                        val saved = prefs.flowFreeSavedState.firstOrNull()
                        val hasSaved = !saved.isNullOrEmpty()
                        hasActiveFlowFree = hasSaved
                        if (hasSaved) {
                            showBeadSortResumeDialog(
                                title = "Flow Free",
                                onResume = {
                                    navigateTo(com.ryan.minigames.ui.flowfree.FlowFreeGameFragment.newInstance(continueExisting = true))
                                },
                                onSelectStage = {
                                    navigateTo(com.ryan.minigames.ui.flowfree.FlowFreeStageSelectFragment.newInstance())
                                }
                            )
                        } else {
                            navigateTo(com.ryan.minigames.ui.flowfree.FlowFreeStageSelectFragment.newInstance())
                        }
                    }
                }
            ),

            // 4. Hashi (Bridges)
            DashboardGameItem(
                id = "hashi",
                title = "Hashi Bridges",
                bannerResId = R.drawable.banner_hashi,
                hasActiveGame = hasActiveHashi,
                onPlayClick = {
                    navigateTo(com.ryan.minigames.ui.hashi.HashiStageSelectFragment.newInstance())
                }
            ),

            // 5. Killer Sudoku
            DashboardGameItem(
                id = "killer_sudoku",
                title = "Killer Sudoku",
                bannerResId = R.drawable.banner_killer_sudoku,
                hasActiveGame = hasActiveKillerSudoku,
                onPlayClick = {
                    if (hasActiveKillerSudoku) {
                        showResumeOrNewGameDialog(
                            title = "Killer Sudoku",
                            message = "Ditemukan permainan Killer Sudoku tersimpan. Ingin melanjutkan atau mulai permainan baru?",
                            onResume = {
                                navigateTo(KillerSudokuGameFragment.newInstance(continueExisting = true))
                            },
                            onNewGame = {
                                showKillerSudokuDifficultyDialog()
                            }
                        )
                    } else {
                        showKillerSudokuDifficultyDialog()
                    }
                }
            ),

            // 6. Mahjong Solitaire
            DashboardGameItem(
                id = "mahjong",
                title = "Mahjong",
                bannerResId = R.drawable.banner_mahjong,
                hasActiveGame = hasActiveMahjong,
                onPlayClick = {
                    navigateTo(com.ryan.minigames.ui.mahjong.MahjongStageSelectFragment.newInstance())
                }
            ),

            // 7. Minesweeper
            DashboardGameItem(
                id = "minesweeper",
                title = "Minesweeper",
                bannerResId = R.drawable.banner_minesweeper,
                hasActiveGame = hasActiveMinesweeper,
                onPlayClick = {
                    if (hasActiveMinesweeper) {
                        showResumeOrNewGameDialog(
                            title = "Minesweeper",
                            message = "Ditemukan permainan tersimpan. Ingin melanjutkan atau mulai permainan baru?",
                            onResume = {
                                navigateTo(com.ryan.minigames.ui.minesweeper.MinesweeperGameFragment.newInstance(continueExisting = true))
                            },
                            onNewGame = {
                                showMinesweeperDifficultyDialog()
                            }
                        )
                    } else {
                        showMinesweeperDifficultyDialog()
                    }
                }
            ),

            // 8. Sand Sorting
            DashboardGameItem(
                id = "sand_sort",
                title = "Sand Sorting",
                bannerResId = R.drawable.banner_sand_sort,
                hasActiveGame = hasActiveSandSort,
                onPlayClick = {
                    navigateTo(com.ryan.minigames.ui.sandsort.SandSortStageSelectFragment.newInstance())
                }
            ),

            // 8b. Sand Bus (Falling Sand + Parking Jam)
            DashboardGameItem(
                id = "sand_bus",
                title = "Sand Bus",
                bannerResId = R.drawable.banner_sand_bus,
                onPlayClick = {
                    navigateTo(com.ryan.minigames.ui.sandbus.SandBusStageSelectFragment.newInstance())
                }
            ),

            // 9. Sudoku (Classic)
            DashboardGameItem(
                id = "sudoku",
                title = getString(R.string.sudoku_title),
                bannerResId = R.drawable.banner_sudoku,
                hasActiveGame = sudokuActive,
                onPlayClick = {
                    val active = activeSudokuState
                    if (active != null && (active.status == "IN_PROGRESS" || active.status == "PAUSED")) {
                        showResumeOrNewGameDialog(
                            title = getString(R.string.sudoku_title),
                            message = "Ditemukan permainan tersimpan (${active.difficulty}). Ingin melanjutkan atau pilih tingkat kesulitan baru?",
                            onResume = {
                                navigateTo(SudokuGameFragment.newInstance(active.difficulty, continueExisting = true))
                            },
                            onNewGame = {
                                navigateTo(SudokuDifficultyFragment())
                            }
                        )
                    } else {
                        navigateTo(SudokuDifficultyFragment())
                    }
                }
            ),

            // 10. Tic-Tac-Toe (Multiplayer + Bot)
            DashboardGameItem(
                id = "tictactoe",
                title = "Tic-Tac-Toe",
                bannerResId = R.drawable.banner_tictactoe,
                isMultiplayer = true,
                onPlayClick = {
                    showTicTacToeChoiceDialog()
                }
            ),

            // 11. Monopoli Nusantara (2-4 Players, Offline vs Bot + Online + Trade)
            DashboardGameItem(
                id = "monopoly",
                title = "Monopoli Nusantara",
                bannerResId = R.drawable.banner_monopoly,
                isMultiplayer = true,
                onPlayClick = {
                    showMonopolyChoiceDialog()
                }
            ),

            DashboardGameItem(
                id = "snake",
                title = "Snake",
                bannerResId = R.drawable.banner_snake,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.snake.SnakeMenuFragment.newInstance()) }
            ),
            DashboardGameItem(
                id = "lights_out",
                title = com.ryan.minigames.data.preferences.TrackedGame.LIGHTS_OUT.title,
                bannerResId = R.drawable.banner_lights_out,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.lightsout.LightsOutFragment()) }
            ),
            DashboardGameItem(
                id = "queens",
                title = com.ryan.minigames.data.preferences.TrackedGame.QUEENS.title,
                bannerResId = R.drawable.banner_queens,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.queens.QueensStageSelectFragment.newInstance()) }
            ),
            DashboardGameItem(
                id = "shikaku",
                title = com.ryan.minigames.data.preferences.TrackedGame.SHIKAKU.title,
                bannerResId = R.drawable.banner_shikaku,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.shikaku.ShikakuStageSelectFragment.newInstance()) }
            ),
            DashboardGameItem(
                id = "sokoban",
                title = com.ryan.minigames.data.preferences.TrackedGame.SOKOBAN.title,
                bannerResId = R.drawable.banner_sokoban,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.sokoban.SokobanStageSelectFragment.newInstance()) }
            ),
            DashboardGameItem(
                id = "hanoi",
                title = com.ryan.minigames.data.preferences.TrackedGame.HANOI.title,
                bannerResId = R.drawable.banner_hanoi,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.hanoi.HanoiFragment()) }
            ),
            DashboardGameItem(
                id = "game24",
                title = com.ryan.minigames.data.preferences.TrackedGame.GAME_24.title,
                bannerResId = R.drawable.banner_game24,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.game24.Game24StageSelectFragment.newInstance()) }
            ),
            DashboardGameItem(
                id = "flappy_dodger",
                title = com.ryan.minigames.data.preferences.TrackedGame.FLAPPY_DODGER.title,
                bannerResId = R.drawable.banner_flappy_dodger,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.flappydodger.FlappyDodgerFragment()) }
            ),
            DashboardGameItem(
                id = "dino_runner",
                title = com.ryan.minigames.data.preferences.TrackedGame.DINO_RUNNER.title,
                bannerResId = R.drawable.banner_dino_runner,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.dinorunner.DinoRunnerFragment()) }
            ),
            DashboardGameItem(
                id = "fruit_slicer",
                title = com.ryan.minigames.data.preferences.TrackedGame.FRUIT_SLICER.title,
                bannerResId = R.drawable.banner_fruit_slicer,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.fruitslicer.FruitSlicerFragment()) }
            ),
            DashboardGameItem(
                id = "nonogram",
                title = "Nonogram",
                bannerResId = R.drawable.banner_nonogram,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.nonogram.NonogramStageSelectFragment.newInstance()) }
            ),
            DashboardGameItem(
                id = "circuit_rotate",
                title = "Circuit Rotate",
                bannerResId = R.drawable.banner_circuit_rotate,
                hasActiveGame = hasActiveCircuitRotate,
                onPlayClick = {
                    val prefs = (requireActivity().application as MiniGamesApplication).preferences
                    viewLifecycleOwner.lifecycleScope.launch {
                        val saved = prefs.circuitSavedState.firstOrNull()
                        val hasSaved = !saved.isNullOrEmpty()
                        hasActiveCircuitRotate = hasSaved
                        if (hasSaved) {
                            showBeadSortResumeDialog(
                                title = "Circuit Rotate",
                                onResume = {
                                    navigateTo(com.ryan.minigames.ui.circuitrotate.CircuitRotateGameFragment.newInstance(continueExisting = true))
                                },
                                onSelectStage = {
                                    navigateTo(com.ryan.minigames.ui.circuitrotate.CircuitStageSelectFragment.newInstance())
                                }
                            )
                        } else {
                            navigateTo(com.ryan.minigames.ui.circuitrotate.CircuitStageSelectFragment.newInstance())
                        }
                    }
                }
            ),
            DashboardGameItem(
                id = "memory_grid",
                title = "Memory Grid",
                bannerResId = R.drawable.banner_memory_grid,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.memorygrid.MemoryGridFragment()) }
            ),
            DashboardGameItem(
                id = "card_memory",
                title = "Cocokkan Kartu",
                bannerResId = R.drawable.banner_card_memory,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.cardmemory.CardMemoryFragment()) }
            ),
            DashboardGameItem(
                id = "marble_orbit",
                title = "Marble Orbit",
                bannerResId = R.drawable.banner_marble_orbit,
                onPlayClick = { navigateTo(com.ryan.minigames.ui.marbleorbit.MarbleOrbitStageSelectFragment.newInstance()) }
            ),

            // Unblock Me
            DashboardGameItem(
                id = "unblock_me",
                title = "Unblock Me",
                bannerResId = R.drawable.banner_unblock_me,
                hasActiveGame = hasActiveUnblockMe,
                onPlayClick = {
                    navigateTo(com.ryan.minigames.ui.unblockme.UnblockMeStageSelectFragment.newInstance())
                }
            ),

            // Wordle
            DashboardGameItem(
                id = "wordle",
                title = getString(R.string.wordle_title),
                bannerResId = R.drawable.banner_wordle,
                hasActiveGame = wordleActive,
                onPlayClick = {
                    val active = activeWordleState
                    if (active != null && active.status == "IN_PROGRESS") {
                        showResumeOrNewGameDialog(
                            title = getString(R.string.wordle_title),
                            message = "Ditemukan permainan tersimpan (${active.language.uppercase()} - ${active.wordLength} huruf). Ingin melanjutkan atau mulai baru?",
                            onResume = {
                                navigateTo(WordleGameFragment.newInstance(active.language, active.wordLength, continueExisting = true))
                            },
                            onNewGame = {
                                navigateTo(WordleConfigFragment())
                            }
                        )
                    } else {
                        navigateTo(WordleConfigFragment())
                    }
                }
            )
        )

        val soloGames = games.filter { !it.isMultiplayer }.sortedBy { it.title.lowercase() }
        val multiplayerGames = games.filter { it.isMultiplayer }.sortedBy { it.title.lowercase() }

        binding.tabSolo.text = "SOLO (${soloGames.size})"
        binding.tabMultiplayer.text = "MULTIPLAYER (${multiplayerGames.size})"

        gameAdapter.submitList(if (showMultiplayerTab) multiplayerGames else soloGames)
    }

    private fun showSandSortBottleDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_sand_sort_bottles)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val btn5 = dialog.findViewById<MaterialButton>(R.id.btn_select_5)
        val btn7 = dialog.findViewById<MaterialButton>(R.id.btn_select_7)
        val btn9 = dialog.findViewById<MaterialButton>(R.id.btn_select_9)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_select)

        btn5.setOnClickListener {
            dialog.dismiss()
            navigateTo(SandSortGameFragment.newInstance(5))
        }
        btn7.setOnClickListener {
            dialog.dismiss()
            navigateTo(SandSortGameFragment.newInstance(7))
        }
        btn9.setOnClickListener {
            dialog.dismiss()
            navigateTo(SandSortGameFragment.newInstance(9))
        }
        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showKillerSudokuDifficultyDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_killer_sudoku_difficulty)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val btnEasy = dialog.findViewById<MaterialButton>(R.id.btn_diff_easy)
        val btnMedium = dialog.findViewById<MaterialButton>(R.id.btn_diff_medium)
        val btnHard = dialog.findViewById<MaterialButton>(R.id.btn_diff_hard)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_diff)

        btnEasy.setOnClickListener {
            dialog.dismiss()
            navigateTo(KillerSudokuGameFragment.newInstance(KillerSudokuDifficulty.EASY.name, continueExisting = false))
        }
        btnMedium.setOnClickListener {
            dialog.dismiss()
            navigateTo(KillerSudokuGameFragment.newInstance(KillerSudokuDifficulty.MEDIUM.name, continueExisting = false))
        }
        btnHard.setOnClickListener {
            dialog.dismiss()
            navigateTo(KillerSudokuGameFragment.newInstance(KillerSudokuDifficulty.HARD.name, continueExisting = false))
        }
        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showHashiDifficultyDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_hashi_difficulty)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val btnEasy = dialog.findViewById<MaterialButton>(R.id.btn_hashi_diff_easy)
        val btnMedium = dialog.findViewById<MaterialButton>(R.id.btn_hashi_diff_medium)
        val btnHard = dialog.findViewById<MaterialButton>(R.id.btn_hashi_diff_hard)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_hashi_diff)

        btnEasy.setOnClickListener {
            dialog.dismiss()
            navigateTo(com.ryan.minigames.ui.hashi.HashiStageSelectFragment.newInstance())
        }
        btnMedium.setOnClickListener {
            dialog.dismiss()
            navigateTo(com.ryan.minigames.ui.hashi.HashiStageSelectFragment.newInstance())
        }
        btnHard.setOnClickListener {
            dialog.dismiss()
            navigateTo(com.ryan.minigames.ui.hashi.HashiStageSelectFragment.newInstance())
        }
        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showMinesweeperDifficultyDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_minesweeper_difficulty)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val btnEasy = dialog.findViewById<MaterialButton>(R.id.btn_diff_easy)
        val btnMedium = dialog.findViewById<MaterialButton>(R.id.btn_diff_medium)
        val btnHard = dialog.findViewById<MaterialButton>(R.id.btn_diff_hard)
        val btnCancel = dialog.findViewById<MaterialButton>(R.id.btn_cancel_diff)

        btnEasy.setOnClickListener {
            dialog.dismiss()
            navigateTo(com.ryan.minigames.ui.minesweeper.MinesweeperGameFragment.newInstance(com.ryan.minigames.game.minesweeper.MinesweeperDifficulty.EASY, continueExisting = false))
        }
        btnMedium.setOnClickListener {
            dialog.dismiss()
            navigateTo(com.ryan.minigames.ui.minesweeper.MinesweeperGameFragment.newInstance(com.ryan.minigames.game.minesweeper.MinesweeperDifficulty.MEDIUM, continueExisting = false))
        }
        btnHard.setOnClickListener {
            dialog.dismiss()
            navigateTo(com.ryan.minigames.ui.minesweeper.MinesweeperGameFragment.newInstance(com.ryan.minigames.game.minesweeper.MinesweeperDifficulty.HARD, continueExisting = false))
        }
        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showTicTacToeChoiceDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "TIC-TAC-TOE"
        tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        tvMessage.text = "Pilih mode permainan yang ingin kamu mainkan:\n\n• Main Sendiri (vs Bot): Langsung main melawan AI pintar.\n• Ajak Teman (Online): Kirim undangan ke teman lewat chat untuk bertanding!"

        btnPrimary.text = "MAIN SENDIRI (VS BOT)"
        btnSecondary.text = "AJAK TEMAN (ONLINE)"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            TicTacToeActivity.startBot(requireContext())
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            startOnlineInviteFlow()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showMonopolyChoiceDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "MONOPOLI NUSANTARA"
        tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        tvMessage.text = "Monopoli tema Indonesia untuk 2–4 pemain!\n\n• Main Offline (vs Bot): Pilih 1–3 lawan AI Bot langsung.\n• Main Online (2–4 Pemain): Buat room (Host bisa tambah Bot & undang teman) atau gabung pakai kode room!"

        btnPrimary.text = "MAIN OFFLINE (VS BOT)"
        btnSecondary.text = "MAIN ONLINE (2–4 PEMAIN)"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            val options = arrayOf("2 Pemain (Kamu + 1 Bot)", "3 Pemain (Kamu + 2 Bot)", "4 Pemain (Kamu + 3 Bot)")
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Pilih Jumlah Pemain")
                .setItems(options) { _, which ->
                    MonopolyActivity.startOffline(requireContext(), botCount = which + 1)
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            startMonopolyOnlineFlow()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun startMonopolyOnlineFlow() {
        lifecycleScope.launch {
            val app = MiniGamesApplication.instance
            val session = app.preferences.userSession.firstOrNull()
            if (session == null) {
                Toast.makeText(requireContext(), "Silakan masuk akun terlebih dahulu untuk bermain online!", Toast.LENGTH_LONG).show()
                startActivity(Intent(requireContext(), AuthActivity::class.java))
                return@launch
            }

            val options = arrayOf("Buat Room Baru (Host)", "Gabung Pakai Kode Room")
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Monopoli Nusantara Online")
                .setItems(options) { _, which ->
                    if (which == 0) {
                        lifecycleScope.launch {
                            Toast.makeText(requireContext(), "Membuat room Monopoli...", Toast.LENGTH_SHORT).show()
                            val (res, code) = app.monopolyLobbyRepository.createLobby()
                            if (res is com.ryan.minigames.data.repository.OperationResult.Success && code != null) {
                                MonopolyActivity.startOnline(requireContext(), code, isHost = true)
                            } else {
                                Toast.makeText(
                                    requireContext(),
                                    (res as? com.ryan.minigames.data.repository.OperationResult.Error)?.message ?: "Gagal membuat room",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    } else {
                        showJoinMonopolyCodeDialog()
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun showJoinMonopolyCodeDialog() {
        val input = android.widget.EditText(requireContext()).apply {
            hint = "Contoh: A7K9M2"
            inputType = android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setPadding(48, 32, 48, 32)
        }
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Gabung Room Monopoli")
            .setMessage("Masukkan kode 6 huruf/angka dari Host:")
            .setView(input)
            .setPositiveButton("GABUNG") { _, _ ->
                val code = input.text.toString().trim()
                lifecycleScope.launch {
                    val (res, lobby) = MiniGamesApplication.instance.monopolyLobbyRepository.joinLobbyByCode(code)
                    if (res is com.ryan.minigames.data.repository.OperationResult.Success && lobby != null) {
                        val myUid = MiniGamesApplication.instance.preferences.userSession.firstOrNull()?.userId ?: ""
                        MonopolyActivity.startOnline(
                            requireContext(),
                            lobby.lobbyId,
                            isHost = (lobby.hostUid == myUid)
                        )
                    } else {
                        Toast.makeText(
                            requireContext(),
                            (res as? com.ryan.minigames.data.repository.OperationResult.Error)?.message ?: "Gagal gabung room",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun startOnlineInviteFlow() {
        lifecycleScope.launch {
            val app = MiniGamesApplication.instance
            val session = app.preferences.userSession.firstOrNull()
            if (session == null) {
                Toast.makeText(requireContext(), "Silakan masuk akun terlebih dahulu untuk bermain dengan teman!", Toast.LENGTH_LONG).show()
                startActivity(Intent(requireContext(), AuthActivity::class.java))
                return@launch
            }

            val options = arrayOf("Undang Teman (Buat Room)", "Gabung Pakai Kode Room")
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Tic-Tac-Toe Online")
                .setItems(options) { _, which ->
                    if (which == 0) {
                        openFriendInvitePicker()
                    } else {
                        showJoinRoomCodeDialog()
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun openFriendInvitePicker() {
        lifecycleScope.launch {
            val app = MiniGamesApplication.instance
            val friends = app.authAndSocialRepository.getFriendsList()

            if (friends.isEmpty()) {
                val dialog = Dialog(requireContext())
                dialog.setContentView(R.layout.dialog_game_result)
                dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                dialog.setCancelable(true)

                val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
                val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
                val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
                val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

                tvTitle.text = "Belum Ada Teman"
                tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
                tvMessage.text = "Kamu belum memiliki teman yang terhubung. Buka tab 'Teman' untuk mencari teman berdasarkan username!"
                btnPrimary.text = "Mengerti"
                btnSecondary.visibility = View.GONE
                btnPrimary.setOnClickListener { dialog.dismiss() }
                dialog.show()
                return@launch
            }

            showFriendPickerForInvite(friends)
        }
    }

    private fun showJoinRoomCodeDialog() {
        val input = android.widget.EditText(requireContext()).apply {
            hint = "Contoh: A7K9M2"
            inputType = android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setPadding(48, 32, 48, 32)
        }
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Gabung Room Tic-Tac-Toe")
            .setMessage("Masukkan kode 6 huruf/angka yang dibagikan temanmu:")
            .setView(input)
            .setPositiveButton("GABUNG") { _, _ ->
                val code = input.text.toString().trim()
                lifecycleScope.launch {
                    val (res, lobby) = MiniGamesApplication.instance.authAndSocialRepository.joinTicTacToeLobbyByCode(code)
                    if (res is com.ryan.minigames.data.repository.OperationResult.Success && lobby != null) {
                        val myUid = MiniGamesApplication.instance.preferences.userSession.firstOrNull()?.userId ?: ""
                        TicTacToeActivity.startOnline(
                            requireContext(),
                            lobby.lobbyId,
                            isHost = (lobby.hostUid == myUid)
                        )
                    } else {
                        Toast.makeText(
                            requireContext(),
                            (res as? com.ryan.minigames.data.repository.OperationResult.Error)?.message ?: "Gagal gabung room",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showFriendPickerForInvite(friends: List<com.ryan.minigames.data.repository.FriendProfile>) {
        val friendUsernames = friends.map { "@${it.username} (Streak: ${it.streakCount} Hari)" }.toTypedArray()

        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Pilih Teman untuk Tanding Tic-Tac-Toe")
            .setItems(friendUsernames) { _, which ->
                val selectedFriend = friends[which]
                sendTicTacToeInvite(selectedFriend)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun sendTicTacToeInvite(friend: com.ryan.minigames.data.repository.FriendProfile) {
        lifecycleScope.launch {
            Toast.makeText(requireContext(), "Mengirim undangan ke @${friend.username}...", Toast.LENGTH_SHORT).show()
            val (result, lobbyId) = MiniGamesApplication.instance.authAndSocialRepository.createTicTacToeLobby(
                friendUid = friend.uid,
                friendUsername = friend.username
            )

            if (result is com.ryan.minigames.data.repository.OperationResult.Success && lobbyId != null) {
                Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                TicTacToeActivity.startOnline(requireContext(), lobbyId, isHost = true)
            } else {
                Toast.makeText(
                    requireContext(),
                    (result as? com.ryan.minigames.data.repository.OperationResult.Error)?.message ?: "Gagal membuat lobby",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showResumeOrNewGameDialog(
        title: String,
        message: String,
        onResume: () -> Unit,
        onNewGame: () -> Unit
    ) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = title
        tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        tvMessage.text = message

        btnPrimary.text = getString(R.string.btn_resume)
        btnSecondary.text = getString(R.string.btn_play_again)
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            onResume.invoke()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            onNewGame.invoke()
        }

        dialog.show()

        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showBeadSortResumeDialog(
        title: String = "Bead Sort",
        onResume: () -> Unit,
        onSelectStage: () -> Unit
    ) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(true)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = title
        tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        tvMessage.text = "Ditemukan stage yang belum selesai. Ingin melanjutkan permainan atau memilih stage?"

        btnPrimary.text = "LANJUT STAGE"
        btnSecondary.text = "PILIH STAGE"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            onResume()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            onSelectStage()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun navigateTo(fragment: Fragment) {
        parentFragmentManager.beginTransaction()
            .setCustomAnimations(
                android.R.anim.fade_in,
                android.R.anim.fade_out,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            .replace(R.id.nav_host_fragment, fragment)
            .addToBackStack(null)
            .commit()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
