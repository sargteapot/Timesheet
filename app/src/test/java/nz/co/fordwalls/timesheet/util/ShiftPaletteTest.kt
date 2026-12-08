package nz.co.fordwalls.timesheet.util

import nz.co.fordwalls.timesheet.data.model.*
import org.junit.Assert.assertEquals
import org.junit.Test

class ShiftPaletteTest {
    @Test fun legacyDefaultsUpgradeButCustomColoursRemain() {
        val custom = 0xFF00838F
        for (type in ShiftType.entries) {
            assertEquals(ShiftPalette.default(type), ShiftPalette.resolve(type, ShiftPalette.legacyDefault(type)))
            assertEquals(custom, ShiftPalette.resolve(type, custom))
        }
        assertEquals(5, ShiftType.entries.map { ShiftPalette.default(it) }.distinct().size)
    }
    @Test fun workedHolidayUsesHolidayColourWithoutChangingWorkType() {
        val worked = ShiftEntry(date = 0, startTime = 0, endTime = 0, isPublicHoliday = true)
        val leave = worked.copy(shiftType = ShiftType.PUBLIC_HOLIDAY, isPublicHoliday = false)
        assertEquals(ShiftType.PUBLIC_HOLIDAY, ShiftPalette.displayType(worked))
        assertEquals(ShiftType.WORK, worked.shiftType)
        assertEquals("PUBLIC HOLIDAY · WORKED", ShiftPalette.label(worked))
        assertEquals("PUBLIC HOLIDAY · LEAVE", ShiftPalette.label(leave))
    }
}
