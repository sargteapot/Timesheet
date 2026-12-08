package nz.co.fordwalls.timesheet.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.data.model.UserSettings
import nz.co.fordwalls.timesheet.data.repository.ShiftRepository
import nz.co.fordwalls.timesheet.data.repository.UserPreferencesRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ShiftEntryViewModel(
    private val repository: ShiftRepository,
    private val userPrefs: UserPreferencesRepository,
    private val shiftId: Long?
) : ViewModel() {

    var date by mutableStateOf(LocalDate.now())
    var startTime by mutableStateOf(LocalTime.of(8, 0))
    var endTime by mutableStateOf(LocalTime.of(16, 30))
    var unpaidBreakMinutes by mutableStateOf("0")
    var equipmentId by mutableStateOf("")
    var notes by mutableStateOf("")
    var shiftType by mutableStateOf(ShiftType.WORK)
    var totalHours by mutableStateOf("8.0")
    var expenseAmount by mutableStateOf("0.0")
    var nightShiftAllowance by mutableStateOf(false)
    var callOutRounded by mutableStateOf(false)
    var isPublicHoliday by mutableStateOf(false)
    
    var hasConflict by mutableStateOf(false)

    val recentSiteIds: StateFlow<List<String>> = repository.getRecentSiteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val settings = userPrefs.userSettingsFlow.first()
            if (shiftId != null) {
                repository.getShiftById(shiftId)?.let { shift ->
                    val zoneId = ZoneId.systemDefault()
                    date = java.time.Instant.ofEpochMilli(shift.date).atZone(zoneId).toLocalDate()
                    startTime = java.time.Instant.ofEpochMilli(shift.startTime).atZone(zoneId).toLocalTime()
                    endTime = java.time.Instant.ofEpochMilli(shift.endTime).atZone(zoneId).toLocalTime()
                    unpaidBreakMinutes = shift.unpaidBreakMinutes.toString()
                    equipmentId = shift.equipmentId ?: ""
                    notes = shift.notes
                    shiftType = shift.shiftType
                    totalHours = (shift.totalHoursOverride ?: 8.0f).toString()
                    expenseAmount = shift.expenseAmount.toString()
                    nightShiftAllowance = shift.nightShiftAllowance
                    callOutRounded = shift.callOutRounded
                    isPublicHoliday = shift.isPublicHoliday
                }
            } else {
                // New shift defaults
                if (settings.useDefaultSiteId) equipmentId = settings.defaultSiteId
                if (settings.useDefaultNotes) notes = settings.defaultNotes
                
                // Set correct standard hours based on initial type (usually WORK)
                totalHours = when (shiftType) {
                    ShiftType.PTO -> settings.ptoStandardHours
                    ShiftType.PUBLIC_HOLIDAY -> settings.holidayStandardHours
                    ShiftType.SICK_LEAVE -> settings.sickStandardHours
                    ShiftType.BEREAVEMENT_LEAVE -> settings.bereavementStandardHours
                    else -> settings.standardDayHours
                }.toString()
            }
        }
    }

    fun onShiftTypeChanged(newType: ShiftType) {
        shiftType = newType
        if (newType != ShiftType.WORK) {
            // Apply standard hours default when switching to leave
            viewModelScope.launch {
                val settings = userPrefs.userSettingsFlow.first()
                totalHours = when (newType) {
                    ShiftType.PTO -> settings.ptoStandardHours
                    ShiftType.PUBLIC_HOLIDAY -> settings.holidayStandardHours
                    ShiftType.SICK_LEAVE -> settings.sickStandardHours
                    ShiftType.BEREAVEMENT_LEAVE -> settings.bereavementStandardHours
                    else -> settings.standardDayHours
                }.toString()
            }
        }
    }

    fun checkForConflicts() {
        viewModelScope.launch {
            val zoneId = ZoneId.systemDefault()
            val shiftDate = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val start = date.atTime(startTime).atZone(zoneId).toInstant().toEpochMilli()
            val end = date.atTime(endTime).atZone(zoneId).toInstant().toEpochMilli()

            val otherShifts = repository.getShiftsOnDate(shiftDate, shiftId ?: 0)
            
            // Work and leave use the same overlap rule; adjacent intervals
            // do not conflict. Normalize legacy overnight finish times.
            val effectiveEnd = if (end < start) {
                date.plusDays(1).atTime(endTime).atZone(zoneId).toInstant().toEpochMilli()
            } else end
            hasConflict = otherShifts.any { other ->
                val otherEnd = if (other.endTime < other.startTime) {
                    java.time.Instant.ofEpochMilli(other.endTime).atZone(zoneId)
                        .plusDays(1).toInstant().toEpochMilli()
                } else other.endTime
                start < otherEnd && effectiveEnd > other.startTime
            }
        }
    }

    fun saveShift(onSuccess: () -> Unit) {
        viewModelScope.launch {
            val zoneId = ZoneId.systemDefault()
            val shiftDate = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val start = date.atTime(startTime).atZone(zoneId).toInstant().toEpochMilli()
            val end = date.atTime(endTime).atZone(zoneId).toInstant().toEpochMilli()

            val shift = ShiftEntry(
                id = shiftId ?: 0,
                date = shiftDate,
                startTime = start,
                endTime = end,
                unpaidBreakMinutes = unpaidBreakMinutes.toIntOrNull() ?: 0,
                equipmentId = equipmentId,
                notes = notes,
                shiftType = shiftType,
                totalHoursOverride = if (shiftType != ShiftType.WORK) totalHours.toFloatOrNull() else null,
                expenseAmount = expenseAmount.toFloatOrNull() ?: 0.0f,
                nightShiftAllowance = nightShiftAllowance,
                callOutRounded = callOutRounded,
                isPublicHoliday = isPublicHoliday
            )

            if (shiftId == null) {
                repository.insertShift(shift)
            } else {
                repository.updateShift(shift)
            }
            onSuccess()
        }
    }

    fun deleteShift(onSuccess: () -> Unit) {
        viewModelScope.launch {
            if (shiftId != null) {
                repository.getShiftById(shiftId)?.let {
                    repository.deleteShift(it)
                }
            }
            onSuccess()
        }
    }
}
