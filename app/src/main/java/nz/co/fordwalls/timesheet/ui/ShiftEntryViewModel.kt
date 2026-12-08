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
    var ready by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set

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
                endTime = startTime.plusMinutes((settings.standardDayHours.coerceIn(0f, 23.99f) * 60).toLong())
                
                // Set correct standard hours based on initial type (usually WORK)
                totalHours = when (shiftType) {
                    ShiftType.PTO -> settings.ptoStandardHours
                    ShiftType.PUBLIC_HOLIDAY -> settings.holidayStandardHours
                    ShiftType.SICK_LEAVE -> settings.sickStandardHours
                    ShiftType.BEREAVEMENT_LEAVE -> settings.bereavementStandardHours
                    else -> settings.standardDayHours
                }.toString()
            }
            ready = true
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

            val otherShifts = (-1L..1L).flatMap { offset ->
                repository.getShiftsOnDate(date.plusDays(offset).atStartOfDay(zoneId).toInstant().toEpochMilli(), shiftId ?: 0)
            }.distinctBy { it.id }
            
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
        if (!ready || saving) return
        saving = true
        saveError = null
        viewModelScope.launch {
            try {
            val zoneId = ZoneId.systemDefault()
            val shiftDate = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val start = date.atTime(startTime).atZone(zoneId).toInstant().toEpochMilli()
            val end = (if (endTime < startTime && shiftType == ShiftType.WORK) date.plusDays(1) else date).atTime(endTime).atZone(zoneId).toInstant().toEpochMilli()

            val breakMinutes = unpaidBreakMinutes.toIntOrNull()
            val expense = expenseAmount.toFloatOrNull()
            val leaveHours = totalHours.toFloatOrNull()
            require(expense != null && expense.isFinite() && expense >= 0) { "Enter a valid expense amount" }
            if (shiftType == ShiftType.WORK) {
                require(breakMinutes != null && breakMinutes >= 0 && breakMinutes.toLong() <= (end - start) / 60000) { "Unpaid break cannot exceed shift length" }
            } else {
                require(leaveHours != null && leaveHours.isFinite() && leaveHours in 0f..24f) { "Enter leave hours between 0 and 24" }
            }
            val shift = ShiftEntry(
                id = shiftId ?: 0,
                date = shiftDate,
                startTime = start,
                endTime = end,
                unpaidBreakMinutes = if (shiftType == ShiftType.WORK) breakMinutes ?: 0 else 0,
                equipmentId = equipmentId,
                notes = notes,
                shiftType = shiftType,
                totalHoursOverride = if (shiftType != ShiftType.WORK) totalHours.toFloatOrNull() else null,
                expenseAmount = expenseAmount.toFloatOrNull() ?: 0.0f,
                nightShiftAllowance = shiftType == ShiftType.WORK && nightShiftAllowance,
                callOutRounded = shiftType == ShiftType.WORK && callOutRounded,
                isPublicHoliday = shiftType == ShiftType.WORK && isPublicHoliday
            )

            if (shiftId == null) {
                repository.insertShift(shift)
            } else {
                repository.updateShift(shift)
            }
            onSuccess()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                saveError = e.message ?: "Could not save shift"
            } finally { saving = false }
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
