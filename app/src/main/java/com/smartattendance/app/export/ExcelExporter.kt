package com.smartattendance.app.export

import com.smartattendance.app.core.AttendanceMath
import com.smartattendance.app.domain.model.AttendanceStatus
import org.dhatim.fastexcel.Workbook
import org.dhatim.fastexcel.Worksheet
import java.io.File
import java.io.FileOutputStream

object ExcelExporter {

    private const val COLOR_NAVY = "073572"
    private const val COLOR_BLUE = "0B4EA2"
    private const val COLOR_BANNER_BG = "EEF4FC"
    private const val COLOR_META_BG = "F7FAFF"
    private const val COLOR_ZEBRA = "F8FBFF"
    private const val COLOR_BORDER = "D5E0F0"
    private const val COLOR_TEXT_DARK = "0E1B2E"
    private const val COLOR_TEXT_MUTED = "4E617C"

    private const val COLOR_PRESENT_FG = "156F34"
    private const val COLOR_PRESENT_BG = "E6F6EC"
    private const val COLOR_ABSENT_FG = "B71C1C"
    private const val COLOR_ABSENT_BG = "FCE8E6"
    private const val COLOR_LEAVE_FG = "C65102"
    private const val COLOR_LEAVE_BG = "FFF3E0"
    private const val COLOR_NEUTRAL_BG = "F1F4F9"

    fun exportSingleLecture(data: SingleLectureExportData, targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        FileOutputStream(targetFile).use { out ->
            Workbook(out, "SmartAttendance", "1.0").use { wb ->
                val ws = wb.newWorksheet("Lecture ${data.lectureNumber}")
                val totalCols = 3
                writeHeaderBlock(
                    ws = ws,
                    meta = data.metadata,
                    title = "Single Lecture Attendance — Lecture #${data.lectureNumber}",
                    totalCols = totalCols
                )

                val summaryRow = 4
                val totalCount = data.presentCount + data.absentCount + data.leaveCount
                val pct = AttendanceMath.formatPercentage(
                    data.presentCount,
                    data.absentCount,
                    data.leaveCount,
                    data.metadata.leaveRule
                )
                ws.value(summaryRow, 0, "Summary")
                ws.style(summaryRow, 0).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_NAVY)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(
                    summaryRow,
                    1,
                    "Total: $totalCount  |  Present: ${data.presentCount}  |  Absent: ${data.absentCount}  |  Leave: ${data.leaveCount}"
                )
                ws.style(summaryRow, 1).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_TEXT_DARK)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(summaryRow, 2, pct)
                ws.style(summaryRow, 2).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_BLUE)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                val headerRow = 6
                val headers = listOf("Roll Number", "Student Name", "Status")
                headers.forEachIndexed { col, title ->
                    ws.value(headerRow, col, title)
                    ws.style(headerRow, col)
                        .bold()
                        .fillColor(COLOR_BLUE)
                        .fontColor("FFFFFF")
                        .horizontalAlignment(if (col == 2) "center" else "left")
                        .verticalAlignment("center")
                        .borderStyle("thin")
                        .borderColor(COLOR_NAVY)
                        .set()
                }
                ws.rowHeight(headerRow, 22.0)

                data.rows.forEachIndexed { idx, row ->
                    val r = headerRow + 1 + idx
                    val rowBg = if (idx % 2 == 1) COLOR_ZEBRA else "FFFFFF"
                    ws.value(r, 0, AttendanceMath.sanitizeExcelCell(row.rollNumber))
                    ws.style(r, 0).bold().fontColor(COLOR_NAVY).fillColor(rowBg)
                        .borderStyle("thin").borderColor(COLOR_BORDER).verticalAlignment("center").set()

                    ws.value(r, 1, AttendanceMath.sanitizeExcelCell(row.studentName))
                    ws.style(r, 1).fontColor(COLOR_TEXT_DARK).fillColor(rowBg)
                        .borderStyle("thin").borderColor(COLOR_BORDER).verticalAlignment("center").set()

                    ws.value(r, 2, row.status.code)
                    applyStatusCellStyle(ws, r, 2, row.status)
                }

