package nz.co.fordwalls.timesheet.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import nz.co.fordwalls.timesheet.data.dao.PeriodCommentDao
import nz.co.fordwalls.timesheet.data.dao.ShiftDao
import nz.co.fordwalls.timesheet.data.model.PeriodComment
import nz.co.fordwalls.timesheet.data.model.ShiftEntry

@Database(entities = [ShiftEntry::class, PeriodComment::class], version = 6, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftDao(): ShiftDao
    abstract fun periodCommentDao(): PeriodCommentDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "timesheet_database"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
                INSTANCE = instance
                instance
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `period_comments` (`periodId` TEXT NOT NULL, `comment` TEXT NOT NULL, PRIMARY KEY(`periodId`))"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `shifts` ADD COLUMN `shiftType` TEXT NOT NULL DEFAULT 'WORK'")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `shifts` ADD COLUMN `totalHoursOverride` REAL")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `shifts` ADD COLUMN `expenseAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `shifts` ADD COLUMN `nightShiftAllowance` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `shifts` ADD COLUMN `callOutRounded` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `shifts` ADD COLUMN `isLive` INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `shifts` ADD COLUMN `isPublicHoliday` INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
