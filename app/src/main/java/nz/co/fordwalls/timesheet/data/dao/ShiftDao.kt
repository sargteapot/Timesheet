package nz.co.fordwalls.timesheet.data.dao

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import nz.co.fordwalls.timesheet.data.model.ShiftEntry

@Dao
interface ShiftDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: ShiftEntry)

    @Update
    suspend fun updateShift(shift: ShiftEntry)

    @Delete
    suspend fun deleteShift(shift: ShiftEntry)

    @Query("SELECT * FROM shifts WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, startTime ASC")
    fun getShiftsBetween(startDate: Long, endDate: Long): Flow<List<ShiftEntry>>

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun getShiftById(id: Long): ShiftEntry?

    @Query("SELECT * FROM shifts ORDER BY date DESC")
    fun getAllShifts(): Flow<List<ShiftEntry>>

    @Query("SELECT DISTINCT equipmentId FROM shifts WHERE equipmentId IS NOT NULL AND equipmentId != '' ORDER BY date DESC LIMIT 5")
    fun getRecentSiteIds(): Flow<List<String>>

    @Query("SELECT * FROM shifts WHERE date = :date AND id != :excludeId")
    suspend fun getShiftsOnDate(date: Long, excludeId: Long): List<ShiftEntry>

    @Query("DELETE FROM shifts")
    suspend fun deleteAllShifts()
}
