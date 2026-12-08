package nz.co.fordwalls.timesheet.util

import android.content.Context
import android.util.Log
import nz.co.fordwalls.timesheet.data.model.*
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

class ExcelBackupManager(private val context: Context) {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val zoneId = ZoneId.systemDefault()

    private fun logD(msg: String) = Log.d("ExcelBackupManager", msg)
    private fun logE(msg: String, t: Throwable? = null) = Log.e("ExcelBackupManager", msg, t)

    fun exportToExcel(
        shifts: List<ShiftEntry>,
        comments: List<PeriodComment>,
        settings: UserSettings,
        outputStream: OutputStream
    ) {
        XSSFWorkbook().use { workbook ->
            
            // 1. Shifts Sheet
            val shiftSheet = workbook.createSheet("Shifts")
            val headerRow = shiftSheet.createRow(0)
            val headers = listOf("ID", "Date", "Start", "Finish", "Break", "Notes", "Type", "Override", "Expense", "Night", "CallOut", "Live", "SiteID", "PublicHoliday", "DateEpochMs", "StartEpochMs", "FinishEpochMs", "SiteIsNull", "OverrideIsNull")
            headers.forEachIndexed { i, h -> headerRow.createCell(i).setCellValue(h) }

            shifts.forEachIndexed { i, shift ->
                val row = shiftSheet.createRow(i + 1)
                row.createCell(0).setCellValue(shift.id.toString())
                row.createCell(1).setCellValue(Instant.ofEpochMilli(shift.date).atZone(zoneId).toLocalDate().format(dateFormatter))
                row.createCell(2).setCellValue(Instant.ofEpochMilli(shift.startTime).atZone(zoneId).toLocalTime().format(timeFormatter))
                row.createCell(3).setCellValue(Instant.ofEpochMilli(shift.endTime).atZone(zoneId).toLocalTime().format(timeFormatter))
                row.createCell(4).setCellValue(shift.unpaidBreakMinutes.toDouble())
                row.createCell(5).setCellValue(shift.notes)
                row.createCell(6).setCellValue(shift.shiftType.name)
                row.createCell(7).setCellValue(shift.totalHoursOverride?.toString() ?: "-1")
                row.createCell(8).setCellValue(shift.expenseAmount.toDouble())
                row.createCell(9).setCellValue(if (shift.nightShiftAllowance) 1.0 else 0.0)
                row.createCell(10).setCellValue(if (shift.callOutRounded) 1.0 else 0.0)
                row.createCell(11).setCellValue(if (shift.isLive) 1.0 else 0.0)
                row.createCell(12).setCellValue(shift.equipmentId ?: "")
                row.createCell(13).setCellValue(if (shift.isPublicHoliday) 1.0 else 0.0)
                row.createCell(14).setCellValue(shift.date.toString())
                row.createCell(15).setCellValue(shift.startTime.toString())
                row.createCell(16).setCellValue(shift.endTime.toString())
                row.createCell(17).setCellValue(if (shift.equipmentId == null) 1.0 else 0.0)
                row.createCell(18).setCellValue(if (shift.totalHoursOverride == null) 1.0 else 0.0)
            }

            // 2. Comments Sheet
            val commentSheet = workbook.createSheet("Comments")
            val commentHeader = commentSheet.createRow(0)
            commentHeader.createCell(0).setCellValue("PeriodID")
            commentHeader.createCell(1).setCellValue("Comment")

            comments.forEachIndexed { i, comment ->
                val row = commentSheet.createRow(i + 1)
                row.createCell(0).setCellValue(comment.periodId)
                row.createCell(1).setCellValue(comment.comment)
            }

            // 3. Settings Sheet
            val settingsSheet = workbook.createSheet("Settings")
            val settingsHeader = settingsSheet.createRow(0)
            settingsHeader.createCell(0).setCellValue("Key")
            settingsHeader.createCell(1).setCellValue("Value")

            val settingsMap = mutableMapOf(
                "userName" to settings.userName,
                "weekStartDay" to settings.weekStartDay.name,
                "payPeriodType" to settings.payPeriodType.name,
                "payDay" to settings.payDay.toString(),
                "payPeriodAnchor" to settings.payPeriodAnchor,
                "hourlyRate" to (settings.hourlyRate?.toString() ?: ""),
                "payRateHistory" to PayRateHistory.encode(settings.payRateHistory),
                "dashboardView" to settings.dashboardView.name,
                "themeMode" to settings.themeMode.name,
                "showDetailedView" to settings.showDetailedView.toString(),
                "showPeriod" to settings.showPeriod.toString(),
                "showLastDayOfPay" to settings.showLastDayOfPay.toString(),
                "showReportSiteId" to settings.showReportSiteId.toString(),
                "showReportNotes" to settings.showReportNotes.toString(),
                "entryShowSiteId" to settings.entryShowSiteId.toString(),
                "entryShowNotes" to settings.entryShowNotes.toString(),
                "showPeriodComments" to settings.showPeriodComments.toString(),
                "use24HourFormat" to settings.use24HourFormat.toString(),
                "useTextInputForDateTime" to settings.useTextInputForDateTime.toString(),
                "showEarningsOnDashboard" to settings.showEarningsOnDashboard.toString(),
                "showEarningsOnReport" to settings.showEarningsOnReport.toString(),
                "showSignatureLine" to settings.showSignatureLine.toString(),
                "useRecentSiteSuggestions" to settings.useRecentSiteSuggestions.toString(),
                "showHourTrends" to settings.showHourTrends.toString(),
                "detectOverlappingShifts" to settings.detectOverlappingShifts.toString(),
                "standardDayHours" to settings.standardDayHours.toString(),
                "ptoStandardHours" to settings.ptoStandardHours.toString(),
                "holidayStandardHours" to settings.holidayStandardHours.toString(),
                "sickStandardHours" to settings.sickStandardHours.toString(),
                "bereavementStandardHours" to settings.bereavementStandardHours.toString(),
                "showLeaveAsDays" to settings.showLeaveAsDays.toString(),
                "showReportTitle" to settings.showReportTitle.toString(),
                "reportTitle" to settings.reportTitle,
                "userSignature" to (settings.userSignature?.takeIf { it.length <= 30000 } ?: ""),
                "userSignatureIsNull" to (settings.userSignature == null).toString(),
                "workShiftColor" to settings.workShiftColor.toString(),
                "ptoShiftColor" to settings.ptoShiftColor.toString(),
                "holidayShiftColor" to settings.holidayShiftColor.toString(),
                "sickShiftColor" to settings.sickShiftColor.toString(),
                "bereavementShiftColor" to settings.bereavementShiftColor.toString(),
                "overtimeEnabled" to settings.overtimeThresholdEnabled.toString(),
                "weeklyOT" to settings.weeklyOvertimeHours.toString(),
                "otMultiplier" to settings.overtimeMultiplier.toString(),
                "nightShiftEnabled" to settings.nightShiftRateEnabled.toString(),
                "hourlyAllowanceLabel" to settings.hourlyAllowanceLabel,
                "hourlyAllowanceRate" to settings.hourlyAllowanceRate.toString(),
                "toolAllowanceAmount" to settings.toolAllowanceAmount.toString(),
                "toolAllowanceBasis" to settings.toolAllowanceBasis.name,
                "nightAllowance" to settings.nightShiftAllowanceAmount.toString(),
                "callOutMin" to settings.callOutMinimumHours.toString(),
                "liveModeEnabled" to settings.liveModeEnabled.toString(),
                "defaultNotes" to settings.defaultNotes,
                "defaultSiteId" to settings.defaultSiteId,
                "useDefaultNotes" to settings.useDefaultNotes.toString(),
                "useDefaultSiteId" to settings.useDefaultSiteId.toString(),
                "showEarnings" to settings.showEarnings.toString(),
                "dailyOvertimeHours" to settings.dailyOvertimeHours.toString(),
                "callOutRoundingEnabled" to settings.callOutRoundingEnabled.toString(),
                "entryShowMealExpense" to settings.entryShowMealExpense.toString(),
                "entryShowNightAllowance" to settings.entryShowNightAllowance.toString(),
                "entryShowCallOut" to settings.entryShowCallOut.toString(),
                "liveShiftActiveStatus" to settings.liveShiftActiveStatus.toString(),
                "liveShiftStartTime" to settings.liveShiftStartTime.toString(),
                "liveShiftLastStatusChangeTime" to settings.liveShiftLastStatusChangeTime.toString(),
                "liveShiftAccumulatedBreakMs" to settings.liveShiftAccumulatedBreakMs.toString(),
                "liveShiftIsCallOut" to settings.liveShiftIsCallOut.toString(),
                "liveShiftHasMealAllowance" to settings.liveShiftHasMealAllowance.toString(),
                "liveShiftNotes" to settings.liveShiftNotes
            )

            // Excel limits strings to 32,767 characters per cell. Preserve long
            // signature images without truncation, using numbered settings rows.
            settings.userSignature?.takeIf { it.length > 30000 }?.chunked(30000)
                ?.forEachIndexed { index, part -> settingsMap["userSignaturePart_$index"] = part }

            settingsMap.entries.forEachIndexed { i, entry ->
                val row = settingsSheet.createRow(i + 1)
                row.createCell(0).setCellValue(entry.key)
                row.createCell(1).setCellValue(entry.value)
            }

            val manifest = workbook.createSheet("BackupInfo")
            manifest.createRow(0).apply { createCell(0).setCellValue("Format"); createCell(1).setCellValue("TimeSheet-2") }
            manifest.createRow(1).apply { createCell(0).setCellValue("Shifts"); createCell(1).setCellValue(shifts.size.toDouble()) }
            manifest.createRow(2).apply { createCell(0).setCellValue("Comments"); createCell(1).setCellValue(comments.size.toDouble()) }
            manifest.createRow(3).apply { createCell(0).setCellValue("Settings"); createCell(1).setCellValue(settingsMap.size.toDouble()) }
            workbook.write(outputStream)
        }
    }

