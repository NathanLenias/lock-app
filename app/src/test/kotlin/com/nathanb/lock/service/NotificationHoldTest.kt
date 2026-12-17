package com.nathanb.lock.service

import android.app.Notification
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.nathanb.lock.data.model.AppListMode
import com.nathanb.lock.data.model.BlockRule
import com.nathanb.lock.data.model.EndReason
import com.nathanb.lock.data.repository.LockRepository
import com.nathanb.lock.fake.FakeNfcTagDao
import com.nathanb.lock.fake.FakeProfileDao
import com.nathanb.lock.fake.FakeScheduleDao
import com.nathanb.lock.fake.FakeScheduleProfileDao
import com.nathanb.lock.fake.FakeSessionDao
import com.nathanb.lock.schedule.ScheduleEffects
import com.nathanb.lock.schedule.ScheduleManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationHoldTest {

    @get:Rule val tmpFolder = TemporaryFolder()
    private val dispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(dispatcher)
    private lateinit var repository: LockRepository

    @Before
    fun setup() {
        repository = LockRepository(
            profileDao = FakeProfileDao(),
            sessionDao = FakeSessionDao(),
            nfcTagDao = FakeNfcTagDao(),
            scheduleDao = FakeScheduleDao(),
            scheduleProfileDao = FakeScheduleProfileDao(),
            dataStore = PreferenceDataStoreFactory.create(
                scope = testScope,
                produceFile = { tmpFolder.newFile("hold_prefs.preferences_pb") },
            ),
            ioDispatcher = dispatcher,
        )
    }

    @After fun teardown() = repository.close()

    private suspend fun heldRule(): BlockRule = repository.notificationRule.filterNotNull().first()

    @Test
    fun `messages are held, calls, alarms and ongoing notifications are not`() {
        assertTrue(isHoldable(isClearable = true, category = Notification.CATEGORY_MESSAGE))
        assertTrue(isHoldable(isClearable = true, category = null))
        assertFalse(isHoldable(isClearable = true, category = Notification.CATEGORY_CALL))
        assertFalse(isHoldable(isClearable = true, category = Notification.CATEGORY_ALARM))
        assertFalse(isHoldable(isClearable = false, category = null))
    }

    @Test
    fun `a group with a call keeps its summary, its messages are held one by one`() {
        val summary = ActiveNotification("summary", "g1", isGroupSummary = true, isHoldable = true)
        val message = ActiveNotification("message", "g1", isGroupSummary = false, isHoldable = true)
        val call = ActiveNotification("call", "g1", isGroupSummary = false, isHoldable = false)
        val otherSummary = ActiveNotification("other", "g2", isGroupSummary = true, isHoldable = true)

        assertEquals(listOf(message, otherSummary), selectToHold(listOf(summary, message, call, otherSummary)))
        assertEquals(listOf(summary, message), selectToHold(listOf(summary, message)))
    }

    @Test
    fun `held during the session, released at its end`() = testScope.runTest {
        val id = repository.createProfile("P", listOf("com.a"), blockNotifications = true)
        assertTrue(heldRule().isEmpty)

        repository.startLockSession(id)
        assertEquals(BlockRule(blocked = setOf("com.a")), heldRule())

        repository.endLockSession(EndReason.NFC.value)
        assertTrue(heldRule().isEmpty)
    }

    @Test
    fun `option off holds nothing`() = testScope.runTest {
        repository.startLockSession(repository.createProfile("P", listOf("com.a")))

        assertTrue(heldRule().isEmpty)
        assertFalse(repository.blockRule.value.isEmpty)
    }

    @Test
    fun `emergency pause releases, its end holds again`() = testScope.runTest {
        repository.startLockSession(repository.createProfile("P", listOf("com.a"), blockNotifications = true))

        repository.startEmergencyPause()
        assertTrue(heldRule().isEmpty)

        repository.endEmergencyPause()
        assertEquals(setOf("com.a"), heldRule().blocked)
    }

    @Test
    fun `schedule - only the profiles with the option hold notifications`() = testScope.runTest {
        val silent = repository.createProfile(
            "Silent", emptyList(), appMode = AppListMode.ALLOW,
            allowedPackages = listOf("com.maps"), blockNotifications = true,
        )
        val other = repository.createProfile("Other", listOf("com.b"))
        repository.createSchedule(0b1111111, 0, 0, listOf(silent, other), allDay = true)
        ScheduleManager(repository, NoEffects).evaluateAndRearm()

        assertEquals(BlockRule(allowedOnly = setOf("com.maps")), heldRule())
        assertEquals(setOf("com.b"), repository.blockRule.value.blocked)
    }

    private object NoEffects : ScheduleEffects {
        override fun armWindowBoundary(triggerAtEpochMillis: Long) = Unit
        override fun cancelWindowBoundary() = Unit
        override suspend fun startSessionNotifier() = Unit
        override fun stopSessionNotifier() = Unit
    }
}
