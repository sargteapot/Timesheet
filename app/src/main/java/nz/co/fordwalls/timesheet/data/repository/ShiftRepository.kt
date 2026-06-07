package nz.co.fordwalls.timesheet.data.repository

import kotlinx.coroutines.flow.Flow
import nz.co.fordwalls.timesheet.data.dao.PeriodCommentDao
import nz.co.fordwalls.timesheet.data.dao.ShiftDao
import nz.co.fordwalls.timesheet.data.model.PeriodComment
import nz.co.fordwalls.timesheet.data.model.ShiftEntry

class ShiftRepository(
    private val shiftDao: ShiftDao,
    private val periodCommentDao: PeriodCommentDao
) {

    val allShifts: Flow<List<ShiftEntry>> = shiftDao.getAllShifts()

    fun getShiftsBetween(startDate: Long, endDate: Long): Flow<List<ShiftEntry>> {
        return shiftDao.getShiftsBetween(startDate, endDate)
    }

    suspend fun insertShift(shift: ShiftEntry) {
        shiftDao.insertShift(shift)
    }

    suspend fun updateShift(shift: ShiftEntry) {
        shiftDao.updateShift(shift)
    }

    suspend fun deleteShift(shift: ShiftEntry) {
        shiftDao.deleteShift(shift)
    }

    suspend fun getShiftById(id: Long): ShiftEntry? {
        return shiftDao.getShiftById(id)
    }

    fun getRecentSiteIds(): Flow<List<String>> {
        return shiftDao.getRecentSiteIds()
    }

    suspend fun getShiftsOnDate(date: Long, excludeId: Long): List<ShiftEntry> {
        return shiftDao.getShiftsOnDate(date, excludeId)
    }

    // Period Comments
    fun getCommentForPeriod(id: String): Flow<PeriodComment?> {
        return periodCommentDao.getCommentByPeriodId(id)
    }

    suspend fun savePeriodComment(comment: PeriodComment) {
        periodCommentDao.insertComment(comment)
    }

    suspend fun getAllComments(): List<PeriodComment> {
        return periodCommentDao.getAllComments()
    }

    suspend fun deleteAllData() {
        shiftDao.deleteAllShifts()
        periodCommentDao.deleteAllComments()
    }
}
