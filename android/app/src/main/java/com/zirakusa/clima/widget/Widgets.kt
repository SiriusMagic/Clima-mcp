package com.zirakusa.clima.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import com.zirakusa.clima.MainActivity
import com.zirakusa.clima.R
import com.zirakusa.clima.background.Jobs
import com.zirakusa.clima.background.Notices
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.LifeIndex
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.Scene
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.data.Units
import com.zirakusa.clima.data.WidgetKind
import com.zirakusa.clima.data.WidgetModel
import com.zirakusa.clima.ui.screens.clock
import com.zirakusa.clima.ui.screens.indexLevels
import com.zirakusa.clima.ui.screens.indexName
import com.zirakusa.clima.ui.screens.sceneBackground
import com.zirakusa.clima.ui.screens.skyDrawable
import com.zirakusa.clima.ui.screens.skyName
import java.time.format.TextStyle
import java.util.Locale

/**
 * The home-screen widgets. Each one paints from the saved forecasts only ([WidgetModel]); the hourly job ([Jobs])
 * brings new ones. Android sends their updates; ids that are not this app's own widgets are ignored, and the
 * «Actualizar» button goes to a receiver no other app can call ([WidgetActions]).
 */
abstract class WeatherWidget(val kind: WidgetKind) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val own = manager.getAppWidgetIds(ComponentName(context, javaClass)).toSet()
        ids.filter { it in own }.forEach { Widgets.paint(context, manager, it, kind) }
        Jobs.schedule(context)
    }

    /**
     * Forgets the place of widgets Android has removed. A widget really deleted is no longer among this app's ids, so
     * an id that is still on the home screen (a broadcast from someone else) is ignored and keeps its place.
     */
    override fun onDeleted(context: Context, ids: IntArray) {
        Widgets.forget(context, ids)
    }

    override fun onEnabled(context: Context) = Jobs.schedule(context)
    override fun onDisabled(context: Context) = Jobs.schedule(context)
}

class MiniWidget : WeatherWidget(WidgetKind.MINI)
class NowWidget : WeatherWidget(WidgetKind.NOW)
class TomorrowWidget : WeatherWidget(WidgetKind.TOMORROW)
class HourlyWidget : WeatherWidget(WidgetKind.HOURLY)
class DaysWidget : WeatherWidget(WidgetKind.DAYS)
class ClockWidget : WeatherWidget(WidgetKind.CLOCK)
class TwoWidget : WeatherWidget(WidgetKind.TWO)
class LifeWidget : WeatherWidget(WidgetKind.LIFE)

object Widgets {
    val providers = mapOf(
        WidgetKind.MINI to MiniWidget::class.java, WidgetKind.NOW to NowWidget::class.java, WidgetKind.TOMORROW to TomorrowWidget::class.java,
        WidgetKind.HOURLY to HourlyWidget::class.java, WidgetKind.DAYS to DaysWidget::class.java, WidgetKind.CLOCK to ClockWidget::class.java,
        WidgetKind.TWO to TwoWidget::class.java, WidgetKind.LIFE to LifeWidget::class.java,
    )

    /** This app's widgets on the home screen, by kind. */
    fun ids(context: Context): Map<WidgetKind, IntArray> {
        val m = AppWidgetManager.getInstance(context) ?: return emptyMap()
        return providers.mapValues { (_, c) -> runCatching { m.getAppWidgetIds(ComponentName(context, c)) }.getOrDefault(IntArray(0)) }
    }

    fun count(context: Context) = ids(context).values.sumOf { it.size }

    /** Forgets the chosen place of deleted widgets only: ids still placed by this app are left alone. */
    fun forget(context: Context, deleted: IntArray) {
        val live = ids(context).values.flatMap { it.asList() }.toSet()
        val settings = Settings(SharedValues(context))
        deleted.filter { it !in live }.forEach { settings.forgetWidget(it) }
    }

    /** The kind of one of this app's widgets (null: not ours). */
    fun kindOf(context: Context, id: Int) = ids(context).entries.firstOrNull { id in it.value }?.key

