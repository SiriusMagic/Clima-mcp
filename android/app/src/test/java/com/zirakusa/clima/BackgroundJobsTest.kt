package com.zirakusa.clima

import android.app.job.JobInfo
import android.app.job.JobScheduler
import com.zirakusa.clima.background.Jobs
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SharedValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The jobs Android keeps: none with everything off; the summaries wait for Wi‑Fi when «datos móviles» is off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackgroundJobsTest {
    private val app = RuntimeEnvironment.getApplication()
    private val js = app.getSystemService(JobScheduler::class.java)

    @Test fun summariesFollowTheMobileDataSwitch() {
        val s = Settings(SharedValues(app))
        Jobs.schedule(app)
        assertEquals(0, js.allPendingJobs.size)                                          // no widget, alert or summary
        s.morning = true
        Jobs.schedule(app)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, js.getPendingJob(Jobs.MORNING)?.networkType)
        assertNull(js.getPendingJob(Jobs.REFRESH)); assertNull(js.getPendingJob(Jobs.EVENING))
        s.cellular = false
        Jobs.schedule(app)
        assertEquals(JobInfo.NETWORK_TYPE_UNMETERED, js.getPendingJob(Jobs.MORNING)?.networkType)
        s.rainAlert = true
        Jobs.schedule(app)
        assertEquals(JobInfo.NETWORK_TYPE_UNMETERED, js.getPendingJob(Jobs.REFRESH)?.networkType)
        Jobs.now(app)
        assertEquals(JobInfo.NETWORK_TYPE_UNMETERED, js.getPendingJob(Jobs.NOW)?.networkType)
        s.morning = false; s.rainAlert = false
        Jobs.schedule(app)
        assertNull(js.getPendingJob(Jobs.MORNING)); assertNull(js.getPendingJob(Jobs.REFRESH))
    }
}
