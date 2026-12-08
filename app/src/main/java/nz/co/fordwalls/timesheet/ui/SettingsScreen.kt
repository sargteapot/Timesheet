package nz.co.fordwalls.timesheet.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
    MAIN, APPEARANCE, PREMIUM, GLOBAL, REPORT, DATA_DEFAULTS, STATS_DEFAULTS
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
    var currentSubMenu by remember { mutableStateOf(SettingsSubMenu.MAIN) }
    val scrollState = rememberScrollState()
    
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
                        SettingsSubMenu.APPEARANCE -> "Appearance"
                        SettingsSubMenu.PREMIUM -> "Premium & Advanced"
                        SettingsSubMenu.GLOBAL -> "Global Preferences"
                        SettingsSubMenu.REPORT -> "Report Settings"
                        SettingsSubMenu.DATA_DEFAULTS -> "Data & Defaults"
                        SettingsSubMenu.STATS_DEFAULTS -> "Statistics & Leave Defaults"
                    })
                },
                navigationIcon = {
                    IconButton(onClick = { 
                        viewModel.persistSettings() // Final safety save
                        if (currentSubMenu == SettingsSubMenu.MAIN) onBack() 
                        else currentSubMenu = SettingsSubMenu.MAIN 
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).padding(16.dp).verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (currentSubMenu) {
                SettingsSubMenu.MAIN -> {
                    Text("User Profile", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = viewModel.userName,
                        onValueChange = { viewModel.userName = it },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                        label = { Text("User Name") }
                    )
                    
                    val rateError = viewModel.hourlyRate.isNotEmpty() && viewModel.hourlyRate.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.hourlyRate,
                        onValueChange = { if (isNumber(it)) viewModel.hourlyRate = it },
                        isError = rateError,
                        label = { Text("Hourly Rate ($)") },
                        supportingText = { if (rateError) Text("Invalid number", color = MaterialTheme.colorScheme.error) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !rateError) viewModel.persistSettings() }
                    )

                    HorizontalDivider()

                    ListItem(headlineContent = { Text("Dashboard Appearance") }, supportingContent = { Text("Colors, Dark Mode, and Detailed View") }, trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }, modifier = Modifier.clickable { currentSubMenu = SettingsSubMenu.APPEARANCE })
                    ListItem(headlineContent = { Text("Global Preferences") }, supportingContent = { Text("Live Mode, Formats, and Cycle Config") }, trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }, modifier = Modifier.clickable { currentSubMenu = SettingsSubMenu.GLOBAL })
                    ListItem(headlineContent = { Text("Report Settings") }, supportingContent = { Text("Titles, Signatures, and Field Visibility") }, trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }, modifier = Modifier.clickable { currentSubMenu = SettingsSubMenu.REPORT })
                    ListItem(headlineContent = { Text("Data & Auto-fill Defaults") }, supportingContent = { Text("Backup, Site IDs, and Default Notes") }, trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }, modifier = Modifier.clickable { currentSubMenu = SettingsSubMenu.DATA_DEFAULTS })
                    ListItem(headlineContent = { Text("Premium & Advanced Features") }, supportingContent = { Text("Overtime, Allowances, and Call-outs") }, trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }, modifier = Modifier.clickable { currentSubMenu = SettingsSubMenu.PREMIUM })
                    ListItem(headlineContent = { Text("Statistics & Leave Defaults") }, supportingContent = { Text("Per-leave standard hours and trends") }, trailingContent = { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }, modifier = Modifier.clickable { currentSubMenu = SettingsSubMenu.STATS_DEFAULTS })

                    HorizontalDivider()
                    
                    OutlinedButton(onClick = onCheckUpdate, modifier = Modifier.fillMaxWidth()) { Text("Check for updates") }
                    Text("Change Log", style = MaterialTheme.typography.titleMedium)
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

                SettingsSubMenu.APPEARANCE -> {
                    Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(selected = settings.themeMode == mode, onClick = { viewModel.updateSettings(settings.copy(themeMode = mode)) }, label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { Text("Detailed Shift View"); Text("Show start/finish times on Dashboard", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.showDetailedView, onCheckedChange = { viewModel.updateSettings(settings.copy(showDetailedView = it)) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Earnings on Dashboard")
                        Switch(checked = settings.showEarningsOnDashboard, onCheckedChange = { viewModel.updateSettings(settings.copy(showEarningsOnDashboard = it)) })
                    }
                    HorizontalDivider()
                    Text("Shift Colors", style = MaterialTheme.typography.titleMedium)
                    ColorPickerRow("Work", settings.workShiftColor) { viewModel.updateSettings(settings.copy(workShiftColor = it)) }
                    ColorPickerRow("PTO", settings.ptoShiftColor) { viewModel.updateSettings(settings.copy(ptoShiftColor = it)) }
                    ColorPickerRow("Holiday", settings.holidayShiftColor) { viewModel.updateSettings(settings.copy(holidayShiftColor = it)) }
                    ColorPickerRow("Sick", settings.sickShiftColor) { viewModel.updateSettings(settings.copy(sickShiftColor = it)) }
                    ColorPickerRow("Bereavement", settings.bereavementShiftColor) { viewModel.updateSettings(settings.copy(bereavementShiftColor = it)) }
                }

                SettingsSubMenu.GLOBAL -> {
                    Text("Tracking Modes", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { Text("Live Mode"); Text("Replace 'Add Shift' with real-time tracker", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.liveModeEnabled, onCheckedChange = { viewModel.updateSettings(settings.copy(liveModeEnabled = it)) })
                    }
                    HorizontalDivider()
                    Text("Cycle Configuration", style = MaterialTheme.typography.titleMedium)
                    Text("Week Start Day", style = MaterialTheme.typography.labelMedium)
                    ScrollableTabRow(selectedTabIndex = WeekStartDay.entries.indexOf(settings.weekStartDay), edgePadding = 0.dp, divider = {}) {
                        WeekStartDay.entries.forEach { day -> Tab(selected = settings.weekStartDay == day, onClick = { viewModel.updateSettings(settings.copy(weekStartDay = day)) }, text = { Text(day.name.take(3)) }) }
                    }
                    Text("Pay Period Type", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PayPeriodType.entries.forEach { type -> FilterChip(selected = settings.payPeriodType == type, onClick = { viewModel.updateSettings(settings.copy(payPeriodType = type)) }, label = { Text(type.name.replace("_", " ")) }) }
                    }
                    Text("Default Dashboard View", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardView.entries.forEach { view -> FilterChip(selected = settings.dashboardView == view, onClick = { viewModel.updateSettings(settings.copy(dashboardView = view)) }, label = { Text(view.name) }) }
                    }
                    HorizontalDivider()
                    Text("Time & Date Styles", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Use 24-Hour Format"); Switch(checked = settings.use24HourFormat, onCheckedChange = { viewModel.updateSettings(settings.copy(use24HourFormat = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { Text("Keyboard-based Input"); Text("Use text input instead of dials for time/date", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.useTextInputForDateTime, onCheckedChange = { viewModel.updateSettings(settings.copy(useTextInputForDateTime = it)) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Recent Site Suggestions"); Switch(checked = settings.useRecentSiteSuggestions, onCheckedChange = { viewModel.updateSettings(settings.copy(useRecentSiteSuggestions = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Overlapping Shift Detection"); Switch(checked = settings.detectOverlappingShifts, onCheckedChange = { viewModel.updateSettings(settings.copy(detectOverlappingShifts = it)) }) }
                }

                SettingsSubMenu.REPORT -> {
                    Text("Report Header", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Report Title"); Switch(checked = settings.showReportTitle, onCheckedChange = { viewModel.updateSettings(settings.copy(showReportTitle = it)) }) }
                    if (settings.showReportTitle) {
                        OutlinedTextField(
                            value = viewModel.reportTitle,
                            onValueChange = { viewModel.reportTitle = it },
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                            label = { Text("Report Title") }
                        )
                    }
                    HorizontalDivider()
                    Text("Signatures", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Include Signature Line"); Switch(checked = settings.showSignatureLine, onCheckedChange = { viewModel.updateSettings(settings.copy(showSignatureLine = it)) }) }
                    Button(onClick = { showSignaturePad = true }, modifier = Modifier.fillMaxWidth()) { Text(if (settings.userSignature == null) "Draw Digital Signature" else "Update Digital Signature") }
                    HorizontalDivider()
                    Text("Insights & Earnings", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Earnings on Report"); Switch(checked = settings.showEarningsOnReport, onCheckedChange = { viewModel.updateSettings(settings.copy(showEarningsOnReport = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Visual Trends Chart"); Switch(checked = settings.showHourTrends, onCheckedChange = { viewModel.updateSettings(settings.copy(showHourTrends = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Period Comments"); Switch(checked = settings.showPeriodComments, onCheckedChange = { viewModel.updateSettings(settings.copy(showPeriodComments = it)) }) }
                    HorizontalDivider()
                    Text("Table Visibility", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Date Range"); Switch(checked = settings.showPeriod, onCheckedChange = { viewModel.updateSettings(settings.copy(showPeriod = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Last Day of Pay"); Switch(checked = settings.showLastDayOfPay, onCheckedChange = { viewModel.updateSettings(settings.copy(showLastDayOfPay = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Site ID in Reports"); Switch(checked = settings.showReportSiteId, onCheckedChange = { viewModel.updateSettings(settings.copy(showReportSiteId = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Notes in Reports"); Switch(checked = settings.showReportNotes, onCheckedChange = { viewModel.updateSettings(settings.copy(showReportNotes = it)) }) }
                }

                SettingsSubMenu.DATA_DEFAULTS -> {
                    Text("Auto-fill Defaults", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Use Default Site ID"); Switch(checked = settings.useDefaultSiteId, onCheckedChange = { viewModel.updateSettings(settings.copy(useDefaultSiteId = it)) }) }
                    if (settings.useDefaultSiteId) {
                        OutlinedTextField(
                            value = viewModel.defaultSiteId,
                            onValueChange = { viewModel.defaultSiteId = it },
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                            label = { Text("Default Site ID") }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Use Default Notes"); Switch(checked = settings.useDefaultNotes, onCheckedChange = { viewModel.updateSettings(settings.copy(useDefaultNotes = it)) }) }
                    if (settings.useDefaultNotes) {
                        OutlinedTextField(
                            value = viewModel.defaultNotes,
                            onValueChange = { viewModel.defaultNotes = it },
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.persistSettings() },
                            label = { Text("Default Notes") }
                        )
                    }
                    HorizontalDivider()
                    Text("Manual Entry Toggles", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Site ID Field"); Switch(checked = settings.entryShowSiteId, onCheckedChange = { viewModel.updateSettings(settings.copy(entryShowSiteId = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Notes Field"); Switch(checked = settings.entryShowNotes, onCheckedChange = { viewModel.updateSettings(settings.copy(entryShowNotes = it)) }) }
                    HorizontalDivider()
                    Text("Backup & Cleanup", style = MaterialTheme.typography.titleMedium)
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

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showResetConfirm = true }, modifier = Modifier.weight(1f)) {
                            Text("Reset Settings")
                        }
                        Button(onClick = { showDeleteAllConfirm = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                            Text("Delete Data")
                        }
                    }
                }

                SettingsSubMenu.STATS_DEFAULTS -> {
                    Text("Standard Hours per Type", style = MaterialTheme.typography.titleMedium)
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

                    HorizontalDivider()
                    Text("Insight Controls", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { 
                        Text("Show Visual Trends Chart")
                        Switch(checked = settings.showHourTrends, onCheckedChange = { viewModel.updateSettings(settings.copy(showHourTrends = it)) }) 
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Count Leave as Days")
                            Text("Show leave as 1 day instead of total hours", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = settings.showLeaveAsDays, onCheckedChange = { viewModel.updateSettings(settings.copy(showLeaveAsDays = it)) })
                    }
                }

                SettingsSubMenu.PREMIUM -> {
                    Text("Entry Visibility", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Meal/Expenses"); Switch(checked = settings.entryShowMealExpense, onCheckedChange = { viewModel.updateSettings(settings.copy(entryShowMealExpense = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Night Allowance"); Switch(checked = settings.entryShowNightAllowance, onCheckedChange = { viewModel.updateSettings(settings.copy(entryShowNightAllowance = it)) }) }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Show Call-Out Toggle"); Switch(checked = settings.entryShowCallOut, onCheckedChange = { viewModel.updateSettings(settings.copy(entryShowCallOut = it)) }) }
                    HorizontalDivider()
                    Text("Standard Values", style = MaterialTheme.typography.titleMedium)
                    
                    val workErr = viewModel.standardWorkHours.isNotEmpty() && viewModel.standardWorkHours.toFloatOrNull() == null
                    OutlinedTextField(
                        value = viewModel.standardWorkHours,
                        onValueChange = { if (isNumber(it)) viewModel.standardWorkHours = it },
                        isError = workErr,
                        label = { Text("Standard Day Hours (WORK)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !workErr) viewModel.persistSettings() }
                    )
                    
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

                    HorizontalDivider()
                    Text("Additional Pay & Tool Allowance", style = MaterialTheme.typography.titleMedium)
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
                    Button(onClick = { viewModel.persistSettings() }, modifier = Modifier.fillMaxWidth()) { Text("Save allowance settings") }
                    HorizontalDivider()
                    Text("Overtime Calculations", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Enable Overtime Multipliers"); Switch(checked = settings.overtimeThresholdEnabled, onCheckedChange = { viewModel.updateSettings(settings.copy(overtimeThresholdEnabled = it)) }) }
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
        }
    }

    if (showDeleteAllConfirm) {
        AlertDialog(onDismissRequest = { showDeleteAllConfirm = false }, title = { Text("Delete All Data?") }, text = { Text(viewModel.cleanupError ?: "All shifts and comments will be removed after a verified recovery copy is created.") }, confirmButton = { TextButton(enabled = !viewModel.cleanupBusy, onClick = { viewModel.deleteAllData { showDeleteAllConfirm = false } }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete Everything") } }, dismissButton = { TextButton(onClick = { showDeleteAllConfirm = false }) { Text("Cancel") } })
    }

    if (showResetConfirm) {
        AlertDialog(onDismissRequest = { showResetConfirm = false }, title = { Text("Reset Settings?") }, text = { Text("This will restore all preferences (colors, rates, thresholds) to factory defaults. Your shifts will NOT be deleted.") }, confirmButton = { TextButton(onClick = { viewModel.resetToDefaults { showResetConfirm = false } }) { Text("Reset Everything") } }, dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } })
    }

    if (showSignaturePad) {
        SignaturePad(onDismiss = { showSignaturePad = false }, onSave = { base64 -> viewModel.updateSettings(settings.copy(userSignature = base64)); showSignaturePad = false })
    }
}

@Composable
fun ColorPickerRow(label: String, selectedColor: Long, onColorSelected: (Long) -> Unit) {
    val colors = listOf(0xFFE0E0E0, 0xFF9E9E9E, 0xFFBBDEFB, 0xFF64B5F6, 0xFFC8E6C9, 0xFF81C784, 0xFFFFF9C4, 0xFFFFF176, 0xFFFFCDD2, 0xFFE57373, 0xFFF8BBD0, 0xFFF06292)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            items(colors) { colorLong ->
                val color = Color(colorLong)
                val isSelected = selectedColor == colorLong
                Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent).padding(3.dp).clip(CircleShape).background(color).border(width = if (isSelected) 3.dp else 1.dp, color = if (isSelected) Color.White else Color.Gray.copy(alpha = 0.3f), shape = CircleShape).clickable { onColorSelected(colorLong) }, contentAlignment = Alignment.Center) {
                    if (isSelected) { Icon(imageVector = Icons.Default.Check, contentDescription = "Selected", tint = if (color.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

private fun Modifier.onFocusChanged(onFocusChanged: (androidx.compose.ui.focus.FocusState) -> Unit): Modifier = this.onFocusChanged { state -> onFocusChanged(state) }
