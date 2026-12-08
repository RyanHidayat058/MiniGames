package com.ryan.minigames.ui.blockblast

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentBlockBlastGameBinding
import com.ryan.minigames.game.blockblast.BlockBlastDockItemView
import com.ryan.minigames.ui.ViewModelFactory

class BlockBlastGameFragment : Fragment() {

    private var _binding: FragmentBlockBlastGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BlockBlastViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private var activeGameOverDialog: Dialog? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBlockBlastGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupListeners()
        observeViewModel()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentState()
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnRestart.setOnClickListener {
            viewModel.restartGame()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.BLOCK_BLAST
            )
        }

        // Dock drag and tap listeners
        setupDockDragListener(binding.dockItem0, 0)
        setupDockDragListener(binding.dockItem1, 1)
        setupDockDragListener(binding.dockItem2, 2)

        // Board placement listener
        binding.boardView.onPiecePlacedListener = { dockIdx, r, c ->
            viewModel.placePiece(dockIdx, r, c)
        }
    }

    private fun setupDockDragListener(dView: BlockBlastDockItemView, dockIndex: Int) {
        var startRawX = 0f
        var startRawY = 0f
        var isDragging = false
        var downTime = 0L

        dView.setOnTouchListener { _, event ->
            val piece = viewModel.engine.dock.getOrNull(dockIndex)
            if (piece == null) return@setOnTouchListener false

            val density = resources.displayMetrics.density
            val cellSize = binding.boardView.calculateCellSize().takeIf { it > 0 } ?: (42f * density)
            // Offset so the piece sits naturally right above user's finger (not blocked by thumb)
            val fingerOffset = 24f * density
            val pieceScreenX = event.rawX - (piece.width * cellSize) / 2f
            val pieceScreenY = event.rawY - (piece.height * cellSize) - fingerOffset

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    downTime = System.currentTimeMillis()
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    val dist = kotlin.math.hypot(dx, dy)

                    if (!isDragging && dist > 8f * density) {
                        isDragging = true
                        dView.isBeingDragged = true
                        MiniGamesApplication.instance.soundManager.playBlockPickup()
                        binding.dragOverlayView.blockTheme = viewModel.engine.currentTheme

                        val overlayLoc = IntArray(2)
                        binding.dragOverlayView.getLocationOnScreen(overlayLoc)
                        val overlayX = pieceScreenX - overlayLoc[0]
                        val overlayY = pieceScreenY - overlayLoc[1]

                        binding.dragOverlayView.startDrag(
                            piece,
                            overlayX,
                            overlayY,
                            cellSize
                        )
                    }

                    if (isDragging) {
                        val overlayLoc = IntArray(2)
                        binding.dragOverlayView.getLocationOnScreen(overlayLoc)
                        val overlayX = pieceScreenX - overlayLoc[0]
                        val overlayY = pieceScreenY - overlayLoc[1]

                        binding.dragOverlayView.updateDrag(overlayX, overlayY)

                        val boardLoc = IntArray(2)
                        binding.boardView.getLocationOnScreen(boardLoc)
                        val pieceBoardX = pieceScreenX - boardLoc[0]
                        val pieceBoardY = pieceScreenY - boardLoc[1]
                        binding.boardView.updateDragPreview(piece, pieceBoardX, pieceBoardY)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val duration = System.currentTimeMillis() - downTime
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    val dist = kotlin.math.hypot(dx, dy)

                    if (isDragging) {
                        dView.isBeingDragged = false
                        binding.dragOverlayView.endDrag()

                        val target = binding.boardView.getValidPlacementTarget()
                        binding.boardView.clearDragPreview()

                        if (target != null) {
                            viewModel.placePiece(dockIndex, target.first, target.second)
                        }
                    } else if (dist < 15f * resources.displayMetrics.density && duration < 350) {
                        // Quick tap: fallback to tap-to-select mode
                        viewModel.selectDockPiece(dockIndex)
                    }

                    isDragging = false
                    dView.isBeingDragged = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    dView.isBeingDragged = false
                    binding.dragOverlayView.endDrag()
                    binding.boardView.clearDragPreview()
                    true
                }
                else -> false
            }
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvScore.text = engine.score.toString()
            binding.boardView.engine = engine
            binding.dragOverlayView.blockTheme = engine.currentTheme

            val dockViews = listOf(binding.dockItem0, binding.dockItem1, binding.dockItem2)
            for (i in 0 until 3) {
                val piece = engine.dock[i]
                val dView = dockViews[i]
                dView.blockTheme = engine.currentTheme
                dView.piece = piece

                if (piece != null) {
                    var canFit = false
                    for (r in 0 until 8) {
                        for (c in 0 until 8) {
                            if (engine.canPlace(piece, r, c)) {
                                canFit = true
                                break
                            }
                        }
                        if (canFit) break
                    }
                    dView.canFitOnBoard = canFit
                } else {
                    dView.canFitOnBoard = false
                }
            }
        }

        viewModel.selectedDockIndex.observe(viewLifecycleOwner) { selectedIdx ->
            binding.boardView.selectedDockIndex = selectedIdx
            binding.boardView.selectedPiece = viewModel.engine.dock.getOrNull(selectedIdx)

            binding.dockItem0.isSelectedPiece = (selectedIdx == 0)
            binding.dockItem1.isSelectedPiece = (selectedIdx == 1)
            binding.dockItem2.isSelectedPiece = (selectedIdx == 2)
        }

        viewModel.bestScore.observe(viewLifecycleOwner) { best ->
            binding.tvBestScore.text = best.toString()
        }

        viewModel.lastClearMessage.observe(viewLifecycleOwner) { msg ->
            if (msg != null) {
                binding.tvComboBanner.text = msg
                binding.tvComboBanner.visibility = View.VISIBLE
                binding.tvComboBanner.alpha = 1f
                binding.tvComboBanner.animate()
                    .alpha(0f)
                    .setDuration(1200)
                    .setStartDelay(600)
                    .start()
            } else {
                binding.tvComboBanner.visibility = View.INVISIBLE
            }
        }

        viewModel.gameOverEvent.observe(viewLifecycleOwner) { score ->
            if (score != null) {
                viewModel.consumeGameOverEvent()
                showGameOverDialog(score)
            }
        }

        viewModel.clearedCellsEvent.observe(viewLifecycleOwner) { cells ->
            if (!cells.isNullOrEmpty()) {
                binding.boardView.triggerClearAnimation(cells)
                viewModel.consumeClearedCellsEvent()
            }
        }
    }

    private fun showGameOverDialog(finalScore: Int) {
        if (!isAdded || isStateSaved) return
        activeGameOverDialog?.dismiss()

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "PERMAINAN BERAKHIR"
        tvTitle.setTextColor(Color.parseColor("#000000"))
        tvMessage.text = "Tidak ada balok lagi yang bisa muat di papan!\n\nSkor Akhir: $finalScore\nSkor Terbaik: ${viewModel.bestScore.value ?: finalScore}"

        btnPrimary.text = "MAIN LAGI"
        btnSecondary.text = "DASHBOARD"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeGameOverDialog = null
            viewModel.restartGame()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeGameOverDialog = null
            parentFragmentManager.popBackStack()
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeGameOverDialog = dialog
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeGameOverDialog?.dismiss()
        activeGameOverDialog = null
        _binding = null
    }

    companion object {
        fun newInstance(): BlockBlastGameFragment = BlockBlastGameFragment()
    }
}

