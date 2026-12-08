package nz.co.fordwalls.timesheet.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nz.co.fordwalls.timesheet.data.model.*
import java.time.LocalDate

@Composable
fun PayHistoryPanel(settings: UserSettings, viewModel: SettingsViewModel) {
    var editing by remember { mutableStateOf<PayRate?>(null) }
    var original by remember { mutableStateOf<LocalDate?>(null) }
    var deleting by remember { mutableStateOf<PayRate?>(null) }
    val rates = settings.payRateHistory.sortedByDescending { it.effectiveDate }
    Text("Historical pay", style = MaterialTheme.typography.headlineSmall)
    Text("Add each rate from the date it began. A shift uses the last profile effective on its start date. Pay rises never alter earlier profiles.", style = MaterialTheme.typography.bodyMedium)
    if (rates.isEmpty()) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Text("No dated rates yet. Existing earnings are estimates at your current defaults. Enter the earliest known rate; older entries will be marked as incomplete.", Modifier.padding(16.dp))
        }
    }
    Button(onClick = {
        val today = LocalDate.now()
        original = null
        editing = PayRateHistory.at(settings.payRateHistory, today)?.copy(effectiveDate = today)
            ?: PayRate.fromSettings(today, settings)
    }, modifier = Modifier.fillMaxWidth()) { Text("Add dated pay rate") }
    rates.forEach { rate ->
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Effective " + rate.effectiveDate, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("$" + "%.2f".format(rate.hourlyRate) + " / hour", style = MaterialTheme.typography.headlineSmall)
                Text("Hourly extra $" + "%.2f".format(rate.hourlyAllowanceRate) +
                    "  |  Tools $" + "%.2f".format(rate.toolAllowanceAmount) + " " + rate.toolAllowanceBasis.name.lowercase().replace('_', ' '),
                    style = MaterialTheme.typography.bodySmall)
                Text(if (rate.overtimeEnabled) "Overtime: " + rate.overtimeMultiplier + "× after " + rate.overtimeThreshold + "h/week" else "Overtime premium disabled",
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { original = rate.effectiveDate; editing = rate }) { Text("Edit") }
                    TextButton(enabled = rates.size > 1, onClick = { deleting = rate }) { Text("Remove") }
                }
            }
        }
    }
    Text("Weekly fixed tool allowance is counted once using the first eligible worked shift in the displayed week. Historical dates not covered by a profile are excluded from estimated wages; recorded expenses remain included.", style = MaterialTheme.typography.bodySmall)
    editing?.let { rate ->
        PayRateDialog(rate, viewModel.payHistoryError, onDismiss = { editing = null }) { updated ->
            viewModel.savePayRate(updated, original) { editing = null }
        }
    }
    deleting?.let { rate ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Remove dated rate?") },
            text = { Text("This recalculates historical estimates using the preceding rate, or marks those entries unknown. Your shift records will not be deleted.") },
            confirmButton = { TextButton(onClick = { viewModel.deletePayRate(rate.effectiveDate); deleting = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
}

@Composable
private fun PayRateDialog(rate: PayRate, saveError: String?, onDismiss: () -> Unit, onSave: (PayRate) -> Unit) {
    var date by remember(rate) { mutableStateOf(rate.effectiveDate.toString()) }
    var base by remember(rate) { mutableStateOf(rate.hourlyRate.toString()) }
    var extra by remember(rate) { mutableStateOf(rate.hourlyAllowanceRate.toString()) }
    var tool by remember(rate) { mutableStateOf(rate.toolAllowanceAmount.toString()) }
    var basis by remember(rate) { mutableStateOf(rate.toolAllowanceBasis) }
    var overtime by remember(rate) { mutableStateOf(rate.overtimeEnabled) }
    var threshold by remember(rate) { mutableStateOf(rate.overtimeThreshold.toString()) }
    var multiplier by remember(rate) { mutableStateOf(rate.overtimeMultiplier.toString()) }
    var night by remember(rate) { mutableStateOf(rate.nightAllowance.toString()) }
    var callout by remember(rate) { mutableStateOf(rate.callOutMinimum.toString()) }
    val parsed = runCatching {
        PayRate(LocalDate.parse(date), base.toFloat(), extra.toFloat(), tool.toFloat(), basis,
            overtime, threshold.toFloat(), multiplier.toFloat(), night.toFloat(), callout.toFloat())
    }.getOrNull()
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Dated pay profile") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text("Effective date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                RateField("Base hourly rate ($)", base) { base = it }
                RateField("Extra per worked hour ($)", extra) { extra = it }
                RateField("Tool allowance ($)", tool) { tool = it }
                ToolAllowanceBasis.entries.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = basis == item, onClick = { basis = item })
                        Text(item.name.lowercase().replace('_', ' '))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Overtime premium", Modifier.weight(1f))
                    Switch(overtime, { overtime = it })
                }
                if (overtime) {
                    RateField("Weekly threshold (hours)", threshold) { threshold = it }
                    RateField("Overtime multiplier", multiplier) { multiplier = it }
                }
                RateField("Night allowance ($)", night) { night = it }
                RateField("Call-out minimum (hours)", callout) { callout = it }
                if (parsed == null) Text("Use a valid date and non-negative numeric amounts.", color = MaterialTheme.colorScheme.error)
                saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button(enabled = parsed != null, onClick = { parsed?.let(onSave) }) { Text("Save profile") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun RateField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
}
