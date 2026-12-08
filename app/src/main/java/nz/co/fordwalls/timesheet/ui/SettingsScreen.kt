package nz.co.fordwalls.timesheet.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import nz.co.fordwalls.timesheet.R
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nz.co.fordwalls.timesheet.data.model.*

enum class SettingsSubMenu {
    MAIN, PAY, PAY_HISTORY, PREMIUM, OVERTIME, CYCLE, ENTRY, HOURS, APPEARANCE, REPORT, BACKUP, DANGER, ABOUT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onCheckUpdate: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onExportAutomatic: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    onExportRecovery: (android.net.Uri) -> Unit
) {
    val settings by viewModel.userSettings.collectAsState()
    var currentSubMenu by rememberSaveable { mutableStateOf(SettingsSubMenu.MAIN) }
    fun navigate(menu: SettingsSubMenu) {
        viewModel.persistSettings()
        currentSubMenu = menu
    }
    fun parent(menu: SettingsSubMenu) = when (menu) {
        SettingsSubMenu.PAY_HISTORY, SettingsSubMenu.PREMIUM, SettingsSubMenu.OVERTIME, SettingsSubMenu.CYCLE -> SettingsSubMenu.PAY
        SettingsSubMenu.DANGER -> SettingsSubMenu.BACKUP
        else -> SettingsSubMenu.MAIN
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(currentSubMenu) { scrollState.scrollTo(0) }
    androidx.activity.compose.BackHandler(enabled = currentSubMenu != SettingsSubMenu.MAIN) {
        viewModel.persistSettings()
        currentSubMenu = parent(currentSubMenu)
    }
    
    // Numerical validation helper
    val isNumber = { text: String -> text.isEmpty() || text.matches(Regex("""^\d*\.?\d*$""")) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: android.net.Uri? -> uri?.let { onExportBackup(it) } }

    val automaticLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: android.net.Uri? -> uri?.let { onExportAutomatic(it) } }

    val recoveryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: android.net.Uri? -> uri?.let { onExportRecovery(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? -> uri?.let { onImportBackup(it) } }

    var showSignaturePad by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(when(currentSubMenu) {
                        SettingsSubMenu.MAIN -> "Settings"
                        SettingsSubMenu.PAY -> "Pay & allowances"
                        SettingsSubMenu.PAY_HISTORY -> "Pay rate history"
                        SettingsSubMenu.PREMIUM -> "Default pay rates"
                        SettingsSubMenu.OVERTIME -> "Overtime"
                        SettingsSubMenu.CYCLE -> "Week & pay cycle"
                        SettingsSubMenu.ENTRY -> "Shift entry & tracking"
                        SettingsSubMenu.HOURS -> "Work & leave defaults"
                        SettingsSubMenu.APPEARANCE -> "Appearance & dashboard"
                        SettingsSubMenu.REPORT -> "Profile & reports"
                        SettingsSubMenu.BACKUP -> "Backups & recovery"
                        SettingsSubMenu.DANGER -> "Reset & delete"
                        SettingsSubMenu.ABOUT -> "About & updates"
                    })
                },
                navigationIcon = {
                    IconButton(onClick = { 
                        viewModel.persistSettings() // Final safety save
                        if (currentSubMenu == SettingsSubMenu.MAIN) onBack() 
                        else currentSubMenu = parent(currentSubMenu) 
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).fillMaxWidth().padding(horizontal = 16.dp).verticalScroll(scrollState).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (currentSubMenu) {
                SettingsSubMenu.MAIN -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Image(painterResource(R.drawable.fw_timesheets_launcher), contentDescription = null, modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.medium))
                            Column(Modifier.weight(1f)) {
                                Text("FORD WALLS  /  DIGITAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text("FW Timesheets", style = MaterialTheme.typography.headlineSmall)
                                Text("Your preferences & records", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    FwSettingsGroup("Work & earnings") {
                        FwSettingsLink("Pay & allowances", "Pay history, rates, overtime and pay periods") { navigate(SettingsSubMenu.PAY) }
                        HorizontalDivider()
                        FwSettingsLink("Shift entry & tracking", "Live mode, entry fields and auto-fill") { navigate(SettingsSubMenu.ENTRY) }
                        HorizontalDivider()
                        FwSettingsLink("Work & leave defaults", "Standard hours for work and leave") { navigate(SettingsSubMenu.HOURS) }
                    }
                    FwSettingsGroup("Personalisation") {
                        FwSettingsLink("Appearance & dashboard", "Theme, colours, time format and statistics") { navigate(SettingsSubMenu.APPEARANCE) }
                        HorizontalDivider()
                        FwSettingsLink("Profile & reports", "Your name, report layout and signature") { navigate(SettingsSubMenu.REPORT) }
                    }
                    FwSettingsGroup("App & data") {
                        FwSettingsLink("Backups & recovery", "Excel exports, imports and recovery copies") { navigate(SettingsSubMenu.BACKUP) }
                        HorizontalDivider()
                        FwSettingsLink("About & updates", "Installed version, updates and changelog") { navigate(SettingsSubMenu.ABOUT) }
                    }
                }

                SettingsSubMenu.PAY -> {
                    FwSettingsGroup("Pay configuration") {
                        FwSettingsLink("Pay rate history", "Effective-dated profiles for historical earnings") { navigate(SettingsSubMenu.PAY_HISTORY) }
                        HorizontalDivider()
                        FwSettingsLink("Default pay rates & allowances", "Base rate, hourly extras, tools, night and call-out") { navigate(SettingsSubMenu.PREMIUM) }
                        HorizontalDivider()
                        FwSettingsLink("Overtime", "Weekly threshold and multiplier") { navigate(SettingsSubMenu.OVERTIME) }
                        HorizontalDivider()
                        FwSettingsLink("Week & pay cycle", "Week start and saved payroll cycle") { navigate(SettingsSubMenu.CYCLE) }
                    }
                }

                SettingsSubMenu.PAY_HISTORY -> PayHistoryPanel(settings, viewModel)

                SettingsSubMenu.PREMIUM -> {
                    FwSettingsGroup("Base rate") {
                    val rateError = viewModel.hourlyRate.isNotEmpty() && viewModel.hourlyRate.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.hourlyRate,
                        onValueChange = { if (isNumber(it)) viewModel.hourlyRate = it },
                        isError = rateError,
                        label = { Text("Default hourly rate ($)") },
                        supportingText = { if (rateError) Text("Invalid number", color = MaterialTheme.colorScheme.error) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !rateError) viewModel.persistSettings() }
                    )

                    Text("Default pay is used for estimates only until dated pay history is entered. Add a dated profile for each pay change.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FwSettingsGroup("Hourly & tool allowances") {
                    Text("These values initialise new dated profiles. Existing dated profiles are unchanged when defaults change.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Optional extras. Enter zero to disable. Hourly additions are paid on actual worked time, not leave or call-out top-ups.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = viewModel.hourlyAllowanceLabel,
                        onValueChange = { viewModel.hourlyAllowanceLabel = it.take(80) },
                        label = { Text("Hourly allowance name") },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() })
                    OutlinedTextField(value = viewModel.hourlyAllowanceRate,
                        onValueChange = { if (isNumber(it)) viewModel.hourlyAllowanceRate = it },
                        label = { Text("Extra per worked hour ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() })
                    OutlinedTextField(value = viewModel.toolAllowanceAmount,
                        onValueChange = { if (isNumber(it)) viewModel.toolAllowanceAmount = it },
                        label = { Text("Tool allowance ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() })
                    ToolAllowanceBasis.entries.forEach { basis ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = viewModel.toolAllowanceBasis == basis, onClick = {
                                viewModel.toolAllowanceBasis = basis
                                viewModel.persistSettings()
                            })
                            Text(when (basis) {
                                ToolAllowanceBasis.PER_HOUR -> "Per worked hour"
                                ToolAllowanceBasis.PER_WORK_DAY -> "Per day worked"
                                ToolAllowanceBasis.PER_WORK_WEEK -> "Per week with work"
                            })
                        }
                    }
                    Text("Fixed weekly amounts count once for each configured week containing work in the selected range.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { viewModel.persistSettings() }, modifier = Modifier.fillMaxWidth()) { Text("Save pay defaults") }
                    }
                    FwSettingsGroup("Night & call-out") {
                    val callErr = viewModel.callOutMinimumHours.isNotEmpty() && viewModel.callOutMinimumHours.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.callOutMinimumHours,
                        onValueChange = { if (isNumber(it)) viewModel.callOutMinimumHours = it },
                        isError = callErr,
                        label = { Text("Standard Call-Out Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !callErr) viewModel.persistSettings() }
                    )
                    
                    val nightErr = viewModel.nightShiftAllowanceAmount.isNotEmpty() && viewModel.nightShiftAllowanceAmount.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.nightShiftAllowanceAmount,
                        onValueChange = { if (isNumber(it)) viewModel.nightShiftAllowanceAmount = it },
                        isError = nightErr,
                        label = { Text("Night Allowance Amount ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !nightErr) viewModel.persistSettings() }
                    )
                    }
                }

                SettingsSubMenu.OVERTIME -> {
                    FwSettingsGroup("Default overtime rules") {
                    FwSwitch("Enable Overtime Multipliers", settings.overtimeThresholdEnabled) { enabled -> viewModel.updateSettings { it.copy(overtimeThresholdEnabled = enabled) } }
                    if (settings.overtimeThresholdEnabled) {
                        val weeklyErr = viewModel.weeklyOvertimeHours.isNotEmpty() && viewModel.weeklyOvertimeHours.toFloatOrNull() == null
                        OutlinedTextField(
                            value = viewModel.weeklyOvertimeHours,
                            onValueChange = { if (isNumber(it)) viewModel.weeklyOvertimeHours = it },
                            isError = weeklyErr,
                            label = { Text("Weekly Threshold (Hours)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !weeklyErr) viewModel.persistSettings() }
                        )
                        val multErr = viewModel.overtimeMultiplier.isNotEmpty() && viewModel.overtimeMultiplier.toFloatOrNull() == null
                        OutlinedTextField(
                            value = viewModel.overtimeMultiplier,
                            onValueChange = { if (isNumber(it)) viewModel.overtimeMultiplier = it },
                            isError = multErr,
                            label = { Text("Overtime Multiplier (e.g. 1.5)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !multErr) viewModel.persistSettings() }
                        )
                    }
                    }
                }

                SettingsSubMenu.CYCLE -> {
                    FwSettingsGroup("Week & pay cycle") {
                    Text("Week Start Day", style = MaterialTheme.typography.labelMedium)
                    ScrollableTabRow(selectedTabIndex = WeekStartDay.entries.indexOf(settings.weekStartDay), edgePadding = 0.dp, divider = {}) {
                        WeekStartDay.entries.forEach { day -> Tab(selected = settings.weekStartDay == day, onClick = { viewModel.updateSettings { latest -> latest.copy(weekStartDay = day) } }, text = { Text(day.name.take(3)) }) }
                    }
                    Text("Payroll cycle", style = MaterialTheme.typography.labelMedium)
                    Text("Select Pay period in Appearance & dashboard to use this cycle. Weekly follows the week start; monthly follows the calendar month.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PayPeriodType.entries.forEach { type -> FilterChip(selected = settings.payPeriodType == type, onClick = { viewModel.updateSettings { latest -> latest.copy(payPeriodType = type) } }, label = { Text(when (type) { PayPeriodType.WEEKLY -> "Weekly"; PayPeriodType.BI_WEEKLY -> "Fortnightly"; PayPeriodType.MONTHLY -> "Monthly" }) }) }
                    }
                    if (settings.payPeriodType == PayPeriodType.BI_WEEKLY) {
                        var showAnchorPicker by remember { mutableStateOf(false) }
                        val anchor = runCatching { java.time.LocalDate.parse(settings.payPeriodAnchor) }.getOrNull()
                        Text(if (anchor == null) "Choose a known first day of a fortnightly pay period. Until then, Pay period displays a weekly range." else "Fortnight starts anchored to " + anchor.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { showAnchorPicker = true }, modifier = Modifier.fillMaxWidth()) { Text(if (anchor == null) "Choose period start" else "Change period start") }
                        if (showAnchorPicker) {
                            val picker = rememberDatePickerState(initialSelectedDateMillis = anchor?.atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
                            DatePickerDialog(onDismissRequest = { showAnchorPicker = false }, confirmButton = {
                                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                                    picker.selectedDateMillis?.let { millis ->
                                        val date = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
                                        viewModel.updateSettings { it.copy(payPeriodAnchor = date) }
                                    }
                                    showAnchorPicker = false
                                }) { Text("Save") }
                            }, dismissButton = { TextButton(onClick = { showAnchorPicker = false }) { Text("Cancel") } }) {
                                DatePicker(state = picker)
                            }
                        }
                    }
                    Button(onClick = { viewModel.updateSettings { it.copy(dashboardView = DashboardView.PAY_PERIOD) } }, modifier = Modifier.fillMaxWidth()) { Text("Use pay period on dashboard") }

                    }
                }

                SettingsSubMenu.ENTRY -> {
                    FwSettingsGroup("Tracking & validation") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { Text("Live Mode"); Text("Show real-time tracker alongside manual entry", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.liveModeEnabled, onCheckedChange = { viewModel.updateSettings { latest -> latest.copy(liveModeEnabled = it) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { Text("Keyboard-based Input"); Text("Use text input instead of dials for time/date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.useTextInputForDateTime, onCheckedChange = { viewModel.updateSettings { latest -> latest.copy(useTextInputForDateTime = it) } })
                    }
                    FwSwitch("Recent Site Suggestions", settings.useRecentSiteSuggestions) { enabled -> viewModel.updateSettings { it.copy(useRecentSiteSuggestions = enabled) } }
                    FwSwitch("Overlapping Shift Detection", settings.detectOverlappingShifts) { enabled -> viewModel.updateSettings { it.copy(detectOverlappingShifts = enabled) } }
                    }
                    FwSettingsGroup("Entry fields") {
                    FwSwitch("Show Site ID Field", settings.entryShowSiteId) { enabled -> viewModel.updateSettings { it.copy(entryShowSiteId = enabled) } }
                    FwSwitch("Show Notes Field", settings.entryShowNotes) { enabled -> viewModel.updateSettings { it.copy(entryShowNotes = enabled) } }
                    FwSwitch("Show Meal/Expenses", settings.entryShowMealExpense) { enabled -> viewModel.updateSettings { it.copy(entryShowMealExpense = enabled) } }
                    FwSwitch("Show Night Allowance", settings.entryShowNightAllowance) { enabled -> viewModel.updateSettings { it.copy(entryShowNightAllowance = enabled) } }
                    FwSwitch("Show Call-Out Toggle", settings.entryShowCallOut) { enabled -> viewModel.updateSettings { it.copy(entryShowCallOut = enabled) } }
                    }
                    FwSettingsGroup("Auto-fill") {
                    FwSwitch("Use Default Site ID", settings.useDefaultSiteId) { enabled -> viewModel.updateSettings { it.copy(useDefaultSiteId = enabled) } }
                    if (settings.useDefaultSiteId) {
                        OutlinedTextField(
                            value = viewModel.defaultSiteId,
                            onValueChange = { viewModel.defaultSiteId = it },
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                            label = { Text("Default Site ID") }
                        )
                    }
                    FwSwitch("Use Default Notes", settings.useDefaultNotes) { enabled -> viewModel.updateSettings { it.copy(useDefaultNotes = enabled) } }
                    if (settings.useDefaultNotes) {
                        OutlinedTextField(
                            value = viewModel.defaultNotes,
                            onValueChange = { viewModel.defaultNotes = it },
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                            label = { Text("Default Notes") }
                        )
                    }
                    }
                }

                SettingsSubMenu.HOURS -> {
                    FwSettingsGroup("Standard work hours") {
                    val workErr = viewModel.standardWorkHours.isNotEmpty() && viewModel.standardWorkHours.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.standardWorkHours,
                        onValueChange = { if (isNumber(it)) viewModel.standardWorkHours = it },
                        isError = workErr,
                        label = { Text("Standard Day Hours (WORK)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !workErr) viewModel.persistSettings() }
                    )
                    }
                    FwSettingsGroup("Standard leave hours") {
                    Text("Default hours used when adding leave entries", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))

                    val ptoErr = viewModel.ptoStandardHours.isNotEmpty() && viewModel.ptoStandardHours.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.ptoStandardHours,
                        onValueChange = { if (isNumber(it)) viewModel.ptoStandardHours = it },
                        isError = ptoErr,
                        label = { Text("Standard PTO Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !ptoErr) viewModel.persistSettings() }
                    )
                    
                    val holErr = viewModel.holidayStandardHours.isNotEmpty() && viewModel.holidayStandardHours.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.holidayStandardHours,
                        onValueChange = { if (isNumber(it)) viewModel.holidayStandardHours = it },
                        isError = holErr,
                        label = { Text("Standard Holiday Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !holErr) viewModel.persistSettings() }
                    )

                    val sickErr = viewModel.sickStandardHours.isNotEmpty() && viewModel.sickStandardHours.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.sickStandardHours,
                        onValueChange = { if (isNumber(it)) viewModel.sickStandardHours = it },
                        isError = sickErr,
                        label = { Text("Standard Sick Leave Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !sickErr) viewModel.persistSettings() }
                    )

                    val bereaveErr = viewModel.bereavementStandardHours.isNotEmpty() && viewModel.bereavementStandardHours.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.bereavementStandardHours,
                        onValueChange = { if (isNumber(it)) viewModel.bereavementStandardHours = it },
                        isError = bereaveErr,
                        label = { Text("Standard Bereavement Hours") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !bereaveErr) viewModel.persistSettings() }
                    )
                    }
                }

                SettingsSubMenu.APPEARANCE -> {
                    FwSettingsGroup("Theme") {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(selected = settings.themeMode == mode, onClick = { viewModel.updateSettings { latest -> latest.copy(themeMode = mode) } }, label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    }
                    FwSettingsGroup("Dashboard") {
                    Text("Default Dashboard View", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardView.entries.forEach { view -> FilterChip(selected = settings.dashboardView == view, onClick = { viewModel.updateSettings { latest -> latest.copy(dashboardView = view) } }, label = { Text(if (view == DashboardView.PAY_PERIOD) "Pay period" else view.name.lowercase().replaceFirstChar { it.uppercase() }) }) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { Text("Detailed Shift View"); Text("Show start/finish times on Dashboard", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.showDetailedView, onCheckedChange = { viewModel.updateSettings { latest -> latest.copy(showDetailedView = it) } })
                    }
                    FwSwitch("Show earnings on dashboard", settings.showEarningsOnDashboard) { enabled -> viewModel.updateSettings { it.copy(showEarningsOnDashboard = enabled) } }
                    }
                    FwSettingsGroup("Time format") {
                    FwSwitch("Use 24-hour time format", settings.use24HourFormat) { enabled -> viewModel.updateSettings { it.copy(use24HourFormat = enabled) } }
                    }
                    FwSettingsGroup("Shift colours") {
                    Text("The vivid palette distinguishes shift types on dashboard cards. Previously customised colours are retained unless they match an old default.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        viewModel.updateSettings { it.copy(workShiftColor = ShiftPalette.WORK, ptoShiftColor = ShiftPalette.PTO, holidayShiftColor = ShiftPalette.HOLIDAY, sickShiftColor = ShiftPalette.SICK, bereavementShiftColor = ShiftPalette.BEREAVEMENT) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Apply vivid default colours") }
                    ColorPickerRow("Work", ShiftType.WORK, settings.workShiftColor) { viewModel.updateSettings { latest -> latest.copy(workShiftColor = it) } }
                    ColorPickerRow("PTO", ShiftType.PTO, settings.ptoShiftColor) { viewModel.updateSettings { latest -> latest.copy(ptoShiftColor = it) } }
                    ColorPickerRow("Holiday", ShiftType.PUBLIC_HOLIDAY, settings.holidayShiftColor) { viewModel.updateSettings { latest -> latest.copy(holidayShiftColor = it) } }
                    ColorPickerRow("Sick", ShiftType.SICK_LEAVE, settings.sickShiftColor) { viewModel.updateSettings { latest -> latest.copy(sickShiftColor = it) } }
                    ColorPickerRow("Bereavement", ShiftType.BEREAVEMENT_LEAVE, settings.bereavementShiftColor) { viewModel.updateSettings { latest -> latest.copy(bereavementShiftColor = it) } }
                    }
                    FwSettingsGroup("Statistics") {
                    FwSwitch("Show visual trends chart", settings.showHourTrends) { enabled -> viewModel.updateSettings { it.copy(showHourTrends = enabled) } }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Count Leave as Days")
                            Text("Show leave as 1 day instead of total hours", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.showLeaveAsDays, onCheckedChange = { viewModel.updateSettings { latest -> latest.copy(showLeaveAsDays = it) } })
                    }
                    }
                }

                SettingsSubMenu.REPORT -> {
                    FwSettingsGroup("Profile") {
                    OutlinedTextField(
                        value = viewModel.userName,
                        onValueChange = { viewModel.userName = it },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                        label = { Text("User Name") }
                    )
                    }
                    FwSettingsGroup("Report title") {
                    FwSwitch("Show Report Title", settings.showReportTitle) { enabled -> viewModel.updateSettings { it.copy(showReportTitle = enabled) } }
                    if (settings.showReportTitle) {
                        OutlinedTextField(
                            value = viewModel.reportTitle,
                            onValueChange = { viewModel.reportTitle = it },
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                            label = { Text("Report Title") }
                        )
                    }
                    }
                    FwSettingsGroup("Signature") {
                    FwSwitch("Include Signature Line", settings.showSignatureLine) { enabled -> viewModel.updateSettings { it.copy(showSignatureLine = enabled) } }
                    Button(onClick = { showSignaturePad = true }, modifier = Modifier.fillMaxWidth()) { Text(if (settings.userSignature == null) "Draw Digital Signature" else "Update Digital Signature") }
                    }
                    FwSettingsGroup("Report contents") {
                    FwSwitch("Show Earnings on Report", settings.showEarningsOnReport) { enabled -> viewModel.updateSettings { it.copy(showEarningsOnReport = enabled) } }
                    FwSwitch("Show Period Comments", settings.showPeriodComments) { enabled -> viewModel.updateSettings { it.copy(showPeriodComments = enabled) } }
                    FwSwitch("Show Date Range", settings.showPeriod) { enabled -> viewModel.updateSettings { it.copy(showPeriod = enabled) } }
                    FwSwitch("Show Last Day of Pay", settings.showLastDayOfPay) { enabled -> viewModel.updateSettings { it.copy(showLastDayOfPay = enabled) } }
                    FwSwitch("Show Site ID in Reports", settings.showReportSiteId) { enabled -> viewModel.updateSettings { it.copy(showReportSiteId = enabled) } }
                    FwSwitch("Show Notes in Reports", settings.showReportNotes) { enabled -> viewModel.updateSettings { it.copy(showReportNotes = enabled) } }
                    }
                }

                SettingsSubMenu.BACKUP -> {
                    FwSettingsGroup("Excel backup & restore") {
                    Text("A verified daily snapshot is saved privately when the app is open. Up to 14 daily copies are retained. Export a copy outside the app for protection against uninstall or phone loss.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { automaticLauncher.launch("FW_Timesheets_Automatic_Backup.xlsx") }, modifier = Modifier.fillMaxWidth()) { Text("Export Latest Automatic Backup") }
                    Text("Backups include your shifts, comments and settings. Keep a verified copy outside the app.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { 
                        val dateStr = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd-MMM-yyyy_HH-mm-ss"))
                        exportLauncher.launch("Timesheet_Backup_$dateStr.xlsx") 
                    }, modifier = Modifier.fillMaxWidth()) { Text("Export Excel Backup") }
                    OutlinedButton(onClick = { importLauncher.launch("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") }, modifier = Modifier.fillMaxWidth()) { Text("Import Excel Backup") }
                    
                    OutlinedButton(onClick = {
                        val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd-MMM-yyyy_HH-mm-ss"))
                        recoveryLauncher.launch("Timesheet_Recovery_$stamp.xlsx")
                    }, modifier = Modifier.fillMaxWidth()) { Text("Export Latest Recovery Copy") }
                    }
                    FwSettingsGroup("Advanced") {
                        FwSettingsLink("Reset & delete", "Reset preferences or remove work records") { navigate(SettingsSubMenu.DANGER) }
                    }
                }

                SettingsSubMenu.DANGER -> {
                    FwSettingsGroup("Destructive actions") {
                        Text("Export a fresh backup before changing or deleting records. Reset keeps dated pay history and active live-shift state.", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { showResetConfirm = true }, modifier = Modifier.fillMaxWidth()) { Text("Reset Settings") }
                        OutlinedButton(onClick = { showDeleteAllConfirm = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete All Shift Data") }
                    }
                }

                SettingsSubMenu.ABOUT -> {
                    OutlinedButton(onClick = onCheckUpdate, modifier = Modifier.fillMaxWidth()) { Text("Check for updates") }
                    Text("Change Log", style = MaterialTheme.typography.titleMedium)
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("v1.7", fontWeight = FontWeight.Bold)
                            Text("Settings regrouped by task with dedicated pay, entry, display and recovery screens.", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider()
                            Text("v1.6", fontWeight = FontWeight.Bold)
                            Text("Dated pay profiles, FW visual identity and reorganised settings.", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider()
                            Text("v1.5", fontWeight = FontWeight.Bold)
                            Text("• Daily local backups.\n• Overnight and live-shift fixes.\n• Input validation and weekly overtime corrections.", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("v1.4", fontWeight = FontWeight.Bold)
                            Text("• Verified backups and safer restores.\n• In-app update checks.\n• New FW Timesheets installation.", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("v1.3", fontWeight = FontWeight.Bold)
                            Text("• Dash Swiping: Swipe left/right on the dashboard to change weeks.\n• Live Mode Notes: Add/edit notes while tracking a live shift.\n• Public Holiday Worked: Option to mark standard shifts as worked on a public holiday.\n• PH Stats & Reports: Added PH counter to stats and indicators to all reports.", style = MaterialTheme.typography.bodySmall)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("v1.2", fontWeight = FontWeight.Bold)
                            Text("• Absolute Persistence: Resolved input flickering.\n• Fixed User Name stability.\n• Optimized background data management.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Version " + (androidx.compose.ui.platform.LocalContext.current.packageManager.getPackageInfo(androidx.compose.ui.platform.LocalContext.current.packageName, 0).versionName ?: "unknown"), style = MaterialTheme.typography.labelSmall)
                        Text("Created by Jesse Walls", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    if (showDeleteAllConfirm) {
        AlertDialog(onDismissRequest = { showDeleteAllConfirm = false }, title = { Text("Delete All Data?") }, text = { Text(viewModel.cleanupError ?: "All shifts and comments will be removed after a verified recovery copy is created.") }, confirmButton = { TextButton(enabled = !viewModel.cleanupBusy, onClick = { viewModel.deleteAllData { showDeleteAllConfirm = false } }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete Everything") } }, dismissButton = { TextButton(onClick = { showDeleteAllConfirm = false }) { Text("Cancel") } })
    }

    if (showResetConfirm) {
        AlertDialog(onDismissRequest = { showResetConfirm = false }, title = { Text("Reset Settings?") }, text = { Text("This resets most preferences to defaults, including report/signature and allowance defaults. Your shifts, base hourly rate, dated pay history and active live shift are preserved.") }, confirmButton = { TextButton(onClick = { viewModel.resetToDefaults { showResetConfirm = false } }) { Text("Reset Everything") } }, dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } })
    }

    if (showSignaturePad) {
        SignaturePad(onDismiss = { showSignaturePad = false }, onSave = { base64 -> viewModel.updateSettings { latest -> latest.copy(userSignature = base64) }; showSignaturePad = false })
    }
}

@Composable
fun ColorPickerRow(label: String, type: ShiftType, selectedColor: Long, onColorSelected: (Long) -> Unit) {
    val effectiveColor = ShiftPalette.resolve(type, selectedColor)
    val colors = (listOf(ShiftPalette.default(type), effectiveColor, ShiftPalette.WORK, ShiftPalette.PTO, ShiftPalette.HOLIDAY, ShiftPalette.SICK, ShiftPalette.BEREAVEMENT, 0xFF1976D2, 0xFF00838F, 0xFFF06292, 0xFFE0E0E0, 0xFFBBDEFB, 0xFFC8E6C9, 0xFFFFCDD2, 0xFFF8BBD0)).distinct().filter { it != ShiftPalette.legacyDefault(type) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            items(colors) { colorLong ->
                val color = Color(colorLong)
                val isSelected = effectiveColor == colorLong
                Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent).padding(3.dp).clip(CircleShape).background(color).border(width = if (isSelected) 3.dp else 1.dp, color = if (isSelected) Color.White else Color.Gray.copy(alpha = 0.3f), shape = CircleShape).clickable { onColorSelected(colorLong) }, contentAlignment = Alignment.Center) {
                    if (isSelected) { Icon(imageVector = Icons.Default.Check, contentDescription = "Selected", tint = if (color.luminance() > 0.179f) Color.Black else Color.White, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

@Composable
private fun FwSettingsLink(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FwSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


@Composable
private fun FwSettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
