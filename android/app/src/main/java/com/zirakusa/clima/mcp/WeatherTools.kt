package com.zirakusa.clima.mcp

import com.zirakusa.clima.data.Ask
import com.zirakusa.clima.data.Asked
import com.zirakusa.clima.data.Advice
import com.zirakusa.clima.data.Api
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Forecast
import com.zirakusa.clima.data.Highlight
import com.zirakusa.clima.data.Levels
import com.zirakusa.clima.data.LifeIndex
import com.zirakusa.clima.data.Outcome
import com.zirakusa.clima.data.Outlook
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.RainSoon
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SunArc
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import kotlin.math.roundToInt

/** What the tools read and change; the app gives the real places and Open‑Meteo, tests a fake. */
interface WeatherData {
    /** The places in the order shown («Mi ubicación» first when it is on). */
    fun places(): List<City>
    fun selected(): City?
    suspend fun forecast(city: City): Outcome
    suspend fun search(words: String): List<City>
    /** false when the list is full. */
    fun add(city: City): Boolean
    /** Leaves [ask] waiting for the person, who answers inside Clima: a tool never removes. */
    fun ask(ask: Ask): Asked
    /** Puts a saved place at [to] (0 = first saved place); false when there is no such place. */
    fun move(id: Long, to: Int): Boolean
    /** Clima's settings (units, «datos móviles», sound, notifications). */
    fun settings(): Settings
    /** Whether Android lets Clima post notifications now. */
    fun notificationsAllowed(): Boolean
    /** After a setting changed: the screen and the background jobs follow. */
    fun settingsChanged() {}
}

/** An expected failure the AI can read (structuredContent.error.code), never a crash. */
class ToolFailure(val code: String, message: String) : Exception(message)

/**
 * Clima's MCP tools: the weather now, the forecast (16 days), the rain coming, the sun, the everyday advice and the
 * settings of a saved place, the saved places and a place search; with a read-and-write token also add, remove and
 * order places and turn the notifications on or off. The AI only gives words or coordinates: Clima itself asks
 * Open‑Meteo, at its two fixed addresses.
 */
object WeatherTools {
    class Tool(val name: String, val description: String, val write: Boolean, val schema: JSONObject)

    private fun schema(required: List<String>, vararg props: Pair<String, JSONObject>) = JSONObject()
        .put("type", "object").put("properties", JSONObject().apply { props.forEach { (k, v) -> put(k, v) } })
        .put("required", JSONArray(required)).put("additionalProperties", false)
    private fun prop(type: String, description: String) = JSONObject().put("type", type).put("description", description)
    private val place = "place" to prop("string", "A saved place: its id or name (default: the one shown in Clima).")

    val tools = listOf(
        Tool("weather_places", "The places saved in Clima, in order, and which one is shown. «Mi ubicación» comes without coordinates.", false, schema(emptyList())),
        Tool("weather_now", "The weather now at a saved place: temperature, feels like, sky, humidity, wind, UV, today's max/min, " +
            "rain chance and tips (umbrella, sunscreen…). Metric units.", false, schema(emptyList(), place)),
        Tool("weather_forecast", "The forecast of a saved place: by day (up to ${Api.DAYS}: today and 15 more) and by hour (up to 48), with rain " +
            "chance and amount (mm). Metric units, local time of the place.", false,
            schema(emptyList(), place, "days" to prop("integer", "1–${Api.DAYS}, default 7."), "hours" to prop("integer", "0–48, default 12."))),
        Tool("weather_search", "Looks for places by name (Open‑Meteo), to add one with weather_place_add.", false,
            schema(listOf("query"), "query" to prop("string", "2–${Api.SEARCH_MAX} characters, e.g. «Cuenca»."))),
        Tool("weather_place_add", "Saves a place in Clima (from weather_search).", true,
            schema(listOf("id", "name", "latitude", "longitude"), "id" to prop("integer", "From weather_search."),
                "name" to prop("string", "Up to 80 characters."), "latitude" to prop("number", "-90–90."), "longitude" to prop("number", "-180–180."),
                "admin" to prop("string", "Region."), "country" to prop("string", "Country."))),
        Tool("weather_place_remove", "Asks the person to remove a saved place. Nothing is removed (needs_confirmation) until they read it and confirm it inside Clima.", true, schema(listOf("id"), "id" to prop("integer", "From weather_places."))),
        Tool("weather_place_move", "Changes the order of the saved places: puts one at a position (0 = first saved place; «Mi ubicación» always stays on top).", true,
            schema(listOf("id", "position"), "id" to prop("integer", "From weather_places."), "position" to prop("integer", "0 or more."))),
        Tool("weather_rain_next", "Whether rain is coming at a saved place: rain likely within the next 2 hours (time, chance, mm) and what the next 24 hours bring.", false,
            schema(emptyList(), place)),
        Tool("weather_sun", "Sunrise, sunset, hours of daylight and how far along the sun is today at a saved place (local time).", false, schema(emptyList(), place)),
        Tool("weather_indices", "Everyday advice for today at a saved place, from Clima's own simple rules: sun protection, comfort, sport, clothes, " +
            "cold risk, travel, driving, car wash and mosquitoes, each level 0–3 (0 good or low risk, 3 bad or high risk; clothes 0 light … 3 warm coat).", false,
            schema(emptyList(), place)),
        Tool("weather_settings", "Clima's settings: units, updates on mobile data, ambient sound and the notifications (morning and evening summaries, rain alert).", false,
            schema(emptyList())),
        Tool("weather_alert_set", "Turns Clima's notifications on or off: the morning summary (today, about 8:00), the evening summary (tomorrow, about 20:00) " +
            "and the rain alert (rain likely within 2 hours). Android's notification permission is granted in Clima itself.", true,
            schema(emptyList(), "morning" to prop("boolean", "Morning summary."), "evening" to prop("boolean", "Evening summary."), "rain" to prop("boolean", "Rain alert."))),
    )

