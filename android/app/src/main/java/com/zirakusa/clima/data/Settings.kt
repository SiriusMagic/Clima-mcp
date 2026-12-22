package com.zirakusa.clima.data

import androidx.core.content.edit
import org.json.JSONArray
import java.text.Normalizer

/** Where the settings live: the phone's preferences in the app, a map in the tests. */
interface KeyValues {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

class MapValues(private val map: MutableMap<String, String> = mutableMapOf()) : KeyValues {
    override fun get(key: String) = map[key]
    override fun put(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
}

/**
 * Every setting of Clima, typed. Unknown or broken values fall back to the defaults. [country] (the phone's region)
 * picks the first temperature unit: °F in the United States and nearby territories, °C elsewhere.
 */
class Settings(private val kv: KeyValues, private val country: String = "") {
    private fun flag(key: String, default: Boolean) = kv.get(key)?.let { it == "1" } ?: default
    private fun setFlag(key: String, on: Boolean) = kv.put(key, if (on) "1" else "0")

    var temp: TempUnit get() = kv.get("temp")?.let { runCatching { TempUnit.valueOf(it) }.getOrNull() } ?: TempUnit.defaultFor(country); set(v) = kv.put("temp", v.name)
    var wind: WindUnit get() = kv.get("wind")?.let { runCatching { WindUnit.valueOf(it) }.getOrNull() } ?: WindUnit.KMH; set(v) = kv.put("wind", v.name)
    /** «Mi ubicación» as the first place (needs the approximate location permission). */
    var here: Boolean get() = flag("here", false); set(v) = setFlag("here", v)
    var theme: String? get() = kv.get("theme"); set(v) = kv.put("theme", v)
    /** «Actualizar con datos móviles»: off, the automatic updates (widgets, notifications) wait for Wi‑Fi. */
    var cellular: Boolean get() = flag("cellular", true); set(v) = setFlag("cellular", v)
    /** «Sonido de fondo»: a soft sound made by the phone for rain and storms, only while Clima is open. Off by default. */
    var sound: Boolean get() = flag("sound", false); set(v) = setFlag("sound", v)
    /** «Resumen de la mañana» (today, about 8:00) and «Resumen de la noche» (tomorrow, about 20:00). Off by default. */
    var morning: Boolean get() = flag("morning", false); set(v) = setFlag("morning", v)
    var evening: Boolean get() = flag("evening", false); set(v) = setFlag("evening", v)
    /** «Aviso de lluvia»: a notification when rain is likely within the next two hours. Off by default. */
    var rainAlert: Boolean get() = flag("rain_alert", false); set(v) = setFlag("rain_alert", v)
    /** What was last notified (so the same rain or the same summary is not said twice). */
    var lastRain: String? get() = kv.get("last_rain"); set(v) = kv.put("last_rain", v)
    var lastBrief: String? get() = kv.get("last_brief"); set(v) = kv.put("last_brief", v)
    val anyAlert get() = morning || evening || rainAlert

