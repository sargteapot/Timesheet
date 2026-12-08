package nz.co.fordwalls.timesheet.util

import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.data.model.UserSettings
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

class TimesheetFormatter {

    private val dayFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    private val dateFormatter = DateTimeFormatter.ofPattern("dd-MMM", Locale.ENGLISH)
    private val headerDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val zoneId = ZoneId.systemDefault()

    fun formatPlaintext(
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
        comments: String = "",
        settings: UserSettings? = null
    ): String {
        val timeFormatter = DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm a", Locale.ENGLISH)
        val sb = StringBuilder()
        
        // Header
        sb.append("Name: $userName\n")
        
        if (showPeriod) {
            sb.append("Period: ${range.first.format(headerDateFormatter)} - ${range.second.format(headerDateFormatter)}\n")
        }
        
        if (showLastDayOfPay) {
            sb.append("Last day of pay: ${range.second.format(headerDateFormatter)}\n")
        }
        
        if (showEarnings && hourlyRate != null) {
            val (totalPay, regHours, otHours) = calculateDetailedPay(shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            sb.append("Estimated Earnings: $${String.format("%.2f", totalPay)} (@ $${String.format("%.2f", hourlyRate.toDouble())}/hr)\n")
            val (extra, tools) = calculateAdditionalAllowances(shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            if (extra > 0) sb.append("   ${settings?.hourlyAllowanceLabel ?: "Hourly allowance"}: $${String.format("%.2f", extra)}\n")
            if (tools > 0) sb.append("   Tool allowance: $${String.format("%.2f", tools)}\n")
            if (otHours > 0) {
                sb.append("   (Reg: ${String.format("%.2f", regHours)}h, OT: ${String.format("%.2f", otHours)}h)\n")
            }
        }
        
        sb.append("\n")
        
        val headers = mutableListOf("Day", "Date")
        if (showSiteId) headers.add("Site ID")
        headers.addAll(listOf("Start", "Finish", "Break", "Total"))
        
        sb.append(headers.joinToString("\t") + "\n")
        sb.append("-".repeat(80) + "\n")

        var totalDuration = Duration.ZERO

        shifts.forEach { shift ->
            val date = Instant.ofEpochMilli(shift.date).atZone(zoneId)
            
            val duration = calculateShiftDuration(shift, settings)
            if (shift.shiftType == ShiftType.WORK) {
                totalDuration = totalDuration.plus(duration)
            }

            val row = mutableListOf<String>()
            row.add(dayFormatter.format(date))
            row.add(dateFormatter.format(date))

            if (showSiteId) {
                row.add(shift.equipmentId ?: "")
            }
            
            if (shift.shiftType == ShiftType.WORK) {
                val start = Instant.ofEpochMilli(shift.startTime).atZone(zoneId)
                val end = Instant.ofEpochMilli(shift.endTime).atZone(zoneId)
                var startText = timeFormatter.format(start)
                if (shift.isPublicHoliday) startText += " (PH)"
                row.add(startText)
                row.add(timeFormatter.format(end))
                row.add(formatMinutesAsTime(shift.unpaidBreakMinutes))
            } else {
                row.add(shift.shiftType.name)
                row.add("-")
                row.add("0:00")
            }
            
            row.add(formatDuration(duration))
            sb.append(row.joinToString("\t") + "\n")
            
            if (showNotes && shift.notes.isNotEmpty()) {
                sb.append("\tNotes: ${shift.notes}\n")
            }
        }

        sb.append("-".repeat(80) + "\n")
        sb.append("Total Hours (HH:MM:SS):\t${formatDurationExtended(totalDuration)}\n")
        
        if (comments.isNotEmpty()) {
            sb.append("\nComments: $comments\n")
        }

        return sb.toString()
    }

    fun calculateShiftDuration(shift: ShiftEntry, settings: UserSettings? = null): Duration {
        if (shift.shiftType != ShiftType.WORK) {
            val defaultHours = when (shift.shiftType) {
                ShiftType.PTO -> settings?.ptoStandardHours ?: 8.0f
                ShiftType.PUBLIC_HOLIDAY -> settings?.holidayStandardHours ?: 8.0f
                ShiftType.SICK_LEAVE -> settings?.sickStandardHours ?: 8.0f
                ShiftType.BEREAVEMENT_LEAVE -> settings?.bereavementStandardHours ?: 8.0f
                else -> settings?.standardDayHours ?: 8.0f
            }
            return Duration.ofMinutes(((shift.totalHoursOverride ?: defaultHours) * 60).toLong())
        }

        val start = Instant.ofEpochMilli(shift.startTime)
        var end = Instant.ofEpochMilli(shift.endTime)
        if (end.isBefore(start)) {
            end = end.atZone(zoneId).plusDays(1).toInstant()
        }

        var duration = Duration.between(start, end).minusMinutes(shift.unpaidBreakMinutes.coerceAtLeast(0).toLong())
        if (duration.isNegative) duration = Duration.ZERO

        // Handle Call-Out rounding if applicable
        if (shift.callOutRounded && settings != null) {
            val minMinutes = (settings.callOutMinimumHours * 60).toLong()
            if (duration.toMinutes() < minMinutes) {
                duration = Duration.ofMinutes(minMinutes)
            }
        }

        return duration
    }

    /**
     * Calculates total pay, regular hours, and overtime hours.
     * Triple(TotalPay, RegularHours, OvertimeHours)
     */
    fun calculateAdditionalAllowances(shifts: List<ShiftEntry>, settings: UserSettings): Pair<Double, Double> {
        val work = shifts.filter { it.shiftType == ShiftType.WORK && !it.isLive }
            .filter { !calculateShiftDuration(it.copy(callOutRounded = false), settings).isZero }
        val hours = work.sumOf { calculateShiftDuration(it.copy(callOutRounded = false), settings).toMinutes() } / 60.0
        val days = work.map { Instant.ofEpochMilli(it.date).atZone(zoneId).toLocalDate() }.distinct()
        val weekStart = java.time.DayOfWeek.valueOf(settings.weekStartDay.name)
        val weeks = days.map { it.with(java.time.temporal.TemporalAdjusters.previousOrSame(weekStart)) }.distinct().size
        val units = when (settings.toolAllowanceBasis) {
            nz.co.fordwalls.timesheet.data.model.ToolAllowanceBasis.PER_HOUR -> hours
            nz.co.fordwalls.timesheet.data.model.ToolAllowanceBasis.PER_WORK_DAY -> days.size.toDouble()
            nz.co.fordwalls.timesheet.data.model.ToolAllowanceBasis.PER_WORK_WEEK -> weeks.toDouble()
        }
        return hours * settings.hourlyAllowanceRate.toDouble() to units * settings.toolAllowanceAmount.toDouble()
    }

    fun calculateDetailedPay(shifts: List<ShiftEntry>, settings: UserSettings): Triple<Double, Double, Double> {
        val baseRate = settings.hourlyRate?.toDouble() ?: 0.0
        var totalMinutes = 0L
        var totalExpenses = 0.0
        var totalAllowances = 0.0

        shifts.forEach { shift ->
            val dur = calculateShiftDuration(shift, settings)
            totalMinutes += dur.toMinutes()
            totalExpenses += shift.expenseAmount.toDouble()
            if (shift.nightShiftAllowance) {
                totalAllowances += settings.nightShiftAllowanceAmount.toDouble()
            }
        }

        val totalHours = totalMinutes / 60.0
        var regHours = totalHours
        var otHours = 0.0

        if (settings.overtimeThresholdEnabled) {
            val threshold = settings.weeklyOvertimeHours.toDouble().coerceAtLeast(0.0)
            val startDay = java.time.DayOfWeek.valueOf(settings.weekStartDay.name)
            val weeklyHours = shifts.groupBy {
                Instant.ofEpochMilli(it.date).atZone(zoneId).toLocalDate()
                    .with(java.time.temporal.TemporalAdjusters.previousOrSame(startDay))
            }.values.map { week -> week.sumOf { calculateShiftDuration(it, settings).toMinutes() } / 60.0 }
            otHours = weeklyHours.sumOf { (it - threshold).coerceAtLeast(0.0) }
            regHours = totalHours - otHours
        }

        val (hourlyAddition, toolAddition) = calculateAdditionalAllowances(shifts, settings)
        val pay = (regHours * baseRate) + (otHours * baseRate * settings.overtimeMultiplier.toDouble()) + totalExpenses + totalAllowances + hourlyAddition + toolAddition
        return Triple(pay, regHours, otHours)
    }

    fun formatMinutesAsTime(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return "$h:${m.toString().padStart(2, '0')}"
    }

    fun formatDuration(duration: Duration): String {
        val totalMinutes = duration.toMinutes()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return "$hours:${minutes.toString().padStart(2, '0')}"
    }

    fun formatDurationExtended(duration: Duration): String {
        val totalSeconds = duration.abs().seconds
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }
}
