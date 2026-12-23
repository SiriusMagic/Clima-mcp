package com.zirakusa.clima.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Fetch
import com.zirakusa.clima.data.Forecast
import com.zirakusa.clima.data.KeyValues
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.Removed
import com.zirakusa.clima.data.Schedule
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.TempUnit
import com.zirakusa.clima.data.WeatherService
import com.zirakusa.clima.data.WindUnit
import com.zirakusa.clima.ui.theme.Accent
import com.zirakusa.clima.ui.theme.ThemeMode
import java.io.IOException

/** What covers the weather: nothing, «Lugares», «Añadir lugar» or Ajustes. */
enum class Page { MAIN, PLACES, ADD, SETTINGS }

/**
 * The only owner of Clima's state: the places, the one shown, each forecast (saved ones at once, new ones when old),
 * what is loading or failed, the place search and the settings. [launch] runs the internet work (the activity's
 * scope; tests run it at once). [metered] says whether the phone is on mobile data now. Screens only paint and call.
 */
class ClimaState(private val kv: KeyValues, fetch: Fetch, private val launch: (suspend () -> Unit) -> Unit,
    val now: () -> Long = System::currentTimeMillis, private val language: String = "es", val country: String = "",
    private val metered: () -> Boolean = { false }) {
    private val settings = Settings(kv, country)
    private val places = Places(kv)
    private val service = WeatherService(places, fetch, now)

    /** What Arka asks and only the person does: take a place out. */
    val asks = AskDesk(kv, now) { com.zirakusa.clima.mcp.Proposals.still(it, kv) }
    fun answer(ask: com.zirakusa.clima.data.Ask, yes: Boolean) = asks.decide(ask, yes) {
        com.zirakusa.clima.mcp.Proposals.apply(it, kv).also { reload(); onChange() }
    }
    /** «Ajustes» opens on «Conexión IPC con Gateway Hub» (from its notification). */
    var openHub by mutableStateOf(false)

    var page by mutableStateOf(Page.MAIN)
    var shown by mutableStateOf(emptyList<City>()); private set
    var index by mutableIntStateOf(0); private set
    var forecasts by mutableStateOf(emptyMap<Long, Forecast>()); private set
    var loading by mutableStateOf(emptySet<Long>()); private set
    var failed by mutableStateOf(emptySet<Long>()); private set
    val current get() = shown.getOrNull(index)
    val forecast get() = current?.let { forecasts[it.id] }

    var query by mutableStateOf("")
    var results by mutableStateOf(emptyList<City>()); private set
    var searching by mutableStateOf(false); private set
    var searchFailed by mutableStateOf(false); private set

    /** The phone uses 24 h (the activity says). */
    var h24 by mutableStateOf(true)
    var temp by mutableStateOf(settings.temp); private set
    var wind by mutableStateOf(settings.wind); private set
    var hereOn by mutableStateOf(settings.here); private set
    var themeMode by mutableStateOf(settings.theme?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.BLACK); private set
    var accent by mutableStateOf(settings.accent?.let { runCatching { Accent.valueOf(it) }.getOrNull() } ?: Accent.NARANJA); private set
    var cellular by mutableStateOf(settings.cellular); private set
    var sound by mutableStateOf(settings.sound); private set
    var morning by mutableStateOf(settings.morning); private set
    var evening by mutableStateOf(settings.evening); private set
    var rainAlert by mutableStateOf(settings.rainAlert); private set
    /** The places just taken out, for «Deshacer» (empty when there is nothing to undo). */
    var undo by mutableStateOf(emptyList<Removed>()); private set
    /** Called after places, alerts or «datos móviles» change: the activity updates the widgets and the background jobs. */
    var onChange: () -> Unit = {}

    init { reload() }

    /** Reads places and saved forecasts again (after MCP changed them), keeping the place shown. */
    fun reload() {
        reloadSettings()
        val keep = current?.id ?: places.selected
        shown = Places.shown(places.list(), places.here.takeIf { hereOn })
        index = shown.indexOfFirst { it.id == keep }.coerceAtLeast(0)
        forecasts = shown.mapNotNull { c -> places.cached(c.id)?.let { c.id to it } }.toMap()
    }

    fun select(i: Int) {
        if (i !in shown.indices) return
        index = i; places.selected = shown[i].id
        refresh()
    }

    /** Shows the place with [id] (a notification or a widget was tapped); unknown ids are ignored. */
    fun show(id: Long) { shown.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { page = Page.MAIN; select(it) } }

    /** A new forecast for the place shown when its saved one is old (or always with [force]). */
    fun refresh(force: Boolean = false) {
        val city = current ?: return
        val saved = forecasts[city.id]
        if (city.id in loading || (!force && saved?.fresh(now()) == true)) return
        // «Actualizar con datos móviles» off: on mobile data only a tap (or a place with nothing saved) asks.
        if (!force && saved != null && !Schedule.mayUpdate(manual = false, metered = metered(), cellular = cellular)) return
        loading = loading + city.id
        launch {
            val out = service.forecast(city, force)
            out.forecast?.let { forecasts = forecasts + (city.id to it) }
            failed = if (out.failed) failed + city.id else failed - city.id
            loading = loading - city.id
            if (!out.failed) onChange()
        }
    }

    /** Looks for places named like [query] (the screen waits a moment after typing). */
    fun search() {
        val q = query.trim()
        if (q.length < 2) { results = emptyList(); searchFailed = false; return }
        searching = true
        launch {
            try { results = service.search(q, language).filter { r -> shown.none { it.id == r.id } }; searchFailed = false }
            catch (_: IOException) { results = emptyList(); searchFailed = true }
            catch (_: IllegalArgumentException) { results = emptyList() }
            searching = false
        }
    }

    /** Saves a place from the search and shows it; false when full. */
    fun add(city: City): Boolean {
        if (!places.add(city)) return false
        query = ""; results = emptyList()
        reload(); select(shown.indexOfFirst { it.id == city.id }); page = Page.MAIN; onChange()
        return true
    }

    /** No room for one more saved place. */
    val full get() = Places.full(shown.count { it.id != City.HERE })

    fun remove(city: City) = removeAll(listOf(city))

    /** Takes places out (a swipe or the selection); «Deshacer» puts them back. «Mi ubicación» is turned off instead. */
    fun removeAll(cities: List<City>) {
        if (cities.any { it.id == City.HERE }) changeHere(false)
        val gone = places.take(cities.map { it.id }.filter { it != City.HERE })
        if (gone.isNotEmpty()) undo = gone
        reload(); onChange()
    }

    fun undoRemove() { places.restore(undo); undo = emptyList(); reload(); onChange() }
    fun forgetUndo() { undo = emptyList() }

    /** The saved places in a new order (dragged in «Lugares»). */
    fun reorder(ids: List<Long>) { places.order(ids.filter { it != City.HERE }); reload(); onChange() }

    fun move(city: City, by: Int) {
        val saved = places.list()
        val i = saved.indexOfFirst { it.id == city.id }.takeIf { it >= 0 } ?: return
        places.move(city.id, i + by); reload()
    }

    /** The phone said where it is: «Mi ubicación» gets those coordinates. */
    fun located(lat: Double, lon: Double, name: String) {
        if (!City.valid(lat, lon)) return
        val before = places.here
        places.here = City(City.HERE, name, lat, lon)
        val moved = before == null || kotlin.math.abs(before.lat - lat) + kotlin.math.abs(before.lon - lon) > 0.05
        reload()
        if (moved && hereOn) { index = 0; refresh(force = true) }
    }

    fun changeHere(on: Boolean) { hereOn = on; settings.here = on; reload(); if (on) index = 0; onChange() }
    fun changeCellular(on: Boolean) { cellular = on; settings.cellular = on; onChange() }
    fun changeSound(on: Boolean) { sound = on; settings.sound = on }
    fun changeMorning(on: Boolean) { morning = on; settings.morning = on; onChange() }
    fun changeEvening(on: Boolean) { evening = on; settings.evening = on; onChange() }
    fun changeRainAlert(on: Boolean) { rainAlert = on; settings.rainAlert = on; onChange() }

    /** Settings changed outside the screen (by an MCP tool): read them again. */
    fun reloadSettings() {
        morning = settings.morning; evening = settings.evening; rainAlert = settings.rainAlert; cellular = settings.cellular
        sound = settings.sound; temp = settings.temp; wind = settings.wind
    }
    fun changeTemp(u: TempUnit) { temp = u; settings.temp = u }
    fun changeWind(u: WindUnit) { wind = u; settings.wind = u }
    fun changeTheme(mode: ThemeMode) { themeMode = mode; settings.theme = mode.name }
    fun changeAccent(next: Accent) { accent = next; settings.accent = next.name }
}
