package nz.co.fordwalls.timesheet.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nz.co.fordwalls.timesheet.data.model.*
import nz.co.fordwalls.timesheet.data.repository.ShiftRepository
import nz.co.fordwalls.timesheet.data.repository.UserPreferencesRepository

class SettingsViewModel(
    private val repository: UserPreferencesRepository,
    private val shiftRepository: ShiftRepository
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
    var nightShiftAllowanceAmount by mutableStateOf("")
    var weeklyOvertimeHours by mutableStateOf("")
    var overtimeMultiplier by mutableStateOf("")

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
        nightShiftAllowanceAmount = settings.nightShiftAllowanceAmount.toString()
        weeklyOvertimeHours = settings.weeklyOvertimeHours.toString()
        overtimeMultiplier = settings.overtimeMultiplier.toString()
    }

    fun persistSettings() {
        viewModelScope.launch {
            // Get the absolute latest data from DataStore to ensure toggles/colors are preserved
            val latestSettings = repository.userSettingsFlow.first()
            
            val updated = latestSettings.copy(
                userName = userName,
                hourlyRate = hourlyRate.toFloatOrNull(),
                reportTitle = reportTitle,
                defaultSiteId = defaultSiteId,
                defaultNotes = defaultNotes,
                ptoStandardHours = ptoStandardHours.toFloatOrNull() ?: 8f,
                holidayStandardHours = holidayStandardHours.toFloatOrNull() ?: 8f,
                sickStandardHours = sickStandardHours.toFloatOrNull() ?: 8f,
                bereavementStandardHours = bereavementStandardHours.toFloatOrNull() ?: 8f,
                standardDayHours = standardWorkHours.toFloatOrNull() ?: 8f,
                callOutMinimumHours = callOutMinimumHours.toFloatOrNull() ?: 3f,
                nightShiftAllowanceAmount = nightShiftAllowanceAmount.toFloatOrNull() ?: 30f,
                weeklyOvertimeHours = weeklyOvertimeHours.toFloatOrNull() ?: 40f,
                overtimeMultiplier = overtimeMultiplier.toFloatOrNull() ?: 1.5f
            )
            repository.updateSettings(updated)
        }
    }

    fun updateSettings(settings: UserSettings) {
        viewModelScope.launch {
            repository.updateSettings(settings)
        }
    }

    fun resetToDefaults(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.resetToDefaults()
            val fresh = UserSettings()
            syncUiWithSettings(fresh)
            onComplete()
        }
    }

    fun deleteAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            shiftRepository.deleteAllData()
            onComplete()
        }
    }
}
