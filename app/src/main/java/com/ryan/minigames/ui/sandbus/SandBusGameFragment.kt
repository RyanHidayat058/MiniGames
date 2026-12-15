package com.ryan.minigames.ui.sandbus

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.sandbus.SandBusBoardView
import com.ryan.minigames.game.sandbus.SandBusEngine
import com.ryan.minigames.game.sandbus.SandBusStages
import kotlinx.coroutines.launch

class SandBusGameFragment : Fragment() {

    private val app get() = requireActivity().application as MiniGamesApplication

    private var currentStage = 1
    private var stageStartMs = 0L
    private var engine: SandBusEngine? = null

    private lateinit var boardView: SandBusBoardView
    private lateinit var tvSubtitle: TextView
    private lateinit var tvProgressLabel: TextView
    private lateinit var tvAssistBadge: TextView
    private lateinit var progressFillView: View
    private lateinit var progressTrackView: FrameLayout

    private val ink = 0xFF231E1A.toInt()
    private val ivory = 0xFFF9F4EA.toInt()
    private val oatSand = 0xFFE3D9C6.toInt()
    private val umber = 0xFF5B5147.toInt()
    private val terracotta = 0xFFC45A3D.toInt()
    private val forest = 0xFF3A6E53.toInt()
    private val ochre = 0xFFC98C32.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raw = arguments?.getInt(ARG_STAGE, 1) ?: 1
        currentStage = if (SandBusStages.isSpecialStage(raw)) raw else raw.coerceIn(1, SandBusStages.TOTAL_STAGES)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(ctx, R.color.bg_main))
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        // Top Bar
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val btnBack = MaterialButton(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            insetTop = 0; insetBottom = 0; setPadding(0, 0, 0, 0)
            elevation = 0f
            backgroundTintList = ColorStateList.valueOf(ivory)
            strokeColor = ColorStateList.valueOf(ink)
            strokeWidth = dp(1.5f)
            cornerRadius = dp(12)
            setIconResource(R.drawable.ic_back)
            iconTint = ColorStateList.valueOf(ink)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconPadding = 0
            iconSize = dp(20)
            setOnClickListener { parentFragmentManager.popBackStack() }
        }
        header.addView(btnBack)

        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) }
        }
        titleCol.addView(TextView(ctx).apply {
            text = "SAND BUS"
            textSize = 16f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(ink)
        })
        tvSubtitle = TextView(ctx).apply {
            text = "Stage $currentStage"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(umber)
        }
        titleCol.addView(tvSubtitle)
        header.addView(titleCol)

        val btnGuide = MaterialButton(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            insetTop = 0; insetBottom = 0; setPadding(0, 0, 0, 0)
            elevation = 0f
            backgroundTintList = ColorStateList.valueOf(ivory)
            strokeColor = ColorStateList.valueOf(ink)
            strokeWidth = dp(1.5f)
            cornerRadius = dp(12)
            setIconResource(R.drawable.ic_guide_book)
            iconTint = ColorStateList.valueOf(ink)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            iconPadding = 0
            iconSize = dp(18)
            setOnClickListener { showGuideDialog() }
        }
        header.addView(btnGuide)
        root.addView(header)

        // Compact Progress Row
        val progressRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        }
        tvProgressLabel = TextView(ctx).apply {
            text = "0%"
            textSize = 11f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(ink)
            layoutParams = LinearLayout.LayoutParams(dp(38), -2)
        }
        progressRow.addView(tvProgressLabel)

        progressTrackView = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(10), 1f)
            background = GradientDrawable().apply {
                setColor(oatSand)
                setStroke(dp(1f), ink)
                cornerRadius = dp(5).toFloat()
            }
        }
        progressFillView = View(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT)
            background = GradientDrawable().apply {
                setColor(forest)
                cornerRadius = dp(4).toFloat()
            }
        }
        progressTrackView.addView(progressFillView)
        progressRow.addView(progressTrackView)

        tvAssistBadge = TextView(ctx).apply {
            text = ""
            textSize = 10f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            setTextColor(terracotta)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) }
            visibility = View.GONE
        }
        progressRow.addView(tvAssistBadge)
        root.addView(progressRow)

        // 3-Zone 60 FPS Board Canvas
        boardView = SandBusBoardView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(6) }
            onStateUpdated = { updateHud() }
            onStageWon = { handleStageWon() }
            onStageLost = { handleStageLost() }
            onMagnetRequested = { triggerMagnet() }
            onRestartRequested = { confirmRestartStage() }
        }
        root.addView(boardView)

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadStage(currentStage)
    }

    override fun onResume() {
        super.onResume()
        boardView.startLoop()
    }

    override fun onPause() {
        super.onPause()
        boardView.stopLoop()
    }

    private fun loadStage(stageNum: Int) {
        currentStage = if (SandBusStages.isSpecialStage(stageNum)) stageNum else stageNum.coerceIn(1, SandBusStages.TOTAL_STAGES)
        val newEngine = SandBusEngine(currentStage)
        engine = newEngine
        stageStartMs = System.currentTimeMillis()
        tvSubtitle.text = if (newEngine.config.isSpecialStage) {
            "Special Stage"
        } else {
            "Stage $currentStage"
        }
        boardView.engine = newEngine
        boardView.startLoop()
        updateHud()
    }

    private fun triggerMagnet() {
        val eng = engine ?: return
        if (eng.isWon || eng.isLost) return
        if (eng.magnetChargesLeft <= 0) {
            Toast.makeText(requireContext(), "Booster Magnet sudah digunakan di stage ini!", Toast.LENGTH_SHORT).show()
            return
        }
        val hasActiveOnRoad = eng.activeRoadBusCount > 0
        if (!hasActiveOnRoad) {
            Toast.makeText(requireContext(), "Kirim minimal 1 bus ke jalanan dulu!", Toast.LENGTH_SHORT).show()
            return
        }
        val pulled = eng.useMagnetBooster()
        if (pulled) {
            app.soundManager.playSandBusSuction()
            Toast.makeText(requireContext(), "Magnet menyedot pasir yang cocok!", Toast.LENGTH_SHORT).show()
        } else {
            app.soundManager.playSandBusBump()
            Toast.makeText(requireContext(), "Tidak ada pasir yang cocok di wadah saat ini.", Toast.LENGTH_SHORT).show()
        }
        updateHud()
    }

    private fun updateHud() {
        val eng = engine ?: return
        val pct = eng.progressPercent
        tvProgressLabel.text = "$pct%"

        val trackW = progressTrackView.width
        if (trackW > 0) {
            val targetW = ((trackW * pct) / 100f).toInt().coerceIn(0, trackW)
            val lp = progressFillView.layoutParams
            if (lp.width != targetW) {
                lp.width = targetW
                progressFillView.layoutParams = lp
            }
        }

        val badges = buildList {
            if (eng.usedExtraSlot) add("+SLOT")
            if (eng.usedBooster) add("MAGNET")
        }
        if (badges.isEmpty()) {
            tvAssistBadge.visibility = View.GONE
        } else {
            tvAssistBadge.visibility = View.VISIBLE
            tvAssistBadge.text = badges.joinToString("·")
        }
    }

    private fun confirmRestartStage() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialog.findViewById<TextView>(R.id.dialog_title).text = "Ulangi Stage?"
        dialog.findViewById<TextView>(R.id.dialog_message).text =
            "Progres pasir & bus di stage ini akan direset dari awal. Yakin ingin mengulang?"

        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        btnPrimary.text = "ULANGI"
        btnPrimary.setOnClickListener {
            dialog.dismiss()
            loadStage(currentStage)
        }

        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)
        btnSecondary.text = "Batal"
        btnSecondary.visibility = View.VISIBLE
        btnSecondary.setOnClickListener { dialog.dismiss() }

        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.88f).toInt(), (400 * resources.displayMetrics.density).toInt())
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun handleStageWon() {
        val eng = engine ?: return
        boardView.stopLoop()
        val elapsedSec = ((System.currentTimeMillis() - stageStartMs) / 1000L).coerceAtLeast(1L)
        val usedExtra = eng.usedExtraSlot
        val usedBooster = eng.usedBooster

        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.saveSandBusCompletedStage(
                stageNumber = currentStage,
                usedExtraSlot = usedExtra,
                usedBooster = usedBooster
            )
            app.preferences.gameResults.record(
                TrackedGame.SAND_BUS,
                RoundOutcome.WON,
                metrics = mapOf(RoundMetric.SECONDS to elapsedSec)
            )
            app.preferences.recordDailyCompletion()
            app.applicationScope.launch {
                app.authAndSocialRepository.syncCurrentStreakToCloud()
            }
        }

        val assistNote = when {
            usedExtra && usedBooster -> "\n(Selesai dengan +Slot & Magnet)"
            usedExtra -> "\n(Selesai dengan +Slot Tambahan)"
            usedBooster -> "\n(Selesai dengan Booster Magnet)"
            else -> "\n(Selesai Murni tanpa bantuan!)"
        }

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        val isSpecial = SandBusStages.isSpecialStage(currentStage)
        dialog.findViewById<TextView>(R.id.dialog_title).text =
            if (isSpecial) "Special Stage Selesai!" else "Stage $currentStage Selesai!"
        dialog.findViewById<TextView>(R.id.dialog_message).text =
            "Semua pasir berhasil disedot bersih dalam ${elapsedSec} detik.$assistNote"

        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)

        if (!isSpecial && currentStage < SandBusStages.TOTAL_STAGES) {
            btnPrimary.text = "Stage ${currentStage + 1}"
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                loadStage(currentStage + 1)
            }
        } else {
            btnPrimary.text = "Ulangi Stage"
            btnPrimary.setOnClickListener {
                dialog.dismiss()
                loadStage(currentStage)
            }
        }

        btnSecondary.text = "Pilih Stage"
        btnSecondary.visibility = View.VISIBLE
        btnSecondary.setOnClickListener {
            dialog.dismiss()
            parentFragmentManager.popBackStack()
        }

        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.9f).toInt(), (420 * resources.displayMetrics.density).toInt())
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun handleStageLost() {
        boardView.stopLoop()
        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.gameResults.record(TrackedGame.SAND_BUS, RoundOutcome.LOST)
        }

        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setCancelable(false)

        dialog.findViewById<TextView>(R.id.dialog_title).text = "Jalanan Penuh & Macet!"
        dialog.findViewById<TextView>(R.id.dialog_message).text =
            "Seluruh slot jalanan penuh dan tidak ada bus yang warnanya cocok dengan lapisan pasir paling dasar. Atur ulang urutan busnya!"

        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        btnPrimary.text = "Ulangi Stage"
        btnPrimary.setOnClickListener {
            dialog.dismiss()
            loadStage(currentStage)
        }

        val btnSecondary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary)
        btnSecondary.text = "Pilih Stage"
        btnSecondary.visibility = View.VISIBLE
        btnSecondary.setOnClickListener {
            dialog.dismiss()
            parentFragmentManager.popBackStack()
        }

        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.9f).toInt(), (420 * resources.displayMetrics.density).toInt())
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showGuideDialog() {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialog.findViewById<TextView>(R.id.dialog_title).text = "Cara Main Sand Bus"
        dialog.findViewById<TextView>(R.id.dialog_message).text =
            "• Ketuk bus 3D (Kecil, Sedang, Besar) di parkiran bawah yang jalurnya tidak terhalang.\n" +
            "• Bus melaju di jalanan lurus dari kiri ke kanan sambil menyedot seluruh pasir warna sama yang masuk ke zona 7 baris terbawah.\n" +
            "• Jika tangki atap bus belum penuh saat habis lewat kanan, bus akan muncul lagi dari kiri.\n" +
            "• Gunakan +1 SLOT (kapasitas 5+1 bus di jalan) atau MAGNET (1×/stage) bila terdesak—ulang tanpa bantuan untuk menghapus tandanya!"

        val btnPrimary = dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary)
        btnPrimary.text = "Lanjut Main"
        btnPrimary.setOnClickListener { dialog.dismiss() }
        dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary).visibility = View.GONE

        dialog.show()
        val width = minOf((resources.displayMetrics.widthPixels * 0.9f).toInt(), (420 * resources.displayMetrics.density).toInt())
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
    private fun dp(v: Float) = (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val ARG_STAGE = "arg_stage"

        fun newInstance(stageNumber: Int): SandBusGameFragment =
            SandBusGameFragment().apply {
                arguments = Bundle().apply { putInt(ARG_STAGE, stageNumber) }
            }
    }
}
