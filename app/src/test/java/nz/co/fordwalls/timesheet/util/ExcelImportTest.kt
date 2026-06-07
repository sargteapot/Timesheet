package nz.co.fordwalls.timesheet.util

import android.content.Context
import android.util.Log
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import nz.co.fordwalls.timesheet.data.model.ShiftType
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId

class ExcelImportTest {

    private val context = mockk<Context>(relaxed = true)
    private val manager = ExcelBackupManager(context)
    private val zoneId = ZoneId.systemDefault()

    @Test
    fun testHeuristicHeaderDetection() {
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Sheet1")
        
        // Header at Row 3 (0-indexed)
        val headerRow = sheet.createRow(3)
        headerRow.createCell(3).setCellValue("Start")
        headerRow.createCell(4).setCellValue("Finish")
        headerRow.createCell(5).setCellValue("Break")
        headerRow.createCell(6).setCellValue("Site")
        
        // Data at Row 4
        val dataRow = sheet.createRow(4)
        dataRow.createCell(1).setCellValue("Tuesday")
        dataRow.createCell(2).setCellValue("19-May")
        dataRow.createCell(3).setCellValue("06:30")
        dataRow.createCell(4).setCellValue("20:00")
        dataRow.createCell(5).setCellValue("1:00")
        dataRow.createCell(6).setCellValue("S123")

        val outputStream = ByteArrayOutputStream()
        workbook.write(outputStream)
        val inputStream = ByteArrayInputStream(outputStream.toByteArray())
        
        val results = manager.importFromExcel(inputStream)
        
        assertEquals(1, results.size)
        val shift = results[0]
        val date = LocalDate.of(LocalDate.now().year, 5, 19)
        assertEquals(date.atStartOfDay(zoneId).toInstant().toEpochMilli(), shift.date)
        assertEquals("S123", shift.equipmentId)
        assertEquals(ShiftType.WORK, shift.shiftType)
        assertEquals(60, shift.unpaidBreakMinutes)
    }

    @Test
    fun testPTODetection() {
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Sheet1")
        
        val headerRow = sheet.createRow(0)
        headerRow.createCell(0).setCellValue("Date")
        headerRow.createCell(1).setCellValue("Start")
        
        val dataRow = sheet.createRow(1)
        dataRow.createCell(0).setCellValue("2026-05-20")
        dataRow.createCell(1).setCellValue("PTO")

        val outputStream = ByteArrayOutputStream()
        workbook.write(outputStream)
        val inputStream = ByteArrayInputStream(outputStream.toByteArray())
        
        val results = manager.importFromExcel(inputStream)
        
        println("Imported ${results.size} shifts")
        results.forEach { println("Shift: ${it.shiftType} on ${it.date}") }
        
        assertEquals(1, results.size)
        assertEquals(ShiftType.PTO, results[0].shiftType)
    }
}
