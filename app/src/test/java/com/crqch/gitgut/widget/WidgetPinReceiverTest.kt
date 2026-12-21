package com.crqch.gitgut.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.crqch.gitgut.ui.config.WidgetConfigActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WidgetPinReceiverTest {

    @Test
    fun pinCallbackOpensConfigurationActivityForNewWidget() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val callback = Intent(app, WidgetPinReceiver::class.java).apply {
            action = WidgetPinReceiver.ACTION_PINNED
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 4242)
        }
        WidgetPinReceiver().onReceive(app, callback)

        val started = shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(WidgetConfigActivity::class.java.name, started.component?.className)
        assertEquals(4242, started.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
        assertTrue(started.getBooleanExtra(WidgetConfigActivity.EXTRA_EDIT_MODE, false))
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun invalidPinCallbackIsIgnored() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val callback = Intent(app, WidgetPinReceiver::class.java).apply {
            action = WidgetPinReceiver.ACTION_PINNED
        }
        WidgetPinReceiver().onReceive(app, callback)
        assertEquals(null, shadowOf(app).nextStartedActivity)
    }
}
