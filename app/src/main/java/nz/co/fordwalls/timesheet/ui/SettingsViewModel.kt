package nz.co.fordwalls.timesheet.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nz.co.fordwalls.timesheet.data.model.*
import nz.co.fordwalls.timesheet.data.repository.ShiftRepository
import nz.co.fordwalls.timesheet.data.repository.UserPreferencesRepository

class SettingsViewModel(
    private val repository: UserPreferencesRepository,
    private val shiftRepository: ShiftRepository,
    private val safeDeleteAll: suspend () -> Unit
) : ViewModel() {

    val userSettings: StateFlow<UserSettings> = repository.userSettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserSettings()
        )

    // --- NON-REACTIVE UI STATE (Prevents Feedback Loops) ---
    var userName by mutableStateOf("")
    var hourlyRate by mutableStateOf("")
    var reportTitle by mutableStateOf("")
    var defaultSiteId by mutableStateOf("")
    var defaultNotes by mutableStateOf("")
    
    var ptoStandardHours by mutableStateOf("")
    var holidayStandardHours by mutableStateOf("")
    var sickStandardHours by mutableStateOf("")
    var bereavementStandardHours by mutableStateOf("")
    var standardWorkHours by mutableStateOf("")
    
    var callOutMinimumHours by mutableStateOf("")
    var hourlyAllowanceLabel by mutableStateOf("")
    var hourlyAllowanceRate by mutableStateOf("")
    var toolAllowanceAmount by mutableStateOf("")
    var toolAllowanceBasis by mutableStateOf(ToolAllowanceBasis.PER_WORK_WEEK)
    var nightShiftAllowanceAmount by mutableStateOf("")
    var weeklyOvertimeHours by mutableStateOf("")
    var overtimeMultiplier by mutableStateOf("")

    private var initialized = false
    private val settingsMutex = Mutex()
    var payHistoryError by mutableStateOf<String?>(null)
        private set

    init {
        // Initial load of UI state from DataStore
        viewModelScope.launch {
            val settings = repository.userSettingsFlow.first()
            syncUiWithSettings(settings)
        }
    }

    fun syncUiWithSettings(settings: UserSettings) {
        userName = settings.userName
        hourlyRate = settings.hourlyRate?.toString() ?: ""
        reportTitle = settings.reportTitle
        defaultSiteId = settings.defaultSiteId
        defaultNotes = settings.defaultNotes
        ptoStandardHours = settings.ptoStandardHours.toString()
        holidayStandardHours = settings.holidayStandardHours.toString()
        sickStandardHours = settings.sickStandardHours.toString()
        bereavementStandardHours = settings.bereavementStandardHours.toString()
        standardWorkHours = settings.standardDayHours.toString()
        callOutMinimumHours = settings.callOutMinimumHours.toString()
        hourlyAllowanceLabel = settings.hourlyAllowanceLabel
        hourlyAllowanceRate = settings.hourlyAllowanceRate.toString()
        toolAllowanceAmount = settings.toolAllowanceAmount.toString()
        toolAllowanceBasis = settings.toolAllowanceBasis
        nightShiftAllowanceAmount = settings.nightShiftAllowanceAmount.toString()
        weeklyOvertimeHours = settings.weeklyOvertimeHours.toString()
        overtimeMultiplier = settings.overtimeMultiplier.toString()
        initialized = true
    }

    fun persistSettings() {
        if (!initialized) return
        viewModelScope.launch {
            settingsMutex.withLock {
            // Get the absolute latest data from DataStore to ensure toggles/colors are preserved
            val latestSettings = repository.userSettingsFlow.first()
            
            val updated = latestSettings.copy(
                userName = userName,
                hourlyRate = if (hourlyRate.isBlank()) null else hourlyRate.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.hourlyRate,
                reportTitle = reportTitle,
                defaultSiteId = defaultSiteId,
                defaultNotes = defaultNotes,
                ptoStandardHours = ptoStandardHours.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.ptoStandardHours,
                holidayStandardHours = holidayStandardHours.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.holidayStandardHours,
                sickStandardHours = sickStandardHours.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.sickStandardHours,
                bereavementStandardHours = bereavementStandardHours.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.bereavementStandardHours,
                standardDayHours = standardWorkHours.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.standardDayHours,
                callOutMinimumHours = callOutMinimumHours.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.callOutMinimumHours,
                hourlyAllowanceLabel = hourlyAllowanceLabel.trim().ifBlank { "Hourly allowance" },
                hourlyAllowanceRate = if (hourlyAllowanceRate.isBlank()) 0f else hourlyAllowanceRate.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.hourlyAllowanceRate,
                toolAllowanceAmount = if (toolAllowanceAmount.isBlank()) 0f else toolAllowanceAmount.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.toolAllowanceAmount,
                toolAllowanceBasis = toolAllowanceBasis,
                nightShiftAllowanceAmount = nightShiftAllowanceAmount.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.nightShiftAllowanceAmount,
                weeklyOvertimeHours = weeklyOvertimeHours.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.weeklyOvertimeHours,
                overtimeMultiplier = overtimeMultiplier.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: latestSettings.overtimeMultiplier
            )
            repository.updateSettings(updated)
            }
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            settingsMutex.withLock {
                repository.updateSettings(transform(repository.userSettingsFlow.first()))
            }
        }
    }

    fun savePayRate(rate: PayRate, originalDate: java.time.LocalDate?, onSaved: () -> Unit) {
        viewModelScope.launch {
            settingsMutex.withLock {
                try {
                    val latest = repository.userSettingsFlow.first()
                    val history = latest.payRateHistory.filterNot { it.effectiveDate == originalDate }
                    require(history.none { it.effectiveDate == rate.effectiveDate }) { "A rate already exists for this date" }
                    val updated = (history + rate).sortedBy { it.effectiveDate }
                    PayRateHistory.encode(updated)
                    repository.updateSettings(latest.copy(payRateHistory = updated))
                    payHistoryError = null
                    onSaved()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    payHistoryError = e.message ?: "Could not save rate"
                }
            }
        }
    }
    fun deletePayRate(date: java.time.LocalDate) {
        viewModelScope.launch {
            settingsMutex.withLock {
                val latest = repository.userSettingsFlow.first()
                if (latest.payRateHistory.size <= 1) return@withLock
                repository.updateSettings(latest.copy(payRateHistory = latest.payRateHistory.filterNot { it.effectiveDate == date }))
            }
        }
    }

    fun resetToDefaults(onComplete: () -> Unit) {
        viewModelScope.launch {
            val old = repository.userSettingsFlow.first()
            val fresh = UserSettings(
                hourlyRate = old.hourlyRate,
                payRateHistory = old.payRateHistory,
                liveShiftActiveStatus = old.liveShiftActiveStatus,
                liveShiftStartTime = old.liveShiftStartTime,
                liveShiftLastStatusChangeTime = old.liveShiftLastStatusChangeTime,
                liveShiftAccumulatedBreakMs = old.liveShiftAccumulatedBreakMs,
                liveShiftIsCallOut = old.liveShiftIsCallOut,
                liveShiftHasMealAllowance = old.liveShiftHasMealAllowance,
                liveShiftNotes = old.liveShiftNotes
            )
            repository.updateSettings(fresh)
            syncUiWithSettings(fresh)
            onComplete()
        }
    }

    var cleanupError by mutableStateOf<String?>(null)
        private set
    var cleanupBusy by mutableStateOf(false)
        private set

    fun deleteAllData(onComplete: () -> Unit) {
        if (cleanupBusy) return
        cleanupBusy = true
        cleanupError = null
        viewModelScope.launch {
            try {
                safeDeleteAll()
                onComplete()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                cleanupError = e.message ?: "Could not create recovery copy or delete data"
            } finally { cleanupBusy = false }
        }
    }
}
