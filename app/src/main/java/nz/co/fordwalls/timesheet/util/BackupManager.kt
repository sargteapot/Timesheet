package nz.co.fordwalls.timesheet.util

import android.content.Context
import android.net.Uri
import nz.co.fordwalls.timesheet.data.AppDatabase
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class BackupManager(private val context: Context) {

    private val dbName = "timesheet_database"

    fun exportDatabaseToUri(uri: Uri, onSuccess: () -> Unit, onError: (Exception) -> Unit) {
        try {
            val dbFile = context.getDatabasePath(dbName)
            
            // Check if checkpoints need to be flushed
            // We use a raw query or just close the instance
            AppDatabase.getDatabase(context).close()
            
            // For WAL mode, we might need to copy -wal and -shm files too
            // But usually closing ensures everything is in the .db file
            
            context.contentResolver.openOutputStream(uri)?.use { output ->
                FileInputStream(dbFile).use { input ->
                    input.copyTo(output)
                }
            }
            onSuccess()
        } catch (e: Exception) {
            onError(e)
        }
    }

    fun importDatabaseFromUri(uri: Uri, onSuccess: () -> Unit, onError: (Exception) -> Unit) {
        try {
            val dbFile = context.getDatabasePath(dbName)
            
            // Close and invalidate current DB instance
            AppDatabase.getDatabase(context).close()

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dbFile).use { output ->
                    input.copyTo(output)
                }
            }
            onSuccess()
        } catch (e: Exception) {
            onError(e)
        }
    }
}
