package com.ryan.minigames.ui.sandsort

import android.animation.ValueAnimator
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentSandSortGameBinding
import com.ryan.minigames.game.sandsort.SandSortBottleView
import com.ryan.minigames.game.sandsort.SandSortStages
import com.ryan.minigames.ui.ViewModelFactory

class SandSortGameFragment : Fragment() {

    private var _binding: FragmentSandSortGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SandSortViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private val bottleViewList = mutableListOf<SandSortBottleView>()
    private var activeVictoryDialog: Dialog? = null
    private var isPouringAnimationRunning = false
    private var pourAnimator: ValueAnimator? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSandSortGameBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val stage = arguments?.getInt(ARG_STAGE, 1) ?: 1
        val continueExisting = arguments?.getBoolean(ARG_CONTINUE, false) ?: false
        viewModel.initializeStage(stage, continueExisting)

        setupButtons()
        observeViewModel()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentState()
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            viewModel.saveCurrentState()
            parentFragmentManager.popBackStack()
        }

        binding.btnRestart.setOnClickListener {
            if (!isPouringAnimationRunning) {
                viewModel.restart()
            }
        }

        binding.btnNewLevel.setOnClickListener {
            if (!isPouringAnimationRunning) {
                viewModel.undo()
            }
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.SAND_SORT
            )
        }
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvMoves.text = "${engine.movesCount} Langkah"
            val canUndo = engine.canUndo()
            binding.btnNewLevel.isEnabled = canUndo
            binding.btnNewLevel.alpha = if (canUndo) 1f else 0.45f

            rebuildBottleViewsIfNecessary(engine.totalBottles)

            for (i in engine.bottles.indices) {
                if (i in bottleViewList.indices) {
                    bottleViewList[i].bottle = engine.bottles[i]
                }
            }
        }

        viewModel.selectedBottleIndex.observe(viewLifecycleOwner) { selectedIdx ->
            for (i in bottleViewList.indices) {
                bottleViewList[i].isSelectedBottle = (i == selectedIdx)
            }
        }

        viewModel.currentStage.observe(viewLifecycleOwner) { stage ->
            val diff = SandSortStages.difficultyLabel(stage)
            val totalBottles = SandSortStages.get(stage).totalBottles
            binding.tvLevelBadge.text = "Stage $stage • $diff • $totalBottles Gelas"
        }

        viewModel.isWonEvent.observe(viewLifecycleOwner) { moves ->
            if (moves != null) {
                viewModel.consumeWonEvent()
                MiniGamesApplication.instance.soundManager.playSsWin()
                showVictoryDialog(moves)
            }
        }
    }

    private fun rebuildBottleViewsIfNecessary(totalBottles: Int) {
        if (bottleViewList.size == totalBottles) return

        binding.layoutRowTop.removeAllViews()
        binding.layoutRowBottom.removeAllViews()
        bottleViewList.clear()

        val topCount = (totalBottles + 1) / 2 // 5->3, 6->3, 7->4, 8->4, 9->5, 10->5, 11->6

        val root = binding.root
        val screenWidth = root.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val dp = resources.displayMetrics.density
        val availableWidth = screenWidth - root.paddingLeft - root.paddingRight
        val hMargin = if (topCount >= 6) 2.5f else 4f
        val bottleW = (availableWidth / topCount - (hMargin * 2f) * dp).toInt().coerceAtLeast(1)
        val bottleH = ((if (topCount >= 6) 158 else 175) * dp).toInt()

        for (i in 0 until topCount) {
            val bv = createBottleView(i, bottleW, bottleH, (hMargin * dp).toInt())
            binding.layoutRowTop.addView(bv)
            bottleViewList.add(bv)
        }

        for (i in topCount until totalBottles) {
            val bv = createBottleView(i, bottleW, bottleH, (hMargin * dp).toInt())
            binding.layoutRowBottom.addView(bv)
            bottleViewList.add(bv)
        }
    }

    private fun createBottleView(
        index: Int,
        widthPx: Int,
        heightPx: Int,
        marginPx: Int
    ): SandSortBottleView {
        val bv = SandSortBottleView(requireContext())
        val params = LinearLayout.LayoutParams(widthPx, heightPx).apply {
            marginStart = marginPx
            marginEnd = marginPx
        }
        bv.layoutParams = params
        bv.setOnClickListener {
            if (isPouringAnimationRunning) return@setOnClickListener
            val sound = MiniGamesApplication.instance.soundManager

            val selectedIdx = viewModel.selectedBottleIndex.value ?: -1
            if (selectedIdx != -1 && selectedIdx != index) {
                if (viewModel.canTransfer(selectedIdx, index)) {
                    animatePour(selectedIdx, index) {
                        val (success, bottleDone) = viewModel.executeTransfer(selectedIdx, index)
                        if (success && bottleDone && !viewModel.engine.isWon) {
                            sound.playSsBottleComplete()
                        }
                    }
                } else {
                    sound.playSsWrong()
                    bv.showInvalidPour()
                }
            } else {
                when (viewModel.onBottleSelectToggle(index)) {
                    1 -> sound.playSsSelect(selected = true)
                    0 -> sound.playSsSelect(selected = false)
                }
            }
        }
        return bv
    }

    private fun animatePour(fromIdx: Int, toIdx: Int, onComplete: () -> Unit) {
        val from = bottleViewList.getOrNull(fromIdx) ?: return
        val to = bottleViewList.getOrNull(toIdx) ?: return
        val source = from.bottle ?: return
        val target = to.bottle ?: return
        val color = source.topColor() ?: return
        val amount = minOf(source.layers.asReversed().takeWhile { it == color }.size, target.capacity - target.layers.size)
        if (amount == 0) return
        if (from.width == 0 || to.width == 0) {
            MiniGamesApplication.instance.soundManager.playSsPour(amount)
            onComplete()
            return
        }

        isPouringAnimationRunning = true
        from.isAnimatingPour = true
        from.animate().cancel()
        val root = binding.root
        val dp = resources.displayMetrics.density
        val rootPosition = IntArray(2).also { root.getLocationOnScreen(it) }
        val sourcePosition = IntArray(2).also { from.getLocationOnScreen(it) }
        val destPosition = IntArray(2).also { to.getLocationOnScreen(it) }
        val sourceX = sourcePosition[0] - rootPosition[0] + from.width / 2f
        val sourceY = sourcePosition[1] - rootPosition[1] + from.mouthY
        val restY = sourceY - from.translationY
        val destX = destPosition[0] - rootPosition[0] + to.width / 2f
        val destY = destPosition[1] - rootPosition[1] + to.mouthY
        val direction = if (destX >= sourceX) 1f else -1f
        val pourX = destX - direction * 11f * dp
        val pourY = destY - 25f * dp
        val sourceLayers = source.layers.toList()
        val destLayers = target.layers + List(amount) { color }

        val proxy = SandSortBottleView(requireContext()).apply {
            layout(0, 0, from.width, from.height)
        }
        val sandColor = SandSortBottleView.SAND_COLORS[color % SandSortBottleView.SAND_COLORS.size]
        val streamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val streamPath = Path()
        var progress = 0f
        var pourSoundPlayed = false

        val overlay = object : Drawable() {
            override fun draw(canvas: Canvas) {
                val approach = (progress / 0.3f).coerceIn(0f, 1f)
                val returnTrip = ((progress - 0.7f) / 0.3f).coerceIn(0f, 1f)
                val easedReturn = returnTrip * returnTrip * (3f - 2f * returnTrip)
                val travel = if (progress < 0.3f) approach * (2f - approach) else 1f - easedReturn
                val x = sourceX + (pourX - sourceX) * travel
                val y = sourceY + (pourY - sourceY) * travel + (restY - sourceY) * easedReturn
                val flow = ((progress - 0.3f) / 0.4f).coerceIn(0f, 1f)
                if (flow > 0f && flow < 1f) {
                    val reach = (flow * 6f).coerceAtMost(1f)
                    val tail = ((1f - flow) * 7f).coerceAtMost(1f)
                    streamPath.reset()
                    streamPath.moveTo(x, y)
                    streamPath.quadTo(
                        x + direction * 7f * dp, y + 4f * dp,
                        x + (destX - x) * reach, y + (destY - y) * reach
                    )
                    streamPaint.color = 0xFF231E1A.toInt()
                    streamPaint.strokeWidth = 5.5f * tail * dp
                    canvas.drawPath(streamPath, streamPaint)
                    streamPaint.color = sandColor
                    streamPaint.strokeWidth = 3.4f * tail * dp
                    canvas.drawPath(streamPath, streamPaint)
                }
                canvas.save()
                canvas.translate(x, y)
                canvas.rotate(direction * 105f * travel)
                canvas.translate(-from.width / 2f, -from.mouthY)
                proxy.draw(canvas)
                canvas.restore()
            }

            override fun setAlpha(alpha: Int) = Unit
            override fun setColorFilter(colorFilter: ColorFilter?) = Unit
            @Deprecated("Drawable pixel opacity is no longer used")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
        overlay.setBounds(0, 0, root.width, root.height)
        proxy.previewSand(sourceLayers, sourceLayers.size.toFloat())
        root.overlay.add(overlay)
        from.alpha = 0f
        var cancelled = false

        pourAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 565L
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedFraction
                if (!pourSoundPlayed && progress >= 0.27f) {
                    pourSoundPlayed = true
                    MiniGamesApplication.instance.soundManager.playSsPour(amount)
                }
                val flow = ((progress - 0.3f) / 0.4f).coerceIn(0f, 1f)
                proxy.previewSand(sourceLayers, sourceLayers.size - amount * flow)
                to.previewSand(destLayers, target.layers.size + amount * flow)
                overlay.invalidateSelf()
            }
            doOnCancel { cancelled = true }
            doOnEnd {
                root.overlay.remove(overlay)
                from.alpha = 1f
                from.translationY = 0f
                from.isAnimatingPour = false
                to.previewSand(null)
                isPouringAnimationRunning = false
                pourAnimator = null
                if (!cancelled) onComplete()
            }
            start()
        }
    }

    private fun showVictoryDialog(moves: Int) {
        if (!isAdded || isStateSaved) return
        activeVictoryDialog?.dismiss()

        val stageNum = viewModel.engine.currentStage
        val hasNext = stageNum < SandSortStages.TOTAL_STAGES

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "STAGE $stageNum SELESAI!"
        tvTitle.setTextColor(Color.parseColor("#231E1A"))
        tvMessage.text = "Luar biasa! Semua warna pasir berhasil dipisahkan dengan sempurna!\n\nLangkah: $moves"

        if (hasNext) {
            btnPrimary.text = "STAGE BERIKUTNYA"
            btnSecondary.text = "PILIH STAGE"
            btnSecondary.visibility = View.VISIBLE
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                activeVictoryDialog = null
                viewModel.loadNextStage()
            }
            btnSecondary.setOnClickListener {
                dialog.dismiss()
                activeVictoryDialog = null
                parentFragmentManager.popBackStack()
            }
        } else {
            btnPrimary.text = "PILIH STAGE"
            btnSecondary.visibility = View.GONE
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                activeVictoryDialog = null
                parentFragmentManager.popBackStack()
            }
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeVictoryDialog = dialog
    }

    override fun onDestroyView() {
        pourAnimator?.cancel()
        super.onDestroyView()
        activeVictoryDialog?.dismiss()
        activeVictoryDialog = null
        bottleViewList.clear()
        _binding = null
    }

    companion object {
        const val ARG_STAGE = "arg_stage"
        const val ARG_CONTINUE = "arg_continue"

        fun newInstance(bottles: Int = 7, forceNew: Boolean = false): SandSortGameFragment =
            newInstanceForStage(1, !forceNew)

        fun newInstanceForStage(stage: Int, continueExisting: Boolean = false): SandSortGameFragment =
            SandSortGameFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_STAGE, stage)
                    putBoolean(ARG_CONTINUE, continueExisting)
                }
            }
    }
}
