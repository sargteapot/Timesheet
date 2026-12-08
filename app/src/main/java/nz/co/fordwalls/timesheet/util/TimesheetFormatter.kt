package nz.co.fordwalls.timesheet.util

import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.data.model.UserSettings
import nz.co.fordwalls.timesheet.data.model.PayRateHistory
import nz.co.fordwalls.timesheet.data.model.ToolAllowanceBasis
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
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
        
        if (showEarnings && (hourlyRate != null || settings?.payRateHistory?.isNotEmpty() == true)) {
            val (totalPay, regHours, otHours) = calculateDetailedPay(shifts, settings ?: UserSettings(hourlyRate = hourlyRate))
            sb.append(earningsSummary(totalPay, shifts, settings ?: UserSettings(hourlyRate = hourlyRate)) + "\n")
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
            val minMinutes = ((profileFor(shift, settings)?.callOutMinimumHours ?: settings.callOutMinimumHours) * 60).toLong()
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
    private fun dateOf(shift: ShiftEntry): LocalDate =
        Instant.ofEpochMilli(shift.date).atZone(zoneId).toLocalDate()

    private fun weekOf(date: LocalDate, settings: UserSettings): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.valueOf(settings.weekStartDay.name)))

    private fun profileFor(shift: ShiftEntry, settings: UserSettings): UserSettings? =
        if (settings.payRateHistory.isEmpty()) settings
        else PayRateHistory.at(settings.payRateHistory, dateOf(shift))?.applyTo(settings)

    fun payCoverageNote(shifts: List<ShiftEntry>, settings: UserSettings): String? {
        val completed = shifts.filter { !it.isLive }
        if (completed.isEmpty()) return null
        if (settings.payRateHistory.isEmpty()) return "Current rates only; add dated pay history"
        val missing = completed.count { profileFor(it, settings) == null }
        return if (missing > 0) "Partial estimate: $missing entries have no dated rate" else null
    }

    fun earningsSummary(pay: Double, shifts: List<ShiftEntry>, settings: UserSettings): String {
        val note = payCoverageNote(shifts, settings)
        val label = if (settings.payRateHistory.isNotEmpty() && note != null) "Known earnings" else "Estimated earnings"
        return "$label: $" + String.format(Locale.ENGLISH, "%.2f", pay) + (note?.let { " ($it)" } ?: "")
    }

    private fun ordered(shifts: List<ShiftEntry>) = shifts.filter { !it.isLive }
        .sortedWith(compareBy<ShiftEntry> { it.date }.thenBy { it.startTime }.thenBy { it.id })

    fun calculateAdditionalAllowances(shifts: List<ShiftEntry>, settings: UserSettings): Pair<Double, Double> {
        var extra = 0.0
        var tools = 0.0
        val paidDays = mutableSetOf<LocalDate>()
        val paidWeeks = mutableSetOf<LocalDate>()
        for (shift in ordered(shifts)) {
            if (shift.shiftType != ShiftType.WORK) continue
            val profile = profileFor(shift, settings) ?: continue
            val hours = calculateShiftDuration(shift.copy(callOutRounded = false), profile).toMinutes() / 60.0
            if (hours <= 0) continue
            val day = dateOf(shift)
            extra += hours * profile.hourlyAllowanceRate
            if (profile.toolAllowanceAmount > 0f) {
                tools += when (profile.toolAllowanceBasis) {
                    ToolAllowanceBasis.PER_HOUR -> hours * profile.toolAllowanceAmount
                    ToolAllowanceBasis.PER_WORK_DAY -> if (paidDays.add(day)) profile.toolAllowanceAmount.toDouble() else 0.0
                    ToolAllowanceBasis.PER_WORK_WEEK -> if (paidWeeks.add(weekOf(day, settings))) profile.toolAllowanceAmount.toDouble() else 0.0
                }
            }
        }
        return extra to tools
    }

    fun calculateDetailedPay(shifts: List<ShiftEntry>, settings: UserSettings): Triple<Double, Double, Double> {
        var pay = 0.0
        var regHours = 0.0
        var otHours = 0.0
        val weeklyHours = mutableMapOf<LocalDate, Double>()
        for (shift in ordered(shifts)) {
            val profile = profileFor(shift, settings)
            val hours = calculateShiftDuration(shift, profile ?: settings).toMinutes() / 60.0
            val week = weekOf(dateOf(shift), settings)
            val previous = weeklyHours[week] ?: 0.0
            weeklyHours[week] = previous + hours
            val regular = if (profile?.overtimeThresholdEnabled == true)
                hours.coerceAtMost((profile.weeklyOvertimeHours.toDouble() - previous).coerceAtLeast(0.0))
                else hours
            val overtime = hours - regular
            regHours += regular
            otHours += overtime
            pay += shift.expenseAmount.toDouble()
            if (profile != null) {
                val rate = profile.hourlyRate?.toDouble() ?: 0.0
                pay += regular * rate + overtime * rate * profile.overtimeMultiplier
                if (shift.nightShiftAllowance) pay += profile.nightShiftAllowanceAmount
            }
        }
        val (hourlyAddition, toolAddition) = calculateAdditionalAllowances(shifts, settings)
        return Triple(pay + hourlyAddition + toolAddition, regHours, otHours)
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
