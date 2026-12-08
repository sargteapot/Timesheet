package nz.co.fordwalls.timesheet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nz.co.fordwalls.timesheet.MainViewModel
import nz.co.fordwalls.timesheet.data.model.ShiftType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val hourTrends by viewModel.hourTrends.collectAsState()
    val lifetimeStats by viewModel.lifetimeStats.collectAsState()
    val lifetimePayNote by viewModel.lifetimePayNote.collectAsState()
    val ytdStats by viewModel.ytdStats.collectAsState()
    val topSites by viewModel.topSites.collectAsState()
    val averages by viewModel.averages.collectAsState()
    val phWorkedCount by viewModel.phWorkedCount.collectAsState()
    val settings by viewModel.settings.collectAsState()

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Statistics", style = MaterialTheme.typography.headlineSmall) },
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
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // 1. Lifetime Summary
            Text("Lifetime Overview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(modifier = Modifier.padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Total Hours", style = MaterialTheme.typography.labelMedium)
                        Text(String.format("%.1f", lifetimeStats.first), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    }
                    if (settings.showEarningsOnDashboard) {
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                            Text(if (settings.payRateHistory.isNotEmpty() && lifetimePayNote != null) "Known earnings" else "Total est. pay", style = MaterialTheme.typography.labelMedium)
                            Text("$${String.format("%.2f", lifetimeStats.second)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            lifetimePayNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }

            // 2. Hour Trends Chart
            Text("Historical Trends", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Last 4 Periods Comparison", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val maxHours = hourTrends.maxOfOrNull { it.second }?.coerceAtLeast(1f) ?: 1f
                        hourTrends.forEach { (label, hours) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (hours > 0) String.format("%.1f", hours) else "0",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((130 * (hours / maxHours)).dp.coerceAtLeast(2.dp))
                                        .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = label, 
                                    style = MaterialTheme.typography.labelSmall, 
                                    maxLines = 1,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 3. Year-to-Date Leave
            val leaveLabel = if (settings.showLeaveAsDays) "Days" else "Hours"
            Text("Year to Date ($leaveLabel)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatBox(Modifier.weight(1f), "Work", ytdStats[ShiftType.WORK] ?: 0f, Icons.Default.Timer, MaterialTheme.colorScheme.secondary, "hours")
                    StatBox(Modifier.weight(1f), "PTO", ytdStats[ShiftType.PTO] ?: 0f, Icons.Default.Event, Color(0xFFC8E6C9), leaveLabel.lowercase())
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatBox(Modifier.weight(1f), "Sick", ytdStats[ShiftType.SICK_LEAVE] ?: 0f, Icons.Default.MedicalServices, Color(0xFFFFCDD2), leaveLabel.lowercase())
                    StatBox(Modifier.weight(1f), "Holiday", ytdStats[ShiftType.PUBLIC_HOLIDAY] ?: 0f, Icons.Default.Timer, Color(0xFFBBDEFB), leaveLabel.lowercase())
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatBox(Modifier.weight(1f), "Bereave", ytdStats[ShiftType.BEREAVEMENT_LEAVE] ?: 0f, Icons.Default.History, Color(0xFFF8BBD0), leaveLabel.lowercase())
                    StatBox(Modifier.weight(1f), "PH Worked", phWorkedCount.toFloat(), Icons.Default.Business, Color(0xFFFFCC80), "days")
                }
            }

            // 4. Top Sites Leaderboard
            if (topSites.isNotEmpty()) {
                Text("Most Frequent Sites", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        topSites.forEachIndexed { index, (site, count) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("#${index + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp))
                                Icon(Icons.Default.Business, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(site, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text("$count shifts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            if (index < topSites.size - 1) HorizontalDivider()
                        }
                    }
                }
            }

            // 5. Averages
            Text("Averages", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Avg. Shift Duration", style = MaterialTheme.typography.labelMedium)
                        Text(String.format("%.2f hrs", averages["shiftDuration"] ?: 0f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Icon(Icons.Default.Timer, null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun StatBox(modifier: Modifier, label: String, value: Float, icon: ImageVector, color: Color, unit: String) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = color.copy(alpha = 0.15f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(icon, null, modifier = Modifier.size(20.dp), tint = color)
            Spacer(modifier = Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(if (unit == "days") String.format("%.0f", value) else String.format("%.1f", value), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
