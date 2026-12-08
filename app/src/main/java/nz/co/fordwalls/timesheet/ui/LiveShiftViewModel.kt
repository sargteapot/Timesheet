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

    private fun validTransition(timestamp: Long): Boolean {
        if (!ready || busy) return false
        val earliest = if (_status.value == LiveStatus.OFF_DUTY) 0L else lastStatusChangeTime
        if (timestamp < earliest || timestamp > System.currentTimeMillis() + 60000) {
            errorMessage = "Choose a time between the last status change and now."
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

    init {
        // Load initial state from DataStore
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

    fun startOnDuty(timestamp: Long = System.currentTimeMillis()) {
        if (_status.value == LiveStatus.ON_DUTY || !validTransition(timestamp)) return
        stopTimer()
        
        viewModelScope.launch {
            val settings = userPrefs.userSettingsFlow.first()
            var newAccumulatedBreak = accumulatedBreakMs
            
            if (_status.value == LiveStatus.REST) {
                // We were resting, add the last rest segment to total
                newAccumulatedBreak += (timestamp - lastStatusChangeTime)
            }
            
            // If it's the very first start
            if (liveStartTime == 0L) {
                liveStartTime = timestamp
            }

            accumulatedBreakMs = newAccumulatedBreak
            lastStatusChangeTime = timestamp
            _status.value = LiveStatus.ON_DUTY
            
            userPrefs.updateSettings(settings.copy(
                liveShiftActiveStatus = LiveStatus.ON_DUTY,
                liveShiftStartTime = liveStartTime,
                liveShiftLastStatusChangeTime = lastStatusChangeTime,
                liveShiftAccumulatedBreakMs = accumulatedBreakMs,
                liveShiftIsCallOut = isCallOut,
                liveShiftHasMealAllowance = hasMealAllowance,
                liveShiftNotes = notes
            ))
            
            startTimer()
        }
    }

    fun saveNotes(newNotes: String) {
        notes = newNotes
        viewModelScope.launch {
            val settings = userPrefs.userSettingsFlow.first()
            userPrefs.updateSettings(settings.copy(liveShiftNotes = newNotes))
        }
    }

    fun startRest(timestamp: Long = System.currentTimeMillis()) {
        if (_status.value != LiveStatus.ON_DUTY || !validTransition(timestamp)) return
        stopTimer()
        
        viewModelScope.launch {
            val settings = userPrefs.userSettingsFlow.first()
            
            lastStatusChangeTime = timestamp
            _status.value = LiveStatus.REST
            
            userPrefs.updateSettings(settings.copy(
                liveShiftActiveStatus = LiveStatus.REST,
                liveShiftLastStatusChangeTime = lastStatusChangeTime
            ))
            
            startTimer()
        }
    }

    fun endShift(timestamp: Long = System.currentTimeMillis(), onSuccess: () -> Unit) {
        if (_status.value == LiveStatus.OFF_DUTY || !validTransition(timestamp)) return
        busy = true
        stopTimer()
        
        viewModelScope.launch {
            val settings = userPrefs.userSettingsFlow.first()
            
            var finalAccumulatedBreak = accumulatedBreakMs
            if (_status.value == LiveStatus.REST) {
                finalAccumulatedBreak += (timestamp - lastStatusChangeTime)
            }

            // Compile and save
            val shift = ShiftEntry(
                date = Instant.ofEpochMilli(liveStartTime).atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                startTime = liveStartTime,
                endTime = timestamp,
                unpaidBreakMinutes = (finalAccumulatedBreak / (1000 * 60)).toInt(),
                shiftType = ShiftType.WORK,
                notes = notes,
                callOutRounded = isCallOut,
                nightShiftAllowance = hasMealAllowance
            )
            try {
                repository.insertShift(shift)
            } catch (e: kotlinx.coroutines.CancellationException) {
                busy = false
                throw e
            } catch (e: Exception) {
                busy = false
                errorMessage = "Could not save shift. Try again."
                startTimer()
                return@launch
            }

            // Reset Live State
            userPrefs.updateSettings(settings.copy(
                liveShiftActiveStatus = LiveStatus.OFF_DUTY,
                liveShiftStartTime = 0L,
                liveShiftLastStatusChangeTime = 0L,
                liveShiftAccumulatedBreakMs = 0L,
                liveShiftIsCallOut = false,
                liveShiftHasMealAllowance = false,
                liveShiftNotes = ""
            ))

            _status.value = LiveStatus.OFF_DUTY
            liveStartTime = 0L
            lastStatusChangeTime = 0L
            accumulatedBreakMs = 0L
            isCallOut = false
            hasMealAllowance = false
            busy = false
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
