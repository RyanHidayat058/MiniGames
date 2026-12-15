package com.ryan.minigames.ui.sandbus

import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentBeadSortStageSelectBinding
import com.ryan.minigames.game.sandbus.SandBusStages
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class SandBusStageSelectFragment : Fragment() {

    private var _binding: FragmentBeadSortStageSelectBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: SandBusStageAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBeadSortStageSelectBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        observeProgress()
    }

    private fun setupUI() {
        binding.tvStageSelectTitle.text = "SAND BUS"

        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        binding.btnGuide.setOnClickListener {
            showSandBusGuideDialog()
        }

        adapter = SandBusStageAdapter { selectedStage ->
            parentFragmentManager.beginTransaction()
                .setCustomAnimations(
                    android.R.anim.fade_in,
                    android.R.anim.fade_out,
                    android.R.anim.fade_in,
                    android.R.anim.fade_out
                )
                .replace(R.id.nav_host_fragment, SandBusGameFragment.newInstance(selectedStage))
                .addToBackStack("sand_bus_game")
                .commit()
        }

        val spanCount = if (resources.configuration.smallestScreenWidthDp >= 600) 6 else 4
        val gridLm = GridLayoutManager(requireContext(), spanCount).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int {
                    // Only the divider row spans full width; all 100 regular + Special cards use 1-column square cards!
                    return if (position == SandBusStages.TOTAL_STAGES) spanCount else 1
                }
            }
        }
        binding.rvStages.layoutManager = gridLm
        binding.rvStages.adapter = adapter
    }

    private fun observeProgress() {
        val prefs = (requireActivity().application as MiniGamesApplication).preferences
        viewLifecycleOwner.lifecycleScope.launch {
            combine(
                prefs.sandBusHighestUnlocked,
                prefs.sandBusCompletedStages,
                prefs.sandBusExtraSlotStages,
                prefs.sandBusBoosterStages
            ) { highest, completed, extraSlots, boosters ->
                StageUiState(highest, completed, extraSlots, boosters)
            }.collect { state ->
                adapter.updateState(state)
                val regularCompleted = state.completed.count { it in 1..SandBusStages.TOTAL_STAGES }
                val assistInfo = if (state.extraSlots.isNotEmpty() || state.boosters.isNotEmpty()) {
                    " • Slot+: ${state.extraSlots.size} • Booster: ${state.boosters.size}"
                } else {
                    " • Terbuka: ${state.highest}"
                }
                binding.tvStageSummary.text =
                    "Selesai: $regularCompleted / ${SandBusStages.TOTAL_STAGES} Stage$assistInfo"
            }
        }
    }

    private fun showSandBusGuideDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialog.findViewById<TextView>(R.id.dialog_title).text = "Cara Main Sand Bus"
        dialog.findViewById<TextView>(R.id.dialog_message).text =
            "1. Ketuk bus 3D (Kecil, Sedang, Besar) di parkiran padat bawah yang jalurnya tidak terhalang.\n" +
            "2. Bus masuk ke jalanan lurus (kiri ke kanan, maks 5 bus) dan menyedot pasir warna sama dari dasar wadah.\n" +
            "3. Jika belum penuh setelah seluruh bodi lewat tepi kanan, bus muncul lagi dari kiri. Saat parkiran kosong, jalanan otomatis dipercepat 3.5×!\n" +
            "4. Tersedia +1 SLOT (5+1 di stage reguler, 6+1 di Special Stage) dan booster MAGNET (1×/stage).\n" +
            "5. Tanda +SLOT / MAGNET tampil di stage jika menang memakai bantuan—ulang stage tanpa bantuan untuk membersihkannya!"

        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        btnPrimary.text = "Mengerti"
        btnPrimary.setOnClickListener { dialog.dismiss() }
        dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary).visibility = View.GONE

        dialog.show()
        val width = minOf(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            (420 * resources.displayMetrics.density).toInt()
        )
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class StageUiState(
        val highest: Int,
        val completed: Set<Int>,
        val extraSlots: Set<Int>,
        val boosters: Set<Int>
    )

    private class SandBusStageAdapter(
        private val onStageClicked: (Int) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        companion object {
            private const val TYPE_REGULAR = 0
            private const val TYPE_DIVIDER = 1
            private const val TYPE_SPECIAL = 2
        }

        private var state = StageUiState(1, emptySet(), emptySet(), emptySet())

        fun updateState(newState: StageUiState) {
            state = newState
            notifyDataSetChanged()
        }

        // 100 Regular Stages + 1 Full-Width Divider + Special Stage Cards (My Girl & Maomao)
        override fun getItemCount(): Int = SandBusStages.TOTAL_STAGES + 1 + SandBusStages.SPECIAL_STAGE_IDS.size

        override fun getItemViewType(position: Int): Int = when {
            position < SandBusStages.TOTAL_STAGES -> TYPE_REGULAR
            position == SandBusStages.TOTAL_STAGES -> TYPE_DIVIDER
            else -> TYPE_SPECIAL
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val ctx = parent.context
            val d = ctx.resources.displayMetrics.density
            fun dp(v: Int) = (v * d + 0.5f).toInt()

            return when (viewType) {
                TYPE_DIVIDER -> {
                    val wrap = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = RecyclerView.LayoutParams(-1, -2).apply {
                            setMargins(dp(4), dp(18), dp(4), dp(10))
                        }
                    }
                    val leftLine = View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(2), 1f)
                        setBackgroundColor(0xFF231E1A.toInt())
                    }
                    val label = TextView(ctx).apply {
                        text = "★ SPECIAL STAGE ★"
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
                        setTextColor(0xFFC45A3D.toInt())
                        setPadding(dp(10), 0, dp(10), 0)
                    }
                    val rightLine = View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(2), 1f)
                        setBackgroundColor(0xFF231E1A.toInt())
                    }
                    wrap.addView(leftLine)
                    wrap.addView(label)
                    wrap.addView(rightLine)
                    DividerViewHolder(wrap)
                }

                TYPE_SPECIAL -> {
                    val view = LayoutInflater.from(ctx)
                        .inflate(R.layout.item_bead_sort_stage, parent, false)
                    SpecialViewHolder(view)
                }

                else -> {
                    val view = LayoutInflater.from(ctx)
                        .inflate(R.layout.item_bead_sort_stage, parent, false)
                    StageViewHolder(view)
                }
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (holder) {
                is StageViewHolder -> holder.bind(position + 1, state, onStageClicked)
                is SpecialViewHolder -> {
                    val specialIdx = (position - SandBusStages.TOTAL_STAGES - 1).coerceIn(0, SandBusStages.SPECIAL_STAGE_IDS.lastIndex)
                    val specialId = SandBusStages.SPECIAL_STAGE_IDS[specialIdx]
                    holder.bind(specialIdx + 1, specialId, state, onStageClicked)
                }
            }
        }

        class DividerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)

        class SpecialViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val container: View = itemView.findViewById(R.id.card_stage_container)
            private val ivIcon: ImageView = itemView.findViewById(R.id.iv_stage_boss)
            private val tvNumber: TextView = itemView.findViewById(R.id.tv_stage_number)
            private val tvStatus: TextView = itemView.findViewById(R.id.tv_stage_status)

            fun bind(displayNum: Int, specialId: Int, state: StageUiState, onStageClicked: (Int) -> Unit) {
                val isCompleted = specialId in state.completed
                val usedExtra = specialId in state.extraSlots
                val usedBooster = specialId in state.boosters

                ivIcon.setImageResource(R.drawable.ic_stage_special)
                ivIcon.visibility = View.VISIBLE
                ivIcon.alpha = 1f
                tvNumber.text = displayNum.toString()
                tvNumber.alpha = 1f
                tvStatus.alpha = 1f

                if (isCompleted) {
                    container.setBackgroundResource(R.drawable.bg_bead_stage_card)
                    tvStatus.text = when {
                        usedExtra && usedBooster -> "✓ +S·M"
                        usedExtra -> "✓ +SLOT"
                        usedBooster -> "✓ MAGNET"
                        else -> "SELESAI ✓"
                    }
                } else {
                    container.setBackgroundResource(R.drawable.bg_bead_stage_card_active)
                    tvStatus.text = "MAIN"
                }

                // Always unlocked immediately!
                itemView.setOnClickListener { onStageClicked(specialId) }
            }
        }

        class StageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val container: View = itemView.findViewById(R.id.card_stage_container)
            private val ivBoss: ImageView = itemView.findViewById(R.id.iv_stage_boss)
            private val tvNumber: TextView = itemView.findViewById(R.id.tv_stage_number)
            private val tvStatus: TextView = itemView.findViewById(R.id.tv_stage_status)

            fun bind(
                stageNum: Int,
                state: StageUiState,
                onStageClicked: (Int) -> Unit
            ) {
                val isBoss = SandBusStages.isBossStage(stageNum)
                ivBoss.visibility = if (isBoss) View.VISIBLE else View.GONE
                tvNumber.text = stageNum.toString()

                val isCompleted = stageNum in state.completed
                val usedExtra = stageNum in state.extraSlots
                val usedBooster = stageNum in state.boosters
                val isUnlocked = stageNum <= state.highest || isCompleted

                when {
                    isCompleted -> {
                        container.setBackgroundResource(R.drawable.bg_bead_stage_card)
                        tvStatus.text = when {
                            usedExtra && usedBooster -> "✓ +S·M"
                            usedExtra -> "✓ +SLOT"
                            usedBooster -> "✓ MAGNET"
                            else -> "SELESAI ✓"
                        }
                        tvNumber.alpha = 1f
                        ivBoss.alpha = 1f
                        tvStatus.alpha = 1f
                    }
                    isUnlocked -> {
                        container.setBackgroundResource(R.drawable.bg_bead_stage_card_active)
                        tvStatus.text = "MAIN"
                        tvNumber.alpha = 1f
                        ivBoss.alpha = 1f
                        tvStatus.alpha = 1f
                    }
                    else -> {
                        container.setBackgroundResource(R.drawable.bg_bead_stage_card_locked)
                        tvStatus.text = "\uD83D\uDD12 KUNCI"
                        tvNumber.alpha = 0.5f
                        ivBoss.alpha = 0.55f
                        tvStatus.alpha = 0.6f
                    }
                }

                itemView.setOnClickListener {
                    if (isUnlocked) {
                        onStageClicked(stageNum)
                    } else {
                        Toast.makeText(
                            itemView.context,
                            "Stage $stageNum masih terkunci! Selesaikan stage sebelumnya.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    companion object {
        fun newInstance(): SandBusStageSelectFragment = SandBusStageSelectFragment()
    }
}
