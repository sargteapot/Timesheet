package nz.co.fordwalls.timesheet.util

import nz.co.fordwalls.timesheet.data.model.DashboardView
import nz.co.fordwalls.timesheet.data.model.PayPeriodType
import nz.co.fordwalls.timesheet.data.model.UserSettings
import nz.co.fordwalls.timesheet.data.model.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

class PayPeriodCalculator {

    fun getPayPeriodRange(date: LocalDate, settings: UserSettings): Pair<LocalDate, LocalDate> {
        return when (settings.dashboardView) {
            DashboardView.DAY -> Pair(date, date)
            DashboardView.WEEK -> {
                val startDay = mapToDayOfWeek(settings.weekStartDay)
                val start = date.with(TemporalAdjusters.previousOrSame(startDay))
                val end = start.plusDays(6)
                Pair(start, end)
            }
            DashboardView.MONTH -> {
                val start = date.withDayOfMonth(1)
                val end = date.with(TemporalAdjusters.lastDayOfMonth())
                Pair(start, end)
            }
        }
    }

    private fun mapToDayOfWeek(day: WeekStartDay): DayOfWeek {
        return when (day) {
            WeekStartDay.MONDAY -> DayOfWeek.MONDAY
            WeekStartDay.TUESDAY -> DayOfWeek.TUESDAY
            WeekStartDay.WEDNESDAY -> DayOfWeek.WEDNESDAY
            WeekStartDay.THURSDAY -> DayOfWeek.THURSDAY
            WeekStartDay.FRIDAY -> DayOfWeek.FRIDAY
            WeekStartDay.SATURDAY -> DayOfWeek.SATURDAY
            WeekStartDay.SUNDAY -> DayOfWeek.SUNDAY
        }
    }
}
