package com.akhm.study.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.akhm.study.domain.StudyArchive
import com.akhm.study.domain.StudyStatsEngine
import com.akhm.study.domain.StudyTime
import java.io.OutputStream

/**
 * Pure native Android A4 PDF report generator using android.graphics.pdf.PdfDocument.
 * Pure native Canvas rendering with zero third-party PDF dependencies.
 */
object PdfReportExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 40f
    private const val MARGIN_TOP = 44f
    private const val CONTENT_WIDTH = 515f
    private const val CONTENT_BOTTOM = 796f
    private const val CELL_PAD_H = 5f
    private const val CELL_PAD_V = 4f

    fun exportToStream(
        archive: StudyArchive,
        outputStream: OutputStream,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val stats = StudyStatsEngine.compute(archive, nowMs)
        StudyStatsEngine.assertConsistent(stats)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 34, 60)
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 34, 60)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(72, 88, 110)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 34, 60)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 34, 48)
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(234, 241, 248)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.rgb(204, 211, 221)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }

        val doc = PdfDocument()
        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = MARGIN_TOP

        fun startPage() {
            page?.let {
                canvas?.drawText(
                    "AKHM · Offline Study Archive  |  Page $pageNum",
                    MARGIN_X,
                    PAGE_HEIGHT - 20f,
                    footerPaint
                )
                doc.finishPage(it)
            }
            pageNum++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            page = doc.startPage(info)
            canvas = page!!.canvas
            y = MARGIN_TOP
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > CONTENT_BOTTOM) {
                startPage()
            }
        }

        fun drawWrappedLine(text: String, paint: TextPaint, spacingAfter: Float) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, CONTENT_WIDTH.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
            ensureSpace(layout.height + spacingAfter)
            val c = canvas!!
            c.save()
            c.translate(MARGIN_X, y)
            layout.draw(c)
            c.restore()
            y += layout.height + spacingAfter
        }

        fun drawRow(cells: List<String>, colWidths: FloatArray, isHeader: Boolean) {
            val paint = if (isHeader) headerTextPaint else cellTextPaint
            val layouts = cells.mapIndexed { idx, text ->
                val innerW = (colWidths[idx] - 2 * CELL_PAD_H).toInt().coerceAtLeast(10)
                StaticLayout.Builder.obtain(text, 0, text.length, paint, innerW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .build()
            }
            val rowH = (layouts.maxOfOrNull { it.height } ?: 10) + 2 * CELL_PAD_V
            val c = canvas!!
            var x = MARGIN_X
            for (i in colWidths.indices) {
                val w = colWidths[i]
                if (isHeader) {
                    c.drawRect(x, y, x + w, y + rowH, headerBgPaint)
                }
                c.drawRect(x, y, x + w, y + rowH, borderPaint)
                c.save()
                c.translate(x + CELL_PAD_H, y + CELL_PAD_V)
                layouts[i].draw(c)
                c.restore()
                x += w
            }
            y += rowH
        }

        fun drawTable(title: String, headers: List<String>, rows: List<List<String>>, colWidths: FloatArray) {
            // Keep section heading + header row + at least 1 row together
            ensureSpace(58f)
            y += 10f
            drawWrappedLine(title, sectionPaint, 6f)
            drawRow(headers, colWidths, isHeader = true)
            if (rows.isEmpty()) {
                val emptyRow = List(headers.size) { if (it == 0) "No records" else "" }
                drawRow(emptyRow, colWidths, isHeader = false)
                return
            }
            for (row in rows) {
                val estH = row.mapIndexed { idx, text ->
                    val innerW = (colWidths[idx] - 2 * CELL_PAD_H).toInt().coerceAtLeast(10)
                    StaticLayout.Builder.obtain(text, 0, text.length, cellTextPaint, innerW)
                        .setIncludePad(false)
                        .build()
                        .height
                }.maxOrNull()?.plus(2 * CELL_PAD_V) ?: 18f

                if (y + estH > CONTENT_BOTTOM) {
                    startPage()
                    drawRow(headers, colWidths, isHeader = true)
                }
                drawRow(row, colWidths, isHeader = false)
            }
        }

        try {
            startPage()
            val title = archive.profile?.timerName ?: "AKHM Study Report"
            drawWrappedLine(title, titlePaint, 4f)
            drawWrappedLine("Study record of ${archive.profile?.name ?: "Student"}", metaPaint, 3f)
            drawWrappedLine(
                "Generated ${StudyTime.formatIndiaDate(nowMs)} · ${StudyTime.formatIndiaTime(nowMs)} IST",
                metaPaint,
                3f
            )
            drawWrappedLine(
                "Calculated from ${stats.blocks.size} non-deleted saved study blocks. Active unfinished sessions are excluded.",
                metaPaint,
                3f
            )
            drawWrappedLine(
                "Validation: block, daily, monthly and subject totals reconcile to ${StudyTime.formatDuration(stats.totalMs)}.",
                metaPaint,
                10f
            )

            val twoCol = floatArrayOf(285f, 230f)
            val summaryRows = listOf(
                listOf("Total study time", StudyTime.formatDuration(stats.totalMs)),
                listOf("Study blocks", stats.blocks.size.toString()),
                listOf("Days studied", stats.studiedDaysCount.toString()),
                listOf("Average per studied day", StudyTime.formatDuration(stats.averagePerStudiedDayMs)),
                listOf("Longest block", StudyTime.formatDuration(stats.longestBlockMs)),
                listOf("Current streak", "${stats.currentStreakDays} days"),
                listOf("Longest streak", "${stats.longestStreakDays} days")
            )
            drawTable("Summary", listOf("Measure", "Value"), summaryRows, twoCol)

            val monthRows = stats.months.entries
                .sortedBy { it.key }
                .map { (ym, ms) -> listOf(StudyTime.formatMonthYear(ym), StudyTime.formatDuration(ms)) }
            drawTable("Monthly totals", listOf("Month", "Study time"), monthRows, twoCol)

            val subjectRows = stats.subjects.entries
                .sortedByDescending { it.value }
                .map { (sub, ms) -> listOf(sub, StudyTime.formatDuration(ms)) }
            drawTable("Subject totals", listOf("Subject", "Study time"), subjectRows, twoCol)

            val dayRows = stats.days.entries
                .sortedBy { it.key }
                .map { (day, ms) -> listOf(day.toString(), StudyTime.formatDuration(ms)) }
            drawTable("Daily totals · India time", listOf("Date", "Study time"), dayRows, twoCol)

            val blockCols = floatArrayOf(78f, 58f, 78f, 58f, 64f, 141f, 38f)
            val blockRows = stats.blocks.map { b ->
                listOf(
                    StudyTime.formatIndiaDate(b.startMs),
                    StudyTime.formatIndiaTime(b.startMs),
                    StudyTime.formatIndiaDate(b.endMs),
                    StudyTime.formatIndiaTime(b.endMs),
                    StudyTime.formatDuration(b.totalDurationMs),
                    b.subject.ifBlank { "No subject" },
                    b.pauseCount.toString()
                )
            }
            drawTable(
                "Every saved study block",
                listOf("Start date", "Start", "End date", "End", "Duration", "Subject", "Pauses"),
                blockRows,
                blockCols
            )

            page?.let {
                canvas?.drawText(
                    "AKHM · Offline Study Archive  |  Page $pageNum",
                    MARGIN_X,
                    PAGE_HEIGHT - 20f,
                    footerPaint
                )
                doc.finishPage(it)
            }
            doc.writeTo(outputStream)
            outputStream.flush()
        } finally {
            doc.close()
        }
    }
}
