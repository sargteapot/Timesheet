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
