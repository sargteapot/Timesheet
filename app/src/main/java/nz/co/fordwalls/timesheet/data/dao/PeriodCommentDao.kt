package nz.co.fordwalls.timesheet.data.dao

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import nz.co.fordwalls.timesheet.data.model.PeriodComment

@Dao
interface PeriodCommentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: PeriodComment)

    @Query("SELECT * FROM period_comments WHERE periodId = :id")
    fun getCommentByPeriodId(id: String): Flow<PeriodComment?>

    @Query("SELECT comment FROM period_comments WHERE periodId = :id")
    suspend fun getCommentTextByPeriodId(id: String): String?

    @Query("DELETE FROM period_comments")
    suspend fun deleteAllComments()

    @Query("SELECT * FROM period_comments")
    suspend fun getAllComments(): List<PeriodComment>
}
