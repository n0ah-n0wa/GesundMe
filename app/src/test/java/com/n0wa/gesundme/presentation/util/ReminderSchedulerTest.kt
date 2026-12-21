package com.n0wa.gesundme.presentation.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.testing.FixedClockProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderSchedulerTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private lateinit var context: Context
    private lateinit var alarmScheduler: FakeAlarmWindowScheduler
    private lateinit var scheduler: ReminderScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        alarmScheduler = FakeAlarmWindowScheduler()
        scheduler = ReminderScheduler(
            context = context,
            clock = FixedClockProvider(
                instant = LocalDateTime.of(2026, 6, 15, 8, 0).atZone(berlin).toInstant(),
                zoneId = berlin
            ),
            alarmScheduler = alarmScheduler
        )
    }

    @Test
    fun `schedules one inexact RTC_WAKEUP window for the next local occurrence`() {
        scheduler.scheduleDailyReminder(hour = 9, minute = 0)

        val call = alarmScheduler.setWindowCalls.single()
        val expectedStart = LocalDateTime.of(2026, 6, 15, 9, 0)
            .atZone(berlin)
            .toInstant()
            .toEpochMilli()

        assertEquals(AlarmManager.RTC_WAKEUP, call.type)
        assertEquals(expectedStart, call.windowStartMillis)
        assertEquals(ReminderScheduler.DELIVERY_WINDOW_MILLIS, call.windowLengthMillis)
        assertTrue(call.windowLengthMillis >= ReminderScheduler.MIN_ALLOWED_WINDOW_MILLIS)
        assertEquals(ReminderScheduler.REQUEST_CODE, call.requestCode)
        assertEquals(ReminderScheduler.ACTION, call.action)
    }

    @Test
    fun `changing the configured time replaces the previous pending alarm identity`() {
        scheduler.scheduleDailyReminder(hour = 9, minute = 0)
        scheduler.scheduleDailyReminder(hour = 18, minute = 30)

        assertEquals(2, alarmScheduler.setWindowCalls.size)
        val first = alarmScheduler.setWindowCalls[0]
        val second = alarmScheduler.setWindowCalls[1]
        assertEquals(first.requestCode, second.requestCode)
        assertEquals(first.action, second.action)
        assertTrue(first.operation == second.operation)
        assertNotEquals(first.windowStartMillis, second.windowStartMillis)
        assertEquals(
            LocalDateTime.of(2026, 6, 15, 18, 30).atZone(berlin).toInstant().toEpochMilli(),
            second.windowStartMillis
        )
    }

    @Test
    fun `repeated scheduling with the same time stays idempotent`() {
        scheduler.scheduleDailyReminder(hour = 9, minute = 0)
        scheduler.scheduleDailyReminder(hour = 9, minute = 0)

        assertEquals(2, alarmScheduler.setWindowCalls.size)
        assertEquals(
            alarmScheduler.setWindowCalls[0].windowStartMillis,
            alarmScheduler.setWindowCalls[1].windowStartMillis
        )
        assertTrue(
            alarmScheduler.setWindowCalls[0].operation == alarmScheduler.setWindowCalls[1].operation
        )
    }

    @Test
    fun `cancel uses the same stable pending intent identity`() {
        scheduler.scheduleDailyReminder(hour = 9, minute = 0)
        scheduler.cancelReminder()

        val scheduled = alarmScheduler.setWindowCalls.single()
        val cancelled = alarmScheduler.cancelCalls.single()
        assertEquals(scheduled.requestCode, cancelled.requestCode)
        assertEquals(scheduled.action, cancelled.action)
        assertTrue(scheduled.operation == cancelled.operation)
    }

    private class FakeAlarmWindowScheduler : AlarmWindowScheduler {
        val setWindowCalls = mutableListOf<SetWindowCall>()
        val cancelCalls = mutableListOf<CancelCall>()

        override fun setWindow(
            type: Int,
            windowStartMillis: Long,
            windowLengthMillis: Long,
            operation: PendingIntent
        ) {
            setWindowCalls += SetWindowCall(
                type = type,
                windowStartMillis = windowStartMillis,
                windowLengthMillis = windowLengthMillis,
                operation = operation,
                requestCode = ReminderScheduler.REQUEST_CODE,
                action = ReminderScheduler.ACTION
            )
        }

        override fun cancel(operation: PendingIntent) {
            cancelCalls += CancelCall(
                operation = operation,
                requestCode = ReminderScheduler.REQUEST_CODE,
                action = ReminderScheduler.ACTION
            )
        }
    }

    private data class SetWindowCall(
        val type: Int,
        val windowStartMillis: Long,
        val windowLengthMillis: Long,
        val operation: PendingIntent,
        val requestCode: Int,
        val action: String
    )

    private data class CancelCall(
        val operation: PendingIntent,
        val requestCode: Int,
        val action: String
    )
}
