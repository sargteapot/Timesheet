package nz.co.fordwalls.timesheet.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import nz.co.fordwalls.timesheet.ExportType
import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.util.TimesheetFormatter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportPreviewScreen(
    userName: String,
    range: Pair<LocalDate, LocalDate>,
    shifts: List<ShiftEntry>,
    totalHours: Duration,
    estimatedPay: Float,
    regHours: Float,
    otHours: Float,
    showPeriod: Boolean,
    showLastDayOfPay: Boolean,
    showSiteId: Boolean,
    showNotes: Boolean,
    use24Hour: Boolean,
    showSignatureLine: Boolean,
    hourlyRate: Float?,
    showEarnings: Boolean,
    comment: String,
    showReportTitle: Boolean,
    reportTitle: String,
    userSignature: String?,
    onBack: () -> Unit,
    onExport: (ExportType) -> Unit,
    onExportPng: (Bitmap) -> Unit
) {
    val graphicsLayer = rememberGraphicsLayer()
    val coroutineScope = rememberCoroutineScope()
    var showExportMenu by remember { mutableStateOf(false) }
    val formatter = remember { TimesheetFormatter() }
    
    val signatureBitmap = remember(userSignature) {
        userSignature?.let {
            try {
                val decodedString = Base64.decode(it, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size).asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = { Text("Report Preview") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showExportMenu = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Export")
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Share as PDF") },
                            onClick = { onExport(ExportType.PDF); showExportMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Share as Image (PNG)") },
                            onClick = { 
                                coroutineScope.launch {
                                    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                                    onExportPng(bitmap)
                                }
                                showExportMenu = false 
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share as Excel (.xlsx)") },
                            onClick = { onExport(ExportType.EXCEL); showExportMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Share as CSV") },
                            onClick = { onExport(ExportType.CSV); showExportMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Share as TSV") },
                            onClick = { onExport(ExportType.TSV); showExportMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Plain Text") },
                            onClick = { onExport(ExportType.TEXT); showExportMenu = false }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(Color.Gray.copy(alpha = 0.1f))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 800.dp)
                    .fillMaxWidth()
                    .drawWithContent {
                        graphicsLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(graphicsLayer)
                    },
                color = Color.White,
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                ) {
                    if (showReportTitle) {
                        Text(
                            text = reportTitle.uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    
                    Text("Name: $userName", color = Color.Black)
                    
                    if (showPeriod) {
                        Text("Period: ${range.first.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))} - ${range.second.format(DateTimeFormatter.ofPattern("dd MMM yyyy"))}", color = Color.Black)
                    }
                    
                    if (showLastDayOfPay) {
                        Text("Last day of pay: ${range.second.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy"))}", color = Color.Black)
                    }

                    if (showEarnings) {
                        Text(
                            text = "Estimated Earnings: $${String.format("%.2f", estimatedPay)} (@ $${String.format("%.2f", hourlyRate?.toDouble() ?: 0.0)}/hr)",
                            color = Color.Black,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (otHours > 0) {
                            Text(
                                text = "   (Reg: ${String.format("%.1f", regHours)}h, OT: ${String.format("%.1f", otHours)}h)",
                                color = Color.Black,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))

                    ReportTable(shifts, formatter, use24Hour, showSiteId, showNotes)

                    if (comment.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Comments:", fontWeight = FontWeight.Bold, color = Color.Black)
                        Text(comment, color = Color.Black)
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Total Hours: ${formatter.formatDurationExtended(totalHours)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }

                    if (showSignatureLine) {
                        Spacer(modifier = Modifier.height(48.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier.height(60.dp).fillMaxWidth(),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    if (signatureBitmap != null) {
                                        Image(
                                            bitmap = signatureBitmap,
                                            contentDescription = "Signature",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Fit
                                        )
                                    }
                                }
                                HorizontalDivider(color = Color.Black, thickness = 1.dp)
                                Text("Employee Signature", style = MaterialTheme.typography.labelSmall, color = Color.Black)
                            }
                            Spacer(modifier = Modifier.width(32.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                // Empty box to match employee side height perfectly
                                Box(modifier = Modifier.height(60.dp).fillMaxWidth())
                                HorizontalDivider(color = Color.Black, thickness = 1.dp)
                                Text("Supervisor Signature", style = MaterialTheme.typography.labelSmall, color = Color.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReportTable(
    shifts: List<ShiftEntry>, 
    formatter: TimesheetFormatter, 
    use24Hour: Boolean,
    showSiteId: Boolean,
    showNotes: Boolean
) {
    val zoneId = ZoneId.systemDefault()
    val timeFmt = DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm a")
    val dateFmt = DateTimeFormatter.ofPattern("dd-MMM")
    val dayFmt = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

    Column(modifier = Modifier.border(1.dp, Color.Black)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.LightGray)
                .padding(4.dp)
        ) {
            TableCell(text = "Day", weight = 0.8f, isHeader = true)
            TableCell(text = "Date", weight = 1f, isHeader = true)
            if (showSiteId) TableCell(text = "Site ID", weight = 1f, isHeader = true)
            TableCell(text = "Start", weight = 0.8f, isHeader = true)
            TableCell(text = "Finish", weight = 0.8f, isHeader = true)
            TableCell(text = "Break", weight = 0.7f, isHeader = true)
            TableCell(text = "Total", weight = 1f, isHeader = true)
        }

        shifts.forEach { shift ->
            val date = Instant.ofEpochMilli(shift.date).atZone(zoneId).toLocalDate()
            
            val duration = if (shift.shiftType == ShiftType.WORK) {
                val startInst = Instant.ofEpochMilli(shift.startTime)
                var endInst = Instant.ofEpochMilli(shift.endTime)
                if (endInst.isBefore(startInst)) {
                    endInst = endInst.plus(Duration.ofDays(1))
                }
                var dur = Duration.between(startInst, endInst).minusMinutes(shift.unpaidBreakMinutes.toLong())
                
                // If it's a call-out, we might need to round up to standard minimum
                // But minimum hours is in UserSettings which isn't easily here.
                // We'll trust the logic from the ViewModel/Calculations or pass it in.
                // Let's assume for visual preview we show the raw duration,
                // but we should pass the actual calculated duration from a utility.
                dur
            } else {
                Duration.ofMinutes(((shift.totalHoursOverride ?: 8.0f) * 60).toLong())
            }

            HorizontalDivider(color = Color.Black)
            Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
                TableCell(text = date.format(dayFmt), weight = 0.8f)
                TableCell(text = date.format(dateFmt), weight = 1f)
                if (showSiteId) TableCell(text = shift.equipmentId ?: "", weight = 1f)
                
                if (shift.shiftType == ShiftType.WORK) {
                    val start = Instant.ofEpochMilli(shift.startTime).atZone(zoneId).toLocalTime()
                    val end = Instant.ofEpochMilli(shift.endTime).atZone(zoneId).toLocalTime()
                    
                    var startText = start.format(timeFmt)
                    if (shift.callOutRounded) {
                        startText += " (C/O)"
                    }
                    if (shift.isPublicHoliday) {
                        startText += " (PH)"
                    }
                    
                    TableCell(text = startText, weight = 0.8f)
                    TableCell(text = end.format(timeFmt), weight = 0.8f)
                    TableCell(text = previewFormatMinutes(shift.unpaidBreakMinutes), weight = 0.7f)
                } else {
                    val label = when (shift.shiftType) {
                        ShiftType.PTO -> "PTO"
                        ShiftType.PUBLIC_HOLIDAY -> "HOLIDAY"
                        ShiftType.SICK_LEAVE -> "SICK"
                        ShiftType.BEREAVEMENT_LEAVE -> "BEREAVE"
                        else -> ""
                    }
                    TableCell(text = label, weight = 2.3f)
                }

                TableCell(text = formatter.formatDuration(duration), weight = 1f)
            }
            if (showNotes && shift.notes.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(
                        text = "Notes: ${shift.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black,
                        fontSize = 9.sp,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                }
            }
        }
    }
}

@Composable
fun RowScope.TableCell(text: String, weight: Float, isHeader: Boolean = false) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = if (isHeader) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
        color = Color.Black,
        textAlign = TextAlign.Start,
        maxLines = 2,
        fontSize = 10.sp
    )
}

fun previewFormatMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return "$h:${m.toString().padStart(2, '0')}"
}
