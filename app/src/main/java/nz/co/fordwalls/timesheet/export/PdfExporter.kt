package nz.co.fordwalls.timesheet.export

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.util.Base64
import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.data.model.UserSettings
import nz.co.fordwalls.timesheet.util.TimesheetFormatter
import java.io.File
import java.io.FileOutputStream
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

class PdfExporter {

    private val dayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    private val dateFormatter = DateTimeFormatter.ofPattern("dd-MMM", Locale.ENGLISH)
    private val zoneId = ZoneId.systemDefault()
    private val formatter = TimesheetFormatter()

    fun exportToPdf(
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
        userSignature: String? = null,
        showSignatureLine: Boolean = false,
        settings: UserSettings? = null
    ) {
        val timeFormatter = DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm a", Locale.ENGLISH)
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint()

        var y = 50f
        val margin = 40f

        // Header
        if (showReportTitle) {
            paint.textSize = 14f
            paint.isFakeBoldText = true
            canvas.drawText(reportTitle, margin, y, paint)
            y += 30f
        }

        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Name: $userName", margin, y, paint)
        y += 15f
        
        if (showPeriod) {
            canvas.drawText("Period: ${range.first.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} - ${range.second.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}", margin, y, paint)
            y += 15f
        }
        
        if (showLastDayOfPay) {
            canvas.drawText("Last day of pay: ${range.second.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy"))}", margin, y, paint)
            y += 15f
        }

        if (showEarnings && (hourlyRate != null || settings?.payRateHistory?.isNotEmpty() == true)) {
            val (totalPay, regHours, otHours) = formatter.calculateDetailedPay(shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            canvas.drawText(formatter.earningsSummary(totalPay, shifts, settings ?: UserSettings(hourlyRate = hourlyRate)), margin, y, paint)
            y += 15f
            if (otHours > 0) {
                canvas.drawText("   (Reg: ${String.format("%.2f", regHours)}h, OT: ${String.format("%.2f", otHours)}h)", margin, y, paint)
                y += 15f
            }
        }
        
        y += 20f

        // Table Header
        paint.isFakeBoldText = true
        val headerList = mutableListOf("Day", "Date")
        if (showSiteId) headerList.add("Site ID")
        headerList.addAll(listOf("Start", "Finish", "Break", "Total"))

        val colWidths = mutableListOf(50f, 60f)
        if (showSiteId) colWidths.add(70f)
        colWidths.addAll(listOf(55f, 55f, 50f, 60f))

        var currentX = margin
        headerList.forEachIndexed { i, header ->
            canvas.drawText(header, currentX, y, paint)
            currentX += colWidths[i]
        }
        y += 10f
        canvas.drawLine(margin, y, margin + colWidths.sum(), y, paint)
        y += 15f

        // Data
        paint.isFakeBoldText = false
        var totalDuration = Duration.ZERO

        shifts.forEach { shift ->
            val date = Instant.ofEpochMilli(shift.date).atZone(zoneId)
            
            val duration = formatter.calculateShiftDuration(shift, settings)
            if (shift.shiftType == ShiftType.WORK) {
                totalDuration = totalDuration.plus(duration)
            }

            currentX = margin
            var colIdx = 0
            
            // Day & Date
            canvas.drawText(dayFormatter.format(date), currentX, y, paint)
            currentX += colWidths[colIdx++]
            canvas.drawText(dateFormatter.format(date), currentX, y, paint)
            currentX += colWidths[colIdx++]

            // Site ID
            if (showSiteId) {
                canvas.drawText(shift.equipmentId ?: "", currentX, y, paint)
                currentX += colWidths[colIdx++]
            }
            
            // Times
            if (shift.shiftType == ShiftType.WORK) {
                val startT = Instant.ofEpochMilli(shift.startTime).atZone(zoneId).toLocalTime()
                val endT = Instant.ofEpochMilli(shift.endTime).atZone(zoneId).toLocalTime()
                
                var workLabel = timeFormatter.format(startT)
                if (shift.callOutRounded) workLabel += " (C/O)"
                if (shift.isPublicHoliday) workLabel += " (PH)"
                
                canvas.drawText(workLabel, currentX, y, paint)
                currentX += colWidths[colIdx++]
                canvas.drawText(timeFormatter.format(endT), currentX, y, paint)
                currentX += colWidths[colIdx++]
                canvas.drawText(formatMinutesAsTime(shift.unpaidBreakMinutes), currentX, y, paint)
                currentX += colWidths[colIdx++]
            } else {
                val label = when (shift.shiftType) {
                    ShiftType.PTO -> "PTO"
                    ShiftType.PUBLIC_HOLIDAY -> "Holiday"
                    ShiftType.SICK_LEAVE -> "Sick"
                    ShiftType.BEREAVEMENT_LEAVE -> "Bereave"
                    else -> ""
                }
                canvas.drawText(label, currentX, y, paint)
                currentX += colWidths[colIdx++] + colWidths[colIdx++] + colWidths[colIdx++]
            }
            
            // Total
            canvas.drawText(formatter.formatDuration(duration), currentX, y, paint)
            y += 15f

            // Notes as a new row
            if (showNotes && shift.notes.isNotEmpty()) {
                paint.textSize = 8f
                paint.color = Color.DKGRAY
                val noteText = "Notes: " + if (shift.notes.length > 100) shift.notes.take(97) + "..." else shift.notes
                canvas.drawText(noteText, margin + 10, y, paint)
                paint.textSize = 10f
                paint.color = Color.BLACK
                y += 12f
            }
        }

        y += 25f
        paint.isFakeBoldText = true
        canvas.drawText("Total Hours (HH:MM:SS): ${formatter.formatDurationExtended(totalDuration)}", margin, y, paint)
        y += 30f
        
        if (comments.isNotEmpty()) {
            paint.isFakeBoldText = false
            canvas.drawText("Period Comments:", margin, y, paint)
            y += 15f
            paint.textSize = 9f
            canvas.drawText(comments, margin + 10, y, paint)
            y += 30f
        }

        if (showSignatureLine) {
            val signatureLineY = 780f
            if (userSignature != null) {
                try {
                    val decodedString = Base64.decode(userSignature, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                    if (bitmap != null) {
                        val signWidth = 140f
                        val signHeight = (bitmap.height.toFloat() / bitmap.width.toFloat()) * signWidth
                        canvas.drawBitmap(bitmap, null, android.graphics.RectF(margin, signatureLineY - signHeight - 5f, margin + signWidth, signatureLineY - 5f), paint)
                    }
                } catch (e: Exception) {}
            }
            paint.strokeWidth = 1f
            canvas.drawLine(margin, signatureLineY, margin + 200, signatureLineY, paint)
            paint.isFakeBoldText = true
            canvas.drawText("Employee Signature", margin, signatureLineY + 15, paint)
            canvas.drawLine(margin + 250, signatureLineY, margin + 450, signatureLineY, paint)
            canvas.drawText("Supervisor Signature", margin + 250, signatureLineY + 15, paint)
        }

        document.finishPage(page)
        FileOutputStream(file).use {
            document.writeTo(it)
        }
        document.close()
    }

    private fun formatMinutesAsTime(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return "$h:${m.toString().padStart(2, '0')}"
    }
}
