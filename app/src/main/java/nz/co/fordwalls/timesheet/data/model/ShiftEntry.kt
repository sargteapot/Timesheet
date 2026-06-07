package nz.co.fordwalls.timesheet.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ShiftType {
    WORK, PTO, PUBLIC_HOLIDAY, SICK_LEAVE, BEREAVEMENT_LEAVE
}

@Entity(tableName = "shifts")
data class ShiftEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long, // Epoch millis at start of day
    val startTime: Long, // Epoch millis
    val endTime: Long, // Epoch millis
    val unpaidBreakMinutes: Int = 0,
    val equipmentId: String? = null,
    val notes: String = "",
    val shiftType: ShiftType = ShiftType.WORK,
    val totalHoursOverride: Float? = null,
    val expenseAmount: Float = 0.0f,
    val nightShiftAllowance: Boolean = false,
    val callOutRounded: Boolean = false,
    val isLive: Boolean = false,
    val isPublicHoliday: Boolean = false
)
