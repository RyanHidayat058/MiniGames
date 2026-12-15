package com.ryan.minigames.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils

object PdfReportGenerator {
    fun write(context: Context, report: FullGameStatsReport, uri: Uri) {
        val document = PdfDocument()
        try {
            ReportPages(document, report).draw()
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) {
                "Lokasi PDF tidak bisa dibuka."
            }.use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private class ReportPages(private val document: PdfDocument, private val report: FullGameStatsReport) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(27, 36, 48)
            style = Paint.Style.STROKE
            strokeWidth = 1.15f
        }
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val ink = Color.rgb(25, 35, 48)
        private val muted = Color.rgb(64, 79, 94)
        private lateinit var page: PdfDocument.Page
        private var pageNumber = 0
        private var y = 0f
        private val canvas: Canvas get() = page.canvas

        fun draw() {
            startPage()
            for (section in report.sections) {
                ensureRoom(66f)
                drawSectionHeader(section.game.title, section.game.color)
                for ((index, row) in section.rows.withIndex()) {
                    drawStat(section, row, index)
                }
                for (group in section.groups) {
                    if (y + 45f > 778f) {
                        startPage()
                        drawSectionHeader(section.game.title, section.game.color)
                    }
                    fill.color = ColorUtils.blendARGB(section.game.color, 0xFFF9F4EA.toInt(), 0.57f)
                    canvas.drawRect(38f, y, 557f, y + 21f, fill)
                    writeText(group.name, 49f, y + 14f, 9.5f, true, ink, 496f)
                    y += 21f
                    for ((index, row) in group.rows.withIndex()) {
                        drawStat(section, row, index, group.name)
                    }
                }
                y += 14f
            }
            finishPage()
        }

        private fun startPage() {
            if (pageNumber > 0) finishPage()
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            canvas.drawColor(Color.rgb(250, 252, 251))
            fill.color = Color.rgb(185, 228, 232)
            val header = RectF(38f, 36f, 557f, if (pageNumber == 1) 132f else 94f)
            canvas.drawRoundRect(header, 10f, 10f, fill)
            canvas.drawRoundRect(header, 10f, 10f, stroke)
            writeText("Statistik Mini Games", 52f, 65f, 22f, true, ink, 490f)
            if (pageNumber == 1) {
                writeText("${report.displayName}  /  @${report.username}", 52f, 88f, 11f, true, ink, 488f)
                val streakStatus = if (report.isStreakActiveToday) "aktif hari ini" else "belum aktif hari ini"
                writeText("Streak ${report.streakDays} hari / $streakStatus", 52f, 108f, 10f, false, muted, 286f)
                writeText(report.printDate, 367f, 108f, 10f, false, muted, 175f)
                y = 151f
            } else {
                writeText("@${report.username}  /  ${report.printDate}", 52f, 82f, 9f, false, muted, 490f)
                y = 112f
            }
        }

        private fun finishPage() {
            canvas.drawLine(38f, 799f, 557f, 799f, stroke)
            writeText("Mini Games  /  Ronde tercatat per game", 38f, 817f, 9f, false, muted, 430f)
            writeText(pageNumber.toString(), 527f, 817f, 9f, true, ink, 30f)
            document.finishPage(page)
        }

        private fun ensureRoom(height: Float) {
            if (y + height > 778f) startPage()
        }

        private fun drawSectionHeader(title: String, color: Int) {
            val banner = RectF(38f, y, 557f, y + 28f)
            fill.color = color
            canvas.drawRoundRect(banner, 5f, 5f, fill)
            canvas.drawRoundRect(banner, 5f, 5f, stroke)
            writeText(title, 49f, y + 19f, 12.5f, true, ink, 496f)
            y += 29f
        }

        private fun drawStat(section: GameStatsSection, row: StatRow, index: Int, group: String? = null) {
            if (y + 20f > 778f) {
                startPage()
                val title = if (group == null) section.game.title else "${section.game.title} / $group"
                drawSectionHeader(title, section.game.color)
            }
            fill.color = if (index % 2 == 0) 0xFFF9F4EA.toInt() else Color.rgb(240, 245, 245)
            canvas.drawRect(38f, y, 557f, y + 20f, fill)
            writeText(row.label, 49f, y + 14f, 9.5f, false, muted, 320f)
            writeText(row.value, 393f, y + 14f, 9.5f, true, ink, 151f)
            y += 20f
        }

        private fun writeText(value: String, x: Float, baseline: Float, size: Float, bold: Boolean, color: Int, width: Float) {
            text.textSize = size
            text.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            text.color = color
            val fitted = TextUtils.ellipsize(value, text, width, TextUtils.TruncateAt.END)
            canvas.drawText(fitted.toString(), x, baseline, text)
        }
    }
}
