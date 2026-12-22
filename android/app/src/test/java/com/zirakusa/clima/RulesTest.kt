package com.zirakusa.clima

import com.zirakusa.clima.data.Brief
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Curve
import com.zirakusa.clima.data.Forecast
import com.zirakusa.clima.data.Highlight
import com.zirakusa.clima.data.Levels
import com.zirakusa.clima.data.LifeIndex
import com.zirakusa.clima.data.MapValues
import com.zirakusa.clima.data.Noise
import com.zirakusa.clima.data.Notice
import com.zirakusa.clima.data.Outlook
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.Popular
import com.zirakusa.clima.data.RainSoon
import com.zirakusa.clima.data.Scene
import com.zirakusa.clima.data.Schedule
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.Sky
import com.zirakusa.clima.data.Slot
import com.zirakusa.clima.data.Sound
import com.zirakusa.clima.data.SunArc
import com.zirakusa.clima.data.TempUnit
import com.zirakusa.clima.data.Timeline
import com.zirakusa.clima.data.Updater
import com.zirakusa.clima.data.WidgetModel
import com.zirakusa.clima.data.Api
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** The 1.0 rules (all in data/, from saved answers): 16 days, phrases, sun, hourly line, scenes, sound, alerts, places, widgets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RulesTest {
    private val f = Forecast.parse(Fixtures.forecast16, 1_000)
    private val quito = City(3652462, "Quito", -0.2299, -78.5249, "Pichincha", "Ecuador")

    @Test fun sixteenDaysWithRainAmounts() {
        assertEquals(16, f.days.size); assertEquals(384, f.hours.size)
        assertEquals(3.4, f.today!!.mm, 0.0); assertEquals(41.0, f.days[2].windMax, 0.0)
        assertEquals(LocalDate.of(2026, 11, 22), f.tomorrow!!.date)
        assertEquals(0.8, f.hours.first { it.time == LocalDateTime.of(2026, 11, 21, 14, 0) }.mm, 0.0)
        assertEquals(24, f.hoursOf(LocalDate.of(2026, 11, 22)).size)
        // A forecast saved by 0.6 (7 days, no amounts) still reads, with zeros.
        val old = Forecast.parse(Fixtures.forecast, 0)
        assertEquals(7, old.days.size); assertEquals(0.0, old.today!!.mm, 0.0); assertEquals(0, old.hours.first().humidity)
        val url = Api.forecast(-0.2299, -78.5249)
        assertTrue(url.contains("forecast_days=16")); assertTrue(url.contains("precipitation_sum")); assertTrue(url.startsWith(Api.FORECAST))
    }

    @Test fun phrasesByBand() {
        assertEquals(listOf(0, 1, 2, 3, 5, 8, 12), listOf(0.5, 3.0, 8.0, 15.0, 35.0, 70.0, 130.0).map(Levels::force))
        assertEquals(listOf(0, 1, 2, 3, 4), listOf(0.5, 8.0, 25.0, 55.0, 80.0).map(Levels::wind))
        assertEquals(listOf(0, 1, 2, 3), listOf(3.0, 6.0, 8.0, 11.0).map(Levels::uv))
        assertEquals(listOf(0, 1, 2, 3), listOf(25 to 20.0, 50 to 20.0, 80 to 15.0, 80 to 28.0).map { Levels.humidity(it.first, it.second) })
        assertEquals(listOf(0, 1, 2, 3, 4), listOf(0.0 to 5, 0.0 to 40, 1.0 to 60, 5.0 to 80, 15.0 to 90).map { Levels.rain(it.first, it.second) })
    }

    @Test fun outlookAndHighlight() {
        assertEquals(Outlook(Outlook.Kind.RAIN_STARTS, LocalDateTime.of(2026, 11, 21, 14, 0)), Outlook.of(f))
        val raining = f.copy(now = f.now.copy(sky = Sky.RAIN))
        assertEquals(Outlook.Kind.RAIN_STOPS, Outlook.of(raining).kind)
        val dry = f.copy(hours = f.hours.map { it.copy(sky = Sky.CLEAR, rain = 0, mm = 0.0) })
        assertEquals(Outlook(Outlook.Kind.DRY), Outlook.of(dry))
        val storm = f.copy(hours = f.hours.map { if (it.time.hour == 12) it.copy(sky = Sky.STORM) else it })
        assertEquals(Outlook.Kind.STORM, Outlook.of(storm).kind)
        assertNull(Highlight.of(f.copy(days = f.days.map { it.copy(rain = 10, uv = 5.0, mm = 0.0, windMax = 10.0) })))
        assertEquals(Highlight.Kind.HEAVY_RAIN, Highlight.of(f.copy(days = f.days.map { it.copy(mm = 12.0) }))!!.kind)
        assertEquals(Highlight.Kind.EXTREME_UV, Highlight.of(f.copy(days = f.days.map { it.copy(uv = 11.5) }))!!.kind)
    }

    @Test fun sunArcAndTheHourlyLine() {
        val arc = SunArc.of(f)!!
        assertTrue(arc.day); assertEquals((9 * 60 - 6 * 60 - 2) / 732f, arc.progress, 0.001f); assertEquals(732, arc.daylightMinutes)
        val night = SunArc.of(f.copy(now = f.now.copy(time = LocalDateTime.of(2026, 11, 21, 21, 0))))!!
        assertFalse(night.day); assertEquals(LocalDateTime.of(2026, 11, 22, 6, 2), night.rise)
        val early = SunArc.of(f.copy(now = f.now.copy(time = LocalDateTime.of(2026, 11, 21, 4, 0))))!!
        assertFalse(early.day); assertEquals(0f, early.progress)
        val line = Timeline.of(f)
        val first = line.first() as Slot.At
        assertTrue(first.now); assertEquals(14.2, first.temp, 0.0)                      // «Ahora» from the weather now
        assertEquals(24, line.count { it is Slot.At })
        assertEquals(listOf(false, true), line.filterIsInstance<Slot.Sun>().map { it.rise }) // sunset 18:14, sunrise 06:02
        assertTrue((line.first { it is Slot.At && it.newDay } as Slot.At).time.hour == 0)
        assertEquals(line.map { it.time }.sorted(), line.map { it.time })
        assertEquals(listOf(0f, 0.5f, 1f), Curve.heights(listOf(10.0, 15.0, 20.0)))
        assertEquals(listOf(0.5f, 0.5f), Curve.heights(listOf(3.0, 3.0)))
    }

    @Test fun scenesAndSound() {
        assertEquals(Scene.CLEAR_NIGHT, Scene.of(Sky.CLEAR, false)); assertEquals(Scene.FEW_CLOUDS, Scene.of(Sky.PARTLY_CLOUDY, false))
        assertEquals(Scene.STORM, Scene.of(Sky.STORM, true)); assertEquals(Scene.LIGHT_RAIN, Scene.of(Sky.DRIZZLE, true))
        assertEquals(Sound.NONE, Scene.SNOW.sound); assertEquals(Sound.HEAVY_RAIN, Scene.RAIN.sound)
        val a = ShortArray(22_050); val b = ShortArray(22_050)
        Noise(1).fill(a, Sound.HEAVY_RAIN); Noise(1).fill(b, Sound.HEAVY_RAIN)
        assertTrue(a.contentEquals(b))                                                      // same seed, same sound
        val light = ShortArray(22_050).also { Noise(2).fill(it, Sound.LIGHT_RAIN) }
        assertTrue(Noise.rms(a) > Noise.rms(light)); assertTrue(Noise.rms(a) in 0.01..0.5)
        assertEquals(0.0, Noise.rms(ShortArray(100).also { Noise().fill(it, Sound.NONE) }), 0.0)
        val storm = ShortArray(44_100).also { Noise(3).fill(it, Sound.STORM) }
        assertTrue(storm.all { it in Short.MIN_VALUE..Short.MAX_VALUE } && Noise.rms(storm) > 0)
    }

    @Test fun briefsAndRainAlerts() {
        val m = Brief.of(f, evening = false)!!
        assertEquals(LocalDate.of(2026, 11, 21), m.date); assertEquals(Brief.Advice.UMBRELLA, m.advice); assertEquals(18.0, m.windKmh, 0.0)
        assertEquals("2026-11-21-m", m.key)
        val e = Brief.of(f, evening = true)!!
        assertTrue(e.tomorrow); assertEquals(Sky.RAIN, e.sky); assertTrue(e.humidity in 70..80)
        assertNull(RainSoon.of(f))                                                         // dry until 14:00
        val at13 = f.copy(now = f.now.copy(time = LocalDateTime.of(2026, 11, 21, 13, 0)))
        val soon = RainSoon.of(at13)!!
        assertEquals(LocalDateTime.of(2026, 11, 21, 14, 0), soon.at); assertEquals(70, soon.chance); assertFalse(soon.storm)
        assertNull(RainSoon.toAnnounce(at13, on = false, last = null))
        assertNull(RainSoon.toAnnounce(at13, on = true, last = soon.key))                 // said once
        assertNull(RainSoon.of(at13.copy(now = at13.now.copy(sky = Sky.RAIN))))           // already raining
    }

    @Test fun scheduleAndDataPolicy() {
        val zone = ZoneId.of("America/Guayaquil")
        val at7 = LocalDateTime.of(2026, 11, 21, 7, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(LocalDateTime.of(2026, 11, 21, 8, 0).atZone(zone).toInstant().toEpochMilli(), Schedule.next(at7, 8, zone))
        val at9 = LocalDateTime.of(2026, 11, 21, 9, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(LocalDateTime.of(2026, 11, 22, 8, 0).atZone(zone).toInstant().toEpochMilli(), Schedule.next(at9, 8, zone))
        assertTrue(Schedule.mayUpdate(manual = true, metered = true, cellular = false))
        assertFalse(Schedule.mayUpdate(manual = false, metered = true, cellular = false))
        assertTrue(Schedule.mayUpdate(manual = false, metered = false, cellular = false))
        val s = Settings(MapValues())
        assertFalse(Schedule.needsRefresh(0, s)); assertTrue(Schedule.needsRefresh(1, s)); s.rainAlert = true; assertTrue(Schedule.needsRefresh(0, s))
        assertEquals(TempUnit.F, Settings(MapValues(), "US").temp); assertEquals(TempUnit.C, Settings(MapValues(), "EC").temp)
        assertEquals(TempUnit.F, TempUnit.defaultFor("pr"))
        assertFalse(s.morning || s.evening || s.sound); assertTrue(s.cellular)             // alerts and sound off by default
    }

    /** Every background job and the network it waits for: none without a widget, alert or summary; Wi‑Fi only with «datos móviles» off. */
    @Test fun backgroundJobsFollowTheSettings() {
        val s = Settings(MapValues())
        assertFalse(Schedule.plan(0, s).background)                                         // nothing on: no background internet
        assertEquals(Schedule.Plan(true, false, false, Schedule.Network.ANY), Schedule.plan(2, s))
        s.morning = true
        assertEquals(Schedule.Plan(false, true, false, Schedule.Network.ANY), Schedule.plan(0, s))  // a summary alone is background use
        assertTrue(Schedule.plan(0, s).background)
        s.cellular = false; s.evening = true; s.rainAlert = true
        assertEquals(Schedule.Plan(true, true, true, Schedule.Network.UNMETERED), Schedule.plan(0, s))
        assertFalse(Schedule.mayFetchInBackground(metered = true, settings = s))           // a summary run late on mobile data: saved forecast
        assertTrue(Schedule.mayFetchInBackground(metered = false, settings = s))
        s.cellular = true
        assertTrue(Schedule.mayFetchInBackground(metered = true, settings = s))
        assertEquals(Schedule.Network.ANY, Schedule.plan(0, s).network)
    }

    @Test fun indicesAndPopular() {
        val all = LifeIndex.all(f)
        assertEquals(9, all.size); assertEquals(3, all[LifeIndex.SUN]); assertEquals(2, all[LifeIndex.CLOTHES]); assertEquals(3, all[LifeIndex.CAR_WASH])
        val hot = f.copy(now = f.now.copy(temp = 28.0, feels = 36.0, humidity = 80))
        assertEquals(3, LifeIndex.level(LifeIndex.SPORT, hot)); assertEquals(3, LifeIndex.level(LifeIndex.MOSQUITOES, hot)); assertEquals(0, LifeIndex.level(LifeIndex.CLOTHES, hot))
        assertTrue("Quito" in Popular.forCountry("ec")); assertTrue(Popular.forCountry("ZZ").isNotEmpty())
    }

    @Test fun placesUpToTenUndoAndOrder() {
        val kv = MapValues()
        val places = Places(kv)
        assertEquals(10, Places.MAX)
        repeat(10) { places.add(City(100L + it, "C$it", 0.0, 0.0)) }
        assertFalse(places.add(quito))
        places.store(103, Fixtures.forecast16, 5)
        val gone = places.take(listOf(101L, 103L, 999L))
        assertEquals(listOf(1, 3), gone.map { it.index }); assertEquals(8, places.list().size); assertNull(places.cached(103))
        places.restore(gone)
        assertEquals((100L..109L).toList(), places.list().map { it.id }); assertNotNull(places.cached(103))
        places.order(listOf(109L, 100L))
        assertEquals(listOf(109L, 100L, 101L), places.list().take(3).map { it.id }); assertEquals(10, places.list().size)
        assertTrue(places.take(emptyList()).isEmpty())
    }

    @Test fun widgetModels() {
        val here = City(City.HERE, "Mi ubicación", 1.0, 2.0)
        assertEquals(quito, WidgetModel.place(quito.id, listOf(here, quito), null))
        assertEquals(here, WidgetModel.place(999, listOf(here, quito), null))          // a removed place: the first one
        assertEquals(quito, WidgetModel.place(null, listOf(here, quito), quito.id))
        assertEquals(WidgetModel.NoPlace, WidgetModel.of(null, null, 0))
        assertEquals(WidgetModel.NoData(quito), WidgetModel.of(quito, null, 0))
        val ready = WidgetModel.of(quito, f, 1_000 + WidgetModel.STALE_MS + 60_000) as WidgetModel.Ready
        assertTrue(ready.stale); assertEquals(6, ready.hours().size); assertEquals(LocalDateTime.of(2026, 11, 21, 10, 0), ready.hours().first().time)
        assertEquals(LocalDate.of(2026, 11, 22), ready.days().first().date); assertFalse((WidgetModel.of(quito, f, 2_000) as WidgetModel.Ready).stale)
    }

    /** The background update: only Open‑Meteo, only when old, each notice once, and from the saved forecast offline. */
    @Test fun backgroundUpdate() = runBlocking {
        val kv = MapValues()
        val places = Places(kv)
        val net = Fixtures.Internet()
        var t = 1_000L
        val updater = Updater(kv, net, { t })
        assertTrue(updater.run(Updater.Kind.MORNING, emptyList()).isEmpty())             // no places
        places.add(quito)
        assertTrue(updater.run(Updater.Kind.REFRESH, emptyList()).isEmpty()); assertTrue(net.asked.isEmpty()) // no widget, no alert: nothing asked
        val s = Settings(kv); s.morning = true; s.rainAlert = true
        val first = updater.run(Updater.Kind.MORNING, listOf(null))
        assertEquals(1, net.asked.size); assertTrue(net.asked.all { u -> Api.hosts.any { u.startsWith("https://$it/") } })
        assertEquals(listOf("Quito"), first.map { it.city.name }); assertTrue(first.single() is Notice.Daily)
        assertTrue(updater.run(Updater.Kind.MORNING, listOf(null)).isEmpty())             // the same summary is not said twice
        assertEquals(1, net.asked.size)                                                     // still fresh: not asked again
        assertTrue(updater.run(Updater.Kind.EVENING, emptyList()).isEmpty())               // evening summary is off
        t += Forecast.FRESH_MS; net.online = false
        s.evening = true
        val offline = updater.run(Updater.Kind.EVENING, emptyList())
        assertEquals(LocalDate.of(2026, 11, 22), (offline.single() as Notice.Daily).brief.date) // from the saved forecast
    }
}