    // Generate and reopen before writing to the user's selected destination.
    // Failure propagates to the UI instead of being logged as a silent success.
    fun createVerifiedBackup(
        shifts: List<ShiftEntry>,
        comments: List<PeriodComment>,
        settings: UserSettings
    ): ByteArray {
        val bytes = ByteArrayOutputStream().use { output ->
            exportToExcel(shifts, comments, settings, output)
            output.toByteArray()
        }
        require(bytes.isNotEmpty()) { "Backup is empty" }
        XSSFWorkbook(ByteArrayInputStream(bytes)).use { workbook ->
            require(workbook.getSheet("Shifts").lastRowNum == shifts.size) { "Shift count mismatch" }
            require(workbook.getSheet("Comments").lastRowNum == comments.size) { "Comment count mismatch" }
            require(workbook.getSheet("Settings").lastRowNum > 0) { "Settings are missing" }
        }
        val (restoredShifts, restoredComments, restoredSettings) = importFromExcelFull(ByteArrayInputStream(bytes))
        require(restoredShifts == shifts && restoredComments == comments && restoredSettings == settings) { "Backup round-trip verification failed" }
        return bytes
    }

    fun importFromExcelFull(inputStream: InputStream): Triple<List<ShiftEntry>, List<PeriodComment>, UserSettings?> {
        val shifts = mutableListOf<ShiftEntry>()
        val comments = mutableListOf<PeriodComment>()
        var settings: UserSettings? = null

        WorkbookFactory.create(inputStream).use { workbook ->
            val evaluator = workbook.creationHelper.createFormulaEvaluator()

            // Parse Shifts
            val shiftSheet = requireNotNull(workbook.getSheet("Shifts")) { "Not a TimeSheet backup (Shifts sheet missing)" }
            require(getCellValueAsString(shiftSheet.getRow(0)?.getCell(0), evaluator) == "ID") { "Invalid shift header" }
            for (i in 1..shiftSheet.lastRowNum) {
                val row = requireNotNull(shiftSheet.getRow(i)) { "Missing shift row $i" }
                try {
                    val dateStr = getCellValueAsString(row.getCell(1), evaluator)
                    val startStr = getCellValueAsString(row.getCell(2), evaluator)
                    val endStr = getCellValueAsString(row.getCell(3), evaluator)
                    
                    val date = LocalDate.parse(dateStr, dateFormatter)
                    val start = LocalTime.parse(startStr, timeFormatter)
                    val end = LocalTime.parse(endStr, timeFormatter)
                    
                    val zone = ZoneId.systemDefault()
                    val exact = getCellValueAsString(shiftSheet.getRow(0).getCell(14), evaluator) == "DateEpochMs"
                    fun cell(index: Int) = getCellValueAsString(row.getCell(index), evaluator)
                    val shift = ShiftEntry(
                        id = cell(0).toLong(),
                        date = if (exact) cell(14).toLong() else date.atStartOfDay(zone).toInstant().toEpochMilli(),
                        startTime = if (exact) cell(15).toLong() else date.atTime(start).atZone(zone).toInstant().toEpochMilli(),
                        endTime = if (exact) cell(16).toLong() else (if (end < start) date.plusDays(1) else date).atTime(end).atZone(zone).toInstant().toEpochMilli(),
                        equipmentId = if (cell(17) == "1") null else cell(12).takeIf { exact || it.isNotEmpty() },
                        isPublicHoliday = cell(13) == "1",
                        unpaidBreakMinutes = getCellValueAsString(row.getCell(4), evaluator).toDouble().toInt(),
                        notes = getCellValueAsString(row.getCell(5), evaluator),
                        shiftType = ShiftType.valueOf(getCellValueAsString(row.getCell(6), evaluator)),
                        totalHoursOverride = if (getCellValueAsString(shiftSheet.getRow(0).getCell(18), evaluator) == "OverrideIsNull") {
                            if (cell(18) == "1") null else cell(7).toFloat()
                        } else cell(7).toFloat().takeIf { it >= 0 },
                        expenseAmount = getCellValueAsString(row.getCell(8), evaluator).toFloatOrNull() ?: 0.0f,
                        nightShiftAllowance = getCellValueAsString(row.getCell(9), evaluator).toDouble() == 1.0,
                        callOutRounded = getCellValueAsString(row.getCell(10), evaluator).toDouble() == 1.0,
                        isLive = getCellValueAsString(row.getCell(11), evaluator).toDouble() == 1.0
                    )
                    shifts.add(shift)
                } catch (e: Exception) { throw IllegalArgumentException("Invalid shift row ${i + 1}", e) }
            }

            // Parse Comments
            val commentSheet = requireNotNull(workbook.getSheet("Comments")) { "Comments sheet missing" }
            run {
                for (i in 1..commentSheet.lastRowNum) {
                    val row = requireNotNull(commentSheet.getRow(i)) { "Missing comment row $i" }
                    val pid = getCellValueAsString(row.getCell(0), evaluator)
                    val comm = getCellValueAsString(row.getCell(1), evaluator)
                    require(pid.isNotEmpty()) { "Missing comment ID" }
                    comments.add(PeriodComment(pid, comm))
                }
            }

            // Parse Settings
            val settingsSheet = requireNotNull(workbook.getSheet("Settings")) { "Settings sheet missing" }
            run {
                val sMap = mutableMapOf<String, String>()
                for (i in 1..settingsSheet.lastRowNum) {
                    val row = requireNotNull(settingsSheet.getRow(i)) { "Missing settings row $i" }
                    val k = getCellValueAsString(row.getCell(0), evaluator)
                    val v = getCellValueAsString(row.getCell(1), evaluator)
                    require(k.isNotEmpty() && !sMap.containsKey(k)) { "Invalid or duplicate setting" }
                    sMap[k] = v
                }
                
                require(sMap.isNotEmpty()) { "Settings are empty" }
                workbook.getSheet("BackupInfo")?.let { manifest ->
                    require(getCellValueAsString(manifest.getRow(0).getCell(1), evaluator) == "TimeSheet-2") { "Unsupported backup format" }
                    require(getCellValueAsString(manifest.getRow(1).getCell(1), evaluator).toInt() == shifts.size) { "Shift count mismatch" }
                    require(getCellValueAsString(manifest.getRow(2).getCell(1), evaluator).toInt() == comments.size) { "Comment count mismatch" }
                    require(getCellValueAsString(manifest.getRow(3).getCell(1), evaluator).toInt() == sMap.size) { "Settings count mismatch" }
                }
                if (sMap.isNotEmpty()) {
                    settings = UserSettings(
                        userName = sMap["userName"] ?: "",
                        weekStartDay = try { WeekStartDay.valueOf(sMap["weekStartDay"] ?: "MONDAY") } catch(e: Exception) { WeekStartDay.MONDAY },
                        payPeriodType = try { PayPeriodType.valueOf(sMap["payPeriodType"] ?: "WEEKLY") } catch(e: Exception) { PayPeriodType.WEEKLY },
                        payDay = sMap["payDay"]?.toIntOrNull() ?: 1,
                        payPeriodAnchor = sMap["payPeriodAnchor"] ?: "",
                        hourlyRate = sMap["hourlyRate"]?.toFloatOrNull(),
                        payRateHistory = PayRateHistory.decode(sMap["payRateHistory"] ?: ""),
                        dashboardView = try { DashboardView.valueOf(sMap["dashboardView"] ?: "WEEK") } catch(e: Exception) { DashboardView.WEEK },
                        themeMode = try { ThemeMode.valueOf(sMap["themeMode"] ?: "SYSTEM") } catch(e: Exception) { ThemeMode.SYSTEM },
                        showDetailedView = sMap["showDetailedView"]?.toBoolean() ?: true,
                        showPeriod = sMap["showPeriod"]?.toBoolean() ?: true,
                        showLastDayOfPay = sMap["showLastDayOfPay"]?.toBoolean() ?: true,
                        showReportSiteId = sMap["showReportSiteId"]?.toBoolean() ?: true,
                        showReportNotes = sMap["showReportNotes"]?.toBoolean() ?: true,
                        entryShowSiteId = sMap["entryShowSiteId"]?.toBoolean() ?: true,
                        entryShowNotes = sMap["entryShowNotes"]?.toBoolean() ?: true,
                        showPeriodComments = sMap["showPeriodComments"]?.toBoolean() ?: true,
                        use24HourFormat = sMap["use24HourFormat"]?.toBoolean() ?: true,
                        useTextInputForDateTime = sMap["useTextInputForDateTime"]?.toBoolean() ?: false,
                        showEarningsOnDashboard = sMap["showEarningsOnDashboard"]?.toBoolean() ?: false,
                        showEarningsOnReport = sMap["showEarningsOnReport"]?.toBoolean() ?: false,
                        showSignatureLine = sMap["showSignatureLine"]?.toBoolean() ?: false,
                        useRecentSiteSuggestions = sMap["useRecentSiteSuggestions"]?.toBoolean() ?: false,
                        showHourTrends = sMap["showHourTrends"]?.toBoolean() ?: false,
                        detectOverlappingShifts = sMap["detectOverlappingShifts"]?.toBoolean() ?: false,
                        standardDayHours = sMap["standardDayHours"]?.toFloatOrNull() ?: 8f,
                        ptoStandardHours = sMap["ptoStandardHours"]?.toFloatOrNull() ?: 8f,
                        holidayStandardHours = sMap["holidayStandardHours"]?.toFloatOrNull() ?: 8f,
                        sickStandardHours = sMap["sickStandardHours"]?.toFloatOrNull() ?: 8f,
                        bereavementStandardHours = sMap["bereavementStandardHours"]?.toFloatOrNull() ?: 8f,
                        showLeaveAsDays = sMap["showLeaveAsDays"]?.toBoolean() ?: false,
                        showReportTitle = sMap["showReportTitle"]?.toBoolean() ?: true,
                        reportTitle = sMap["reportTitle"] ?: "Timesheet Report",
                        userSignature = if (sMap["userSignatureIsNull"] == "true") null else sMap["userSignature"]?.takeIf { it.isNotEmpty() }
                            ?: sMap.entries.filter { it.key.startsWith("userSignaturePart_") }
                                .sortedBy { it.key.substringAfterLast('_').toInt() }
                                .joinToString("") { it.value }.takeIf { it.isNotEmpty() || sMap["userSignatureIsNull"] == "false" },
                        workShiftColor = sMap["workShiftColor"]?.toLongOrNull() ?: 0xFFE0E0E0,
                        ptoShiftColor = sMap["ptoShiftColor"]?.toLongOrNull() ?: 0xFFC8E6C9,
                        holidayShiftColor = sMap["holidayShiftColor"]?.toLongOrNull() ?: 0xFFBBDEFB,
                        sickShiftColor = sMap["sickShiftColor"]?.toLongOrNull() ?: 0xFFFFCDD2,
                        bereavementShiftColor = sMap["bereavementShiftColor"]?.toLongOrNull() ?: 0xFFF8BBD0,
                        overtimeThresholdEnabled = sMap["overtimeEnabled"]?.toBoolean() ?: false,
                        weeklyOvertimeHours = sMap["weeklyOT"]?.toFloatOrNull() ?: 40f,
                        overtimeMultiplier = sMap["otMultiplier"]?.toFloatOrNull() ?: 1.5f,
                        nightShiftRateEnabled = sMap["nightShiftEnabled"]?.toBoolean() ?: false,
                        hourlyAllowanceLabel = sMap["hourlyAllowanceLabel"] ?: "Hourly allowance",
                        hourlyAllowanceRate = sMap["hourlyAllowanceRate"]?.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0f,
                        toolAllowanceAmount = sMap["toolAllowanceAmount"]?.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0f,
                        toolAllowanceBasis = runCatching { ToolAllowanceBasis.valueOf(sMap["toolAllowanceBasis"] ?: "PER_WORK_WEEK") }.getOrDefault(ToolAllowanceBasis.PER_WORK_WEEK),
                        nightShiftAllowanceAmount = sMap["nightAllowance"]?.toFloatOrNull() ?: 30f,
                        callOutMinimumHours = sMap["callOutMin"]?.toFloatOrNull() ?: 3f,
                        liveModeEnabled = sMap["liveModeEnabled"]?.toBoolean() ?: false,
                        defaultNotes = sMap["defaultNotes"] ?: "",
                        defaultSiteId = sMap["defaultSiteId"] ?: "",
                        useDefaultNotes = sMap["useDefaultNotes"]?.toBooleanStrictOrNull() ?: false,
                        useDefaultSiteId = sMap["useDefaultSiteId"]?.toBooleanStrictOrNull() ?: false,
                        showEarnings = sMap["showEarnings"]?.toBooleanStrictOrNull() ?: false,
                        dailyOvertimeHours = sMap["dailyOvertimeHours"]?.toFloatOrNull() ?: 8.0f,
                        callOutRoundingEnabled = sMap["callOutRoundingEnabled"]?.toBooleanStrictOrNull() ?: false,
                        entryShowMealExpense = sMap["entryShowMealExpense"]?.toBooleanStrictOrNull() ?: false,
                        entryShowNightAllowance = sMap["entryShowNightAllowance"]?.toBooleanStrictOrNull() ?: false,
                        entryShowCallOut = sMap["entryShowCallOut"]?.toBooleanStrictOrNull() ?: false,
                        liveShiftActiveStatus = sMap["liveShiftActiveStatus"]?.let { LiveStatus.valueOf(it) } ?: LiveStatus.OFF_DUTY,
                        liveShiftStartTime = sMap["liveShiftStartTime"]?.toLongOrNull() ?: 0L,
                        liveShiftLastStatusChangeTime = sMap["liveShiftLastStatusChangeTime"]?.toLongOrNull() ?: 0L,
                        liveShiftAccumulatedBreakMs = sMap["liveShiftAccumulatedBreakMs"]?.toLongOrNull() ?: 0L,
                        liveShiftIsCallOut = sMap["liveShiftIsCallOut"]?.toBooleanStrictOrNull() ?: false,
                        liveShiftHasMealAllowance = sMap["liveShiftHasMealAllowance"]?.toBooleanStrictOrNull() ?: false,
                        liveShiftNotes = sMap["liveShiftNotes"] ?: ""
                    )
                }
            }

        }
        require(comments.map { it.periodId }.distinct().size == comments.size) { "Duplicate comment IDs" }
        require(shifts.map { it.id }.filter { it != 0L }.distinct().size == shifts.count { it.id != 0L }) { "Duplicate shift IDs" }

        return Triple(shifts, comments, settings)
    }

    private fun getCellValueAsString(cell: Cell?, evaluator: FormulaEvaluator): String {
        if (cell == null) return ""
        try {
            val cellType = if (cell.cellType == CellType.FORMULA) evaluator.evaluate(cell).cellType else cell.cellType
            return when (cellType) {
                CellType.STRING -> cell.stringCellValue
                CellType.NUMERIC -> {
                    if (DateUtil.isCellDateFormatted(cell)) {
                        val d = cell.dateCellValue
                        val calendar = Calendar.getInstance()
                        calendar.time = d
                        if (calendar.get(Calendar.YEAR) < 1901) {
                            timeFormatter.format(d.toInstant().atZone(zoneId).toLocalTime())
                        } else {
                            dateFormatter.format(d.toInstant().atZone(zoneId).toLocalDate())
                        }
                    } else {
                        val num = cell.numericCellValue
                        if (num == num.toLong().toDouble()) num.toLong().toString() else num.toString()
                    }
                }
                CellType.BOOLEAN -> cell.booleanCellValue.toString()
                else -> ""
            }
        } catch (e: Exception) {
            return try { cell.toString() } catch(e: Exception) { "" }
        }
    }
}
