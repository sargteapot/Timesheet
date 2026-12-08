package nz.co.fordwalls.timesheet.ui

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.ShiftType
import nz.co.fordwalls.timesheet.data.repository.ShiftRepository
import nz.co.fordwalls.timesheet.data.repository.UserPreferencesRepository
import nz.co.fordwalls.timesheet.data.model.UserSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class ShiftEntryViewModelTest {

    private val repository = mockk<ShiftRepository>(relaxed = true)
    private val userPrefs = mockk<UserPreferencesRepository>(relaxed = true)
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { userPrefs.userSettingsFlow } returns flowOf(UserSettings())
        every { repository.getRecentSiteIds() } returns flowOf(emptyList())
    }

    @Test
    fun `checkForConflicts detects conflict between WORK and PTO`() {
        val viewModel = ShiftEntryViewModel(repository, userPrefs, null)
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now()
        val todayMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()

        // Existing PTO shift: 8am - 4pm
        val existingPto = ShiftEntry(
            id = 1,
            date = todayMillis,
            startTime = today.atTime(8, 0).atZone(zoneId).toInstant().toEpochMilli(),
            endTime = today.atTime(16, 0).atZone(zoneId).toInstant().toEpochMilli(),
            unpaidBreakMinutes = 0,
            shiftType = ShiftType.PTO
        )

        coEvery { repository.getShiftsOnDate(todayMillis, 0) } returns listOf(existingPto)

        // New WORK shift: 9am - 11am
        viewModel.date = today
        viewModel.shiftType = ShiftType.WORK
        viewModel.startTime = LocalTime.of(9, 0)
        viewModel.endTime = LocalTime.of(11, 0)

        viewModel.checkForConflicts()

        assertTrue("Should have conflict with existing PTO", viewModel.hasConflict)
    }

    @Test
    fun `checkForConflicts does not flag conflict when no overlap`() {
        val viewModel = ShiftEntryViewModel(repository, userPrefs, null)
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now()
        val todayMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()

        // Existing Work shift: 8am - 12pm
        val existingWork = ShiftEntry(
            id = 1,
            date = todayMillis,
            startTime = today.atTime(8, 0).atZone(zoneId).toInstant().toEpochMilli(),
            endTime = today.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli(),
            unpaidBreakMinutes = 0,
            shiftType = ShiftType.WORK
        )

        coEvery { repository.getShiftsOnDate(todayMillis, 0) } returns listOf(existingWork)

        // New PTO shift: 1pm - 5pm
        viewModel.date = today
        viewModel.onShiftTypeChanged(ShiftType.PTO)
        viewModel.startTime = LocalTime.of(13, 0)
        viewModel.endTime = LocalTime.of(17, 0)

        viewModel.checkForConflicts()

        assertFalse("Should NOT have conflict as times don't overlap", viewModel.hasConflict)
    }
}