    /** The places the widgets want (null: the one shown in Clima), for the hourly update. */
    fun places(context: Context): List<Long?> {
        val s = Settings(SharedValues(context))
        return ids(context).flatMap { (kind, ids) -> ids.flatMap { id -> listOf(s.widgetPlace(id, 0)) + if (kind == WidgetKind.TWO) listOf(s.widgetPlace(id, 1)) else emptyList() } }
    }

    fun paintAll(context: Context) {
        val m = AppWidgetManager.getInstance(context) ?: return
        ids(context).forEach { (kind, ids) -> ids.forEach { paint(context, m, it, kind) } }
    }

    fun paint(context: Context, manager: AppWidgetManager, id: Int, kind: WidgetKind) {
        val views = runCatching { views(context, id, kind) }.getOrNull() ?: return
        manager.updateAppWidget(id, views)
    }

    private fun layout(kind: WidgetKind) = when (kind) {
        WidgetKind.MINI -> R.layout.widget_mini; WidgetKind.NOW, WidgetKind.TOMORROW -> R.layout.widget_now
        WidgetKind.HOURLY -> R.layout.widget_hourly; WidgetKind.DAYS -> R.layout.widget_days
        WidgetKind.CLOCK -> R.layout.widget_clock; WidgetKind.TWO -> R.layout.widget_two
        WidgetKind.LIFE -> R.layout.widget_life
    }

    /** What one widget shows now. Public for the tests (Robolectric reads the views back). */
    fun views(context: Context, id: Int, kind: WidgetKind): RemoteViews {
        val values = SharedValues(context)
        val settings = Settings(values, Locale.getDefault().country)
        val places = Places(values)
        val shown = Places.shown(places.list(), places.here.takeIf { settings.here })
        val now = System.currentTimeMillis()
        fun model(slot: Int) = WidgetModel.place(settings.widgetPlace(id, slot), shown, places.selected).let { c -> WidgetModel.of(c, c?.let { places.cached(it.id) }, now) }
        val v = RemoteViews(context.packageName, layout(kind))
        val first = model(0)
        if (kind == WidgetKind.TWO) {
            Painter(context, v, settings).two(id, first, if (settings.widgetPlace(id, 1) == null) WidgetModel.NoPlace else model(1))
        } else Painter(context, v, settings).one(id, kind, first)
        return v
    }

    private fun pending(context: Context, code: Int, intent: Intent) =
        PendingIntent.getActivity(context, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    internal fun open(context: Context, widget: Int, slot: Int, city: City?) = pending(context, widget * 10 + slot,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP).apply { city?.let { putExtra(Notices.EXTRA_PLACE, it.id) } })

    internal fun change(context: Context, widget: Int) = pending(context, widget * 10 + 3,
        Intent(context, WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget))

    internal fun refresh(context: Context, widget: Int) = PendingIntent.getBroadcast(context, widget * 10 + 4,
        Intent(context, WidgetActions::class.java).setAction(WidgetActions.REFRESH), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    internal fun clockApp(context: Context, widget: Int) = pending(context, widget * 10 + 5, Intent(AlarmClock.ACTION_SHOW_ALARMS))
    internal fun calendarApp(context: Context, widget: Int) = pending(context, widget * 10 + 6,
        Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()))
}

/** Fills a widget's views from its model. */
private class Painter(private val c: Context, private val v: RemoteViews, private val s: Settings) {
    private val h24 = DateFormat.is24HourFormat(c)
    private fun deg(celsius: Double) = "${Units.temp(celsius, s.temp)}°"

    private fun age(m: WidgetModel.Ready) = if (!m.stale) null else c.getString(R.string.widget_age, if (m.ageMinutes < 120) "${m.ageMinutes} min" else "${m.ageMinutes / 60} h")

    private fun message(text: String, open: PendingIntent) {
        v.setViewVisibility(R.id.content, View.GONE); v.setViewVisibility(R.id.message, View.VISIBLE)
        v.setTextViewText(R.id.message, text); v.setOnClickPendingIntent(R.id.root, open)
        v.setInt(R.id.root, "setBackgroundResource", sceneBackground(null))
    }

