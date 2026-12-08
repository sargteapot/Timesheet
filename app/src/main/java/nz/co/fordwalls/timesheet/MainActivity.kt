package nz.co.fordwalls.timesheet

import android.os.Bundle
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.room.withTransaction
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import nz.co.fordwalls.timesheet.data.AppDatabase
import nz.co.fordwalls.timesheet.data.model.*
import nz.co.fordwalls.timesheet.data.repository.ShiftRepository
import nz.co.fordwalls.timesheet.data.repository.UserPreferencesRepository
import nz.co.fordwalls.timesheet.export.ExcelExporter
import nz.co.fordwalls.timesheet.export.PdfExporter
import nz.co.fordwalls.timesheet.ui.*
import nz.co.fordwalls.timesheet.ui.theme.TimeSheetTheme
import nz.co.fordwalls.timesheet.util.BackupManager
import nz.co.fordwalls.timesheet.util.ExcelBackupManager
import nz.co.fordwalls.timesheet.util.PayPeriodCalculator
import nz.co.fordwalls.timesheet.util.TimesheetFormatter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.io.File

class MainActivity : ComponentActivity() {
    private val repository by lazy { 
        val database = AppDatabase.getDatabase(this)
        ShiftRepository(database.shiftDao(), database.periodCommentDao())
    }
    private val userPrefs by lazy { UserPreferencesRepository(this) }
    private val excelBackupManager by lazy { ExcelBackupManager(this) }

