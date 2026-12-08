package nz.co.fordwalls.timesheet.util

import nz.co.fordwalls.timesheet.data.model.*
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ConfiguredPayPeriodTest {
    private val calculator = PayPeriodCalculator()
    private fun day(s: String) = LocalDate.parse(s)
    private val fortnight = UserSettings(dashboardView = DashboardView.PAY_PERIOD, payPeriodType = PayPeriodType.BI_WEEKLY, payPeriodAnchor = "2026-12-07")
    @Test fun anchoredFortnightHandlesDatesBeforeAndAfterAnchor() {
        assertEquals(day("2026-12-07") to day("2026-12-20"), calculator.getPayPeriodRange(day("2026-12-20"), fortnight))
        assertEquals(day("2026-11-23") to day("2026-12-06"), calculator.getPayPeriodRange(day("2026-12-06"), fortnight))
        assertEquals(day("2026-12-21"), calculator.offsetPeriod(day("2026-12-08"), fortnight, 1))
        assertEquals(day("2026-12-06"), calculator.offsetPeriod(day("2026-12-08"), fortnight, -1))
    }
    @Test fun monthlyAndWeeklyCyclesUseCalendarBoundaries() {
        val monthly = fortnight.copy(payPeriodType = PayPeriodType.MONTHLY)
        assertEquals(day("2024-02-01") to day("2024-02-29"), calculator.getPayPeriodRange(day("2024-02-20"), monthly))
        assertEquals(day("2024-03-01"), calculator.offsetPeriod(day("2024-02-29"), monthly, 1))
        val weekly = fortnight.copy(payPeriodType = PayPeriodType.WEEKLY, weekStartDay = WeekStartDay.SUNDAY)
        assertEquals(day("2026-12-06") to day("2026-12-12"), calculator.getPayPeriodRange(day("2026-12-09"), weekly))
    }
    @Test fun missingAnchorFallsBackWithoutInventingDates() {
        val missing = fortnight.copy(payPeriodAnchor = "")
        assertEquals(day("2026-12-07") to day("2026-12-13"), calculator.getPayPeriodRange(day("2026-12-09"), missing))
        val dayView = fortnight.copy(dashboardView = DashboardView.DAY)
        assertEquals(day("2026-12-09") to day("2026-12-09"), calculator.getPayPeriodRange(day("2026-12-09"), dayView))
    }
}
