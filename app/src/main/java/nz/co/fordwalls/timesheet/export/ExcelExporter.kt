package nz.co.fordwalls.timesheet.export

import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.data.model.UserSettings
import nz.co.fordwalls.timesheet.util.TimesheetFormatter
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

class ExcelExporter {

    private val dayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    private val dateFormatter = DateTimeFormatter.ofPattern("dd-MMM", Locale.ENGLISH)
    private val zoneId = ZoneId.systemDefault()
    private val formatter = TimesheetFormatter()

    fun exportToExcel(
        file: File,
        userName: String,
        range: Pair<java.time.LocalDate, java.time.LocalDate>,
        shifts: List<ShiftEntry>,
        showPeriod: Boolean = true,
        showLastDayOfPay: Boolean = true,
        showSiteId: Boolean = true,
        showNotes: Boolean = true,
        hourlyRate: Float? = null,
        showEarnings: Boolean = false,
        use24Hour: Boolean = true,
        comments: String,
        showReportTitle: Boolean = true,
        reportTitle: String = "Timesheet Report",
        settings: UserSettings? = null
    ) {
        val timeFormatter = DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm a", Locale.ENGLISH)
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Timesheet")

        var rowNum = 0
        if (showReportTitle) {
            val titleRow = sheet.createRow(rowNum++)
            titleRow.createCell(0).setCellValue(reportTitle)
        }

        val headerRow1 = sheet.createRow(rowNum++)
        headerRow1.createCell(0).setCellValue("Name:")
        headerRow1.createCell(1).setCellValue(userName)

        if (showPeriod) {
            val periodRow = sheet.createRow(rowNum++)
            periodRow.createCell(0).setCellValue("Period:")
            periodRow.createCell(1).setCellValue("${range.first.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} - ${range.second.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}")
        }

        if (showLastDayOfPay) {
            val lastDayRow = sheet.createRow(rowNum++)
            lastDayRow.createCell(0).setCellValue("Last day of pay:")
            lastDayRow.createCell(1).setCellValue(range.second.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy")))
        }

        if (showEarnings && (hourlyRate != null || settings?.payRateHistory?.isNotEmpty() == true)) {
            val (totalPay, regHours, otHours) = formatter.calculateDetailedPay(shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            val earningsRow = sheet.createRow(rowNum++)
            earningsRow.createCell(0).setCellValue("Estimated Earnings:")
            var earningsText = formatter.earningsSummary(totalPay, shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            if (otHours > 0) earningsText += " (Reg: ${String.format("%.2f", regHours)}h, OT: ${String.format("%.2f", otHours)}h)"
            earningsRow.createCell(1).setCellValue(earningsText)
        }

        rowNum++
        val tableHeader = sheet.createRow(rowNum++)
        val headerList = mutableListOf("Day", "Date")
        if (showSiteId) headerList.add("Site ID")
        headerList.addAll(listOf("Start", "Finish", "Break", "Total"))
        if (showNotes) headerList.add("Notes")
        headerList.forEachIndexed { index, title -> tableHeader.createCell(index).setCellValue(title) }

        var totalDuration = Duration.ZERO
        shifts.forEach { shift ->
            val row = sheet.createRow(rowNum++)
            val date = Instant.ofEpochMilli(shift.date).atZone(zoneId)
            val duration = formatter.calculateShiftDuration(shift, settings)
            if (shift.shiftType == ShiftType.WORK) {
                totalDuration = totalDuration.plus(duration)
            }

            var cellIdx = 0
            row.createCell(cellIdx++).setCellValue(dayFormatter.format(date))
            row.createCell(cellIdx++).setCellValue(dateFormatter.format(date))
            if (showSiteId) row.createCell(cellIdx++).setCellValue(shift.equipmentId ?: "")
            
            if (shift.shiftType == ShiftType.WORK) {
                val startT = Instant.ofEpochMilli(shift.startTime).atZone(zoneId).toLocalTime()
                val endT = Instant.ofEpochMilli(shift.endTime).atZone(zoneId).toLocalTime()
                var startVal = startT.format(timeFormatter)
                if (shift.callOutRounded) startVal += " (C/O)"
                if (shift.isPublicHoliday) startVal += " (PH)"
                row.createCell(cellIdx++).setCellValue(startVal)
                row.createCell(cellIdx++).setCellValue(timeFormatter.format(endT))
                row.createCell(cellIdx++).setCellValue(formatMinutesAsTime(shift.unpaidBreakMinutes))
            } else {
                row.createCell(cellIdx++).setCellValue(shift.shiftType.name)
                row.createCell(cellIdx++).setCellValue("-")
                row.createCell(cellIdx++).setCellValue("0:00")
            }
            row.createCell(cellIdx++).setCellValue(formatter.formatDuration(duration))
            if (showNotes) row.createCell(cellIdx++).setCellValue(shift.notes)
        }

        rowNum++
        val totalRow = sheet.createRow(rowNum++)
        totalRow.createCell(0).setCellValue("Total Hours (HH:MM:SS):")
        totalRow.createCell(1).setCellValue(formatter.formatDurationExtended(totalDuration))
        val commentRow = sheet.createRow(rowNum++)
        commentRow.createCell(0).setCellValue("Period Comments:")
        commentRow.createCell(1).setCellValue(comments)

        FileOutputStream(file).use { workbook.write(it) }
        workbook.close()
    }

    private fun formatMinutesAsTime(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return "$h:${m.toString().padStart(2, '0')}"
    }

    fun exportToCsv(file: File, userName: String, range: Pair<java.time.LocalDate, java.time.LocalDate>, shifts: List<ShiftEntry>, showPeriod: Boolean = true, showLastDayOfPay: Boolean = true, showSiteId: Boolean = true, showNotes: Boolean = true, hourlyRate: Float? = null, showEarnings: Boolean = false, use24Hour: Boolean = true, comments: String, settings: UserSettings? = null) {
        exportToDelimited(file, userName, range, shifts, showPeriod, showLastDayOfPay, showSiteId, showNotes, hourlyRate, showEarnings, use24Hour, comments, ",", settings)
    }

    fun exportToTsv(file: File, userName: String, range: Pair<java.time.LocalDate, java.time.LocalDate>, shifts: List<ShiftEntry>, showPeriod: Boolean = true, showLastDayOfPay: Boolean = true, showSiteId: Boolean = true, showNotes: Boolean = true, hourlyRate: Float? = null, showEarnings: Boolean = false, use24Hour: Boolean = true, comments: String, settings: UserSettings? = null) {
        exportToDelimited(file, userName, range, shifts, showPeriod, showLastDayOfPay, showSiteId, showNotes, hourlyRate, showEarnings, use24Hour, comments, "\t", settings)
    }

    private fun exportToDelimited(file: File, userName: String, range: Pair<java.time.LocalDate, java.time.LocalDate>, shifts: List<ShiftEntry>, showPeriod: Boolean = true, showLastDayOfPay: Boolean = true, showSiteId: Boolean = true, showNotes: Boolean = true, hourlyRate: Float? = null, showEarnings: Boolean = false, use24Hour: Boolean = true, comments: String, delimiter: String, settings: UserSettings? = null) {
        val timeFormatter = DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm a", Locale.ENGLISH)
        val sb = StringBuilder()
        sb.append("Name:${delimiter}$userName\n")
        if (showPeriod) sb.append("Period:${delimiter}${range.first.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} - ${range.second.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}\n")
        if (showLastDayOfPay) sb.append("Last day of pay:${delimiter}${range.second.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy"))}\n")

        if (showEarnings && (hourlyRate != null || settings?.payRateHistory?.isNotEmpty() == true)) {
            val (totalPay, regHours, otHours) = formatter.calculateDetailedPay(shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            var earningsText = formatter.earningsSummary(totalPay, shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            if (otHours > 0) earningsText += " (Reg: ${String.format("%.2f", regHours)}h OT: ${String.format("%.2f", otHours)}h)"
            sb.append("Estimated Earnings:${delimiter}$earningsText\n")
        }
        
        sb.append("\n")
        val headerList = mutableListOf("Day", "Date")
        if (showSiteId) headerList.add("Site ID")
        headerList.addAll(listOf("Start", "Finish", "Break", "Total"))
        if (showNotes) headerList.add("Notes")
        sb.append(headerList.joinToString(delimiter) + "\n")

        var totalDuration = Duration.ZERO
        shifts.forEach { shift ->
            val date = Instant.ofEpochMilli(shift.date).atZone(zoneId)
            val duration = formatter.calculateShiftDuration(shift, settings)
            if (shift.shiftType == ShiftType.WORK) {
                totalDuration = totalDuration.plus(duration)
            }
            val row = mutableListOf<String>()
            row.add(dayFormatter.format(date))
            row.add(dateFormatter.format(date))
            if (showSiteId) row.add(shift.equipmentId ?: "")
            if (shift.shiftType == ShiftType.WORK) {
                val startT = Instant.ofEpochMilli(shift.startTime).atZone(zoneId).toLocalTime()
                val endT = Instant.ofEpochMilli(shift.endTime).atZone(zoneId).toLocalTime()
                var startVal = startT.format(timeFormatter)
                if (shift.callOutRounded) startVal += " (C/O)"
                if (shift.isPublicHoliday) startVal += " (PH)"
                row.add(startVal)
                row.add(timeFormatter.format(endT))
                row.add(formatMinutesAsTime(shift.unpaidBreakMinutes))
            } else {
                row.add(shift.shiftType.name)
                row.add("-")
                row.add("0:00")
            }
            row.add(formatter.formatDuration(duration))
            if (showNotes) row.add(shift.notes.replace("\n", " "))
            sb.append(row.joinToString(delimiter) + "\n")
        }
        sb.append("\nTotal Hours (HH:MM:SS):${delimiter}${formatter.formatDurationExtended(totalDuration)}\n")
        sb.append("Period Comments:${delimiter}\"${comments.replace("\"", "\"\"")}\"")
        file.writeText(sb.toString())
    }
}