    fun one(id: Int, kind: WidgetKind, m: WidgetModel) {
        when (m) {
            WidgetModel.NoPlace -> return message(c.getString(R.string.widget_pick), Widgets.open(c, id, 0, null))
            is WidgetModel.NoData -> return message(c.getString(R.string.widget_open, m.city.name), Widgets.open(c, id, 0, m.city))
            is WidgetModel.Ready -> Unit
        }
        val f = m.f
        val tomorrow = if (kind == WidgetKind.TOMORROW) f.tomorrow else null
        v.setViewVisibility(R.id.message, View.GONE); v.setViewVisibility(R.id.content, View.VISIBLE)
        v.setInt(R.id.root, "setBackgroundResource", sceneBackground(Scene.of(tomorrow?.sky ?: f.now.sky, tomorrow == null && f.now.day)))
        v.setOnClickPendingIntent(R.id.root, Widgets.open(c, id, 0, m.city))
        val sky = tomorrow?.let { skyDrawable(it.sky) } ?: skyDrawable(f.now.sky, f.now.day)
        when (kind) {
            WidgetKind.NOW, WidgetKind.TOMORROW -> v.setTextViewCompoundDrawablesRelative(R.id.temp, 0, 0, sky, 0)
            WidgetKind.CLOCK -> v.setTextViewCompoundDrawablesRelative(R.id.temp, sky, 0, 0, 0)
            else -> v.setImageViewResource(R.id.sky, sky)
        }
        v.setTextViewText(R.id.temp, tomorrow?.let { deg(it.max) } ?: deg(f.now.temp))
        v.setTextViewText(R.id.desc, c.getString(skyName(tomorrow?.sky ?: f.now.sky)))
        if (kind == WidgetKind.MINI) return
        v.setTextViewText(R.id.city, m.city.name)
        // «Mi ubicación» wears a small pin before its name.
        v.setTextViewCompoundDrawablesRelative(R.id.city, if (m.here) R.drawable.ic_here_small else 0, 0, 0, 0)
        if (kind == WidgetKind.CLOCK) {
            v.setOnClickPendingIntent(R.id.clock, Widgets.clockApp(c, id)); v.setOnClickPendingIntent(R.id.date, Widgets.calendarApp(c, id))
            v.setOnClickPendingIntent(R.id.weather, Widgets.open(c, id, 0, m.city))
            return
        }
        v.setOnClickPendingIntent(R.id.change, Widgets.change(c, id))
        val day = tomorrow ?: f.today
        v.setTextViewText(R.id.maxmin, day?.let { c.getString(R.string.max_min, Units.temp(it.max, s.temp), Units.temp(it.min, s.temp)) +
            (if (tomorrow != null && it.rain >= 20) " · ${it.rain}%" else "") } ?: "–")
        val old = age(m)
        v.setViewVisibility(R.id.age, if (old != null) View.VISIBLE else View.GONE); v.setTextViewText(R.id.age, old.orEmpty())
        if (kind == WidgetKind.TOMORROW) { v.setViewVisibility(R.id.label, View.VISIBLE); v.setTextViewText(R.id.label, c.getString(R.string.tomorrow)) }
        if (kind == WidgetKind.HOURLY || kind == WidgetKind.DAYS || kind == WidgetKind.LIFE) v.setOnClickPendingIntent(R.id.refresh, Widgets.refresh(c, id))
        if (kind == WidgetKind.HOURLY) m.hours(6).forEachIndexed { i, h ->
            cell(i, "h", clock(h.time, h24), skyDrawable(h.sky, h.day), deg(h.temp))
        }
        if (kind == WidgetKind.DAYS) m.days(4).forEachIndexed { i, d ->
            cell(i, "d", d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).replace(".", ""), skyDrawable(d.sky),
                "${Units.temp(d.max, s.temp)}°/${Units.temp(d.min, s.temp)}°")
        }
        if (kind == WidgetKind.LIFE) LifeIndex.WIDGET.forEachIndexed { i, index ->
            v.setTextViewText(LIFE[i][0], c.getString(indexName(index)))
            v.setTextViewText(LIFE[i][1], c.resources.getStringArray(indexLevels(index))[LifeIndex.level(index, f).coerceIn(0, 3)])
        }
    }

    private fun cell(i: Int, prefix: String, label: String, icon: Int, value: String) {
        val (t, img, value_) = (if (prefix == "h") HOURS else DAYS)[i].let { Triple(it[0], it[1], it[2]) }
        v.setTextViewText(t, label); v.setImageViewResource(img, icon); v.setTextViewText(value_, value)
    }

    companion object {
        private val HOURS = arrayOf(intArrayOf(R.id.h0_t, R.id.h0_i, R.id.h0_v), intArrayOf(R.id.h1_t, R.id.h1_i, R.id.h1_v), intArrayOf(R.id.h2_t, R.id.h2_i, R.id.h2_v), intArrayOf(R.id.h3_t, R.id.h3_i, R.id.h3_v), intArrayOf(R.id.h4_t, R.id.h4_i, R.id.h4_v), intArrayOf(R.id.h5_t, R.id.h5_i, R.id.h5_v))
        private val LIFE = arrayOf(intArrayOf(R.id.x0_t, R.id.x0_v), intArrayOf(R.id.x1_t, R.id.x1_v), intArrayOf(R.id.x2_t, R.id.x2_v), intArrayOf(R.id.x3_t, R.id.x3_v))
        private val DAYS = arrayOf(intArrayOf(R.id.d0_t, R.id.d0_i, R.id.d0_v), intArrayOf(R.id.d1_t, R.id.d1_i, R.id.d1_v), intArrayOf(R.id.d2_t, R.id.d2_i, R.id.d2_v), intArrayOf(R.id.d3_t, R.id.d3_i, R.id.d3_v))
    }

    fun two(id: Int, a: WidgetModel, b: WidgetModel) {
        v.setViewVisibility(R.id.message, View.GONE); v.setViewVisibility(R.id.content, View.VISIBLE)
        v.setInt(R.id.root, "setBackgroundResource", sceneBackground((a as? WidgetModel.Ready)?.f?.now?.let { Scene.of(it.sky, it.day) }))
        column(id, 0, a, R.id.c0, R.id.c0_city, R.id.c0_sky, R.id.c0_temp, R.id.c0_desc)
        column(id, 1, b, R.id.c1, R.id.c1_city, R.id.c1_sky, R.id.c1_temp, R.id.c1_desc)
    }

    private fun column(id: Int, slot: Int, m: WidgetModel, box: Int, city: Int, sky: Int, temp: Int, desc: Int) {
        fun here(on: Boolean) = v.setTextViewCompoundDrawablesRelative(city, if (on) R.drawable.ic_here_small else 0, 0, 0, 0)
        when (m) {
            WidgetModel.NoPlace -> {
                v.setTextViewText(city, ""); v.setTextViewText(temp, "+"); v.setImageViewResource(sky, R.drawable.ic_swap)
                v.setTextViewText(desc, c.getString(if (slot == 1) R.string.widget_add_second else R.string.widget_pick))
                here(false)
                v.setOnClickPendingIntent(box, if (slot == 1) Widgets.change(c, id) else Widgets.open(c, id, slot, null))
            }
            is WidgetModel.NoData -> {
                v.setTextViewText(city, m.city.name); v.setTextViewText(temp, "–"); v.setImageViewResource(sky, R.drawable.ic_sky_cloud)
                v.setTextViewText(desc, c.getString(R.string.widget_open, m.city.name)); here(m.city.id == City.HERE)
                v.setOnClickPendingIntent(box, Widgets.open(c, id, slot, m.city))
            }
            is WidgetModel.Ready -> {
                v.setTextViewText(city, m.city.name); v.setTextViewText(temp, deg(m.f.now.temp)); v.setImageViewResource(sky, skyDrawable(m.f.now.sky, m.f.now.day))
                v.setTextViewText(desc, listOfNotNull(c.getString(skyName(m.f.now.sky)), age(m)).joinToString(" · "))
                here(m.here)
                v.setOnClickPendingIntent(box, Widgets.open(c, id, slot, m.city))
            }
        }
    }
}
