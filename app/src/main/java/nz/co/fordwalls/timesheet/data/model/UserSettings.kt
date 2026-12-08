package nz.co.fordwalls.timesheet.data.model

enum class WeekStartDay {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY
}

enum class PayPeriodType {
    WEEKLY, BI_WEEKLY, MONTHLY
}

enum class DashboardView {
    DAY, WEEK, MONTH, PAY_PERIOD
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class EarningsMode {
    OFF, DASHBOARD_ONLY, DASHBOARD_AND_REPORT
}

enum class ToolAllowanceBasis { PER_HOUR, PER_WORK_DAY, PER_WORK_WEEK }

enum class LiveStatus {
    OFF_DUTY, ON_DUTY, REST
}

data class UserSettings(
    val userName: String = "",
    // ... previous fields
    val weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    val payPeriodType: PayPeriodType = PayPeriodType.WEEKLY,
    val payDay: Int = 1,
    val payPeriodAnchor: String = "",
    val hourlyRate: Float? = null,
    val payRateHistory: List<PayRate> = emptyList(),
    val defaultNotes: String = "",
    val defaultSiteId: String = "",
    val dashboardView: DashboardView = DashboardView.WEEK,
    val useDefaultNotes: Boolean = false,
    val useDefaultSiteId: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val showDetailedView: Boolean = true,
    val showPeriod: Boolean = true,
    val showLastDayOfPay: Boolean = true,
    val showReportSiteId: Boolean = true,
    val showReportNotes: Boolean = true,
    val entryShowSiteId: Boolean = true,
    val entryShowNotes: Boolean = true,
    val showPeriodComments: Boolean = true,
    val use24HourFormat: Boolean = true,
    val useTextInputForDateTime: Boolean = false,
    val showEarningsOnDashboard: Boolean = false,
    val showEarningsOnReport: Boolean = false,
    val showSignatureLine: Boolean = false,
    val useRecentSiteSuggestions: Boolean = false,
    val showHourTrends: Boolean = false,
    val detectOverlappingShifts: Boolean = false,
    val showEarnings: Boolean = false,
    
    val standardDayHours: Float = 8.0f,
    val ptoStandardHours: Float = 8.0f,
    val holidayStandardHours: Float = 8.0f,
    val sickStandardHours: Float = 8.0f,
    val bereavementStandardHours: Float = 8.0f,
    val showLeaveAsDays: Boolean = false,

    val showReportTitle: Boolean = true,
    val reportTitle: String = "Timesheet Report",
    val userSignature: String? = null, 
    
    val workShiftColor: Long = 0xFFE0E0E0,
    val ptoShiftColor: Long = 0xFFC8E6C9,
    val holidayShiftColor: Long = 0xFFBBDEFB,
    val sickShiftColor: Long = 0xFFFFCDD2,
    val bereavementShiftColor: Long = 0xFFF8BBD0,
    
    // New Feature Settings
    val overtimeThresholdEnabled: Boolean = false,
    val weeklyOvertimeHours: Float = 40.0f,
    val dailyOvertimeHours: Float = 8.0f,
    val overtimeMultiplier: Float = 1.5f,
    
    val nightShiftRateEnabled: Boolean = false,
    val hourlyAllowanceLabel: String = "Hourly allowance",
    val hourlyAllowanceRate: Float = 0f,
    val toolAllowanceAmount: Float = 0f,
    val toolAllowanceBasis: ToolAllowanceBasis = ToolAllowanceBasis.PER_WORK_WEEK,
    val nightShiftAllowanceAmount: Float = 30.0f, 
    
    val callOutMinimumHours: Float = 3.0f,
    val callOutRoundingEnabled: Boolean = false,
    
    // Input Preferences
    val entryShowMealExpense: Boolean = false,
    val entryShowNightAllowance: Boolean = false,
    val entryShowCallOut: Boolean = false,
    
    // Live Mode Persistence
    val liveModeEnabled: Boolean = false,
    val liveShiftActiveStatus: LiveStatus = LiveStatus.OFF_DUTY,
    val liveShiftStartTime: Long = 0L,
    val liveShiftLastStatusChangeTime: Long = 0L,
    val liveShiftAccumulatedBreakMs: Long = 0L,
    val liveShiftIsCallOut: Boolean = false,
    val liveShiftHasMealAllowance: Boolean = false,
    val liveShiftNotes: String = ""
)
