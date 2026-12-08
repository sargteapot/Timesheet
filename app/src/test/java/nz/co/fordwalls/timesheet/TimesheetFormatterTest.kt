package nz.co.fordwalls.timesheet

import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.util.TimesheetFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class TimesheetFormatterTest {

    private val formatter = TimesheetFormatter()
    private val zoneId = ZoneId.systemDefault()

    @Test
    fun testFormatDurationExtended() {
        val duration = Duration.ofHours(73)
        assertEquals("73:00:00", formatter.formatDurationExtended(duration))
    }

    @Test
    fun weeklyOvertimeResetsEachWeek() {
        val first = LocalDate.of(2026, 5, 11)
        val shifts = (0..1).flatMap { week ->
            (0..4).map { day ->
                val date = first.plusWeeks(week.toLong()).plusDays(day.toLong())
                ShiftEntry(date = date.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    startTime = date.atTime(6, 0).atZone(zoneId).toInstant().toEpochMilli(),
                    endTime = date.atTime(14, 0).atZone(zoneId).toInstant().toEpochMilli())
            }
        }
        val result = formatter.calculateDetailedPay(shifts, nz.co.fordwalls.timesheet.data.model.UserSettings(
            hourlyRate = 30f, overtimeThresholdEnabled = true, weeklyOvertimeHours = 40f))
        assertEquals(2400.0, result.first, 0.001)
        assertEquals(80.0, result.second, 0.001)
        assertEquals(0.0, result.third, 0.001)
    }

    @Test
    fun excessiveBreakNeverCreatesNegativeHours() {
        val start = LocalDate.of(2026, 5, 11).atTime(8, 0).atZone(zoneId).toInstant().toEpochMilli()
        val shift = ShiftEntry(date = start, startTime = start, endTime = start + 3600000L, unpaidBreakMinutes = 120)
        assertEquals(Duration.ZERO, formatter.calculateShiftDuration(shift))
    }

    @Test
    fun additionalAllowancesExcludeLeaveAndCallOutTopUps() {
        val day = LocalDate.of(2026, 5, 11)
        val start = day.atTime(8, 0).atZone(zoneId).toInstant().toEpochMilli()
        val shift = ShiftEntry(date = day.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            startTime = start, endTime = start + 3600000L, callOutRounded = true)
        val leave = shift.copy(shiftType = nz.co.fordwalls.timesheet.data.model.ShiftType.PTO)
        val settings = nz.co.fordwalls.timesheet.data.model.UserSettings(hourlyRate = 25f,
            hourlyAllowanceRate = 0.5f, toolAllowanceAmount = 10f,
            toolAllowanceBasis = nz.co.fordwalls.timesheet.data.model.ToolAllowanceBasis.PER_WORK_DAY)
        val result = formatter.calculateAdditionalAllowances(listOf(shift, leave), settings)
        assertEquals(0.5, result.first, 0.001)
        assertEquals(10.0, result.second, 0.001)
        assertEquals(285.5, formatter.calculateDetailedPay(listOf(shift, leave), settings).first, 0.001)
    }

    @Test
    fun datedPayUsesHistoricalRatesAndFlagsUncoveredEntries() {
        val first = LocalDate.of(2026, 5, 11)
        fun shift(day: LocalDate): ShiftEntry {
            val start = day.atTime(8, 0).atZone(zoneId).toInstant().toEpochMilli()
            return ShiftEntry(date = day.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                startTime = start, endTime = start + 28800000L)
        }
        val rates = listOf(nz.co.fordwalls.timesheet.data.model.PayRate(first, 20f, 0.5f),
            nz.co.fordwalls.timesheet.data.model.PayRate(first.plusDays(1), 30f, 1f))
        val settings = nz.co.fordwalls.timesheet.data.model.UserSettings(hourlyRate = 99f, payRateHistory = rates)
        val shifts = listOf(shift(first.minusDays(1)), shift(first), shift(first.plusDays(1)))
        assertEquals(412.0, formatter.calculateDetailedPay(shifts, settings).first, 0.001)
        assertTrue(formatter.payCoverageNote(shifts, settings)!!.contains("1 entries"))
        assertEquals(rates, nz.co.fordwalls.timesheet.data.model.PayRateHistory.decode(
            nz.co.fordwalls.timesheet.data.model.PayRateHistory.encode(rates)))
    }

    @Test
    fun testFormatPlaintext() {
        val date = LocalDate.of(2026, 5, 12)
        val startTime = date.atTime(6, 30).atZone(zoneId).toInstant().toEpochMilli()
        val endTime = date.atTime(20, 0).atZone(zoneId).toInstant().toEpochMilli()
        
        val shifts = listOf(
            ShiftEntry(
                date = date.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                startTime = startTime,
                endTime = endTime,
                unpaidBreakMinutes = 60
            )
        )

        val output = formatter.formatPlaintext(
            userName = "Jesse Walls",
            range = LocalDate.of(2026, 5, 12) to LocalDate.of(2026, 5, 18),
            shifts = shifts,
            comments = "Some notes"
        )

        println(output)
        
        assertTrue(output.contains("Name: Jesse Walls"))
        assertTrue(output.contains("Last day of pay: 18 May 2026"))
        assertTrue(output.contains("Tue\t12-May"))
        assertTrue(output.contains("12-May"))
        assertTrue(output.contains("6:30"))
        assertTrue(output.contains("20:00"))
        assertTrue(output.contains("1:00"))
        assertTrue(output.contains("6:30\t20:00\t1:00\t12:30\n"))
        assertTrue(output.contains("Total Hours (HH:MM:SS):\t12:30:00"))
        assertTrue(output.contains("Comments: Some notes"))
    }
}
