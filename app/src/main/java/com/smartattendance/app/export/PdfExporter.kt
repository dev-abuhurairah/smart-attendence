package com.smartattendance.app.export

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.smartattendance.app.core.AttendanceMath
import com.smartattendance.app.domain.model.AttendanceStatus
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    private const val PORTRAIT_W = 595
    private const val PORTRAIT_H = 842
    private const val LANDSCAPE_W = 842
    private const val LANDSCAPE_H = 595
    private const val MARGIN = 24f

    const val SINGLE_LECTURE_ROWS_PER_PAGE = 30
    const val REGISTER_ROWS_PER_PAGE = 20
    const val REGISTER_COLS_PER_PAGE = 12
    const val REPORT_ROWS_PER_PAGE = 28

    private val COLOR_NAVY = Color.parseColor("#073572")
    private val COLOR_BLUE = Color.parseColor("#0B4EA2")
    private val COLOR_BANNER_BG = Color.parseColor("#F1F6FD")
    private val COLOR_BORDER = Color.parseColor("#D4E1F4")
    private val COLOR_ZEBRA = Color.parseColor("#F8FBFF")
    private val COLOR_TEXT_DARK = Color.parseColor("#0E1B2E")
    private val COLOR_TEXT_MUTED = Color.parseColor("#4F627D")

    private val COLOR_PRESENT_FG = Color.parseColor("#157337")
    private val COLOR_PRESENT_BG = Color.parseColor("#E6F6EC")
    private val COLOR_ABSENT_FG = Color.parseColor("#C62828")
    private val COLOR_ABSENT_BG = Color.parseColor("#FCE8E6")
    private val COLOR_LEAVE_FG = Color.parseColor("#D65A00")
    private val COLOR_LEAVE_BG = Color.parseColor("#FFF3E0")

    fun exportSingleLecture(data: SingleLectureExportData, targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        val chunks = if (data.rows.isEmpty()) listOf(emptyList()) else data.rows.chunked(SINGLE_LECTURE_ROWS_PER_PAGE)
        val totalPages = chunks.size

        val doc = PdfDocument()
        try {
            chunks.forEachIndexed { pageIndex, pageRows ->
                val pageInfo = PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                drawSingleLecturePage(
                    canvas = page.canvas,
                    width = PORTRAIT_W.toFloat(),
                    height = PORTRAIT_H.toFloat(),
                    data = data,
                    rows = pageRows,
                    startIndex = pageIndex * SINGLE_LECTURE_ROWS_PER_PAGE,
                    pageNumber = pageIndex + 1,
                    totalPages = totalPages
                )
                doc.finishPage(page)
            }
            FileOutputStream(targetFile).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        check(targetFile.exists() && targetFile.length() > 0L) { "Generated PDF is empty." }
        return targetFile
    }

    fun exportFullRegister(data: FullRegisterExportData, targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        val rowChunks = if (data.rows.isEmpty()) listOf(emptyList()) else data.rows.chunked(REGISTER_ROWS_PER_PAGE)
        val colSlices = buildColumnSlices(data.columns.size, REGISTER_COLS_PER_PAGE)
        val totalPages = rowChunks.size * colSlices.size

        val doc = PdfDocument()
        try {
            var pageCounter = 0
            rowChunks.forEachIndexed { rowPageIdx, pageRows ->
                colSlices.forEachIndexed { sliceIdx, colRange ->
                    pageCounter++
                    val includeSummary = sliceIdx == colSlices.lastIndex
                    val pageInfo = PdfDocument.PageInfo.Builder(LANDSCAPE_W, LANDSCAPE_H, pageCounter).create()
                    val page = doc.startPage(pageInfo)
                    drawRegisterPage(
                        canvas = page.canvas,
                        width = LANDSCAPE_W.toFloat(),
                        height = LANDSCAPE_H.toFloat(),
                        data = data,
                        rows = pageRows,
                        startIndex = rowPageIdx * REGISTER_ROWS_PER_PAGE,
                        colRange = colRange,
                        includeSummaryCols = includeSummary,
                        pageNumber = pageCounter,
                        totalPages = totalPages
                    )
                    doc.finishPage(page)
                }
            }
            FileOutputStream(targetFile).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        check(targetFile.exists() && targetFile.length() > 0L) { "Generated PDF is empty." }
        return targetFile
    }

    fun exportReport(data: ReportExportData, targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        val chunks = if (data.rows.isEmpty()) listOf(emptyList()) else data.rows.chunked(REPORT_ROWS_PER_PAGE)
        val totalPages = chunks.size

        val doc = PdfDocument()
        try {
            chunks.forEachIndexed { idx, pageRows ->
                val pageInfo = PdfDocument.PageInfo.Builder(PORTRAIT_W, PORTRAIT_H, idx + 1).create()
                val page = doc.startPage(pageInfo)
                drawReportPage(
                    canvas = page.canvas,
                    width = PORTRAIT_W.toFloat(),
                    height = PORTRAIT_H.toFloat(),
                    data = data,
                    rows = pageRows,
                    startIndex = idx * REPORT_ROWS_PER_PAGE,
                    pageNumber = idx + 1,
                    totalPages = totalPages
                )
                doc.finishPage(page)
            }
            FileOutputStream(targetFile).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        check(targetFile.exists() && targetFile.length() > 0L) { "Generated report PDF is empty." }
        return targetFile
    }

    internal fun buildColumnSlices(totalCols: Int, colsPerPage: Int): List<IntRange> {
        if (totalCols <= 0) return listOf(IntRange.EMPTY)
        val slices = mutableListOf<IntRange>()
        var start = 0
        while (start < totalCols) {
            val end = minOf(start + colsPerPage - 1, totalCols - 1)
            slices.add(start..end)
            start += colsPerPage
        }
        return slices
    }

    internal fun drawSingleLecturePage(
        canvas: Canvas,
        width: Float,
        height: Float,
        data: SingleLectureExportData,
        rows: List<SingleLectureRow>,
        startIndex: Int = 0,
        pageNumber: Int,
        totalPages: Int
    ) {
        canvas.drawColor(Color.WHITE)
        val pct = AttendanceMath.formatPercentage(
            data.presentCount,
            data.absentCount,
            data.leaveCount,
            data.metadata.leaveRule
        )
        val totalCount = data.presentCount + data.absentCount + data.leaveCount
        var y = drawHeaderBanner(
            canvas = canvas,
            width = width,
            meta = data.metadata,
            badgeText = "LECTURE #${data.lectureNumber}",
            kpiChips = listOf(
                KpiChip("Total", totalCount.toString(), COLOR_NAVY, COLOR_BANNER_BG),
                KpiChip("Present", data.presentCount.toString(), COLOR_PRESENT_FG, COLOR_PRESENT_BG),
                KpiChip("Absent", data.absentCount.toString(), COLOR_ABSENT_FG, COLOR_ABSENT_BG),
                KpiChip("Leave", data.leaveCount.toString(), COLOR_LEAVE_FG, COLOR_LEAVE_BG),
                KpiChip("Rate", pct, COLOR_BLUE, COLOR_BANNER_BG)
            )
        )

        val tableW = width - MARGIN * 2
        val colSrW = 30f
        val colRollW = 96f
        val colStatusW = 92f
        val colNameW = tableW - colSrW - colRollW - colStatusW
        val rowH = 19.5f

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE }
        val headerText = makeTextPaint(Color.WHITE, 9.5f, bold = true)
        val cellText = makeTextPaint(COLOR_TEXT_DARK, 9.5f, bold = false)
        val rollText = makeTextPaint(COLOR_NAVY, 9.5f, bold = true)
        val mutedText = makeTextPaint(COLOR_TEXT_MUTED, 8.8f, bold = false)
        val borderPaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }

        // Rounded top header
        val headerPath = Path().apply {
            addRoundRect(
                RectF(MARGIN, y, MARGIN + tableW, y + rowH),
                floatArrayOf(6f, 6f, 6f, 6f, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        canvas.drawPath(headerPath, headerBg)
        canvas.drawText("#", MARGIN + 8f, y + 13.5f, headerText)
        canvas.drawText("Roll No", MARGIN + colSrW + 6f, y + 13.5f, headerText)
        canvas.drawText("Student Name", MARGIN + colSrW + colRollW + 6f, y + 13.5f, headerText)
        canvas.drawText("Status", MARGIN + colSrW + colRollW + colNameW + 24f, y + 13.5f, headerText)
        y += rowH

        val altPaint = Paint().apply { color = COLOR_ZEBRA }
        rows.forEachIndexed { idx, row ->
            if (idx % 2 == 1) {
                canvas.drawRect(MARGIN, y, MARGIN + tableW, y + rowH, altPaint)
            }
            canvas.drawRect(MARGIN, y, MARGIN + tableW, y + rowH, borderPaint)
            canvas.drawText((startIndex + idx + 1).toString(), MARGIN + 8f, y + 13.5f, mutedText)
            canvas.drawText(ellipsize(row.rollNumber, rollText, colRollW - 10f), MARGIN + colSrW + 6f, y + 13.5f, rollText)
            canvas.drawText(ellipsize(row.studentName, cellText, colNameW - 12f), MARGIN + colSrW + colRollW + 6f, y + 13.5f, cellText)

            val pillLeft = MARGIN + colSrW + colRollW + colNameW + 10f
            drawStatusPill(
                canvas = canvas,
                rect = RectF(pillLeft, y + 2.5f, pillLeft + colStatusW - 20f, y + rowH - 2.5f),
                label = "${row.status.code} • ${row.status.label}",
                status = row.status,
                textSize = 8.2f
            )
            y += rowH
        }

        drawPageFooter(canvas, width, height, data.metadata.generatedAtLabel, pageNumber, totalPages)
    }

    internal fun drawRegisterPage(
        canvas: Canvas,
        width: Float,
        height: Float,
        data: FullRegisterExportData,
        rows: List<RegisterStudentRow>,
        startIndex: Int = 0,
        colRange: IntRange,
        includeSummaryCols: Boolean,
        pageNumber: Int,
        totalPages: Int
    ) {
        canvas.drawColor(Color.WHITE)
        val totalP = data.rows.sumOf { it.presentCount }
        val totalA = data.rows.sumOf { it.absentCount }
        val totalL = data.rows.sumOf { it.leaveCount }
        val overallPct = AttendanceMath.formatPercentage(totalP, totalA, totalL, data.metadata.leaveRule)

        var y = drawHeaderBanner(
            canvas = canvas,
            width = width,
            meta = data.metadata,
            badgeText = "FULL REGISTER",
            kpiChips = listOf(
                KpiChip("Students", data.rows.size.toString(), COLOR_NAVY, COLOR_BANNER_BG),
                KpiChip("Lectures", data.columns.size.toString(), COLOR_BLUE, COLOR_BANNER_BG),
                KpiChip("Present", totalP.toString(), COLOR_PRESENT_FG, COLOR_PRESENT_BG),
                KpiChip("Absent", totalA.toString(), COLOR_ABSENT_FG, COLOR_ABSENT_BG),
                KpiChip("Overall", overallPct, COLOR_BLUE, COLOR_BANNER_BG)
            )
        )

        val colSrW = 24f
        val colRollW = 68f
        val colNameW = 132f
        val dateCols = if (colRange.isEmpty()) emptyList() else colRange.toList()
        val summaryCount = if (includeSummaryCols) 4 else 0
        val remainingW = (width - MARGIN * 2 - colSrW - colRollW - colNameW).coerceAtLeast(100f)
        val dynamicColCount = (dateCols.size + summaryCount).coerceAtLeast(1)
        val colW = (remainingW / dynamicColCount).coerceAtMost(48f)
        val rowH = 19.5f

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE }
        val summaryHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY }
        val headerText = makeTextPaint(Color.WHITE, 8.5f, bold = true)
        val cellText = makeTextPaint(COLOR_TEXT_DARK, 8.6f, bold = false)
        val rollText = makeTextPaint(COLOR_NAVY, 8.6f, bold = true)
        val mutedText = makeTextPaint(COLOR_TEXT_MUTED, 8f, bold = false)
        val borderPaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.7f
            style = Paint.Style.STROKE
        }

        val totalUsedW = colSrW + colRollW + colNameW + colW * (dateCols.size + summaryCount)
        canvas.drawRect(MARGIN, y, MARGIN + totalUsedW, y + rowH, headerBg)
        canvas.drawText("#", MARGIN + 6f, y + 13f, headerText)
        canvas.drawText("Roll No", MARGIN + colSrW + 4f, y + 13f, headerText)
        canvas.drawText("Student Name", MARGIN + colSrW + colRollW + 4f, y + 13f, headerText)

        var x = MARGIN + colSrW + colRollW + colNameW
        dateCols.forEach { idx ->
            val lbl = ellipsize(data.columns[idx].shortLabel, headerText, colW - 4f)
            canvas.drawText(lbl, x + 3f, y + 13f, headerText)
            x += colW
        }
        if (includeSummaryCols) {
            canvas.drawRect(x, y, x + colW * 4, y + rowH, summaryHeaderBg)
            listOf("P", "A", "L", "%").forEach { lbl ->
                canvas.drawText(lbl, x + colW / 2f - 5f, y + 13f, headerText)
                x += colW
            }
        }
        y += rowH

        val altPaint = Paint().apply { color = COLOR_ZEBRA }
        val lowBgPaint = Paint().apply { color = COLOR_ABSENT_BG }
        rows.forEachIndexed { rIdx, row ->
            when {
                row.isLowAttendance -> canvas.drawRect(MARGIN, y, MARGIN + totalUsedW, y + rowH, lowBgPaint)
                rIdx % 2 == 1 -> canvas.drawRect(MARGIN, y, MARGIN + totalUsedW, y + rowH, altPaint)
            }
            canvas.drawRect(MARGIN, y, MARGIN + totalUsedW, y + rowH, borderPaint)

            canvas.drawText((startIndex + rIdx + 1).toString(), MARGIN + 6f, y + 13f, mutedText)
            canvas.drawText(ellipsize(row.rollNumber, rollText, colRollW - 6f), MARGIN + colSrW + 4f, y + 13f, rollText)
            val name = if (row.isArchived) "${row.studentName}*" else row.studentName
            canvas.drawText(ellipsize(name, cellText, colNameW - 8f), MARGIN + colSrW + colRollW + 4f, y + 13f, cellText)

            var cx = MARGIN + colSrW + colRollW + colNameW
            dateCols.forEach { colIdx ->
                val st = row.statuses.getOrNull(colIdx)
                if (st != null) {
                    drawStatusPill(
                        canvas = canvas,
                        rect = RectF(cx + 4f, y + 2.5f, cx + colW - 4f, y + rowH - 2.5f),
                        label = st.code,
                        status = st,
                        textSize = 8f
                    )
                } else {
                    canvas.drawText("-", cx + colW / 2f - 2f, y + 13f, mutedText)
                }
                cx += colW
            }
            if (includeSummaryCols) {
                val pPaint = makeTextPaint(COLOR_PRESENT_FG, 8.6f, bold = true)
                val aPaint = makeTextPaint(COLOR_ABSENT_FG, 8.6f, bold = true)
                val lPaint = makeTextPaint(COLOR_LEAVE_FG, 8.6f, bold = true)
                val pctPaint = makeTextPaint(if (row.isLowAttendance) COLOR_ABSENT_FG else COLOR_NAVY, 8.6f, bold = true)

                canvas.drawText(row.presentCount.toString(), cx + colW / 2f - 5f, y + 13f, pPaint)
                canvas.drawText(row.absentCount.toString(), cx + colW + colW / 2f - 5f, y + 13f, aPaint)
                canvas.drawText(row.leaveCount.toString(), cx + colW * 2 + colW / 2f - 5f, y + 13f, lPaint)
                canvas.drawText(ellipsize(row.percentageLabel, pctPaint, colW - 4f), cx + colW * 3 + 4f, y + 13f, pctPaint)
            }
            y += rowH
        }

        drawPageFooter(canvas, width, height, data.metadata.generatedAtLabel, pageNumber, totalPages)
    }

    internal fun drawReportPage(
        canvas: Canvas,
        width: Float,
        height: Float,
        data: ReportExportData,
        rows: List<ReportExportRow>,
        startIndex: Int = 0,
        pageNumber: Int,
        totalPages: Int
    ) {
        canvas.drawColor(Color.WHITE)
        val meta = ExportMetadata(
            instituteName = data.instituteName,
            logoPath = data.logoPath,
            programName = data.reportTitle,
            semesterLabel = data.activeRuleLabel,
            section = "",
            subjectName = "Threshold: ${data.threshold}%",
            teacherName = "Smart Attendance Analytics",
            dateRangeLabel = data.dateRangeLabel,
            leaveRule = com.smartattendance.app.domain.model.LeaveRule.INCLUDE_LEAVE,
            generatedAtLabel = ""
        )

        var y = drawHeaderBanner(
            canvas = canvas,
            width = width,
            meta = meta,
            badgeText = "ANALYTICS REPORT",
            kpiChips = listOf(
                KpiChip("Entries", data.rows.size.toString(), COLOR_NAVY, COLOR_BANNER_BG),
                KpiChip("Present", data.totalPresent.toString(), COLOR_PRESENT_FG, COLOR_PRESENT_BG),
                KpiChip("Absent", data.totalAbsent.toString(), COLOR_ABSENT_FG, COLOR_ABSENT_BG),
                KpiChip("Leave", data.totalLeave.toString(), COLOR_LEAVE_FG, COLOR_LEAVE_BG),
                KpiChip("Overall", data.overallPercentageLabel, COLOR_BLUE, COLOR_BANNER_BG)
            )
        )

        val tableW = width - MARGIN * 2
        val colSrW = 26f
        val col1W = 148f
        val col2W = 166f
        val numW = (tableW - colSrW - col1W - col2W) / 4f
        val rowH = 19.5f

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE }
        val headerText = makeTextPaint(Color.WHITE, 9f, bold = true)
        val cellText = makeTextPaint(COLOR_TEXT_DARK, 9f, bold = false)
        val boldCell = makeTextPaint(COLOR_TEXT_DARK, 9f, bold = true)
        val mutedText = makeTextPaint(COLOR_TEXT_MUTED, 8.3f, bold = false)
        val borderPaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }

        val headerPath = Path().apply {
            addRoundRect(
                RectF(MARGIN, y, MARGIN + tableW, y + rowH),
                floatArrayOf(6f, 6f, 6f, 6f, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        canvas.drawPath(headerPath, headerBg)
        canvas.drawText("#", MARGIN + 6f, y + 13.5f, headerText)
        canvas.drawText("Item", MARGIN + colSrW + 4f, y + 13.5f, headerText)
        canvas.drawText("Details", MARGIN + colSrW + col1W + 4f, y + 13.5f, headerText)
        canvas.drawText("P", MARGIN + colSrW + col1W + col2W + numW / 2f - 4f, y + 13.5f, headerText)
        canvas.drawText("A", MARGIN + colSrW + col1W + col2W + numW + numW / 2f - 4f, y + 13.5f, headerText)
        canvas.drawText("L", MARGIN + colSrW + col1W + col2W + numW * 2 + numW / 2f - 4f, y + 13.5f, headerText)
        canvas.drawText("%", MARGIN + colSrW + col1W + col2W + numW * 3 + numW / 2f - 5f, y + 13.5f, headerText)
        y += rowH

        val altPaint = Paint().apply { color = COLOR_ZEBRA }
        val lowBgPaint = Paint().apply { color = COLOR_ABSENT_BG }
        rows.forEachIndexed { rIdx, row ->
            when {
                row.isLowAttendance -> canvas.drawRect(MARGIN, y, MARGIN + tableW, y + rowH, lowBgPaint)
                rIdx % 2 == 1 -> canvas.drawRect(MARGIN, y, MARGIN + tableW, y + rowH, altPaint)
            }
            canvas.drawRect(MARGIN, y, MARGIN + tableW, y + rowH, borderPaint)

            canvas.drawText((startIndex + rIdx + 1).toString(), MARGIN + 6f, y + 13.5f, mutedText)
            canvas.drawText(ellipsize(row.primaryLabel, boldCell, col1W - 8f), MARGIN + colSrW + 4f, y + 13.5f, boldCell)
            canvas.drawText(ellipsize(row.secondaryLabel, cellText, col2W - 8f), MARGIN + colSrW + col1W + 4f, y + 13.5f, mutedText)

            val pPaint = makeTextPaint(COLOR_PRESENT_FG, 9f, bold = true)
            val aPaint = makeTextPaint(COLOR_ABSENT_FG, 9f, bold = true)
            val lPaint = makeTextPaint(COLOR_LEAVE_FG, 9f, bold = true)
            canvas.drawText(row.presentCount.toString(), MARGIN + colSrW + col1W + col2W + numW / 2f - 6f, y + 13.5f, pPaint)
            canvas.drawText(row.absentCount.toString(), MARGIN + colSrW + col1W + col2W + numW + numW / 2f - 6f, y + 13.5f, aPaint)
            canvas.drawText(row.leaveCount.toString(), MARGIN + colSrW + col1W + col2W + numW * 2 + numW / 2f - 6f, y + 13.5f, lPaint)

            val pctRect = RectF(
                MARGIN + colSrW + col1W + col2W + numW * 3 + 3f,
                y + 2.5f,
                MARGIN + tableW - 3f,
                y + rowH - 2.5f
            )
            drawPill(
                canvas = canvas,
                rect = pctRect,
                label = row.percentageLabel,
                fgColor = if (row.isLowAttendance) COLOR_ABSENT_FG else COLOR_PRESENT_FG,
                bgColor = if (row.isLowAttendance) Color.WHITE else COLOR_PRESENT_BG,
                textSize = 8.4f
            )
            y += rowH
        }

        drawPageFooter(canvas, width, height, data.metadataOrEmpty(), pageNumber, totalPages)
    }

    private fun ReportExportData.metadataOrEmpty(): String = "Low < $threshold%"

    private data class KpiChip(
        val label: String,
        val value: String,
        val fgColor: Int,
        val bgColor: Int
    )

    private fun drawHeaderBanner(
        canvas: Canvas,
        width: Float,
        meta: ExportMetadata,
        badgeText: String,
        kpiChips: List<KpiChip>
    ): Float {
        val cardW = width - MARGIN * 2
        val bannerH = if (meta.topic.isBlank()) 56f else 68f
        val bannerRect = RectF(MARGIN, MARGIN, MARGIN + cardW, MARGIN + bannerH)

        // Banner background + border + left accent stripe
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BANNER_BG }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BLUE }

        canvas.drawRoundRect(bannerRect, 8f, 8f, bgPaint)
        canvas.drawRoundRect(bannerRect, 8f, 8f, borderPaint)
        canvas.drawRoundRect(RectF(MARGIN, MARGIN, MARGIN + 5f, MARGIN + bannerH), 4f, 4f, accentPaint)

        var textStartX = MARGIN + 14f
        val logoFile = meta.logoPath?.let { File(it) }?.takeIf { it.exists() }
        if (logoFile != null) {
            val logoBmp: Bitmap? = runCatching { BitmapFactory.decodeFile(logoFile.absolutePath) }.getOrNull()
            if (logoBmp != null) {
                try {
                    val logoSize = 38f
                    val dest = RectF(textStartX, MARGIN + 9f, textStartX + logoSize, MARGIN + 9f + logoSize)
                    canvas.save()
                    val clipPath = Path().apply { addRoundRect(dest, 6f, 6f, Path.Direction.CW) }
                    canvas.clipPath(clipPath)
                    canvas.drawBitmap(logoBmp, null, dest, null)
                    canvas.restore()
                    textStartX += logoSize + 10f
                } finally {
                    logoBmp.recycle()
                }
            }
        }

        // Badge top-right
        val badgeW = 108f
        drawPill(
            canvas = canvas,
            rect = RectF(MARGIN + cardW - badgeW - 10f, MARGIN + 8f, MARGIN + cardW - 10f, MARGIN + 24f),
            label = badgeText,
            fgColor = Color.WHITE,
            bgColor = COLOR_BLUE,
            textSize = 7.8f
        )

        val titlePaint = makeTextPaint(COLOR_NAVY, 13.5f, bold = true)
        val subPaint = makeTextPaint(COLOR_TEXT_DARK, 9.2f, bold = false)
        val mutedPaint = makeTextPaint(COLOR_TEXT_MUTED, 8.6f, bold = false)

        val titleMaxW = cardW - (textStartX - MARGIN) - badgeW - 20f
        canvas.drawText(ellipsize(meta.instituteName, titlePaint, titleMaxW), textStartX, MARGIN + 21f, titlePaint)

        val sec = if (meta.section.isBlank()) "" else " (${meta.section})"
        val line1 = "${meta.programName} • ${meta.semesterLabel}$sec • ${meta.subjectName}"
        canvas.drawText(ellipsize(line1, subPaint, cardW - (textStartX - MARGIN) - 12f), textStartX, MARGIN + 36f, subPaint)

        val line2 = "Teacher: ${meta.teacherName} • ${meta.dateRangeLabel}"
        canvas.drawText(ellipsize(line2, mutedPaint, cardW - (textStartX - MARGIN) - 12f), textStartX, MARGIN + 49f, mutedPaint)

        if (meta.topic.isNotBlank()) {
            canvas.drawText(
                ellipsize("Topic: ${meta.topic}", mutedPaint, cardW - (textStartX - MARGIN) - 12f),
                textStartX,
                MARGIN + 61f,
                mutedPaint
            )
        }

        // KPI Chips row
        val chipTop = MARGIN + bannerH + 7f
        val chipH = 26f
        val gap = 6f
        val chipW = (cardW - gap * (kpiChips.size - 1)) / kpiChips.size
        kpiChips.forEachIndexed { idx, chip ->
            val left = MARGIN + idx * (chipW + gap)
            val rect = RectF(left, chipTop, left + chipW, chipTop + chipH)
            val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chip.bgColor }
            val chipBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
            }
            canvas.drawRoundRect(rect, 6f, 6f, chipBg)
            canvas.drawRoundRect(rect, 6f, 6f, chipBorder)

            val valPaint = makeTextPaint(chip.fgColor, 10f, bold = true)
            val lblPaint = makeTextPaint(COLOR_TEXT_MUTED, 7.3f, bold = false)
            val valW = valPaint.measureText(chip.value)
            val lblW = lblPaint.measureText(chip.label)
            canvas.drawText(chip.value, left + (chipW - valW) / 2f, chipTop + 12.5f, valPaint)
            canvas.drawText(chip.label, left + (chipW - lblW) / 2f, chipTop + 22f, lblPaint)
        }

        return chipTop + chipH + 8f
    }

    private fun drawStatusPill(
        canvas: Canvas,
        rect: RectF,
        label: String,
        status: AttendanceStatus,
        textSize: Float
    ) {
        val (fg, bg) = when (status) {
            AttendanceStatus.PRESENT -> COLOR_PRESENT_FG to COLOR_PRESENT_BG
            AttendanceStatus.ABSENT -> COLOR_ABSENT_FG to COLOR_ABSENT_BG
            AttendanceStatus.LEAVE -> COLOR_LEAVE_FG to COLOR_LEAVE_BG
        }
        drawPill(canvas, rect, label, fg, bg, textSize)
    }

    private fun drawPill(
        canvas: Canvas,
        rect: RectF,
        label: String,
        fgColor: Int,
        bgColor: Int,
        textSize: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, 5f, 5f, bgPaint)
        val txtPaint = makeTextPaint(fgColor, textSize, bold = true)
        val textW = txtPaint.measureText(label)
        val x = rect.left + ((rect.width() - textW) / 2f).coerceAtLeast(2f)
        val y = rect.centerY() - (txtPaint.descent() + txtPaint.ascent()) / 2f
        canvas.drawText(label, x, y, txtPaint)
    }

    private fun drawPageFooter(
        canvas: Canvas,
        width: Float,
        height: Float,
        generatedInfo: String,
        pageNumber: Int,
        totalPages: Int
    ) {
        val lineY = height - 26f
        val linePaint = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN, lineY, width - MARGIN, lineY, linePaint)

        val footerPaint = makeTextPaint(COLOR_TEXT_MUTED, 8.5f, bold = false)
        val leftLabel = if (generatedInfo.isBlank()) {
            "Generated by Smart Attendance"
        } else {
            "Generated by Smart Attendance • $generatedInfo"
        }
        canvas.drawText(leftLabel, MARGIN, height - 12f, footerPaint)

        drawPill(
            canvas = canvas,
            rect = RectF(width - MARGIN - 68f, height - 22f, width - MARGIN, height - 7f),
            label = "Page $pageNumber of $totalPages",
            fgColor = COLOR_NAVY,
            bgColor = COLOR_BANNER_BG,
            textSize = 8f
        )
    }

    private fun makeTextPaint(color: Int, size: Float, bold: Boolean): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = size
            if (bold) {
                this.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        }
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 4f) return ""
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }
}
