package nz.co.fordwalls.timesheet.util

import android.content.Context
import io.mockk.mockk
import nz.co.fordwalls.timesheet.data.model.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.OutputStream
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

class ExcelImportTest {
    private val manager = ExcelBackupManager(mockk<Context>(relaxed = true))
    private val zone = ZoneId.systemDefault()
    private val date = LocalDate.of(2026, 5, 19)
    private val shift = ShiftEntry(
        id = 7,
        date = date.atStartOfDay(zone).toInstant().toEpochMilli(),
        startTime = date.atTime(6, 30).atZone(zone).toInstant().toEpochMilli(),
        endTime = date.atTime(20, 0).atZone(zone).toInstant().toEpochMilli(),
        unpaidBreakMinutes = 60,
        notes = "Test shift"
    )

    @Test
    fun backupContainsAllRowsAndRestoresSupportedFields() {
        val comments = listOf(PeriodComment("week", "Test comment"))
        val bytes = manager.createVerifiedBackup(listOf(shift, shift.copy(id = 8)), comments, UserSettings(userName = "Test", userSignature = "small-signature"))
        assertTrue(bytes.isNotEmpty())
        val (shifts, restoredComments, settings) = manager.importFromExcelFull(ByteArrayInputStream(bytes))
        assertEquals(2, shifts.size)
        assertEquals(shift.startTime, shifts.first().startTime)
        assertEquals(shift.endTime, shifts.first().endTime)
        assertEquals(60, shifts.first().unpaidBreakMinutes)
        assertEquals(comments, restoredComments)
        assertEquals("Test", settings?.userName)
        assertEquals("small-signature", settings?.userSignature)
    }

    @Test
    fun largeSignatureDoesNotCreateEmptyBackup() {
        val signature = "abcdefgh01234567".repeat(5000)
        val bytes = manager.createVerifiedBackup(listOf(shift), emptyList(), UserSettings(userSignature = signature))
        val (shifts, _, settings) = manager.importFromExcelFull(ByteArrayInputStream(bytes))
        assertEquals(1, shifts.size)
        assertEquals(signature, settings?.userSignature)
    }

    @Test
    fun backupWithNoShiftsStillContainsWorkbook() {
        val bytes = manager.createVerifiedBackup(emptyList(), emptyList(), UserSettings())
        XSSFWorkbook(ByteArrayInputStream(bytes)).use {
            assertEquals(0, it.getSheet("Shifts").lastRowNum)
            assertNotNull(it.getSheet("Settings"))
        }
    }

    @Test
    fun outputFailureIsNotSilentlySwallowed() {
        val failing = object : OutputStream() {
            override fun write(b: Int) { throw IOException("Simulated write failure") }
        }
        try {
            manager.exportToExcel(listOf(shift), emptyList(), UserSettings(), failing)
            fail("Export should throw when writing fails")
        } catch (expected: Exception) {
            // POI may wrap the IOException.
        }
    }
}
