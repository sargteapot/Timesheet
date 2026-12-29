package nz.co.fordwalls.timesheet.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import nz.co.fordwalls.timesheet.data.model.LiveStatus
import nz.co.fordwalls.timesheet.data.model.ShiftEntry
import nz.co.fordwalls.timesheet.data.model.UserSettings
import nz.co.fordwalls.timesheet.data.repository.ShiftRepository
import nz.co.fordwalls.timesheet.data.repository.UserPreferencesRepository
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class LiveShiftViewModelTest {
    private val repository = mockk<ShiftRepository>(relaxed = true)
    private val prefs = mockk<UserPreferencesRepository>(relaxed = true)
    private val store = ViewModelStore()
    private val minute = 60_000L
    private val now = System.currentTimeMillis()
    private val start = now - 8 * 60 * minute
    private val lastChange = now - 60 * minute

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { repository.getShiftsOnDate(any(), any()) } returns emptyList()
    }

    @After
    fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun model(status: LiveStatus = LiveStatus.ON_DUTY): LiveShiftViewModel {
        every { prefs.userSettingsFlow } returns flowOf(UserSettings(
            liveShiftActiveStatus = status,
            liveShiftStartTime = start,
            liveShiftLastStatusChangeTime = lastChange,
            liveShiftAccumulatedBreakMs = 30 * minute,
            liveShiftNotes = "Delivery run",
            liveShiftIsCallOut = true,
            liveShiftHasMealAllowance = true
        ))
        return ViewModelProvider(store, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LiveShiftViewModel(repository, prefs) as T
        })[LiveShiftViewModel::class.java]
    }

    @Test
    fun `later finish is saved exactly and ends tracking once`() {
        val vm = model()
        val finish = now + 2 * 60 * minute
        val saved = slot<ShiftEntry>()
        var callbacks = 0
        vm.endShift(finish) { callbacks++ }
        vm.endShift(finish) { callbacks++ }
        coVerify(exactly = 1) { repository.insertShift(capture(saved)) }
        assertEquals(finish, saved.captured.endTime)
        assertEquals(start, saved.captured.startTime)
        assertEquals(30, saved.captured.unpaidBreakMinutes)
        assertEquals("Delivery run", saved.captured.notes)
        assertTrue(saved.captured.callOutRounded)
        assertTrue(saved.captured.nightShiftAllowance)
        assertEquals(LiveStatus.OFF_DUTY, vm.status.value)
        assertNull(vm.errorMessage)
        assertEquals(1, callbacks)
        coVerify(exactly = 1) { prefs.updateLiveShift(LiveStatus.OFF_DUTY, 0L, 0L, 0L, false, false, "") }
    }

    @Test
    fun `earlier finish after last change remains supported`() {
        val vm = model()
        val saved = slot<ShiftEntry>()
        val finish = now - 30 * minute
        vm.endShift(finish) {}
        coVerify { repository.insertShift(capture(saved)) }
        assertEquals(finish, saved.captured.endTime)
        assertEquals(LiveStatus.OFF_DUTY, vm.status.value)
    }

    @Test
    fun `finish before last change keeps live tracking and saves nothing`() {
        val vm = model()
        vm.endShift(lastChange - minute) { fail("Invalid finish succeeded") }
        coVerify(exactly = 0) { repository.insertShift(any()) }
        assertEquals(LiveStatus.ON_DUTY, vm.status.value)
        assertNotNull(vm.errorMessage)
    }

    @Test
    fun `finishing during rest counts through chosen later finish`() {
        val vm = model(LiveStatus.REST)
        val finish = now + 60 * minute
        val saved = slot<ShiftEntry>()
        vm.endShift(finish) {}
        coVerify { repository.insertShift(capture(saved)) }
        assertEquals(150, saved.captured.unpaidBreakMinutes)
    }

    @Test
    fun `future finish on following date retains shift start date`() {
        val vm = model()
        val zone = ZoneId.systemDefault()
        val finish = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .plusDays(1).atTime(1, 0).atZone(zone).toInstant().toEpochMilli()
        val saved = slot<ShiftEntry>()
        vm.endShift(finish) {}
        coVerify { repository.insertShift(capture(saved)) }
        assertEquals(finish, saved.captured.endTime)
        assertEquals(Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli(), saved.captured.date)
    }

    @Test
    fun `future rest is still rejected`() {
        val vm = model()
        vm.startRest(now + 60 * minute)
        assertEquals(LiveStatus.ON_DUTY, vm.status.value)
        assertNotNull(vm.errorMessage)
        coVerify(exactly = 0) { prefs.updateLiveShift(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `future resume from rest is still rejected`() {
        val vm = model(LiveStatus.REST)
        vm.startOnDuty(now + 60 * minute)
        assertEquals(LiveStatus.REST, vm.status.value)
        assertNotNull(vm.errorMessage)
        coVerify(exactly = 0) { prefs.updateLiveShift(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `failed save keeps live shift available for retry`() {
        val vm = model()
        coEvery { repository.insertShift(any()) } throws IllegalStateException("Storage unavailable")
        vm.endShift(now + 60 * minute) { fail("Failed save succeeded") }
        assertEquals(LiveStatus.ON_DUTY, vm.status.value)
        assertEquals("Delivery run", vm.notes)
        assertFalse(vm.busy)
        assertNotNull(vm.errorMessage)
        coVerify(exactly = 0) { prefs.updateLiveShift(any(), any(), any(), any(), any(), any(), any()) }
    }
}
