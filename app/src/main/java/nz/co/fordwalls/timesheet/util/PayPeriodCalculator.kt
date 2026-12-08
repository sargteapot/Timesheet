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
            DashboardView.PAY_PERIOD -> getConfiguredPayPeriod(date, settings)
            DashboardView.MONTH -> {
                val start = date.withDayOfMonth(1)
                val end = date.with(TemporalAdjusters.lastDayOfMonth())
                Pair(start, end)
            }
        }
    }

    fun getConfiguredPayPeriod(date: LocalDate, settings: UserSettings): Pair<LocalDate, LocalDate> {
        val weekStart = date.with(TemporalAdjusters.previousOrSame(mapToDayOfWeek(settings.weekStartDay)))
        return when (settings.payPeriodType) {
            PayPeriodType.WEEKLY -> weekStart to weekStart.plusDays(6)
            PayPeriodType.MONTHLY -> date.withDayOfMonth(1) to date.with(TemporalAdjusters.lastDayOfMonth())
            PayPeriodType.BI_WEEKLY -> {
                val anchor = runCatching { LocalDate.parse(settings.payPeriodAnchor) }.getOrNull()
                    ?: return weekStart to weekStart.plusDays(6)
                val elapsed = java.time.temporal.ChronoUnit.DAYS.between(anchor, date)
                val start = anchor.plusDays(Math.floorDiv(elapsed, 14L) * 14L)
                start to start.plusDays(13)
            }
        }
    }

    fun offsetPeriod(date: LocalDate, settings: UserSettings, offset: Int): LocalDate {
        var reference = date
        repeat(kotlin.math.abs(offset)) {
            val range = getPayPeriodRange(reference, settings)
            reference = if (offset < 0) range.first.minusDays(1) else range.second.plusDays(1)
        }
        return reference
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
