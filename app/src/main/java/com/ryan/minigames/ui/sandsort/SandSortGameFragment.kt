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
import com.ryan.minigames.ui.ViewModelFactory

class SandSortGameFragment : Fragment() {

    private var _binding: FragmentSandSortGameBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SandSortViewModel by viewModels {
        ViewModelFactory(requireActivity().application as MiniGamesApplication)
    }

    private val bottleViewList = mutableListOf<SandSortBottleView>()
    private var activeVictoryDialog: Dialog? = null
    private var activeBottleChooserDialog: Dialog? = null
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

        val forceNew = arguments?.getBoolean(ARG_FORCE_NEW, false) ?: false
        val count = arguments?.getInt(ARG_BOTTLES, 7) ?: 7
        viewModel.initialize(if (savedInstanceState == null && forceNew) count else null)

        setupButtons()
        observeViewModel()
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentState()
    }

    private fun setupButtons() {
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnRestart.setOnClickListener {
            if (!isPouringAnimationRunning) viewModel.restart()
        }

        binding.btnNewLevel.setOnClickListener {
            if (!isPouringAnimationRunning) viewModel.nextLevel()
        }

        binding.btnGuide.setOnClickListener {
            com.ryan.minigames.ui.common.GameGuideHelper.showGuideDialog(
                requireContext(),
                com.ryan.minigames.ui.common.GameGuideHelper.GameType.SAND_SORT
            )
        }

        binding.btnChangeBottles.setOnClickListener {
            if (isPouringAnimationRunning) return@setOnClickListener
            showBottleChooserDialog { count ->
                viewModel.nextLevel(count)
            }
        }
    }

    private fun showBottleChooserDialog(onSelected: (Int) -> Unit) {
        if (!isAdded || isStateSaved) return
        activeBottleChooserDialog?.dismiss()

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
            activeBottleChooserDialog = null
            onSelected(5)
        }
        btn7.setOnClickListener {
            dialog.dismiss()
            activeBottleChooserDialog = null
            onSelected(7)
        }
        btn9.setOnClickListener {
            dialog.dismiss()
            activeBottleChooserDialog = null
            onSelected(9)
        }
        btnCancel.setOnClickListener {
            dialog.dismiss()
            activeBottleChooserDialog = null
        }

        dialog.show()
        val dialogWidth = (resources.displayMetrics.widthPixels * 0.88).toInt().coerceIn(
            (310 * resources.displayMetrics.density).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        activeBottleChooserDialog = dialog
    }

    private fun observeViewModel() {
        viewModel.engineState.observe(viewLifecycleOwner) { engine ->
            binding.tvMoves.text = "${engine.movesCount} Langkah"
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

        viewModel.currentLevel.observe(viewLifecycleOwner) { level ->
            binding.tvLevelBadge.text = "Level $level"
        }

        viewModel.isWonEvent.observe(viewLifecycleOwner) { moves ->
            if (moves != null) {
                viewModel.consumeWonEvent()
                showVictoryDialog(moves)
            }
        }
    }

    private fun rebuildBottleViewsIfNecessary(totalBottles: Int) {
        if (bottleViewList.size == totalBottles) return

        binding.layoutRowTop.removeAllViews()
        binding.layoutRowBottom.removeAllViews()
        bottleViewList.clear()

        val topCount = when (totalBottles) {
            5 -> 3
            7 -> 4
            9 -> 5
            else -> 4
        }

        val root = binding.root
        val screenWidth = root.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val availableWidth = screenWidth - root.paddingLeft - root.paddingRight
        val bottleW = (availableWidth / topCount - 8f * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        val bottleH = (175 * resources.displayMetrics.density).toInt()

        // Create top row bottles
        for (i in 0 until topCount) {
            val bv = createBottleView(i, bottleW, bottleH)
            binding.layoutRowTop.addView(bv)
            bottleViewList.add(bv)
        }

        // Create bottom row bottles
        for (i in topCount until totalBottles) {
            val bv = createBottleView(i, bottleW, bottleH)
            binding.layoutRowBottom.addView(bv)
            bottleViewList.add(bv)
        }
    }

    private fun createBottleView(index: Int, widthPx: Int, heightPx: Int): SandSortBottleView {
        val bv = SandSortBottleView(requireContext())
        val params = LinearLayout.LayoutParams(widthPx, heightPx).apply {
            marginStart = (4 * resources.displayMetrics.density).toInt()
            marginEnd = (4 * resources.displayMetrics.density).toInt()
        }
        bv.layoutParams = params
        bv.setOnClickListener {
            if (isPouringAnimationRunning) return@setOnClickListener

            val selectedIdx = viewModel.selectedBottleIndex.value ?: -1
            if (selectedIdx != -1 && selectedIdx != index) {
                if (viewModel.canTransfer(selectedIdx, index)) {
                    animatePour(selectedIdx, index) { viewModel.executeTransfer(selectedIdx, index) }
                } else {
                    bv.showInvalidPour()
                }
            } else {
                viewModel.onBottleClicked(index)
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
                    streamPath.quadTo(x + direction * 7f * dp, y + 4f * dp,
                        x + (destX - x) * reach, y + (destY - y) * reach)
                    streamPaint.color = Color.BLACK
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

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val tvTitle = dialog.findViewById<TextView>(R.id.dialog_title)
        val tvMessage = dialog.findViewById<TextView>(R.id.dialog_message)
        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        tvTitle.text = "LEVEL SELESAI!"
        tvTitle.setTextColor(Color.parseColor("#000000"))
        tvMessage.text = "Luar biasa! Semua warna pasir berhasil dipisahkan dengan sempurna!\n\nLangkah: $moves\nStreak harianmu tetap terjaga!"

        btnPrimary.text = "LEVEL BERIKUTNYA"
        btnSecondary.text = "DASHBOARD"
        btnSecondary.visibility = View.VISIBLE

        btnPrimary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            viewModel.nextLevel()
        }

        btnSecondary.setOnClickListener {
            dialog.dismiss()
            activeVictoryDialog = null
            parentFragmentManager.popBackStack()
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
        activeBottleChooserDialog?.dismiss()
        activeBottleChooserDialog = null
        bottleViewList.clear()
        _binding = null
    }

    companion object {
        const val ARG_BOTTLES = "arg_bottles"
        const val ARG_FORCE_NEW = "arg_force_new"

        fun newInstance(bottles: Int = 7, forceNew: Boolean = false): SandSortGameFragment =
            SandSortGameFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_BOTTLES, bottles)
                    putBoolean(ARG_FORCE_NEW, forceNew)
                }
            }
    }
}

