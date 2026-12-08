package nz.co.fordwalls.timesheet.data.repository

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import nz.co.fordwalls.timesheet.data.model.*
import java.io.IOException

private val Context.dataStore by preferencesDataStore(name = "user_settings")

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val USER_NAME = stringPreferencesKey("user_name")
        val WEEK_START_DAY = stringPreferencesKey("week_start_day")
        val PAY_PERIOD_TYPE = stringPreferencesKey("pay_period_type")
        val PAY_DAY = intPreferencesKey("pay_day")
        val PAY_PERIOD_ANCHOR = stringPreferencesKey("pay_period_anchor")
        val HOURLY_RATE = floatPreferencesKey("hourly_rate")
        val PAY_RATE_HISTORY = stringPreferencesKey("pay_rate_history")
        val DEFAULT_NOTES = stringPreferencesKey("default_notes")
        val DEFAULT_SITE_ID = stringPreferencesKey("default_site_id")
        val DASHBOARD_VIEW = stringPreferencesKey("dashboard_view")
        val USE_DEFAULT_NOTES = booleanPreferencesKey("use_default_notes")
        val USE_DEFAULT_SITE_ID = booleanPreferencesKey("use_default_site_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHOW_DETAILED_VIEW = booleanPreferencesKey("show_detailed_view")
        val SHOW_PERIOD = booleanPreferencesKey("show_period")
        val SHOW_LAST_DAY_OF_PAY = booleanPreferencesKey("show_last_day_of_pay")
        val SHOW_REPORT_SITE_ID = booleanPreferencesKey("show_report_site_id")
        val SHOW_REPORT_NOTES = booleanPreferencesKey("show_report_notes")
        val ENTRY_SHOW_SITE_ID = booleanPreferencesKey("entry_show_site_id")
        val ENTRY_SHOW_NOTES = booleanPreferencesKey("entry_show_notes")
        val SHOW_PERIOD_COMMENTS = booleanPreferencesKey("show_period_comments")
        val USE_24_HOUR_FORMAT = booleanPreferencesKey("use_24_hour_format")
        val USE_TEXT_INPUT_FOR_DATE_TIME = booleanPreferencesKey("use_text_input_for_date_time")
        val SHOW_EARNINGS_ON_DASHBOARD = booleanPreferencesKey("show_earnings_on_dashboard")
        val SHOW_EARNINGS_ON_REPORT = booleanPreferencesKey("show_earnings_on_report")
        val SHOW_SIGNATURE_LINE = booleanPreferencesKey("show_signature_line")
        val USE_RECENT_SITE_SUGGESTIONS = booleanPreferencesKey("use_recent_site_suggestions")
        val SHOW_HOUR_TRENDS = booleanPreferencesKey("show_hour_trends")
        val DETECT_OVERLAPPING_SHIFTS = booleanPreferencesKey("detect_overlapping_shifts")
        val STANDARD_DAY_HOURS = floatPreferencesKey("standard_day_hours")
        val PTO_STANDARD_HOURS = floatPreferencesKey("pto_standard_hours")
        val HOLIDAY_STANDARD_HOURS = floatPreferencesKey("holiday_standard_hours")
        val SICK_STANDARD_HOURS = floatPreferencesKey("sick_standard_hours")
        val BEREAVEMENT_STANDARD_HOURS = floatPreferencesKey("bereavement_standard_hours")
        val SHOW_LEAVE_AS_DAYS = booleanPreferencesKey("show_leave_as_days")
        val SHOW_REPORT_TITLE = booleanPreferencesKey("show_report_title")
        val REPORT_TITLE = stringPreferencesKey("report_title")
        val USER_SIGNATURE = stringPreferencesKey("user_signature")
        val WORK_SHIFT_COLOR = longPreferencesKey("work_shift_color")
        val PTO_SHIFT_COLOR = longPreferencesKey("pto_shift_color")
        val HOLIDAY_SHIFT_COLOR = longPreferencesKey("holiday_shift_color")
        val SICK_SHIFT_COLOR = longPreferencesKey("sick_shift_color")
        val BEREAVEMENT_SHIFT_COLOR = longPreferencesKey("bereavement_shift_color")
        val OVERTIME_THRESHOLD_ENABLED = booleanPreferencesKey("overtime_threshold_enabled")
        val WEEKLY_OVERTIME_HOURS = floatPreferencesKey("weekly_overtime_hours")
        val DAILY_OVERTIME_HOURS = floatPreferencesKey("daily_overtime_hours")
        val OVERTIME_MULTIPLIER = floatPreferencesKey("overtime_multiplier")
        val NIGHT_SHIFT_RATE_ENABLED = booleanPreferencesKey("night_shift_rate_enabled")
        val HOURLY_ALLOWANCE_LABEL = stringPreferencesKey("hourly_allowance_label")
        val HOURLY_ALLOWANCE_RATE = floatPreferencesKey("hourly_allowance_rate")
        val TOOL_ALLOWANCE_AMOUNT = floatPreferencesKey("tool_allowance_amount")
        val TOOL_ALLOWANCE_BASIS = stringPreferencesKey("tool_allowance_basis")
        val NIGHT_SHIFT_ALLOWANCE_AMOUNT = floatPreferencesKey("night_shift_allowance_amount")
        val CALL_OUT_MINIMUM_HOURS = floatPreferencesKey("call_out_minimum_hours")
        val CALL_OUT_ROUNDING_ENABLED = booleanPreferencesKey("call_out_rounding_enabled")
        val ENTRY_SHOW_MEAL_EXPENSE = booleanPreferencesKey("entry_show_meal_expense")
        val ENTRY_SHOW_NIGHT_ALLOWANCE = booleanPreferencesKey("entry_show_night_allowance")
        val ENTRY_SHOW_CALL_OUT = booleanPreferencesKey("entry_show_call_out")
        val LIVE_MODE_ENABLED = booleanPreferencesKey("live_mode_enabled")
        
        val LIVE_SHIFT_ACTIVE_STATUS = stringPreferencesKey("live_shift_active_status")
        val LIVE_SHIFT_START_TIME = longPreferencesKey("live_shift_start_time")
        val LIVE_SHIFT_LAST_CHANGE_TIME = longPreferencesKey("live_shift_last_change_time")
        val LIVE_SHIFT_ACCUMULATED_BREAK = longPreferencesKey("live_shift_accumulated_break")
        val LIVE_SHIFT_IS_CALL_OUT = booleanPreferencesKey("live_shift_is_call_out")
        val LIVE_SHIFT_HAS_MEAL = booleanPreferencesKey("live_shift_has_meal")
        val LIVE_SHIFT_NOTES = stringPreferencesKey("live_shift_notes")
    }

    val userSettingsFlow: Flow<UserSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            UserSettings(
                userName = preferences[PreferencesKeys.USER_NAME] ?: "",
                weekStartDay = try {
                    WeekStartDay.valueOf(preferences[PreferencesKeys.WEEK_START_DAY] ?: WeekStartDay.MONDAY.name)
                } catch (e: Exception) { WeekStartDay.MONDAY },
                payPeriodType = try {
                    PayPeriodType.valueOf(preferences[PreferencesKeys.PAY_PERIOD_TYPE] ?: PayPeriodType.WEEKLY.name)
                } catch (e: Exception) { PayPeriodType.WEEKLY },
                payDay = preferences[PreferencesKeys.PAY_DAY] ?: 1,
                payPeriodAnchor = preferences[PreferencesKeys.PAY_PERIOD_ANCHOR] ?: "",
                hourlyRate = preferences[PreferencesKeys.HOURLY_RATE],
                payRateHistory = PayRateHistory.decode(preferences[PreferencesKeys.PAY_RATE_HISTORY] ?: ""),
                defaultNotes = preferences[PreferencesKeys.DEFAULT_NOTES] ?: "",
                defaultSiteId = preferences[PreferencesKeys.DEFAULT_SITE_ID] ?: "",
                dashboardView = try {
                    DashboardView.valueOf(preferences[PreferencesKeys.DASHBOARD_VIEW] ?: DashboardView.WEEK.name)
                } catch (e: Exception) { DashboardView.WEEK },
                useDefaultNotes = preferences[PreferencesKeys.USE_DEFAULT_NOTES] ?: false,
                useDefaultSiteId = preferences[PreferencesKeys.USE_DEFAULT_SITE_ID] ?: false,
                themeMode = try {
                    ThemeMode.valueOf(preferences[PreferencesKeys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
                } catch (e: Exception) { ThemeMode.SYSTEM },
                showDetailedView = preferences[PreferencesKeys.SHOW_DETAILED_VIEW] ?: true,
                showPeriod = preferences[PreferencesKeys.SHOW_PERIOD] ?: true,
                showLastDayOfPay = preferences[PreferencesKeys.SHOW_LAST_DAY_OF_PAY] ?: true,
                showReportSiteId = preferences[PreferencesKeys.SHOW_REPORT_SITE_ID] ?: true,
                showReportNotes = preferences[PreferencesKeys.SHOW_REPORT_NOTES] ?: true,
                entryShowSiteId = preferences[PreferencesKeys.ENTRY_SHOW_SITE_ID] ?: true,
                entryShowNotes = preferences[PreferencesKeys.ENTRY_SHOW_NOTES] ?: true,
                showPeriodComments = preferences[PreferencesKeys.SHOW_PERIOD_COMMENTS] ?: true,
                use24HourFormat = preferences[PreferencesKeys.USE_24_HOUR_FORMAT] ?: true,
                useTextInputForDateTime = preferences[PreferencesKeys.USE_TEXT_INPUT_FOR_DATE_TIME] ?: false,
                showEarningsOnDashboard = preferences[PreferencesKeys.SHOW_EARNINGS_ON_DASHBOARD] ?: false,
                showEarningsOnReport = preferences[PreferencesKeys.SHOW_EARNINGS_ON_REPORT] ?: false,
                showSignatureLine = preferences[PreferencesKeys.SHOW_SIGNATURE_LINE] ?: false,
                useRecentSiteSuggestions = preferences[PreferencesKeys.USE_RECENT_SITE_SUGGESTIONS] ?: false,
                showHourTrends = preferences[PreferencesKeys.SHOW_HOUR_TRENDS] ?: false,
                detectOverlappingShifts = preferences[PreferencesKeys.DETECT_OVERLAPPING_SHIFTS] ?: false,
                standardDayHours = preferences[PreferencesKeys.STANDARD_DAY_HOURS] ?: 8.0f,
                ptoStandardHours = preferences[PreferencesKeys.PTO_STANDARD_HOURS] ?: 8.0f,
                holidayStandardHours = preferences[PreferencesKeys.HOLIDAY_STANDARD_HOURS] ?: 8.0f,
                sickStandardHours = preferences[PreferencesKeys.SICK_STANDARD_HOURS] ?: 8.0f,
                bereavementStandardHours = preferences[PreferencesKeys.BEREAVEMENT_STANDARD_HOURS] ?: 8.0f,
                showLeaveAsDays = preferences[PreferencesKeys.SHOW_LEAVE_AS_DAYS] ?: false,
                showReportTitle = preferences[PreferencesKeys.SHOW_REPORT_TITLE] ?: true,
                reportTitle = preferences[PreferencesKeys.REPORT_TITLE] ?: "Timesheet Report",
                userSignature = preferences[PreferencesKeys.USER_SIGNATURE],
                workShiftColor = preferences[PreferencesKeys.WORK_SHIFT_COLOR] ?: 0xFFE0E0E0,
                ptoShiftColor = preferences[PreferencesKeys.PTO_SHIFT_COLOR] ?: 0xFFC8E6C9,
                holidayShiftColor = preferences[PreferencesKeys.HOLIDAY_SHIFT_COLOR] ?: 0xFFBBDEFB,
                sickShiftColor = preferences[PreferencesKeys.SICK_SHIFT_COLOR] ?: 0xFFFFCDD2,
                bereavementShiftColor = preferences[PreferencesKeys.BEREAVEMENT_SHIFT_COLOR] ?: 0xFFF8BBD0,
                
                overtimeThresholdEnabled = preferences[PreferencesKeys.OVERTIME_THRESHOLD_ENABLED] ?: false,
                weeklyOvertimeHours = preferences[PreferencesKeys.WEEKLY_OVERTIME_HOURS] ?: 40.0f,
                dailyOvertimeHours = preferences[PreferencesKeys.DAILY_OVERTIME_HOURS] ?: 8.0f,
                overtimeMultiplier = preferences[PreferencesKeys.OVERTIME_MULTIPLIER] ?: 1.5f,
                nightShiftRateEnabled = preferences[PreferencesKeys.NIGHT_SHIFT_RATE_ENABLED] ?: false,
                hourlyAllowanceLabel = preferences[PreferencesKeys.HOURLY_ALLOWANCE_LABEL] ?: "Hourly allowance",
                hourlyAllowanceRate = preferences[PreferencesKeys.HOURLY_ALLOWANCE_RATE] ?: 0f,
                toolAllowanceAmount = preferences[PreferencesKeys.TOOL_ALLOWANCE_AMOUNT] ?: 0f,
                toolAllowanceBasis = runCatching { ToolAllowanceBasis.valueOf(preferences[PreferencesKeys.TOOL_ALLOWANCE_BASIS] ?: "PER_WORK_WEEK") }.getOrDefault(ToolAllowanceBasis.PER_WORK_WEEK),
                nightShiftAllowanceAmount = preferences[PreferencesKeys.NIGHT_SHIFT_ALLOWANCE_AMOUNT] ?: 30.0f,
                callOutMinimumHours = preferences[PreferencesKeys.CALL_OUT_MINIMUM_HOURS] ?: 3.0f,
                callOutRoundingEnabled = preferences[PreferencesKeys.CALL_OUT_ROUNDING_ENABLED] ?: false,
                
                entryShowMealExpense = preferences[PreferencesKeys.ENTRY_SHOW_MEAL_EXPENSE] ?: false,
                entryShowNightAllowance = preferences[PreferencesKeys.ENTRY_SHOW_NIGHT_ALLOWANCE] ?: false,
                entryShowCallOut = preferences[PreferencesKeys.ENTRY_SHOW_CALL_OUT] ?: false,
                liveModeEnabled = preferences[PreferencesKeys.LIVE_MODE_ENABLED] ?: false,
                
                liveShiftActiveStatus = try {
                    LiveStatus.valueOf(preferences[PreferencesKeys.LIVE_SHIFT_ACTIVE_STATUS] ?: LiveStatus.OFF_DUTY.name)
                } catch (e: Exception) { LiveStatus.OFF_DUTY },
                liveShiftStartTime = preferences[PreferencesKeys.LIVE_SHIFT_START_TIME] ?: 0L,
                liveShiftLastStatusChangeTime = preferences[PreferencesKeys.LIVE_SHIFT_LAST_CHANGE_TIME] ?: 0L,
                liveShiftAccumulatedBreakMs = preferences[PreferencesKeys.LIVE_SHIFT_ACCUMULATED_BREAK] ?: 0L,
                liveShiftIsCallOut = preferences[PreferencesKeys.LIVE_SHIFT_IS_CALL_OUT] ?: false,
                liveShiftHasMealAllowance = preferences[PreferencesKeys.LIVE_SHIFT_HAS_MEAL] ?: false,
                liveShiftNotes = preferences[PreferencesKeys.LIVE_SHIFT_NOTES] ?: ""
            )
        }

    suspend fun updateSettings(settings: UserSettings) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.USER_NAME] = settings.userName
            preferences[PreferencesKeys.WEEK_START_DAY] = settings.weekStartDay.name
            preferences[PreferencesKeys.PAY_PERIOD_TYPE] = settings.payPeriodType.name
            preferences[PreferencesKeys.PAY_DAY] = settings.payDay
            preferences[PreferencesKeys.PAY_PERIOD_ANCHOR] = settings.payPeriodAnchor
            preferences[PreferencesKeys.DEFAULT_NOTES] = settings.defaultNotes
            preferences[PreferencesKeys.DEFAULT_SITE_ID] = settings.defaultSiteId
            preferences[PreferencesKeys.DASHBOARD_VIEW] = settings.dashboardView.name
            preferences[PreferencesKeys.USE_DEFAULT_NOTES] = settings.useDefaultNotes
            preferences[PreferencesKeys.USE_DEFAULT_SITE_ID] = settings.useDefaultSiteId
            preferences[PreferencesKeys.THEME_MODE] = settings.themeMode.name
            preferences[PreferencesKeys.SHOW_DETAILED_VIEW] = settings.showDetailedView
            preferences[PreferencesKeys.SHOW_PERIOD] = settings.showPeriod
            preferences[PreferencesKeys.SHOW_LAST_DAY_OF_PAY] = settings.showLastDayOfPay
            preferences[PreferencesKeys.SHOW_REPORT_SITE_ID] = settings.showReportSiteId
            preferences[PreferencesKeys.SHOW_REPORT_NOTES] = settings.showReportNotes
            preferences[PreferencesKeys.ENTRY_SHOW_SITE_ID] = settings.entryShowSiteId
            preferences[PreferencesKeys.ENTRY_SHOW_NOTES] = settings.entryShowNotes
            preferences[PreferencesKeys.SHOW_PERIOD_COMMENTS] = settings.showPeriodComments
            preferences[PreferencesKeys.USE_24_HOUR_FORMAT] = settings.use24HourFormat
            preferences[PreferencesKeys.USE_TEXT_INPUT_FOR_DATE_TIME] = settings.useTextInputForDateTime
            preferences[PreferencesKeys.SHOW_EARNINGS_ON_DASHBOARD] = settings.showEarningsOnDashboard
            preferences[PreferencesKeys.SHOW_EARNINGS_ON_REPORT] = settings.showEarningsOnReport
            preferences[PreferencesKeys.SHOW_SIGNATURE_LINE] = settings.showSignatureLine
            preferences[PreferencesKeys.USE_RECENT_SITE_SUGGESTIONS] = settings.useRecentSiteSuggestions
            preferences[PreferencesKeys.SHOW_HOUR_TRENDS] = settings.showHourTrends
            preferences[PreferencesKeys.DETECT_OVERLAPPING_SHIFTS] = settings.detectOverlappingShifts
            preferences[PreferencesKeys.STANDARD_DAY_HOURS] = settings.standardDayHours
            preferences[PreferencesKeys.PTO_STANDARD_HOURS] = settings.ptoStandardHours
            preferences[PreferencesKeys.HOLIDAY_STANDARD_HOURS] = settings.holidayStandardHours
            preferences[PreferencesKeys.SICK_STANDARD_HOURS] = settings.sickStandardHours
            preferences[PreferencesKeys.BEREAVEMENT_STANDARD_HOURS] = settings.bereavementStandardHours
            preferences[PreferencesKeys.SHOW_LEAVE_AS_DAYS] = settings.showLeaveAsDays
            preferences[PreferencesKeys.SHOW_REPORT_TITLE] = settings.showReportTitle
            preferences[PreferencesKeys.REPORT_TITLE] = settings.reportTitle
            preferences[PreferencesKeys.WORK_SHIFT_COLOR] = settings.workShiftColor
            preferences[PreferencesKeys.PTO_SHIFT_COLOR] = settings.ptoShiftColor
            preferences[PreferencesKeys.HOLIDAY_SHIFT_COLOR] = settings.holidayShiftColor
            preferences[PreferencesKeys.SICK_SHIFT_COLOR] = settings.sickShiftColor
            preferences[PreferencesKeys.BEREAVEMENT_SHIFT_COLOR] = settings.bereavementShiftColor
            
            preferences[PreferencesKeys.OVERTIME_THRESHOLD_ENABLED] = settings.overtimeThresholdEnabled
            preferences[PreferencesKeys.WEEKLY_OVERTIME_HOURS] = settings.weeklyOvertimeHours
            preferences[PreferencesKeys.DAILY_OVERTIME_HOURS] = settings.dailyOvertimeHours
            preferences[PreferencesKeys.OVERTIME_MULTIPLIER] = settings.overtimeMultiplier
            preferences[PreferencesKeys.NIGHT_SHIFT_RATE_ENABLED] = settings.nightShiftRateEnabled
            preferences[PreferencesKeys.HOURLY_ALLOWANCE_LABEL] = settings.hourlyAllowanceLabel
            preferences[PreferencesKeys.HOURLY_ALLOWANCE_RATE] = settings.hourlyAllowanceRate
            preferences[PreferencesKeys.TOOL_ALLOWANCE_AMOUNT] = settings.toolAllowanceAmount
            preferences[PreferencesKeys.TOOL_ALLOWANCE_BASIS] = settings.toolAllowanceBasis.name
            preferences[PreferencesKeys.NIGHT_SHIFT_ALLOWANCE_AMOUNT] = settings.nightShiftAllowanceAmount
            preferences[PreferencesKeys.CALL_OUT_MINIMUM_HOURS] = settings.callOutMinimumHours
            preferences[PreferencesKeys.CALL_OUT_ROUNDING_ENABLED] = settings.callOutRoundingEnabled
            
            preferences[PreferencesKeys.ENTRY_SHOW_MEAL_EXPENSE] = settings.entryShowMealExpense
            preferences[PreferencesKeys.ENTRY_SHOW_NIGHT_ALLOWANCE] = settings.entryShowNightAllowance
            preferences[PreferencesKeys.ENTRY_SHOW_CALL_OUT] = settings.entryShowCallOut
            preferences[PreferencesKeys.LIVE_MODE_ENABLED] = settings.liveModeEnabled
            
            preferences[PreferencesKeys.LIVE_SHIFT_ACTIVE_STATUS] = settings.liveShiftActiveStatus.name
            preferences[PreferencesKeys.LIVE_SHIFT_START_TIME] = settings.liveShiftStartTime
            preferences[PreferencesKeys.LIVE_SHIFT_LAST_CHANGE_TIME] = settings.liveShiftLastStatusChangeTime
            preferences[PreferencesKeys.LIVE_SHIFT_ACCUMULATED_BREAK] = settings.liveShiftAccumulatedBreakMs
            preferences[PreferencesKeys.LIVE_SHIFT_IS_CALL_OUT] = settings.liveShiftIsCallOut
            preferences[PreferencesKeys.LIVE_SHIFT_HAS_MEAL] = settings.liveShiftHasMealAllowance
            preferences[PreferencesKeys.LIVE_SHIFT_NOTES] = settings.liveShiftNotes

            settings.userSignature?.let {
                preferences[PreferencesKeys.USER_SIGNATURE] = it
            } ?: preferences.remove(PreferencesKeys.USER_SIGNATURE)
            
            preferences[PreferencesKeys.PAY_RATE_HISTORY] = PayRateHistory.encode(settings.payRateHistory)
            settings.hourlyRate?.let {
                preferences[PreferencesKeys.HOURLY_RATE] = it
            } ?: preferences.remove(PreferencesKeys.HOURLY_RATE)
        }
    }

    suspend fun updateLiveShift(
        status: LiveStatus, start: Long, lastChange: Long, breaks: Long,
        callOut: Boolean, nightAllowance: Boolean, notes: String
    ) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LIVE_SHIFT_ACTIVE_STATUS] = status.name
            preferences[PreferencesKeys.LIVE_SHIFT_START_TIME] = start
            preferences[PreferencesKeys.LIVE_SHIFT_LAST_CHANGE_TIME] = lastChange
            preferences[PreferencesKeys.LIVE_SHIFT_ACCUMULATED_BREAK] = breaks
            preferences[PreferencesKeys.LIVE_SHIFT_IS_CALL_OUT] = callOut
            preferences[PreferencesKeys.LIVE_SHIFT_HAS_MEAL] = nightAllowance
            preferences[PreferencesKeys.LIVE_SHIFT_NOTES] = notes
        }
    }

    suspend fun resetToDefaults() {
        context.dataStore.edit { it.clear() }
    }
}
