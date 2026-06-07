package nz.co.fordwalls.timesheet.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "period_comments")
data class PeriodComment(
    @PrimaryKey
    val periodId: String, // String representing the start date of the period (e.g., "2026-05-12")
    val comment: String
)
