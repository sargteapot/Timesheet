package nz.co.fordwalls.timesheet.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nz.co.fordwalls.timesheet.data.model.ShiftType
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftEntryScreen(
    viewModel: ShiftEntryViewModel,
    showSiteId: Boolean = true,
    showNotes: Boolean = true,
    showMealExpense: Boolean = false,
    showNightAllowance: Boolean = false,
    showCallOut: Boolean = false,
    use24Hour: Boolean = true,
    useTextInput: Boolean = false,
    useSuggestions: Boolean = false,
    detectConflicts: Boolean = false,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit
) {
    val scrollState = rememberScrollState()
    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    
    val recentSites by viewModel.recentSiteIds.collectAsState()
    var showSitesDropdown by remember { mutableStateOf(false) }

    val timeFormat = if (use24Hour) "H:mm" else "h:mm a"
    val timeFormatter = DateTimeFormatter.ofPattern(timeFormat)

    // --- DEFERRED STATES ---
    var localSiteId by remember(viewModel.equipmentId) { mutableStateOf(viewModel.equipmentId) }
    var localNotes by remember(viewModel.notes) { mutableStateOf(viewModel.notes) }
    var localBreak by remember(viewModel.unpaidBreakMinutes) { mutableStateOf(viewModel.unpaidBreakMinutes) }
    var localTotalOverride by remember(viewModel.totalHours) { mutableStateOf(viewModel.totalHours) }
    var localExpense by remember(viewModel.expenseAmount) { mutableStateOf(viewModel.expenseAmount) }

    val isNumber = { text: String -> text.isEmpty() || text.matches(Regex("""^\d*\.?\d{0,2}$""")) }
    val isInt = { text: String -> text.isEmpty() || text.all { it.isDigit() } }

    LaunchedEffect(viewModel.date, viewModel.startTime, viewModel.endTime, viewModel.shiftType) {
        if (detectConflicts) { viewModel.checkForConflicts() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shift details", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = { IconButton(onClick = { showDeleteConfirm = true }) { Icon(Icons.Default.Delete, contentDescription = "Delete Shift", tint = MaterialTheme.colorScheme.error) } }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).padding(16.dp).verticalScroll(scrollState).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (detectConflicts && viewModel.hasConflict) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Warning: This shift overlaps with another entry on the same day.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }

            // Shift Type
            Text("Type of entry", style = MaterialTheme.typography.labelMedium)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ShiftType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = viewModel.shiftType == type,
                        onClick = { viewModel.onShiftTypeChanged(type) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = ShiftType.entries.size),
                        label = { Text(type.name.take(6), fontSize = 10.sp, maxLines = 1) }
                    )
                }
            }

            // Date
            OutlinedTextField(
                value = viewModel.date.format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy")),
                onValueChange = {}, label = { Text("Date") }, readOnly = true, modifier = Modifier.fillMaxWidth(),
                trailingIcon = { IconButton(onClick = { showDatePicker = true }) { Icon(Icons.Default.DateRange, contentDescription = "Select Date") } }
            )

            if (viewModel.shiftType == ShiftType.WORK) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedCard(onClick = { showStartTimePicker = true }, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(16.dp)) { Text("Start Time", style = MaterialTheme.typography.labelMedium); Text(viewModel.startTime.format(timeFormatter), style = MaterialTheme.typography.headlineSmall) }
                    }
                    OutlinedCard(onClick = { showEndTimePicker = true }, modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(16.dp)) { Text("Finish Time", style = MaterialTheme.typography.labelMedium); Text(viewModel.endTime.format(timeFormatter), style = MaterialTheme.typography.headlineSmall) }
                    }
                }

                val breakErr = localBreak.isNotEmpty() && localBreak.toIntOrNull() == null
                OutlinedTextField(
                    value = localBreak, onValueChange = { if (isInt(it)) localBreak = it },
                    isError = breakErr, label = { Text("Unpaid Break (Minutes)") },
                    supportingText = { if (breakErr) Text("Must be a whole number", color = MaterialTheme.colorScheme.error) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !breakErr) viewModel.unpaidBreakMinutes = localBreak }
                )
                
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (showNightAllowance) { Checkbox(checked = viewModel.nightShiftAllowance, onCheckedChange = { viewModel.nightShiftAllowance = it }); Text("Apply Night Allowance", style = MaterialTheme.typography.bodyMedium); Spacer(modifier = Modifier.width(16.dp)) }
                    if (showCallOut) { Checkbox(checked = viewModel.callOutRounded, onCheckedChange = { viewModel.callOutRounded = it }); Text("Call-Out", style = MaterialTheme.typography.bodyMedium); Spacer(modifier = Modifier.width(16.dp)) }
                    Checkbox(checked = viewModel.isPublicHoliday, onCheckedChange = { viewModel.isPublicHoliday = it }); Text("Public Holiday", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                val overrideErr = localTotalOverride.isNotEmpty() && localTotalOverride.toFloatOrNull() == null
                OutlinedTextField(
                    value = localTotalOverride, onValueChange = { if (isNumber(it)) localTotalOverride = it },
                    isError = overrideErr, label = { Text("Total Hours Override") },
                    supportingText = { if (overrideErr) Text("Invalid number", color = MaterialTheme.colorScheme.error) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !overrideErr) viewModel.totalHours = localTotalOverride }
                )
            }

            if (showMealExpense) {
                val expenseErr = localExpense.isNotEmpty() && localExpense.toFloatOrNull() == null
                OutlinedTextField(
                    value = localExpense, onValueChange = { if (isNumber(it)) localExpense = it },
                    isError = expenseErr, label = { Text("Meal / Expenses ($)") },
                    supportingText = { if (expenseErr) Text("Invalid amount", color = MaterialTheme.colorScheme.error) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused && !expenseErr) viewModel.expenseAmount = localExpense }
                )
            }

            if (showSiteId) {
                Box {
                    OutlinedTextField(
                        value = localSiteId, onValueChange = { localSiteId = it; if (useSuggestions) showSitesDropdown = true },
                        label = { Text("Equipment ID / Site / Tags") },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.equipmentId = localSiteId },
                        trailingIcon = { if (useSuggestions && recentSites.isNotEmpty()) { IconButton(onClick = { showSitesDropdown = !showSitesDropdown }) { Icon(Icons.Default.ArrowDropDown, contentDescription = null) } } }
                    )
                    if (useSuggestions && showSitesDropdown && recentSites.isNotEmpty()) {
                        DropdownMenu(expanded = showSitesDropdown, onDismissRequest = { showSitesDropdown = false }, modifier = Modifier.fillMaxWidth(0.9f)) {
                            Text("Recent Sites", modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.labelSmall)
                            recentSites.forEach { site -> DropdownMenuItem(text = { Text(site) }, onClick = { localSiteId = site; viewModel.equipmentId = site; showSitesDropdown = false }) }
                        }
                    }
                }
            }

            if (showNotes) {
                OutlinedTextField(
                    value = localNotes, onValueChange = { localNotes = it },
                    label = { Text("Notes") }, modifier = Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) viewModel.notes = localNotes },
                    minLines = 3
                )
            }

            viewModel.saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = { 
                viewModel.equipmentId = localSiteId
                viewModel.notes = localNotes
                viewModel.unpaidBreakMinutes = localBreak.ifBlank { "0" }
                viewModel.totalHours = localTotalOverride
                viewModel.expenseAmount = localExpense.ifBlank { "0" }
                viewModel.saveShift(onSaved) 
            }, enabled = !viewModel.saving, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) { Text(if (viewModel.saving) "Saving…" else "Save Shift") }

            if (showDeleteConfirm) {
                AlertDialog(onDismissRequest = { showDeleteConfirm = false }, title = { Text("Delete Shift?") }, text = { Text("Are you sure you want to delete this shift entry? This cannot be undone.") }, confirmButton = { TextButton(onClick = { viewModel.deleteShift(onDeleted); showDeleteConfirm = false }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") } }, dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } })
            }
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = viewModel.date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(onDismissRequest = { showDatePicker = false }, confirmButton = { TextButton(onClick = { dpState.selectedDateMillis?.let { viewModel.date = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate() }; showDatePicker = false }) { Text("OK") } }) { DatePicker(state = dpState) }
    }

    if (showStartTimePicker) {
        TimePickerDialog(initialHour = viewModel.startTime.hour, initialMinute = viewModel.startTime.minute, is24Hour = use24Hour, useTextInput = useTextInput, onDismiss = { showStartTimePicker = false }, onConfirm = { h, m -> viewModel.startTime = LocalTime.of(h, m); showStartTimePicker = false })
    }

    if (showEndTimePicker) {
        TimePickerDialog(initialHour = viewModel.endTime.hour, initialMinute = viewModel.endTime.minute, is24Hour = use24Hour, useTextInput = useTextInput, onDismiss = { showEndTimePicker = false }, onConfirm = { h, m -> viewModel.endTime = LocalTime.of(h, m); showEndTimePicker = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(initialHour: Int, initialMinute: Int, is24Hour: Boolean, useTextInput: Boolean, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val tpState = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = is24Hour)
    AlertDialog(onDismissRequest = onDismiss, confirmButton = { TextButton(onClick = { onConfirm(tpState.hour, tpState.minute) }) { Text("OK") } }, dismissButton = { TextButton(onClick = { onDismiss() }) { Text("Cancel") } }, text = { Column(horizontalAlignment = Alignment.CenterHorizontally) { if (useTextInput) { TimeInput(state = tpState) } else { TimePicker(state = tpState) } } })
}
