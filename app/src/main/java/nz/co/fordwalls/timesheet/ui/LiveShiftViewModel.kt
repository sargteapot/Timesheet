package nz.co.fordwalls.timesheet.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import nz.co.fordwalls.timesheet.data.model.LiveStatus
import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.data.model.UserSettings
import nz.co.fordwalls.timesheet.data.repository.ShiftRepository
import nz.co.fordwalls.timesheet.data.repository.UserPreferencesRepository
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LiveShiftViewModel(
    private val repository: ShiftRepository,
    private val userPrefs: UserPreferencesRepository
) : ViewModel() {

    private val _status = mutableStateOf(LiveStatus.OFF_DUTY)
    val status: State<LiveStatus> = _status

    private var _elapsedTime = mutableLongStateOf(0L)
    val elapsedTime: State<Long> = _elapsedTime

    private var timerJob: Job? = null
    var ready by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private fun validTransition(timestamp: Long, allowFuture: Boolean = false): Boolean {
        if (!ready || busy) return false
        val earliest = if (_status.value == LiveStatus.OFF_DUTY) 0L else lastStatusChangeTime
        if (timestamp < earliest || (!allowFuture && timestamp > System.currentTimeMillis() + 60000)) {
            errorMessage = if (allowFuture) "Choose a finish time at or after the last status change."
                else "Choose a time between the last status change and now."
            return false
        }
        errorMessage = null
        return true
    }
    
    // For Dialogs
    var showStartDialog by mutableStateOf(false)
    var showRestDialog by mutableStateOf(false)
    var showEndDialog by mutableStateOf(false)
    var showNotesDialog by mutableStateOf(false)
    
    var manualTimeMillis by mutableLongStateOf(System.currentTimeMillis())
    var isCallOut by mutableStateOf(false)
    var hasMealAllowance by mutableStateOf(false)
    var notes by mutableStateOf("")

    private var accumulatedBreakMs = 0L
    private var lastStatusChangeTime = 0L
    private var liveStartTime = 0L

    init { reload() }

    fun reload() {
        ready = false
        stopTimer()
        viewModelScope.launch {
            val settings = userPrefs.userSettingsFlow.first()
            _status.value = settings.liveShiftActiveStatus
            accumulatedBreakMs = settings.liveShiftAccumulatedBreakMs
            lastStatusChangeTime = settings.liveShiftLastStatusChangeTime
            liveStartTime = settings.liveShiftStartTime
            isCallOut = settings.liveShiftIsCallOut
            hasMealAllowance = settings.liveShiftHasMealAllowance
            notes = settings.liveShiftNotes
            
            ready = true
            if (_status.value != LiveStatus.OFF_DUTY) {
                startTimer()
            }
        }
    }

    private fun persistTransition(action: suspend () -> Unit) {
        busy = true
        viewModelScope.launch {
            try {
                action()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = e.message ?: "Could not save live shift"
            } finally { busy = false }
        }
    }

    fun startOnDuty(timestamp: Long = System.currentTimeMillis()) {
        if (_status.value == LiveStatus.ON_DUTY || !validTransition(timestamp)) return
        persistTransition {
            val newBreak = accumulatedBreakMs + if (_status.value == LiveStatus.REST) timestamp - lastStatusChangeTime else 0L
            val newStart = if (_status.value == LiveStatus.OFF_DUTY) timestamp else liveStartTime
            userPrefs.updateLiveShift(LiveStatus.ON_DUTY, newStart, timestamp, newBreak, isCallOut, hasMealAllowance, notes)
            liveStartTime = newStart
            accumulatedBreakMs = newBreak
            lastStatusChangeTime = timestamp
            _status.value = LiveStatus.ON_DUTY
            startTimer()
        }
    }

    fun saveNotes(newNotes: String) {
        if (!ready || busy || _status.value == LiveStatus.OFF_DUTY) return
        persistTransition {
            userPrefs.updateLiveShift(_status.value, liveStartTime, lastStatusChangeTime, accumulatedBreakMs, isCallOut, hasMealAllowance, newNotes)
            notes = newNotes
        }
    }

    fun startRest(timestamp: Long = System.currentTimeMillis()) {
        if (_status.value != LiveStatus.ON_DUTY || !validTransition(timestamp)) return
        persistTransition {
            userPrefs.updateLiveShift(LiveStatus.REST, liveStartTime, timestamp, accumulatedBreakMs, isCallOut, hasMealAllowance, notes)
            lastStatusChangeTime = timestamp
            _status.value = LiveStatus.REST
            startTimer()
        }
    }

    fun endShift(timestamp: Long = System.currentTimeMillis(), onSuccess: () -> Unit) {
        if (_status.value == LiveStatus.OFF_DUTY || !validTransition(timestamp, allowFuture = true)) return
        persistTransition {
            val settings = userPrefs.userSettingsFlow.first()
            val finalBreak = accumulatedBreakMs + if (_status.value == LiveStatus.REST) timestamp - lastStatusChangeTime else 0L
            val zone = ZoneId.systemDefault()
            val shift = ShiftEntry(
                date = Instant.ofEpochMilli(liveStartTime).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli(),
                startTime = liveStartTime,
                endTime = timestamp,
                unpaidBreakMinutes = (finalBreak.coerceIn(0L, timestamp - liveStartTime) / 60000).toInt(),
                equipmentId = settings.defaultSiteId.takeIf { settings.useDefaultSiteId && it.isNotBlank() },
                shiftType = ShiftType.WORK,
                notes = notes,
                callOutRounded = isCallOut,
                nightShiftAllowance = hasMealAllowance
            )
            // A retry after the shift was inserted but the preferences write failed
            // must not add the same live shift twice.
            val existing = repository.getShiftsOnDate(shift.date, 0).firstOrNull {
                it.shiftType == ShiftType.WORK && it.startTime == liveStartTime
            }
            if (existing == null) repository.insertShift(shift)
            else if (existing.copy(id = 0) != shift) {
                error("A shift with this start time already exists. Check the saved entry before ending live tracking.")
            }
            userPrefs.updateLiveShift(LiveStatus.OFF_DUTY, 0L, 0L, 0L, false, false, "")
            stopTimer()
            _status.value = LiveStatus.OFF_DUTY
            liveStartTime = 0L
            lastStatusChangeTime = 0L
            accumulatedBreakMs = 0L
            isCallOut = false
            hasMealAllowance = false
            notes = ""
            onSuccess()
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                _elapsedTime.longValue = (System.currentTimeMillis() - lastStatusChangeTime).coerceAtLeast(0L)
                delay(1000)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
        _elapsedTime.longValue = 0L
    }
}
