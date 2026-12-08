package nz.co.fordwalls.timesheet.data.model

/** The old per-type defaults are upgraded at display time; custom values remain stored. */
object ShiftPalette {
    const val WORK = 0xFF90A4AE
    const val PTO = 0xFF43A047
    const val HOLIDAY = 0xFFFFB300
    const val SICK = 0xFFE53935
    const val BEREAVEMENT = 0xFFAB47BC

    fun legacyDefault(type: ShiftType): Long = when (type) {
        ShiftType.WORK -> 0xFFE0E0E0
        ShiftType.PTO -> 0xFFC8E6C9
        ShiftType.PUBLIC_HOLIDAY -> 0xFFBBDEFB
        ShiftType.SICK_LEAVE -> 0xFFFFCDD2
        ShiftType.BEREAVEMENT_LEAVE -> 0xFFF8BBD0
    }
    fun default(type: ShiftType): Long = when (type) {
        ShiftType.WORK -> WORK
        ShiftType.PTO -> PTO
        ShiftType.PUBLIC_HOLIDAY -> HOLIDAY
        ShiftType.SICK_LEAVE -> SICK
        ShiftType.BEREAVEMENT_LEAVE -> BEREAVEMENT
    }
    fun resolve(type: ShiftType, stored: Long): Long =
        if (stored == legacyDefault(type)) default(type) else stored

    fun displayType(shift: ShiftEntry): ShiftType =
        if (shift.shiftType == ShiftType.WORK && shift.isPublicHoliday) ShiftType.PUBLIC_HOLIDAY else shift.shiftType

    fun storedColor(type: ShiftType, settings: UserSettings): Long = when (type) {
        ShiftType.WORK -> settings.workShiftColor
        ShiftType.PTO -> settings.ptoShiftColor
        ShiftType.PUBLIC_HOLIDAY -> settings.holidayShiftColor
        ShiftType.SICK_LEAVE -> settings.sickShiftColor
        ShiftType.BEREAVEMENT_LEAVE -> settings.bereavementShiftColor
    }
    fun label(shift: ShiftEntry): String = when (shift.shiftType) {
        ShiftType.WORK -> if (shift.isPublicHoliday) "PUBLIC HOLIDAY · WORKED" else "WORK"
        ShiftType.PTO -> "PAID TIME OFF"
        ShiftType.PUBLIC_HOLIDAY -> "PUBLIC HOLIDAY · LEAVE"
        ShiftType.SICK_LEAVE -> "SICK LEAVE"
        ShiftType.BEREAVEMENT_LEAVE -> "BEREAVEMENT LEAVE"
    }
}