    /** The place a home-screen widget shows ([slot] 1 is the second column of «Dos lugares»); null: the place shown in Clima. */
    fun widgetPlace(widget: Int, slot: Int = 0): Long? = kv.get("w_${widget}_$slot")?.toLongOrNull()
    fun setWidgetPlace(widget: Int, place: Long?, slot: Int = 0) = kv.put("w_${widget}_$slot", place?.toString())
    fun forgetWidget(widget: Int) { setWidgetPlace(widget, null, 0); setWidgetPlace(widget, null, 1) }
    var accent: String? get() = kv.get("accent"); set(v) = kv.put("accent", v)
}

/**
 * The saved places, the one shown, and each place's last forecast (Open‑Meteo's own text and when it came), so
 * Clima opens at once and works offline. At most [MAX] places.
 */
class Places(private val kv: KeyValues) {
    fun list(): List<City> = runCatching {
        val a = JSONArray(kv.get(KEY) ?: "[]")
        (0 until a.length()).map { City.from(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    /** Adds a place (or keeps the one already there); false when full. */
    fun add(city: City): Boolean {
        val items = list()
        if (items.any { it.id == city.id }) return true
        if (full(items.size)) return false
        save(items + city); return true
    }

    fun remove(id: Long): Boolean {
        val items = list()
        if (items.none { it.id == id }) return false
        save(items.filterNot { it.id == id }); kv.put("fc_$id", null); kv.put("fa_$id", null)
        return true
    }

    /** Takes several places out at once (selection or a swipe), keeping what [restore] needs to undo it. */
    fun take(ids: Collection<Long>): List<Removed> {
        val items = list()
        val gone = items.withIndex().filter { it.value.id in ids }.map { (i, c) -> Removed(c, i, kv.get("fc_${c.id}"), kv.get("fa_${c.id}")) }
        if (gone.isEmpty()) return gone
        save(items.filterNot { it.id in ids }); gone.forEach { kv.put("fc_${it.city.id}", null); kv.put("fa_${it.city.id}", null) }
        return gone
    }

    /** «Deshacer»: puts taken places back where they were, with their saved forecast (as long as there is room). */
    fun restore(gone: List<Removed>) {
        val items = list().toMutableList()
        gone.sortedBy { it.index }.forEach { r ->
            if (items.any { it.id == r.city.id } || full(items.size)) return@forEach
            items.add(r.index.coerceIn(0, items.size), r.city)
            if (r.text != null && r.at != null) { kv.put("fc_${r.city.id}", r.text); kv.put("fa_${r.city.id}", r.at) }
        }
        save(items)
    }

    /** Puts the saved places in the order of [ids] (dragged in «Lugares»); places not named keep their turn at the end. */
    fun order(ids: List<Long>) {
        val items = list()
        save(ids.mapNotNull { id -> items.firstOrNull { it.id == id } } + items.filter { it.id !in ids })
    }

    fun move(id: Long, to: Int) {
        val items = list().toMutableList()
        val i = items.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        val c = items.removeAt(i); items.add(to.coerceIn(0, items.size), c); save(items)
    }

    var selected: Long? get() = kv.get("selected")?.toLongOrNull(); set(v) = kv.put("selected", v?.toString())

    /** «Mi ubicación»: the last coordinates the phone gave. */
    var here: City? get() = kv.get("here_city")?.let { runCatching { City.from(org.json.JSONObject(it)) }.getOrNull() }
        set(v) = kv.put("here_city", v?.json()?.toString())

    fun cached(id: Long): Forecast? {
        val text = kv.get("fc_$id") ?: return null
        val at = kv.get("fa_$id")?.toLongOrNull() ?: return null
        return runCatching { Forecast.parse(text, at) }.getOrNull()
    }

    fun store(id: Long, text: String, at: Long) { kv.put("fc_$id", text); kv.put("fa_$id", at.toString()) }

    private fun save(items: List<City>) = kv.put(KEY, JSONArray(items.map { it.json() }).toString())

    companion object {
        /** Up to 10 places, «Mi ubicación» apart (lists saved before 1.0 with more keep them, but take no new one). */
        const val MAX = 10
        private const val KEY = "cities"

        /** No room for one more: [saved] places already («Límite de lugares» under the search box). */
        fun full(saved: Int) = saved >= MAX

        /** The places in the order shown: «Mi ubicación» first (when on and known), then the saved ones. */
        fun shown(saved: List<City>, here: City?) = listOfNotNull(here) + saved.filterNot { it.id == City.HERE }

        /** A saved place by its id or its name (accents and case ignored). */
        fun find(cities: List<City>, what: String): City? {
            what.trim().toLongOrNull()?.let { id -> cities.firstOrNull { it.id == id }?.let { return it } }
            val q = plain(what)
            return cities.firstOrNull { plain(it.name) == q } ?: cities.firstOrNull { plain(it.name).startsWith(q) }
        }

        fun plain(s: String) = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    }
}

/** A place taken out, with its turn and saved forecast, for «Deshacer». */
data class Removed(val city: City, val index: Int, val text: String?, val at: String?)

/** The phone's preferences file «clima» (kept out of backups). The MCP tools and the family summary read the same. */
class SharedValues(context: android.content.Context) : KeyValues {
    private val prefs = context.applicationContext.getSharedPreferences("clima", android.content.Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, value: String?) {
        prefs.edit(commit = true) { if (value == null) remove(key) else putString(key, value) }
    }
}