    private val liveViewModel: LiveShiftViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LiveShiftViewModel(repository, userPrefs) as T
        }
    }

    private val mainViewModel: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(repository, userPrefs) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkForAppUpdate(false)
        scheduleLocalBackups()
        
        setContent {
            val settings by userPrefs.userSettingsFlow.collectAsState(initial = UserSettings())
            val useDarkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            TimeSheetTheme(darkTheme = useDarkTheme) {
                var currentScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
                
                // Historical cache files must never replace live records automatically.

                BackHandler(enabled = currentScreen != Screen.Dashboard) {
                    currentScreen = Screen.Dashboard
                }
                
                when (val screen = currentScreen) {
                    is Screen.Dashboard -> {
                        val shifts by mainViewModel.currentPeriodShifts.collectAsState()
                        val range by mainViewModel.currentPeriodRange.collectAsState()
                        val periodComment by mainViewModel.currentPeriodComment.collectAsState()
                        
                        DashboardScreen(
                            viewModel = mainViewModel,
                            onAddShift = { currentScreen = Screen.ShiftEntry(null) },
                            onEditShift = { id -> currentScreen = Screen.ShiftEntry(id) },
                            onOpenSettings = { currentScreen = Screen.Settings },
                            onOpenReport = { 
                                currentScreen = Screen.ReportPreview(range, shifts, periodComment?.comment ?: "") 
                            },
                            onOpenStats = { currentScreen = Screen.Stats },
                            onOpenLive = { currentScreen = Screen.LiveShift }
                        )
                    }
                    is Screen.Stats -> {
                        StatsScreen(
                            viewModel = mainViewModel,
                            onBack = { currentScreen = Screen.Dashboard }
                        )
                    }
                    is Screen.LiveShift -> {
                        LiveShiftScreen(
                            viewModel = liveViewModel,
                            use24Hour = settings.use24HourFormat,
                            useTextInput = settings.useTextInputForDateTime,
                            showCallOut = settings.entryShowCallOut,
                            showMealAllowance = settings.entryShowNightAllowance,
                            onBack = { currentScreen = Screen.Dashboard }
                        )
                    }
                    is Screen.ReportPreview -> {
                        val settingsFlowState by userPrefs.userSettingsFlow.collectAsState(initial = UserSettings())
                        val formatter = remember { TimesheetFormatter() }
                        
                        val shiftsForReport = screen.shifts
                        // Only sum WORK hours for the report total
                        val totalHours = shiftsForReport.filter { it.shiftType == ShiftType.WORK }.fold(Duration.ZERO) { acc, shift ->
                            acc.plus(formatter.calculateShiftDuration(shift, settingsFlowState))
                        }

                        val (totalPay, regHours, otHours) = formatter.calculateDetailedPay(shiftsForReport, settingsFlowState)

                        ReportPreviewScreen(
                            userName = settingsFlowState.userName,
                            range = screen.range,
                            shifts = shiftsForReport,
                            totalHours = totalHours,
                            estimatedPay = totalPay.toFloat(),
                            earningsDescription = formatter.earningsSummary(totalPay, shiftsForReport, settingsFlowState),
                            regHours = regHours.toFloat(),
                            otHours = otHours.toFloat(),
                            showPeriod = settingsFlowState.showPeriod,
                            showLastDayOfPay = settingsFlowState.showLastDayOfPay,
                            showSiteId = settingsFlowState.showReportSiteId,
                            showNotes = settingsFlowState.showReportNotes,
                            use24Hour = settingsFlowState.use24HourFormat,
                            showSignatureLine = settingsFlowState.showSignatureLine,
                            hourlyRate = settingsFlowState.hourlyRate,
                            showEarnings = settingsFlowState.showEarningsOnReport,
                            comment = if (settingsFlowState.showPeriodComments) screen.comment else "",
                            showReportTitle = settingsFlowState.showReportTitle,
                            reportTitle = settingsFlowState.reportTitle,
                            userSignature = settingsFlowState.userSignature,
                            onBack = { currentScreen = Screen.Dashboard },
                            onExport = { type -> shareExport(type, shiftsForReport, screen.range, settingsFlowState, screen.comment) },
                            onExportPng = { bitmap -> shareBitmap(bitmap, settingsFlowState, screen.range) }
                        )
                    }
                    is Screen.ShiftEntry -> {
                        val viewModel = remember(screen.id) {
                            ShiftEntryViewModel(repository, userPrefs, screen.id)
                        }
                        ShiftEntryScreen(
                            viewModel = viewModel,
                            showSiteId = settings.entryShowSiteId,
                            showNotes = settings.entryShowNotes,
                            showMealExpense = settings.entryShowMealExpense,
                            showNightAllowance = settings.entryShowNightAllowance,
                            showCallOut = settings.entryShowCallOut,
                            use24Hour = settings.use24HourFormat,
                            useTextInput = settings.useTextInputForDateTime,
                            useSuggestions = settings.useRecentSiteSuggestions,
                            detectConflicts = settings.detectOverlappingShifts,
                            onBack = { currentScreen = Screen.Dashboard },
                            onSaved = { currentScreen = Screen.Dashboard },
                            onDeleted = { currentScreen = Screen.Dashboard }
                        )
                    }
                    is Screen.Settings -> {
                        val viewModel = remember { SettingsViewModel(userPrefs, repository) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                AppDatabase.getDatabase(this@MainActivity).withTransaction {
                                    val bytes = excelBackupManager.createVerifiedBackup(repository.allShifts.first(), repository.getAllComments(), userPrefs.userSettingsFlow.first())
                                    val dir = File(filesDir, "restore-recovery").apply { mkdirs() }
                                    val atomic = android.util.AtomicFile(File(dir, "before-delete-${System.currentTimeMillis()}.xlsx"))
                                    val stream = atomic.startWrite()
                                    try {
                                        stream.write(bytes)
                                        atomic.finishWrite(stream)
                                    } catch (e: Exception) {
                                        atomic.failWrite(stream)
                                        throw e
                                    }
                                    check(atomic.readFully().contentEquals(bytes)) { "Recovery copy verification failed" }
                                    repository.deleteAllData()
                                }
                            }
                        } }
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { currentScreen = Screen.Dashboard },
                            onCheckUpdate = { checkForAppUpdate(true) },
                            onExportAutomatic = { uri -> exportAutomaticBackup(uri) },
                            onExportBackup = { uri ->
                                lifecycleScope.launch {
                                    try {
                                        val count = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            val allShifts = repository.allShifts.first()
                                            val allComments = repository.getAllComments()
                                            val currentSettings = userPrefs.userSettingsFlow.first()
                                            val bytes = excelBackupManager.createVerifiedBackup(allShifts, allComments, currentSettings)
                                            val output = contentResolver.openOutputStream(uri, "wt")
                                                ?: error("Cannot open backup destination")
                                            output.use { it.write(bytes) }
                                            val saved = contentResolver.openInputStream(uri)
                                                ?: error("Cannot verify saved backup")
                                            saved.use { check(it.readBytes().contentEquals(bytes)) { "Saved file differs from backup" } }
                                            allShifts.size
                                        }
                                        android.widget.Toast.makeText(this@MainActivity, "Backup verified: $count shifts saved", android.widget.Toast.LENGTH_LONG).show()
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        android.util.Log.e("TimeSheet", "Backup export failed", e)
                                        android.widget.Toast.makeText(this@MainActivity, "Backup failed: ${e.message ?: e.javaClass.simpleName}. Do not rely on this file.", android.widget.Toast.LENGTH_LONG).show()
                                    } catch (e: LinkageError) {
                                        android.util.Log.e("TimeSheet", "Backup library failure", e)
                                        android.widget.Toast.makeText(this@MainActivity, "Backup library failed. Do not rely on this file.", android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            onExportRecovery = { uri ->
                                lifecycleScope.launch {
                                    try {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            val file = File(filesDir, "restore-recovery").listFiles()
                                                ?.filter { it.extension == "xlsx" }?.maxByOrNull { it.lastModified() }
                                                ?: error("No recovery copy exists yet")
                                            val bytes = file.readBytes()
                                            excelBackupManager.importFromExcelFull(java.io.ByteArrayInputStream(bytes))
                                            val output = contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open destination")
                                            output.use { it.write(bytes) }
                                            val saved = contentResolver.openInputStream(uri) ?: error("Cannot verify recovery copy")
                                            saved.use { check(it.readBytes().contentEquals(bytes)) { "Recovery copy verification failed" } }
                                        }
                                        android.widget.Toast.makeText(this@MainActivity, "Recovery copy verified and saved", android.widget.Toast.LENGTH_LONG).show()
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        android.widget.Toast.makeText(this@MainActivity, "Recovery export failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            onImportBackup = { uri ->
                                lifecycleScope.launch {
                                    try {
                                        val imported = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            val input = contentResolver.openInputStream(uri) ?: error("Cannot open backup")
                                            input.use { excelBackupManager.importFromExcelFull(it) }
                                        }
                                        val (shifts, comments, importedSettings) = imported
                                        android.app.AlertDialog.Builder(this@MainActivity)
                                            .setTitle("Restore backup?")
                                            .setMessage("Replace existing shifts and comments with ${shifts.size} shifts and ${comments.size} comments? A recovery copy of your current data will be saved first. Older backups may not include every field.")
                                            .setNegativeButton("Cancel", null)
                                            .setPositiveButton("Restore") { _, _ ->
                                                lifecycleScope.launch {
                                                    try {
                                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                            val database = AppDatabase.getDatabase(this@MainActivity)
                                                            database.withTransaction {
                                                                val currentSettings = userPrefs.userSettingsFlow.first()
                                                                val currentShifts = repository.allShifts.first()
                                                                val currentComments = repository.getAllComments()
                                                                val recovery = excelBackupManager.createVerifiedBackup(currentShifts, currentComments, currentSettings)
                                                                val recoveryDir = File(filesDir, "restore-recovery").apply { mkdirs() }
                                                                val recoveryFile = android.util.AtomicFile(File(recoveryDir, "before-restore-${System.currentTimeMillis()}.xlsx"))
                                                                val stream = recoveryFile.startWrite()
                                                                try {
                                                                    stream.write(recovery)
                                                                    recoveryFile.finishWrite(stream)
                                                                } catch (e: Exception) {
                                                                    recoveryFile.failWrite(stream)
                                                                    throw e
                                                                }
                                                                check(recoveryFile.readFully().contentEquals(recovery)) { "Recovery copy verification failed" }
                                                                repository.deleteAllData()
                                                                shifts.forEach { repository.insertShift(it) }
                                                                comments.forEach { repository.savePeriodComment(it) }
                                                                importedSettings?.let { userPrefs.updateSettings(it) }
                                                            }
                                                        }
                                                        android.widget.Toast.makeText(this@MainActivity, "Restore complete: ${shifts.size} shifts", android.widget.Toast.LENGTH_LONG).show()
                                                        liveViewModel.reload()
                                                        recreate()
                                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                                        throw e
                                                    } catch (e: Exception) {
                                                        android.util.Log.e("TimeSheet", "Restore failed", e)
                                                        android.widget.Toast.makeText(this@MainActivity, "Restore failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            }
                                            .show()
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        android.util.Log.e("TimeSheet", "Invalid backup", e)
                                        android.widget.Toast.makeText(this@MainActivity, "Backup could not be read. No records changed.", android.widget.Toast.LENGTH_LONG).show()
                                    } catch (e: LinkageError) {
                                        android.util.Log.e("TimeSheet", "Backup library failure", e)
                                        android.widget.Toast.makeText(this@MainActivity, "Backup library failed. No records changed.", android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Private daily recovery snapshots. No network upload and no destructive cleanup
    // until a newly generated workbook has been verified and written atomically.
    private fun scheduleLocalBackups() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val dir = File(filesDir, "automatic-backups").apply { mkdirs() }
                            val target = File(dir, "daily-${LocalDate.now()}.xlsx")
                            if (!target.exists()) {
                                val snapshot = AppDatabase.getDatabase(this@MainActivity).withTransaction {
                                    Triple(repository.allShifts.first(), repository.getAllComments(), userPrefs.userSettingsFlow.first())
                                }
                                if (snapshot.first.isNotEmpty()) {
                                    val bytes = excelBackupManager.createVerifiedBackup(snapshot.first, snapshot.second, snapshot.third)
                                    val atomic = android.util.AtomicFile(target)
                                    val stream = atomic.startWrite()
                                    try {
                                        stream.write(bytes)
                                        atomic.finishWrite(stream)
                                    } catch (e: Exception) {
                                        atomic.failWrite(stream)
                                        throw e
                                    }
                                    check(atomic.readFully().contentEquals(bytes))
                                    dir.listFiles()?.filter { it.name.matches(Regex("daily-[0-9-]+\\.xlsx")) }
                                        ?.sortedByDescending { it.name }?.drop(14)?.forEach { it.delete() }
                                }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            android.util.Log.e("FW Timesheets", "Automatic backup failed", e)
                        } catch (e: LinkageError) {
                            android.util.Log.e("FW Timesheets", "Automatic backup unavailable", e)
                        }
                    }
                    kotlinx.coroutines.delay(300000)
                }
            }
        }
    }

    private fun exportAutomaticBackup(uri: Uri) {
        lifecycleScope.launch {
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val latest = File(filesDir, "automatic-backups").listFiles()
                        ?.filter { it.extension == "xlsx" }?.maxByOrNull { it.name }
                        ?: error("No automatic backup yet")
                    val bytes = latest.readBytes()
                    excelBackupManager.importFromExcelFull(java.io.ByteArrayInputStream(bytes))
                    val output = contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open destination")
                    output.use { it.write(bytes) }
                    val saved = contentResolver.openInputStream(uri) ?: error("Cannot verify destination")
                    saved.use { check(it.readBytes().contentEquals(bytes)) }
                }
                android.widget.Toast.makeText(this@MainActivity, "Automatic backup exported and verified", android.widget.Toast.LENGTH_LONG).show()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.widget.Toast.makeText(this@MainActivity, "Automatic backup export failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private var updateBusy = false

    private fun checkForAppUpdate(manual: Boolean) {
        if (updateBusy) return
        updateBusy = true
        lifecycleScope.launch {
            try {
                val updater = nz.co.fordwalls.timesheet.util.AppUpdater(this@MainActivity)
                val release = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    updater.latest()
                }
                if (release == null) {
                    if (manual) android.widget.Toast.makeText(this@MainActivity, "You're up to date", android.widget.Toast.LENGTH_SHORT).show()
                } else if (!isFinishing && !isDestroyed) {
                    android.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle("FW Timesheets update available")
                        .setMessage("Version ${release.version} is available. Download and install the signed update? Your saved records will remain in place.")
                        .setNegativeButton("Later", null)
                        .setPositiveButton("Update") { _, _ -> downloadAppUpdate(updater, release) }
                        .show()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (manual) android.widget.Toast.makeText(this@MainActivity, "Update check failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            } finally { updateBusy = false }
        }
    }

    private fun downloadAppUpdate(updater: nz.co.fordwalls.timesheet.util.AppUpdater, release: nz.co.fordwalls.timesheet.util.AppUpdater.Release) {
        if (updateBusy) return
        if (!packageManager.canRequestPackageInstalls()) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Allow updates")
                .setMessage("Allow FW Timesheets to install updates, then return and tap Check for updates again.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open settings") { _, _ ->
                    startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                }.show()
            return
        }
        updateBusy = true
        val dialog = android.app.ProgressDialog(this).apply {
            setMessage("Downloading and verifying update…")
            setCancelable(false)
            show()
        }
        lifecycleScope.launch {
            try {
                val apk = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { updater.download(release) }
                val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.fileprovider", apk)
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                })
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.widget.Toast.makeText(this@MainActivity, "Update failed: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            } finally {
                dialog.dismiss()
                updateBusy = false
            }
        }
    }

    private fun shareExport(type: ExportType, shifts: List<nz.co.fordwalls.timesheet.data.model.ShiftEntry>, range: Pair<LocalDate, LocalDate>, settings: UserSettings, comment: String) {
        val exportDir = File(cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val dateStr = range.second.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy"))
        val fileName = "Timesheet_${settings.userName.replace(" ", "_")}_$dateStr"

        val file = when (type) {
            ExportType.EXCEL -> {
                val f = File(exportDir, "$fileName.xlsx")
                ExcelExporter().exportToExcel(f, settings.userName, range, shifts, settings.showPeriod, settings.showLastDayOfPay, settings.showReportSiteId, settings.showReportNotes, settings.hourlyRate, settings.showEarningsOnReport, settings.use24HourFormat, comment, settings.showReportTitle, settings.reportTitle, settings)
                f
            }
            ExportType.CSV -> {
                val f = File(exportDir, "$fileName.csv")
                ExcelExporter().exportToCsv(f, settings.userName, range, shifts, settings.showPeriod, settings.showLastDayOfPay, settings.showReportSiteId, settings.showReportNotes, settings.hourlyRate, settings.showEarningsOnReport, settings.use24HourFormat, comment, settings)
                f
            }
            ExportType.TSV -> {
                val f = File(exportDir, "$fileName.tsv")
                ExcelExporter().exportToTsv(f, settings.userName, range, shifts, settings.showPeriod, settings.showLastDayOfPay, settings.showReportSiteId, settings.showReportNotes, settings.hourlyRate, settings.showEarningsOnReport, settings.use24HourFormat, comment, settings)
                f
            }
            ExportType.PDF -> {
                val f = File(exportDir, "$fileName.pdf")
                PdfExporter().exportToPdf(f, settings.userName, range, shifts, settings.showPeriod, settings.showLastDayOfPay, settings.showReportSiteId, settings.showReportNotes, settings.hourlyRate, settings.showEarningsOnReport, settings.use24HourFormat, comment, settings.showReportTitle, settings.reportTitle, settings.userSignature, settings.showSignatureLine, settings)
                f
            }
            ExportType.TEXT -> {
                val text = TimesheetFormatter().formatPlaintext(settings.userName, range, shifts, settings.showPeriod, settings.showLastDayOfPay, settings.showReportSiteId, settings.showReportNotes, settings.hourlyRate, settings.showEarningsOnReport, settings.use24HourFormat, comment, settings)
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, text)
                    this.type = "text/plain"
                }
                startActivity(Intent.createChooser(sendIntent, "Share Timesheet"))
                return
            }
            ExportType.PNG -> return // Handled via shareBitmap
        }

        val uri = androidx.core.content.FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            this.type = contentResolver.getType(uri)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share Timesheet"))
    }

    private fun shareBitmap(bitmap: Bitmap, settings: UserSettings, range: Pair<LocalDate, LocalDate>) {
        val exportDir = File(cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val dateStr = range.second.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy"))
        val fileName = "Timesheet_${settings.userName.replace(" ", "_")}_$dateStr.png"
        val file = File(exportDir, fileName)

        java.io.FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val uri = androidx.core.content.FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            this.type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share Timesheet Image"))
    }
}

enum class ExportType {
    EXCEL, CSV, TSV, PDF, TEXT, PNG
}

sealed class Screen {
    object Dashboard : Screen()
    object Stats : Screen()
    object LiveShift : Screen()
    data class ShiftEntry(val id: Long?) : Screen()
    object Settings : Screen()
    data class ReportPreview(
        val range: Pair<LocalDate, LocalDate>, 
        val shifts: List<nz.co.fordwalls.timesheet.data.model.ShiftEntry>,
        val comment: String
    ) : Screen()
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: ShiftRepository,
    private val userPrefs: UserPreferencesRepository
) : ViewModel() {
    
    val settings: StateFlow<UserSettings> = userPrefs.userSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val payPeriodCalculator = PayPeriodCalculator()
    
    private val _currentReferenceDate = MutableStateFlow(LocalDate.now())
    val currentReferenceDate: StateFlow<LocalDate> = _currentReferenceDate

    val currentPeriodRange: StateFlow<Pair<LocalDate, LocalDate>> = combine(
        settings, _currentReferenceDate
    ) { userSettings, refDate ->
        payPeriodCalculator.getPayPeriodRange(refDate, userSettings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDate.now() to LocalDate.now())

    val currentPeriodShifts: StateFlow<List<ShiftEntry>> = combine(
        settings, _currentReferenceDate
    ) { userSettings, refDate ->
        val range = payPeriodCalculator.getPayPeriodRange(refDate, userSettings)
        val zoneId = ZoneId.systemDefault()
        val start = range.first.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = range.second.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1
        repository.getShiftsBetween(start, end)
    }.flatMapLatest { it }
     .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalHours: StateFlow<Duration> = combine(currentPeriodShifts, settings) { shifts, userSettings ->
        val formatter = TimesheetFormatter()
        // Only count WORK shifts in the Total Hours summary
        shifts.filter { it.shiftType == ShiftType.WORK }.fold(Duration.ZERO) { acc, shift ->
            acc.plus(formatter.calculateShiftDuration(shift, userSettings))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Duration.ZERO)

    val currentPeriodComment: StateFlow<nz.co.fordwalls.timesheet.data.model.PeriodComment?> = combine(
        settings, _currentReferenceDate
    ) { userSettings, refDate ->
        val range = payPeriodCalculator.getPayPeriodRange(refDate, userSettings)
        repository.getCommentForPeriod(range.first.toString())
    }.flatMapLatest { it }
     .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val hourTrends: StateFlow<List<Pair<String, Float>>> = combine(
        settings, _currentReferenceDate, repository.allShifts
    ) { userSettings, refDate, shifts ->
        val trends = mutableListOf<Pair<String, Float>>()
        val zoneId = ZoneId.systemDefault()
        val formatter = TimesheetFormatter()
        for (i in 0 until 4) {
            val periodRefDate = when (userSettings.dashboardView) {
                nz.co.fordwalls.timesheet.data.model.DashboardView.DAY -> refDate.minusDays(i.toLong())
                nz.co.fordwalls.timesheet.data.model.DashboardView.WEEK -> refDate.minusWeeks(i.toLong())
                nz.co.fordwalls.timesheet.data.model.DashboardView.MONTH -> refDate.minusMonths(i.toLong())
            }
            val range = payPeriodCalculator.getPayPeriodRange(periodRefDate, userSettings)
            val start = range.first.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val end = range.second.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1
            
            val periodShifts = shifts.filter { it.date in start..end && it.shiftType == ShiftType.WORK }
            val totalMinutes = periodShifts.fold(0L) { acc, shift ->
                acc + formatter.calculateShiftDuration(shift, userSettings).toMinutes()
            }
            
            val label = when (userSettings.dashboardView) {
                nz.co.fordwalls.timesheet.data.model.DashboardView.DAY -> range.first.format(DateTimeFormatter.ofPattern("dd MMM"))
                nz.co.fordwalls.timesheet.data.model.DashboardView.WEEK -> {
                    val weekOfYear = range.first.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                    "W$weekOfYear"
                }
                nz.co.fordwalls.timesheet.data.model.DashboardView.MONTH -> range.first.format(DateTimeFormatter.ofPattern("MMM"))
            }
            trends.add(label to totalMinutes / 60f)
        }
        trends.reversed()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Advanced Stats State Flows
    val lifetimePayNote: StateFlow<String?> = combine(repository.allShifts, settings) { shifts, prefs ->
        TimesheetFormatter().payCoverageNote(shifts, prefs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val lifetimeStats: StateFlow<Pair<Float, Float>> = combine(repository.allShifts, settings) { shifts, userSettings ->
        val formatter = TimesheetFormatter()
        val totalMinutes = shifts.sumOf { formatter.calculateShiftDuration(it, userSettings).toMinutes() }
        val (totalPay, _, _) = formatter.calculateDetailedPay(shifts, userSettings)
        (totalMinutes / 60f) to totalPay.toFloat()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f to 0f)

    val ytdStats: StateFlow<Map<ShiftType, Float>> = combine(repository.allShifts, settings) { shifts, userSettings ->
        val currentYear = LocalDate.now().year
        val zoneId = ZoneId.systemDefault()
        val formatter = TimesheetFormatter()
        
        shifts.filter { 
            Instant.ofEpochMilli(it.date).atZone(zoneId).year == currentYear 
        }.groupBy { it.shiftType }.mapValues { (type, typeShifts) ->
            if (userSettings.showLeaveAsDays && type != ShiftType.WORK) {
                typeShifts.size.toFloat()
            } else {
                typeShifts.sumOf { formatter.calculateShiftDuration(it, userSettings).toMinutes() } / 60f
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val phWorkedCount: StateFlow<Int> = repository.allShifts.map { shifts ->
        val currentYear = LocalDate.now().year
        val zoneId = ZoneId.systemDefault()
        shifts.filter {
            it.shiftType == ShiftType.WORK && it.isPublicHoliday &&
            Instant.ofEpochMilli(it.date).atZone(zoneId).year == currentYear
        }.map { Instant.ofEpochMilli(it.date).atZone(zoneId).toLocalDate() }.distinct().size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val topSites: StateFlow<List<Pair<String, Int>>> = repository.allShifts.map { shifts ->
        shifts.filter { !it.equipmentId.isNullOrBlank() }
            .groupBy { it.equipmentId!! }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
            .take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val averages: StateFlow<Map<String, Float>> = combine(repository.allShifts, settings) { shifts, userSettings ->
        val workShifts = shifts.filter { it.shiftType == ShiftType.WORK }
        val formatter = TimesheetFormatter()
        val avgHours = if (workShifts.isNotEmpty()) {
            workShifts.sumOf { formatter.calculateShiftDuration(it, userSettings).toMinutes() } / 60f / workShifts.size
        } else 0f
        
        mapOf("shiftDuration" to avgHours)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Live Mode State
    private val _liveShift = MutableStateFlow<ShiftEntry?>(null)
    val liveShift: StateFlow<ShiftEntry?> = _liveShift

    fun startLiveShift() {
        val now = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now().atStartOfDay(zoneId).toInstant().toEpochMilli()
        val shift = ShiftEntry(
            date = today,
            startTime = now,
            endTime = now, 
            isLive = true
        )
        viewModelScope.launch {
            _liveShift.value = shift
            repository.insertShift(shift)
        }
    }

    fun toggleRestLiveShift() {
        // Implementation for rest logic
    }

    fun endLiveShift() {
        viewModelScope.launch {
            val live = _liveShift.value ?: return@launch
            val updated = live.copy(endTime = System.currentTimeMillis(), isLive = false)
            repository.updateShift(updated)
            _liveShift.value = null
        }
    }

    fun savePeriodComment(text: String) {
        viewModelScope.launch {
            val range = currentPeriodRange.value
            repository.savePeriodComment(nz.co.fordwalls.timesheet.data.model.PeriodComment(range.first.toString(), text))
        }
    }

    fun navigateToPreviousPeriod() {
        val currentRef = _currentReferenceDate.value
        val settings = settings.value
        _currentReferenceDate.value = when (settings.dashboardView) {
            nz.co.fordwalls.timesheet.data.model.DashboardView.DAY -> currentRef.minusDays(1)
            nz.co.fordwalls.timesheet.data.model.DashboardView.WEEK -> currentRef.minusWeeks(1)
            nz.co.fordwalls.timesheet.data.model.DashboardView.MONTH -> currentRef.minusMonths(1)
        }
    }

    fun navigateToNextPeriod() {
        val currentRef = _currentReferenceDate.value
        val settings = settings.value
        _currentReferenceDate.value = when (settings.dashboardView) {
            nz.co.fordwalls.timesheet.data.model.DashboardView.DAY -> currentRef.plusDays(1)
            nz.co.fordwalls.timesheet.data.model.DashboardView.WEEK -> currentRef.plusWeeks(1)
            nz.co.fordwalls.timesheet.data.model.DashboardView.MONTH -> currentRef.plusMonths(1)
        }
    }

    fun navigateToCurrentPeriod() {
        _currentReferenceDate.value = LocalDate.now()
    }

    fun jumpToDate(date: LocalDate) {
        _currentReferenceDate.value = date
    }
}

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onAddShift: () -> Unit,
    onEditShift: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shifts by viewModel.currentPeriodShifts.collectAsState()
    val totalHours by viewModel.totalHours.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val range by viewModel.currentPeriodRange.collectAsState()
    val periodComment by viewModel.currentPeriodComment.collectAsState()
    val hourTrends by viewModel.hourTrends.collectAsState()
    val formatter = remember { TimesheetFormatter() }
    val dateRangeFmt = DateTimeFormatter.ofPattern("dd MMM")
    
    var showDatePicker by remember { mutableStateOf(false) }

    var localComment by remember(range.first, periodComment?.comment) { 
        mutableStateOf(periodComment?.comment ?: "") 
    }

    Scaffold(
        topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            TopAppBar(
                title = { 
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.fw_timesheets_launcher),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp).clip(MaterialTheme.shapes.small)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("FW Timesheets", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text("WORK  /  TIME  /  PAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                        } 
                    }
                },
                actions = {
                    IconButton(onClick = onOpenStats) {
                        Icon(Icons.Default.Analytics, contentDescription = "Stats")
                    }
                    IconButton(onClick = onOpenReport) {
                        Icon(Icons.Default.Share, contentDescription = "Preview & Export")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            val trackingActive = settings.liveShiftActiveStatus != LiveStatus.OFF_DUTY
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left Side: Always show standard manual entry button
                FloatingActionButton(
                    onClick = onAddShift,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Shift Manual")
                }

                // Right Side: Show Live Mode toggle or Tracker link
                if (settings.liveModeEnabled || trackingActive) {
                    ExtendedFloatingActionButton(
                        onClick = onOpenLive,
                        icon = { 
                            if (trackingActive) {
                                Icon(Icons.Default.Timer, null, tint = MaterialTheme.colorScheme.primary)
                            } else {
                                Icon(Icons.Default.PlayArrow, null)
                            }
                        },
                        text = { 
                            if (trackingActive) {
                                Text("Tracking Active")
                            } else {
                                Text("Start Live")
                            }
                        },
                        containerColor = if (trackingActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                }
            }
        },
        floatingActionButtonPosition = FabPosition.Center
    ) { innerPadding ->
        val periodLabel = when (settings.dashboardView) {
            DashboardView.DAY -> "DAY SUMMARY"
            DashboardView.WEEK -> "WEEK SUMMARY"
            DashboardView.MONTH -> "MONTH SUMMARY"
        }

        LazyColumn(
            modifier = modifier
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .fillMaxSize()
                .pointerInput(Unit) {
                    var totalDragAmount = 0f
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (totalDragAmount > 100f) {
                                viewModel.navigateToPreviousPeriod()
                            } else if (totalDragAmount < -100f) {
                                viewModel.navigateToNextPeriod()
                            }
                            totalDragAmount = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDragAmount += dragAmount
                        }
                    )
                },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.navigateToPreviousPeriod() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
                    }
                    
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${range.first.format(dateRangeFmt)} - ${range.second.format(dateRangeFmt)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { showDatePicker = true }
                        )
                        TextButton(
                            onClick = { viewModel.navigateToCurrentPeriod() },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.height(24.dp)
                        ) {
                            Text(
                                text = range.first.year.toString(),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    IconButton(onClick = { viewModel.navigateToNextPeriod() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .semantics(mergeDescendants = true) {
                            val trendsText = if (settings.showHourTrends && hourTrends.isNotEmpty()) {
                                ", including a trend chart of previous periods"
                            } else ""
                            val earningsText = if (settings.showEarningsOnDashboard) {
                                val earnings = formatter.calculateDetailedPay(shifts, settings).first
                                ", " + formatter.earningsSummary(earnings, shifts, settings)
                            } else ""
                            
                            contentDescription = "Summary for $periodLabel: ${formatter.formatDurationExtended(totalHours)} total hours$earningsText$trendsText"
                        },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = periodLabel, style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = formatter.formatDurationExtended(totalHours),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        
                        if (settings.showEarningsOnDashboard) {
                            val (totalPay, regHours, otHours) = formatter.calculateDetailedPay(shifts, settings)
                            val (hourlyExtra, toolExtra) = formatter.calculateAdditionalAllowances(shifts, settings)
                            if (hourlyExtra > 0) Text("${settings.hourlyAllowanceLabel}: $${String.format("%.2f", hourlyExtra)}", style = MaterialTheme.typography.bodyMedium)
                            if (toolExtra > 0) Text("Tool allowance: $${String.format("%.2f", toolExtra)}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = (if (settings.payRateHistory.isNotEmpty() && formatter.payCoverageNote(shifts, settings) != null) "Known earnings: " else "Est. pay: ") + "$" + String.format("%.2f", totalPay),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            formatter.payCoverageNote(shifts, settings)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                            if (otHours > 0) {
                                Text(
                                    text = "Reg: ${String.format("%.1f", regHours)}h | OT: ${String.format("%.1f", otHours)}h",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }

                        if (settings.showHourTrends && hourTrends.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(text = "Period Totals (Hours)", style = MaterialTheme.typography.labelSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth().height(100.dp).padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                val maxHours = hourTrends.maxOf { it.second }.coerceAtLeast(1f)
                                hourTrends.forEach { (label, hours) ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally, 
                                        modifier = Modifier
                                            .weight(1f)
                                            .semantics { 
                                                contentDescription = "$label: ${String.format("%.1f", hours)} hours" 
                                            }
                                    ) {
                                        Text(
                                            text = if (hours > 0) String.format("%.1f", hours) else "0", 
                                            style = MaterialTheme.typography.labelSmall, 
                                            fontSize = 8.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height((60 * (hours / maxHours)).dp.coerceAtLeast(2.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), MaterialTheme.shapes.extraSmall)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = label, 
                                            style = MaterialTheme.typography.labelSmall, 
                                            fontSize = 8.sp,
                                            maxLines = 1,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (settings.showPeriodComments) {
                    Text(
                        text = "Period Comment",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = localComment,
                        onValueChange = { 
                            localComment = it
                            viewModel.savePeriodComment(it) 
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        placeholder = { Text("Add a comment for this period...") },
                        minLines = 2
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            item {
                Text(
                    text = "Shifts",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            if (shifts.isEmpty()) {
                item {
                    Text(text = "No shifts for this period.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                items(shifts) { shift ->
                        val bgColor = when (shift.shiftType) {
                            nz.co.fordwalls.timesheet.data.model.ShiftType.WORK -> settings.workShiftColor
                            nz.co.fordwalls.timesheet.data.model.ShiftType.PTO -> settings.ptoShiftColor
                            nz.co.fordwalls.timesheet.data.model.ShiftType.PUBLIC_HOLIDAY -> settings.holidayShiftColor
                            nz.co.fordwalls.timesheet.data.model.ShiftType.SICK_LEAVE -> settings.sickShiftColor
                            nz.co.fordwalls.timesheet.data.model.ShiftType.BEREAVEMENT_LEAVE -> settings.bereavementShiftColor
                        }
                    ShiftItem(
                        shift = shift,
                        formatter = formatter,
                        settings = settings,
                        isDetailed = settings.showDetailedView,
                        use24Hour = settings.use24HourFormat,
                        backgroundColor = androidx.compose.ui.graphics.Color(bgColor),
                        onClick = { onEditShift(shift.id) }
                    )
                }
            }
            
            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = range.first.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        val jumpDate = Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        viewModel.jumpToDate(jumpDate)
                    }
                    showDatePicker = false
                }) { Text("Jump to Date") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.navigateToCurrentPeriod()
                    showDatePicker = false
                }) { Text("Current Period") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun ShiftItem(
    shift: ShiftEntry, 
    formatter: TimesheetFormatter, 
    settings: UserSettings,
    isDetailed: Boolean,
    use24Hour: Boolean,
    backgroundColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = CardDefaults.shape
            ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface 
        )
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(backgroundColor))
        Column(modifier = Modifier.weight(1f).padding(16.dp)) {
            val zoneId = ZoneId.systemDefault()
            val date = Instant.ofEpochMilli(shift.date).atZone(zoneId).toLocalDate()
            val start = Instant.ofEpochMilli(shift.startTime).atZone(zoneId).toLocalTime()
            val end = Instant.ofEpochMilli(shift.endTime).atZone(zoneId).toLocalTime()
            val timeFmt = DateTimeFormatter.ofPattern(if (use24Hour) "H:mm" else "h:mm a")

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = date.format(DateTimeFormatter.ofPattern("EEE, dd MMM")), 
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (shift.isPublicHoliday) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                "PH", 
                                style = MaterialTheme.typography.labelSmall, 
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                
                val duration = formatter.calculateShiftDuration(shift, settings)
                
                Text(
                    text = formatter.formatDuration(duration), 
                    style = MaterialTheme.typography.titleMedium, 
                    fontWeight = FontWeight.Bold
                )
            }

            if (isDetailed) {
                Spacer(modifier = Modifier.height(4.dp))
                if (shift.shiftType == nz.co.fordwalls.timesheet.data.model.ShiftType.WORK) {
                    Row(
                        modifier = Modifier.fillMaxWidth(), 
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Start", style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.6f))
                            var startText = start.format(timeFmt)
                            if (shift.callOutRounded) startText += " (C/O)"
                            Text(startText, style = MaterialTheme.typography.bodyMedium)
                        }
                        Column {
                            Text("Finish", style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.6f))
                            Text(end.format(timeFmt), style = MaterialTheme.typography.bodyMedium)
                        }
                        Column {
                            Text("Break", style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.6f))
                            val h = shift.unpaidBreakMinutes / 60
                            val m = shift.unpaidBreakMinutes % 60
                            Text("$h:${m.toString().padStart(2, '0')}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    val duration = formatter.calculateShiftDuration(shift)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Total", style = MaterialTheme.typography.labelSmall, color = LocalContentColor.current.copy(alpha = 0.6f))
                            Text(formatter.formatDuration(duration), style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            text = when (shift.shiftType) {
                                nz.co.fordwalls.timesheet.data.model.ShiftType.PTO -> "Paid Time Off"
                                nz.co.fordwalls.timesheet.data.model.ShiftType.PUBLIC_HOLIDAY -> "Public Holiday"
                                nz.co.fordwalls.timesheet.data.model.ShiftType.SICK_LEAVE -> "Sick Leave"
                                nz.co.fordwalls.timesheet.data.model.ShiftType.BEREAVEMENT_LEAVE -> "Bereavement Leave"
                                nz.co.fordwalls.timesheet.data.model.ShiftType.WORK -> ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalContentColor.current.copy(alpha = 0.6f),
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            if (shift.notes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = shift.notes, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
    }
}
