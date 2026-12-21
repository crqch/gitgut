package com.crqch.gitgut.widget

import android.app.AlarmManager
import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.crqch.gitgut.config.WidgetConfig
import com.crqch.gitgut.config.WidgetConfigStore
import com.crqch.gitgut.config.WidgetType
import com.crqch.gitgut.data.AvatarStore
import com.crqch.gitgut.data.CalendarCache
import com.crqch.gitgut.data.ContributionCalendar
import com.crqch.gitgut.data.ContributionDay
import com.crqch.gitgut.data.StatusStore
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WidgetLifecycleTest {

    private lateinit var context: Context
    private lateinit var store: WidgetConfigStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        store = WidgetConfigStore(context)
        listOf(601, 602).forEach { id ->
            store.delete(id)
            WidgetRefreshScheduler.cancelWidget(context, id)
            WidgetBitmapStore.deleteForWidget(context, id)
        }
        listOf("alice", "bob").forEach { user ->
            CalendarCache.delete(context, user)
            AvatarStore.delete(context, user)
            StatusStore.delete(context, user)
        }
    }

    private fun seedUser(user: String) {
        CalendarCache.write(
            context,
            ContributionCalendar(user, listOf(ContributionDay(LocalDate.parse("2026-12-21"), 3, 2)), 1L),
        )
        StatusStore.write(context, com.crqch.gitgut.data.UserStatus(user, 1L, 1L))
        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        AvatarStore.save(context, user, out.toByteArray())
    }

    @Test
    fun cleanupRemovesOnlyTheDeletedWidgetsStateAndPrunesUnusedUsers() = runBlocking {
        store.save(601, WidgetConfig(users = listOf("alice"), refreshIntervalHours = 3))
        store.save(602, WidgetConfig(users = listOf("bob"), type = WidgetType.NUMBER, refreshIntervalHours = 12))
        seedUser("alice")
        seedUser("bob")
        WidgetRefreshScheduler.schedulePeriodic(context, 601, 3)
        WidgetRefreshScheduler.schedulePeriodic(context, 602, 12)
        WidgetRefreshScheduler.enqueueImmediate(context, 601)
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        assertNotNull(WidgetBitmapStore.save(context, 601, 20, 20, bitmap))
        assertNotNull(WidgetBitmapStore.save(context, 602, 20, 20, bitmap))
        assertNotNull(WidgetBitmapStore.save(context, 6010, 20, 20, bitmap))
        val tickBefore = WidgetEvents.tick.value

        WidgetCleanup.cleanup(context, 601)

        assertNull(store.get(601))
        assertNotNull(store.get(602))
        val wm = WorkManager.getInstance(context)
        assertTrue(wm.getWorkInfosForUniqueWork("refresh-widget-601").get().all { it.state == WorkInfo.State.CANCELLED })
        assertTrue(wm.getWorkInfosForUniqueWork("refresh-now-601").get().all { it.state == WorkInfo.State.CANCELLED })
        val bobWork = wm.getWorkInfosForUniqueWork("refresh-widget-602").get()
        assertTrue(bobWork.isNotEmpty())
        assertTrue(bobWork.none { it.state == WorkInfo.State.CANCELLED })

        // Widget 601's files are gone; 602's and the 6010-prefixed widget's files remain.
        val dir = java.io.File(context.filesDir, "widgets")
        assertFalse(dir.listFiles().orEmpty().any { it.name.startsWith("widget_601_") })
        assertTrue(dir.listFiles().orEmpty().any { it.name.startsWith("widget_602_") })
        assertTrue(dir.listFiles().orEmpty().any { it.name.startsWith("widget_6010_") })
        WidgetBitmapStore.deleteForWidget(context, 6010)

        // Alice is no longer referenced, Bob is.
        assertNull(CalendarCache.read(context, "alice"))
        assertNull(AvatarStore.read(context, "alice"))
        assertNull(StatusStore.read(context, "alice"))
        assertNotNull(CalendarCache.read(context, "bob"))
        assertNotNull(AvatarStore.read(context, "bob"))
        // Events tick is only bumped by refreshes/config saves; cleanup leaves it untouched.
        assertEquals(tickBefore, WidgetEvents.tick.value)
    }

    @Test
    fun deletingTheLastWidgetCancelsTheMidnightAlarm() = runBlocking {
        store.save(602, WidgetConfig(users = listOf("bob")))
        seedUser("bob")
        MidnightAlarmScheduler.scheduleNext(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isNotEmpty())

        WidgetCleanup.cleanup(context, 602)
        assertNull(store.get(602))
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        assertNull(CalendarCache.read(context, "bob"))
    }

    @Test
    fun ensureScheduledSchedulesPeriodicWorkAndNextMidnight() {
        store.save(601, WidgetConfig(users = listOf("alice"), refreshIntervalHours = 12))
        WidgetRefreshScheduler.ensureScheduledForAll(context)
        val wm = WorkManager.getInstance(context)
        val infos = wm.getWorkInfosForUniqueWork("refresh-widget-601").get()
        assertTrue(infos.isNotEmpty())
        assertTrue(infos.any { it.state == WorkInfo.State.ENQUEUED })
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarm = shadowOf(alarmManager).scheduledAlarms.single()
        val now = ZonedDateTime.now()
        val expectedMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusSeconds(2).toInstant().toEpochMilli()
        assertEquals(expectedMidnight, alarm.triggerAtTime)
        assertTrue(WidgetEvents.tick.value >= 0)
    }

    @Test
    fun cleanupWithSharedUserKeepsCacheForRemainingWidget() = runBlocking {
        store.save(601, WidgetConfig(users = listOf("alice")))
        store.save(602, WidgetConfig(users = listOf("alice")))
        seedUser("alice")
        WidgetCleanup.cleanup(context, 601)
        assertNotNull(CalendarCache.read(context, "alice"))
        assertNotNull(store.get(602))
    }
}