    fun available(access: Access) = tools.filter { !it.write || access == Access.WRITE }

    suspend fun call(name: String, args: JSONObject, access: Access, data: WeatherData): JSONObject {
        val tool = tools.firstOrNull { it.name == name } ?: throw ToolFailure("UNKNOWN_TOOL", "No tool named $name.")
        if (tool.write && access != Access.WRITE) throw ToolFailure("READ_ONLY", "This token can only read. Ask for a read-and-write token.")
        val known = tool.schema.getJSONObject("properties").keys().asSequence().toSet()
        args.keys().forEach { if (it !in known) throw ToolFailure("BAD_ARGUMENT", "Unknown argument «$it».") }
        return when (name) {
            "weather_places" -> JSONObject().put("selected", data.selected()?.id ?: JSONObject.NULL)
                .put("places", JSONArray(data.places().map { place(it) }))
            "weather_now" -> pick(args, data).let { c -> now(c, get(c, data)) }
            "weather_forecast" -> forecast(args, data)
            "weather_search" -> search(args, data)
            "weather_place_add" -> add(args, data)
            "weather_place_remove" -> long(args, "id").let { id ->
                if (id == City.HERE) throw ToolFailure("BAD_ARGUMENT", "«Mi ubicación» is turned off in Clima › Ajustes, not removed.")
                val city = data.places().firstOrNull { it.id == id } ?: throw ToolFailure("NOT_FOUND", "No saved place with id $id.")
                when (data.ask(Proposals.remove(city))) {
                    Asked.WAITING -> JSONObject().put("needs_confirmation", true).put("done", false).put("place", place(city))
                        .put("message", "Nothing was removed. The person has to confirm it inside Clima.")
                    Asked.TOO_MANY -> throw ToolFailure("TOO_MANY", "Too many requests: the person has to answer the ones waiting in Clima first.")
                    Asked.SILENT -> throw ToolFailure("NOTIFICATIONS_OFF", "Clima's notifications are off, so it can't ask the person. Nothing was removed.")
                }
            }
            "weather_place_move" -> move(args, data)
            "weather_rain_next" -> pick(args, data).let { c -> rainNext(c, get(c, data)) }
            "weather_sun" -> pick(args, data).let { c -> sun(c, get(c, data)) }
            "weather_indices" -> pick(args, data).let { c -> get(c, data).let { f ->
                JSONObject().put("place", place(c)).put("indices", JSONArray(LifeIndex.all(f).map { (i, l) -> JSONObject().put("key", i.key).put("level", l) }))
            } }
            "weather_settings" -> settings(data)
            "weather_alert_set" -> alertSet(args, data)
            else -> throw ToolFailure("UNKNOWN_TOOL", "No tool named $name.")
        }
    }

    /** A saved city has public coordinates; where the phone is («Mi ubicación») does not leave: the weather there is enough. */
    private fun place(c: City) = JSONObject().put("id", c.id).put("name", c.name).put("region", c.region)
        .put("latitude", if (c.id == City.HERE) JSONObject.NULL else c.lat).put("longitude", if (c.id == City.HERE) JSONObject.NULL else c.lon).put("here", c.id == City.HERE)

