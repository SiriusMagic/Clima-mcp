package com.zirakusa.clima

import android.appwidget.AppWidgetManager
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.widget.NowWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A delete broadcast only forgets widgets that are really gone: a live widget keeps its chosen place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetDeleteTest {
    @Test fun aLiveWidgetKeepsItsPlace() {
        val app = RuntimeEnvironment.getApplication()
        val live = shadowOf(AppWidgetManager.getInstance(app)).createWidget(NowWidget::class.java, R.layout.widget_now)
        val gone = live + 100
        val settings = Settings(SharedValues(app))
        settings.setWidgetPlace(live, 3652462); settings.setWidgetPlace(gone, 3654665)
        NowWidget().onDeleted(app, intArrayOf(live, gone))                    // e.g. a broadcast sent by another app
        assertEquals(3652462L, settings.widgetPlace(live, 0))
        assertNull(settings.widgetPlace(gone, 0))
    }
}