                val footerRow = headerRow + 1 + data.rows.size
                ws.value(footerRow, 0, "Totals")
                ws.style(footerRow, 0).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_NAVY)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 1, "${data.rows.size} Student(s)")
                ws.style(footerRow, 1).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_TEXT_DARK)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 2, "P:${data.presentCount} A:${data.absentCount} L:${data.leaveCount}")
                ws.style(footerRow, 2).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_NAVY)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                ws.width(0, 18.0)
                ws.width(1, 32.0)
                ws.width(2, 16.0)
                ws.freezePane(2, headerRow + 1)
            }
        }
        verifyNonEmpty(targetFile)
        return targetFile
    }

    fun exportFullRegister(data: FullRegisterExportData, targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        FileOutputStream(targetFile).use { out ->
            Workbook(out, "SmartAttendance", "1.0").use { wb ->
                val ws = wb.newWorksheet("Full Register")
                val totalCols = 2 + data.columns.size + 4
                writeHeaderBlock(
                    ws = ws,
                    meta = data.metadata,
                    title = "Full Attendance Register (${data.columns.size} Lecture(s))",
                    totalCols = totalCols
                )

                val headerRow = 5
                ws.value(headerRow, 0, "Roll Number")
                ws.value(headerRow, 1, "Student Name")
                listOf(0, 1).forEach { col ->
                    ws.style(headerRow, col)
                        .bold().fillColor(COLOR_BLUE).fontColor("FFFFFF")
                        .verticalAlignment("center").borderStyle("thin").borderColor(COLOR_NAVY).set()
                }

                data.columns.forEachIndexed { idx, col ->
                    val c = 2 + idx
                    ws.value(headerRow, c, col.shortLabel)
                    ws.style(headerRow, c)
                        .bold().fillColor(COLOR_BLUE).fontColor("FFFFFF")
                        .horizontalAlignment("center").verticalAlignment("center")
                        .borderStyle("thin").borderColor(COLOR_NAVY).set()
                    ws.width(c, 10.5)
                }

                val summaryStartCol = 2 + data.columns.size
                val summaryHeaders = listOf("Present", "Absent", "Leave", "Attendance %")
                summaryHeaders.forEachIndexed { offset, title ->
                    val c = summaryStartCol + offset
                    ws.value(headerRow, c, title)
                    ws.style(headerRow, c)
                        .bold().fillColor(COLOR_NAVY).fontColor("FFFFFF")
                        .horizontalAlignment("center").verticalAlignment("center")
                        .borderStyle("thin").borderColor(COLOR_NAVY).set()
                    ws.width(c, 13.0)
                }
                ws.rowHeight(headerRow, 22.0)

                data.rows.forEachIndexed { rIdx, row ->
                    val r = headerRow + 1 + rIdx
                    val rowBg = when {
                        row.isLowAttendance -> COLOR_ABSENT_BG
                        rIdx % 2 == 1 -> COLOR_ZEBRA
                        else -> "FFFFFF"
                    }

                    ws.value(r, 0, AttendanceMath.sanitizeExcelCell(row.rollNumber))
                    ws.style(r, 0).bold().fontColor(COLOR_NAVY).fillColor(rowBg)
                        .borderStyle("thin").borderColor(COLOR_BORDER).verticalAlignment("center").set()

                    val displayName = if (row.isArchived) "${row.studentName} (Archived)" else row.studentName
                    ws.value(r, 1, AttendanceMath.sanitizeExcelCell(displayName))
                    ws.style(r, 1).fontColor(COLOR_TEXT_DARK).fillColor(rowBg)
                        .borderStyle("thin").borderColor(COLOR_BORDER).verticalAlignment("center").set()

                    row.statuses.forEachIndexed { cIdx, status ->
                        val c = 2 + cIdx
                        ws.value(r, c, status?.code ?: "-")
                        applyStatusCellStyle(ws, r, c, status)
                    }

                    ws.value(r, summaryStartCol, row.presentCount)
                    ws.style(r, summaryStartCol).bold().fontColor(COLOR_PRESENT_FG).fillColor(rowBg)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, summaryStartCol + 1, row.absentCount)
                    ws.style(r, summaryStartCol + 1).bold().fontColor(COLOR_ABSENT_FG).fillColor(rowBg)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, summaryStartCol + 2, row.leaveCount)
                    ws.style(r, summaryStartCol + 2).bold().fontColor(COLOR_LEAVE_FG).fillColor(rowBg)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, summaryStartCol + 3, row.percentageLabel)
                    ws.style(r, summaryStartCol + 3).bold()
                        .fontColor(if (row.isLowAttendance) COLOR_ABSENT_FG else COLOR_NAVY)
                        .fillColor(if (row.isLowAttendance) COLOR_ABSENT_BG else rowBg)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                }

                // Summary totals row
                val footerRow = headerRow + 1 + data.rows.size
                val totalP = data.rows.sumOf { it.presentCount }
                val totalA = data.rows.sumOf { it.absentCount }
                val totalL = data.rows.sumOf { it.leaveCount }
                val overallPct = AttendanceMath.formatPercentage(totalP, totalA, totalL, data.metadata.leaveRule)

                ws.value(footerRow, 0, "Totals")
                ws.style(footerRow, 0).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_NAVY)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 1, "${data.rows.size} Student(s)")
                ws.style(footerRow, 1).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_TEXT_DARK)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                for (cIdx in data.columns.indices) {
                    val col = 2 + cIdx
                    val pCount = data.rows.count { it.statuses.getOrNull(cIdx) == AttendanceStatus.PRESENT }
                    ws.value(footerRow, col, "P:$pCount")
                    ws.style(footerRow, col).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_TEXT_MUTED)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                }
                ws.value(footerRow, summaryStartCol, totalP)
                ws.style(footerRow, summaryStartCol).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_PRESENT_FG)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, summaryStartCol + 1, totalA)
                ws.style(footerRow, summaryStartCol + 1).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_ABSENT_FG)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, summaryStartCol + 2, totalL)
                ws.style(footerRow, summaryStartCol + 2).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_LEAVE_FG)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, summaryStartCol + 3, overallPct)
                ws.style(footerRow, summaryStartCol + 3).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_NAVY)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                ws.width(0, 18.0)
                ws.width(1, 30.0)
                ws.freezePane(2, headerRow + 1)
            }
        }
        verifyNonEmpty(targetFile)
        return targetFile
    }

    fun exportReport(data: ReportExportData, targetFile: File): File {
        targetFile.parentFile?.mkdirs()
        FileOutputStream(targetFile).use { out ->
            Workbook(out, "SmartAttendance", "1.0").use { wb ->
                val ws = wb.newWorksheet("Report")
                val totalCols = 7
                ws.value(0, 0, AttendanceMath.sanitizeExcelCell(data.instituteName))
                ws.range(0, 0, 0, totalCols - 1).merge()
                ws.style(0, 0).bold().fontSize(14).fontColor("FFFFFF").fillColor(COLOR_NAVY)
                    .verticalAlignment("center").set()
                ws.rowHeight(0, 26.0)

                ws.value(1, 0, AttendanceMath.sanitizeExcelCell(data.reportTitle))
                ws.range(1, 0, 1, totalCols - 1).merge()
                ws.style(1, 0).bold().fontSize(11).fontColor(COLOR_BLUE).fillColor(COLOR_BANNER_BG).set()

                ws.value(2, 0, "${data.dateRangeLabel}  •  ${data.activeRuleLabel}  •  Low < ${data.threshold}%")
                ws.range(2, 0, 2, totalCols - 1).merge()
                ws.style(2, 0).fontColor(COLOR_TEXT_MUTED).fillColor(COLOR_META_BG).set()

                ws.value(
                    3,
                    0,
                    "Overall: Present=${data.totalPresent}  |  Absent=${data.totalAbsent}  |  Leave=${data.totalLeave}  |  Overall: ${data.overallPercentageLabel}"
                )
                ws.range(3, 0, 3, totalCols - 1).merge()
                ws.style(3, 0).bold().fontColor(COLOR_NAVY).fillColor(COLOR_BANNER_BG).set()

                val headerRow = 5
                val headers = listOf("Item", "Details", "Present", "Absent", "Leave", "Percentage", "Status")
                headers.forEachIndexed { c, h ->
                    ws.value(headerRow, c, h)
                    ws.style(headerRow, c)
                        .bold()
                        .fillColor(COLOR_BLUE)
                        .fontColor("FFFFFF")
                        .horizontalAlignment(if (c >= 2) "center" else "left")
                        .verticalAlignment("center")
                        .borderStyle("thin")
                        .borderColor(COLOR_NAVY)
                        .set()
                }
                ws.rowHeight(headerRow, 22.0)

                data.rows.forEachIndexed { idx, row ->
                    val r = headerRow + 1 + idx
                    val rowBg = when {
                        row.isLowAttendance -> COLOR_ABSENT_BG
                        idx % 2 == 1 -> COLOR_ZEBRA
                        else -> "FFFFFF"
                    }

                    ws.value(r, 0, AttendanceMath.sanitizeExcelCell(row.primaryLabel))
                    ws.style(r, 0).bold().fontColor(COLOR_TEXT_DARK).fillColor(rowBg)
                        .borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, 1, AttendanceMath.sanitizeExcelCell(row.secondaryLabel))
                    ws.style(r, 1).fontColor(COLOR_TEXT_MUTED).fillColor(rowBg)
                        .borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, 2, row.presentCount)
                    ws.style(r, 2).fontColor(COLOR_PRESENT_FG).fillColor(rowBg)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, 3, row.absentCount)
                    ws.style(r, 3).fontColor(COLOR_ABSENT_FG).fillColor(rowBg)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, 4, row.leaveCount)
                    ws.style(r, 4).fontColor(COLOR_LEAVE_FG).fillColor(rowBg)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, 5, row.percentageLabel)
                    ws.style(r, 5).bold()
                        .fontColor(if (row.isLowAttendance) COLOR_ABSENT_FG else COLOR_NAVY)
                        .fillColor(rowBg).horizontalAlignment("center")
                        .borderStyle("thin").borderColor(COLOR_BORDER).set()

                    ws.value(r, 6, if (row.isLowAttendance) "LOW (<${data.threshold}%)" else "OK")
                    ws.style(r, 6).bold()
                        .fontColor(if (row.isLowAttendance) COLOR_ABSENT_FG else COLOR_PRESENT_FG)
                        .fillColor(if (row.isLowAttendance) COLOR_ABSENT_BG else COLOR_PRESENT_BG)
                        .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                }

                val footerRow = headerRow + 1 + data.rows.size
                ws.value(footerRow, 0, "Overall Totals")
                ws.style(footerRow, 0).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_NAVY)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 1, "${data.rows.size} Entry(s)")
                ws.style(footerRow, 1).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_TEXT_MUTED)
                    .borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 2, data.totalPresent)
                ws.style(footerRow, 2).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_PRESENT_FG)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 3, data.totalAbsent)
                ws.style(footerRow, 3).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_ABSENT_FG)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 4, data.totalLeave)
                ws.style(footerRow, 4).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_LEAVE_FG)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 5, data.overallPercentageLabel)
                ws.style(footerRow, 5).bold().fillColor(COLOR_BANNER_BG).fontColor(COLOR_NAVY)
                    .horizontalAlignment("center").borderStyle("thin").borderColor(COLOR_BORDER).set()
                ws.value(footerRow, 6, "")
                ws.style(footerRow, 6).fillColor(COLOR_BANNER_BG).borderStyle("thin").borderColor(COLOR_BORDER).set()

                ws.width(0, 26.0)
                ws.width(1, 28.0)
                ws.width(2, 11.0)
                ws.width(3, 11.0)
                ws.width(4, 11.0)
                ws.width(5, 13.0)
                ws.width(6, 15.0)
                ws.freezePane(1, headerRow + 1)
            }
        }
        verifyNonEmpty(targetFile)
        return targetFile
    }

    private fun writeHeaderBlock(
        ws: Worksheet,
        meta: ExportMetadata,
        title: String,
        totalCols: Int
    ) {
        val lastCol = (totalCols - 1).coerceAtLeast(1)
        ws.value(0, 0, AttendanceMath.sanitizeExcelCell(meta.instituteName))
        ws.range(0, 0, 0, lastCol).merge()
        ws.style(0, 0).bold().fontSize(14).fontColor("FFFFFF").fillColor(COLOR_NAVY)
            .verticalAlignment("center").set()
        ws.rowHeight(0, 26.0)

        ws.value(1, 0, AttendanceMath.sanitizeExcelCell(title))
        ws.range(1, 0, 1, lastCol).merge()
        ws.style(1, 0).bold().fontSize(11).fontColor(COLOR_BLUE).fillColor(COLOR_BANNER_BG).set()

        val sec = if (meta.section.isBlank()) "" else " (${meta.section})"
        ws.value(2, 0, AttendanceMath.sanitizeExcelCell("${meta.programName} • ${meta.semesterLabel}$sec • ${meta.subjectName}"))
        ws.range(2, 0, 2, lastCol).merge()
        ws.style(2, 0).fontColor(COLOR_TEXT_DARK).fillColor(COLOR_META_BG).set()

        val topicPart = if (meta.topic.isBlank()) "" else " • Topic: ${meta.topic}"
        ws.value(3, 0, AttendanceMath.sanitizeExcelCell("Teacher: ${meta.teacherName} • ${meta.dateRangeLabel}$topicPart"))
        ws.range(3, 0, 3, lastCol).merge()
        ws.style(3, 0).fontColor(COLOR_TEXT_MUTED).fillColor(COLOR_META_BG).set()
    }

    private fun applyStatusCellStyle(ws: Worksheet, row: Int, col: Int, status: AttendanceStatus?) {
        val (fg, bg) = when (status) {
            AttendanceStatus.PRESENT -> COLOR_PRESENT_FG to COLOR_PRESENT_BG
            AttendanceStatus.ABSENT -> COLOR_ABSENT_FG to COLOR_ABSENT_BG
            AttendanceStatus.LEAVE -> COLOR_LEAVE_FG to COLOR_LEAVE_BG
            null -> COLOR_TEXT_MUTED to COLOR_NEUTRAL_BG
        }
        ws.style(row, col)
            .bold()
            .fontColor(fg)
            .fillColor(bg)
            .horizontalAlignment("center")
            .verticalAlignment("center")
            .borderStyle("thin")
            .borderColor(COLOR_BORDER)
            .set()
    }

    private fun verifyNonEmpty(file: File) {
        check(file.exists() && file.length() > 0L) {
            "Generated Excel file is empty or missing."
        }
    }
}
