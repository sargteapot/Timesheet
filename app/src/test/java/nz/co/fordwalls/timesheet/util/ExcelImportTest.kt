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
    fun exactRoundTripIncludesOvernightAndAllSettings() {
        val overnight = shift.copy(
            equipmentId = "fleet-test", isPublicHoliday = true,
            endTime = shift.endTime + 86400000L + 1234L,
            totalHoursOverride = 9.5f, nightShiftAllowance = true,
            callOutRounded = true, isLive = true, expenseAmount = 20f
        )
        val settings = UserSettings(
            defaultSiteId = "fleet-test", defaultNotes = "default",
            useDefaultSiteId = true, useDefaultNotes = true,
            dailyOvertimeHours = 10f, callOutRoundingEnabled = true,
            liveShiftActiveStatus = LiveStatus.REST, liveShiftStartTime = 123456789L,
            liveShiftLastStatusChangeTime = 123456999L, liveShiftAccumulatedBreakMs = 210L,
            liveShiftNotes = "live note", liveShiftIsCallOut = true,
            liveShiftHasMealAllowance = true, entryShowMealExpense = true,
            entryShowNightAllowance = true, entryShowCallOut = true
        )
        val bytes = manager.createVerifiedBackup(listOf(overnight), emptyList(), settings)
        val restored = manager.importFromExcelFull(ByteArrayInputStream(bytes))
        assertEquals(listOf(overnight), restored.first)
        assertEquals(settings, restored.third)
    }

    @Test
    fun legacyWorkbookStillImportsAndMalformedRowsAreRejected() {
        val bytes = manager.createVerifiedBackup(listOf(shift), emptyList(), UserSettings())
        val legacy = java.io.ByteArrayOutputStream()
        XSSFWorkbook(ByteArrayInputStream(bytes)).use { book ->
            val sheet = book.getSheet("Shifts")
            for (row in sheet) {
                for (index in 12..17) row.getCell(index)?.let { row.removeCell(it) }
            }
            book.write(legacy)
        }
        assertEquals(listOf(shift), manager.importFromExcelFull(ByteArrayInputStream(legacy.toByteArray())).first)
        val broken = java.io.ByteArrayOutputStream()
        XSSFWorkbook(ByteArrayInputStream(bytes)).use { book ->
            book.getSheet("Shifts").getRow(1).getCell(1).setCellValue("not-a-date")
            book.write(broken)
        }
        try {
            manager.importFromExcelFull(ByteArrayInputStream(broken.toByteArray()))
            fail("Malformed shift must not be accepted")
        } catch (expected: IllegalArgumentException) {
            // Expected.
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