    private fun pick(args: JSONObject, data: WeatherData): City {
        val places = data.places()
        if (places.isEmpty()) throw ToolFailure("NO_PLACES", "Clima has no places yet: add one (weather_search, then weather_place_add).")
        if (!args.has("place")) return data.selected() ?: places.first()
        val what = args.opt("place").let { it as? String ?: (it as? Number)?.toLong()?.toString() } ?: throw ToolFailure("BAD_ARGUMENT", "«place» is an id or a name.")
        return Places.find(places, what) ?: throw ToolFailure("NOT_FOUND", "No saved place «$what». See weather_places.")
    }

    private suspend fun get(c: City, data: WeatherData): Forecast {
        val out = data.forecast(c)
        return out.forecast ?: throw ToolFailure("OFFLINE", "The phone couldn't reach Open‑Meteo and has no saved forecast for ${c.name}.")
    }

    private fun r(v: Double) = (v * 10).roundToInt() / 10.0

    private fun now(c: City, f: Forecast): JSONObject {
        val n = f.now; val t = f.today
        return JSONObject().put("place", place(c)).put("time", n.time.toString()).put("updated_minutes_ago", f.age(System.currentTimeMillis()))
            .put("temp_c", r(n.temp)).put("feels_c", r(n.feels)).put("sky", n.sky.key).put("day", n.day).put("humidity", n.humidity)
            .put("wind_kmh", r(n.wind)).put("wind_from_deg", n.windFrom).put("pressure_hpa", r(n.pressure)).put("uv", r(n.uv))
            .put("precipitation_mm", r(n.precipitation))
            .put("today", t?.let { JSONObject().put("max_c", r(it.max)).put("min_c", r(it.min)).put("rain_chance", it.rain).put("uv_max", r(it.uv))
                .put("sunrise", it.sunrise?.toString() ?: JSONObject.NULL).put("sunset", it.sunset?.toString() ?: JSONObject.NULL) } ?: JSONObject.NULL)
            .put("tips", JSONArray(Advice.tips(f).map { it.key }))
            .put("levels", JSONObject().put("rain", Levels.rain(t?.mm ?: 0.0, t?.rain ?: 0)).put("wind_force", Levels.force(n.wind)).put("wind", Levels.wind(n.wind))
                .put("uv", Levels.uv(t?.uv ?: n.uv)).put("humidity", Levels.humidity(n.humidity, n.temp)))
            .put("highlight", Highlight.of(f)?.let { JSONObject().put("kind", it.kind.key).put("value", r(it.value)) } ?: JSONObject.NULL)
    }

    private fun rainNext(c: City, f: Forecast): JSONObject {
        val soon = RainSoon.of(f); val o = Outlook.of(f)
        return JSONObject().put("place", place(c)).put("raining_now", f.now.sky.wet)
            .put("rain_soon", soon?.let { JSONObject().put("time", it.at.toString()).put("chance", it.chance).put("mm", r(it.mm)).put("storm", it.storm) } ?: JSONObject.NULL)
            .put("next_24h", JSONObject().put("kind", o.kind.key).put("time", o.at?.toString() ?: JSONObject.NULL))
    }

    private fun sun(c: City, f: Forecast): JSONObject {
        val a = SunArc.of(f) ?: throw ToolFailure("NO_DATA", "Open‑Meteo gave no sunrise or sunset for ${c.name}.")
        return JSONObject().put("place", place(c)).put("time", f.now.time.toString()).put("sun_up", a.day).put("progress", (a.progress * 100).roundToInt() / 100.0)
            .put("sunrise", a.rise?.toString() ?: JSONObject.NULL).put("sunset", a.set?.toString() ?: JSONObject.NULL).put("daylight_minutes", a.daylightMinutes)
    }

    private fun settings(data: WeatherData): JSONObject {
        val s = data.settings()
        return JSONObject().put("temperature_unit", s.temp.symbol).put("wind_unit", s.wind.symbol).put("update_on_mobile_data", s.cellular)
            .put("ambient_sound", s.sound).put("notifications_allowed", data.notificationsAllowed())
            .put("alerts", JSONObject().put("morning", s.morning).put("evening", s.evening).put("rain", s.rainAlert))
    }

    private fun alertSet(args: JSONObject, data: WeatherData): JSONObject {
        if (args.length() == 0) throw ToolFailure("BAD_ARGUMENT", "Give at least one of «morning», «evening» or «rain».")
        fun flag(k: String) = if (!args.has(k)) null else args.opt(k) as? Boolean ?: throw ToolFailure("BAD_ARGUMENT", "«$k» is true or false.")
        val morning = flag("morning"); val evening = flag("evening"); val rain = flag("rain")
        val s = data.settings()
        morning?.let { s.morning = it }; evening?.let { s.evening = it }; rain?.let { s.rainAlert = it }
        data.settingsChanged()
        return settings(data).put("note", if (s.anyAlert && !data.notificationsAllowed()) "Android blocks Clima's notifications: allow them in Clima › Ajustes › Notificaciones." else JSONObject.NULL)
    }

