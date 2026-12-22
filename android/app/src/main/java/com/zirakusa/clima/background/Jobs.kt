package com.zirakusa.clima.background

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import androidx.core.content.edit
import com.zirakusa.clima.Net
import com.zirakusa.clima.data.Fetch
import com.zirakusa.clima.data.Schedule
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.data.Updater
import com.zirakusa.clima.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.ZoneId
import java.util.Locale

/**
 * The background work, with Android's own job scheduler (inexact, battery-friendly; no extra library and no exact
 * alarms): an hourly update while there is a widget or the rain alert, and the morning and evening summaries in a
 * one-hour window. With «Actualizar con datos móviles» off every job (hourly, summaries and a widget's «Actualizar»)
 * waits for an unmetered network, and a job that runs anyway on mobile data uses the saved forecast ([Schedule.plan]).
 */
object Jobs {
    const val REFRESH = 7101
    const val MORNING = 7102
    const val EVENING = 7103
    const val NOW = 7104
    private const val FILE = "jobs"

    /** Brings the jobs in line with the settings and the widgets (called after any change; cheap when nothing changed). */
    fun schedule(context: Context) {
        val app = context.applicationContext
        val js = app.getSystemService(JobScheduler::class.java) ?: return
        val settings = Settings(SharedValues(app))
        val prefs = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val plan = Schedule.plan(Widgets.count(app), settings)
        val net = type(plan.network)
        if (plan.refresh) {
            // Scheduling again would restart the hour: only when it is missing or its network rule changed.
            if (js.getPendingJob(REFRESH) == null || prefs.getInt("net", -1) != net) {
                js.schedule(JobInfo.Builder(REFRESH, component(app)).setPeriodic(Schedule.REFRESH_MS, 15 * 60_000L)
                    .setRequiredNetworkType(net).setPersisted(true).build())
                prefs.edit { putInt("net", net) }
            }
        } else js.cancel(REFRESH)
        // A summary already waiting keeps its time, unless its network rule changed.
        val again = prefs.getInt("daily_net", -1) != net
        daily(app, js, MORNING, plan.morning, Schedule.MORNING_HOUR, net, again)
        daily(app, js, EVENING, plan.evening, Schedule.EVENING_HOUR, net, again)
        prefs.edit { putInt("daily_net", net) }
    }

    private fun type(n: Schedule.Network) = if (n == Schedule.Network.ANY) JobInfo.NETWORK_TYPE_ANY else JobInfo.NETWORK_TYPE_UNMETERED
    private fun network(context: Context) = type(Schedule.plan(0, Settings(SharedValues(context))).network)

    /** «Actualizar» on a widget: one update as soon as there is internet (Wi‑Fi only with «datos móviles» off). */
    fun now(context: Context) {
        val app = context.applicationContext
        app.getSystemService(JobScheduler::class.java)?.schedule(JobInfo.Builder(NOW, component(app))
            .setRequiredNetworkType(network(app)).build())
    }

    private fun daily(context: Context, js: JobScheduler, id: Int, on: Boolean, hour: Int, net: Int, force: Boolean) {
        if (!on) return js.cancel(id)
        if (!force && js.getPendingJob(id) != null) return
        val wait = (Schedule.next(System.currentTimeMillis(), hour, ZoneId.systemDefault()) - System.currentTimeMillis()).coerceAtLeast(0)
        // The deadline lets the summary come even without that network: then it uses the saved forecast (see [run]).
        js.schedule(JobInfo.Builder(id, component(context)).setMinimumLatency(wait).setOverrideDeadline(wait + Schedule.WINDOW_MS)
            .setRequiredNetworkType(net).setPersisted(true).build())
    }

    internal fun next(context: Context, id: Int) {
        val app = context.applicationContext
        val js = app.getSystemService(JobScheduler::class.java) ?: return
        val s = Settings(SharedValues(app))
        val net = network(app)
        if (id == MORNING) daily(app, js, id, s.morning, Schedule.MORNING_HOUR, net, force = true)
        if (id == EVENING) daily(app, js, id, s.evening, Schedule.EVENING_HOUR, net, force = true)
    }

    private fun component(context: Context) = ComponentName(context, UpdateJob::class.java)

    /** Runs one job: updates through [Net] (Open‑Meteo only), repaints the widgets and posts what [Updater] says. */
    suspend fun run(context: Context, id: Int) {
        val kind = when (id) { MORNING -> Updater.Kind.MORNING; EVENING -> Updater.Kind.EVENING; else -> Updater.Kind.REFRESH }
        val values = SharedValues(context)
        val metered = context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: true
        // On mobile data with «datos móviles» off nothing is fetched: the saved forecasts answer.
        val fetch = if (Schedule.mayFetchInBackground(metered, Settings(values))) Net else Fetch { throw IOException("Wi‑Fi only") }
        val notices = Updater(values, fetch, country = Locale.getDefault().country).run(kind, Widgets.places(context))
        Widgets.paintAll(context)
        notices.forEach { Notices.post(context, it) }
    }
}

/** Android runs the jobs here (only the system may bind it: BIND_JOB_SERVICE). */
class UpdateJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            runCatching { Jobs.run(applicationContext, params.jobId) }
            jobFinished(params, false)
            // The next summary is scheduled only now: scheduling the same id while it runs would stop it.
            Jobs.next(applicationContext, params.jobId)
        }
        return true
    }

    /** Stopped by the system: the hourly update tries again later; a summary moves on to its next day. */
    override fun onStopJob(params: JobParameters): Boolean {
        if (params.jobId == Jobs.MORNING || params.jobId == Jobs.EVENING) { Jobs.next(applicationContext, params.jobId); return false }
        return true
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
