package com.ryan.minigames.ui.profile

import android.app.Dialog
import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.graphics.ColorUtils
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.R
import com.ryan.minigames.databinding.FragmentFullStatsBinding
import com.ryan.minigames.ui.common.ChartSlice
import com.ryan.minigames.ui.common.FullGameStatsReport
import com.ryan.minigames.ui.common.GameStatsSection
import com.ryan.minigames.ui.common.PdfReportGenerator
import com.ryan.minigames.ui.common.StatRow
import com.ryan.minigames.ui.common.loadGameStatsReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class FullStatsFragment : Fragment() {
    private var _binding: FragmentFullStatsBinding? = null
    private val binding get() = _binding!!
    private val app get() = requireActivity().application as MiniGamesApplication
    private var cachedReport: FullGameStatsReport? = null

    private val createPdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && _binding != null) exportPdf(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFullStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnStatsBack.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.btnDownloadPdf.isEnabled = false
        binding.btnDownloadPdf.setOnClickListener {
            val report = cachedReport ?: return@setOnClickListener
            val name = report.username.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32)
            createPdf.launch("Statistik_MiniGames_${name}_${LocalDate.now()}.pdf")
        }
        val application = app
        viewLifecycleOwner.lifecycleScope.launch {
            val report = withContext(Dispatchers.IO) { loadGameStatsReport(application) }
            cachedReport = report
            binding.btnDownloadPdf.isEnabled = true
            val slices = report.activitySlices()
            binding.chartGameActivity.setData(slices)
            buildLegend(slices)
            binding.layoutGameStats.removeAllViews()
            report.sections.forEach { binding.layoutGameStats.addView(buildGameCard(it)) }
        }
    }

    private val inkColor = Color.parseColor("#231E1A")
    private val ivoryColor = Color.parseColor("#F9F4EA")
    private val oatSandColor = Color.parseColor("#E3D9C6")
    private val altRowColor = Color.parseColor("#EFE7D8")

    private fun buildGameCard(section: GameStatsSection) = MaterialCardView(requireContext()).apply {
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
        radius = dp(12).toFloat()
        cardElevation = 0f
        strokeColor = inkColor
        strokeWidth = dp(2)
        setCardBackgroundColor(ivoryColor)

        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        body.addView(label(section.game.title, 15f, true, ivoryColor).apply {
            setBackgroundColor(section.game.color)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        })
        section.rows.forEachIndexed { index, entry -> body.addView(buildRow(entry, index)) }
        for (group in section.groups) {
            body.addView(label(group.name, 13f, true).apply {
                setBackgroundColor(oatSandColor)
                setPadding(dp(14), dp(8), dp(14), dp(8))
            })
            group.rows.forEachIndexed { index, entry -> body.addView(buildRow(entry, index)) }
        }
        addView(body)
    }

    private fun buildRow(entry: StatRow, index: Int) = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(14), dp(6), dp(14), dp(6))
        if (index % 2 != 0) setBackgroundColor(altRowColor)
        addView(label(entry.label, 13f), LinearLayout.LayoutParams(0, -2, 1f))
        addView(label(entry.value, 13f, true).apply {
            setPadding(dp(10), 0, 0, 0)
        })
    }

    private fun buildLegend(slices: List<ChartSlice>) {
        val legend = binding.layoutChartLegend
        legend.removeAllViews()
        if (slices.isEmpty()) {
            legend.addView(label("Belum ada ronde yang tercatat.", 13f))
            return
        }
        for (slice in slices.sortedByDescending { it.value }) {
            legend.addView(LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
                addView(View(context).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(4).toFloat()
                        setColor(slice.color)
                        setStroke(dp(1), inkColor)
                    }
                }, LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(8) })
                addView(label(slice.label, 13f), LinearLayout.LayoutParams(0, -2, 1f))
                addView(label(slice.value.toInt().toString(), 13f, true))
            })
        }
    }

    private fun exportPdf(uri: Uri) {
        val application = app
        binding.btnDownloadPdf.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    PdfReportGenerator.write(application, loadGameStatsReport(application), uri)
                }
                showExportActions(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: Exception) {
                Toast.makeText(requireContext(), "Gagal menyimpan PDF: ${problem.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                _binding?.btnDownloadPdf?.isEnabled = cachedReport != null
            }
        }
    }

    private fun showExportActions(uri: Uri) {
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_game_result)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.findViewById<TextView>(R.id.dialog_title).text = "PDF tersimpan"
        dialog.findViewById<TextView>(R.id.dialog_message).text = "Laporan statistik per game siap dibuka atau dibagikan."
        dialog.findViewById<MaterialButton>(R.id.dialog_btn_primary).apply {
            text = "Buka PDF"
            setOnClickListener {
                dialog.dismiss()
                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                try { startActivity(intent) } catch (_: android.content.ActivityNotFoundException) { sharePdf(uri) }
            }
        }
        dialog.findViewById<MaterialButton>(R.id.dialog_btn_secondary).apply {
            visibility = View.VISIBLE
            text = "Bagikan"
            setOnClickListener {
                dialog.dismiss()
                sharePdf(uri)
            }
        }
        dialog.show()
        dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels - dp(32), dp(420)), -2)
    }

    private fun sharePdf(uri: Uri) {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Statistik Mini Games", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(share, "Bagikan statistik"))
    }

    private fun label(value: String, size: Float, bold: Boolean = false, color: Int = inkColor) = TextView(requireContext()).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onDestroyView() {
        cachedReport = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        fun newInstance(): FullStatsFragment = FullStatsFragment()
    }
}
