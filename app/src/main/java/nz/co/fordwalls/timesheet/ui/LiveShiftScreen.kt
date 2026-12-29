package nz.co.fordwalls.timesheet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nz.co.fordwalls.timesheet.data.model.LiveStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveShiftScreen(
    viewModel: LiveShiftViewModel,
    use24Hour: Boolean = true,
    useTextInput: Boolean = false,
    showCallOut: Boolean = false,
    showMealAllowance: Boolean = false,
    onBack: () -> Unit
) {
    val status by viewModel.status
    val elapsedTime by viewModel.elapsedTime
    
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Live shift", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            viewModel.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            // Large Segment Timer
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when(status) {
                        LiveStatus.ON_DUTY -> "ON DUTY"
                        LiveStatus.REST -> "RESTING"
                        LiveStatus.OFF_DUTY -> "READY"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = when(status) {
                        LiveStatus.ON_DUTY -> MaterialTheme.colorScheme.primary
                        LiveStatus.REST -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = formatMillis(elapsedTime),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    fontSize = 64.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons
            Button(
                onClick = { 
                    viewModel.manualTimeMillis = System.currentTimeMillis()
                    viewModel.showStartDialog = true 
                },
                modifier = Modifier.fillMaxWidth().height(80.dp),
                enabled = viewModel.ready && !viewModel.busy && status != LiveStatus.ON_DUTY,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ON DUTY", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { 
                    viewModel.manualTimeMillis = System.currentTimeMillis()
                    viewModel.showRestDialog = true 
                },
                modifier = Modifier.fillMaxWidth().height(80.dp),
                enabled = viewModel.ready && !viewModel.busy && status == LiveStatus.ON_DUTY,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Icon(Icons.Default.Coffee, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("REST", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { 
                    viewModel.manualTimeMillis = System.currentTimeMillis()
                    viewModel.showEndDialog = true 
                },
                modifier = Modifier.fillMaxWidth().height(80.dp),
                enabled = viewModel.ready && !viewModel.busy && status != LiveStatus.OFF_DUTY,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Stop, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("OFF DUTY", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { viewModel.showNotesDialog = true },
                modifier = Modifier.fillMaxWidth().height(80.dp),
                enabled = viewModel.ready && !viewModel.busy && status != LiveStatus.OFF_DUTY,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
            ) {
                Icon(Icons.Default.EditNote, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("NOTES", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (viewModel.showNotesDialog) {
        NotesDialog(
            initialNotes = viewModel.notes,
            onDismiss = { viewModel.showNotesDialog = false },
            onSave = { 
                viewModel.saveNotes(it)
                viewModel.showNotesDialog = false
            }
        )
    }

    // Dialogs with integrated time pickers
    if (viewModel.showStartDialog) {
        val currentTime = Instant.ofEpochMilli(viewModel.manualTimeMillis).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
        TimePickerDialog(
            title = "Confirm Start Time",
            initialHour = currentTime.hour,
            initialMinute = currentTime.minute,
            is24Hour = use24Hour,
            useTextInput = useTextInput,
            extraContent = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 16.dp)) {
                    if (showCallOut) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = viewModel.isCallOut, onCheckedChange = { viewModel.isCallOut = it })
                            Text("On-Call Shift")
                        }
                    }
                    if (showMealAllowance) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = viewModel.hasMealAllowance, onCheckedChange = { viewModel.hasMealAllowance = it })
                            Text("Night Allowance")
                        }
                    }
                }
            },
            onDismiss = { viewModel.showStartDialog = false },
            onConfirm = { hour, minute ->
                val newTime = LocalDate.now().atTime(hour, minute).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                viewModel.startOnDuty(newTime)
                viewModel.showStartDialog = false
            }
        )
    }

    if (viewModel.showRestDialog) {
        val currentTime = Instant.ofEpochMilli(viewModel.manualTimeMillis).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
        TimePickerDialog(
            title = "Confirm Rest Start Time",
            initialHour = currentTime.hour,
            initialMinute = currentTime.minute,
            is24Hour = use24Hour,
            useTextInput = useTextInput,
            onDismiss = { viewModel.showRestDialog = false },
            onConfirm = { hour, minute ->
                val newTime = LocalDate.now().atTime(hour, minute).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                viewModel.startRest(newTime)
                viewModel.showRestDialog = false
            }
        )
    }

    if (viewModel.showEndDialog) {
        val zone = ZoneId.systemDefault()
        val initialDateTime = Instant.ofEpochMilli(viewModel.manualTimeMillis).atZone(zone)
        val currentTime = initialDateTime.toLocalTime()
        var finishDate by remember { mutableStateOf(initialDateTime.toLocalDate()) }
        var showFinishDatePicker by remember { mutableStateOf(false) }
        TimePickerDialog(
            title = "Confirm Finish Time",
            initialHour = currentTime.hour,
            initialMinute = currentTime.minute,
            is24Hour = use24Hour,
            useTextInput = useTextInput,
            extraContent = {
                TextButton(onClick = { showFinishDatePicker = true }) {
                    Text("Finish date: ${finishDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))}")
                }
                Text(
                    "Earlier and later finish times are allowed. Confirm saves the selected finish time and ends live tracking now.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            onDismiss = { viewModel.showEndDialog = false },
            onConfirm = { hour, minute ->
                val newTime = finishDate.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
                viewModel.showEndDialog = false
                viewModel.endShift(newTime) {
                    onBack()
                }
            }
        )
        if (showFinishDatePicker) {
            // Material date-picker values represent calendar dates in UTC.
            val dateState = rememberDatePickerState(
                initialSelectedDateMillis = finishDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                initialDisplayMode = if (useTextInput) DisplayMode.Input else DisplayMode.Picker
            )
            DatePickerDialog(
                onDismissRequest = { showFinishDatePicker = false },
                confirmButton = {
                    TextButton(
                        enabled = dateState.selectedDateMillis != null,
                        onClick = {
                            dateState.selectedDateMillis?.let {
                                finishDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            }
                            showFinishDatePicker = false
                        }
                    ) { Text("Confirm") }
                },
                dismissButton = {
                    TextButton(onClick = { showFinishDatePicker = false }) { Text("Cancel") }
                }
            ) { DatePicker(state = dateState) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    is24Hour: Boolean,
    useTextInput: Boolean,
    extraContent: @Composable () -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = is24Hour
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(timePickerState.hour, timePickerState.minute) }) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                if (useTextInput) {
                    TimeInput(state = timePickerState)
                } else {
                    TimePicker(state = timePickerState)
                }
                extraContent()
            }
        }
    )
}

@Composable
fun NotesDialog(
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onSave(text) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = { Text("Shift Notes") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                placeholder = { Text("Enter notes...") }
            )
        }
    )
}

private fun formatMillis(millis: Long): String {
    val seconds = (millis / 1000) % 60
    val minutes = (millis / (1000 * 60)) % 60
    val hours = (millis / (1000 * 60 * 60))
    return String.format("%02d:%02d:%02d", hours, minutes, seconds)
}