    private fun move(args: JSONObject, data: WeatherData): JSONObject {
        val id = long(args, "id")
        if (id == City.HERE) throw ToolFailure("BAD_ARGUMENT", "«Mi ubicación» always stays on top.")
        val to = int(args, "position").takeIf { it >= 0 } ?: throw ToolFailure("BAD_ARGUMENT", "«position» is 0 or more.")
        if (!data.move(id, to)) throw ToolFailure("NOT_FOUND", "No saved place with id $id.")
        return JSONObject().put("places", JSONArray(data.places().map { place(it) }))
    }

    private suspend fun forecast(args: JSONObject, data: WeatherData): JSONObject {
        val days = if (args.has("days")) int(args, "days").takeIf { it in 1..Api.DAYS } ?: throw ToolFailure("BAD_ARGUMENT", "«days» is 1–${Api.DAYS}.") else 7
        val hours = if (args.has("hours")) int(args, "hours").takeIf { it in 0..48 } ?: throw ToolFailure("BAD_ARGUMENT", "«hours» is 0–48.") else 12
        val c = pick(args, data)
        val f = get(c, data)
        return JSONObject().put("place", place(c)).put("timezone", f.zone)
            .put("days", JSONArray(f.days.take(days).map {
                JSONObject().put("date", it.date.toString()).put("sky", it.sky.key).put("max_c", r(it.max)).put("min_c", r(it.min))
                    .put("rain_chance", it.rain).put("precipitation_mm", r(it.mm)).put("wind_max_kmh", r(it.windMax)).put("uv_max", r(it.uv))
            }))
            .put("hours", JSONArray(f.nextHours(hours).map {
                JSONObject().put("time", it.time.toString()).put("temp_c", r(it.temp)).put("sky", it.sky.key).put("rain_chance", it.rain)
                    .put("precipitation_mm", r(it.mm))
            }))
    }

    private suspend fun search(args: JSONObject, data: WeatherData): JSONObject {
        val q = (args.opt("query") as? String)?.trim() ?: throw ToolFailure("BAD_ARGUMENT", "«query» is text.")
        if (q.length !in 2..Api.SEARCH_MAX) throw ToolFailure("BAD_ARGUMENT", "«query» has 2–${Api.SEARCH_MAX} characters.")
        val found = try { data.search(q) } catch (_: IOException) { throw ToolFailure("OFFLINE", "The phone couldn't reach Open‑Meteo.") }
        return JSONObject().put("places", JSONArray(found.map { place(it).put("admin", it.admin).put("country", it.country) }))
    }

    private fun add(args: JSONObject, data: WeatherData): JSONObject {
        val id = long(args, "id").takeIf { it > 0 } ?: throw ToolFailure("BAD_ARGUMENT", "«id» comes from weather_search.")
        val name = (args.opt("name") as? String)?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 } ?: throw ToolFailure("BAD_ARGUMENT", "«name» is 1–80 characters.")
        val lat = (args.opt("latitude") as? Number)?.toDouble() ?: throw ToolFailure("BAD_ARGUMENT", "«latitude» is a number.")
        val lon = (args.opt("longitude") as? Number)?.toDouble() ?: throw ToolFailure("BAD_ARGUMENT", "«longitude» is a number.")
        if (!City.valid(lat, lon)) throw ToolFailure("BAD_ARGUMENT", "«latitude» is -90–90 and «longitude» -180–180.")
        fun s(k: String) = (args.opt(k) as? String)?.trim()?.take(80).orEmpty()
        val city = City(id, name, lat, lon, s("admin"), s("country"))
        if (!data.add(city)) throw ToolFailure("FULL", "Clima keeps up to ${Places.MAX} places. Remove one first.")
        return JSONObject().put("added", place(city))
    }

    private fun int(args: JSONObject, key: String) = (args.opt(key) as? Int) ?: (args.opt(key) as? Long)?.toInt()
        ?: throw ToolFailure("BAD_ARGUMENT", "«$key» is a whole number.")
    private fun long(args: JSONObject, key: String) = (args.opt(key) as? Int)?.toLong() ?: (args.opt(key) as? Long)
        ?: throw ToolFailure("BAD_ARGUMENT", "«$key» is a whole number.")
}
