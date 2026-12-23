package com.zirakusa.clima

import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.MapValues
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.WeatherService
import com.zirakusa.clima.mcp.Access
import com.zirakusa.clima.mcp.McpHandler
import com.zirakusa.clima.mcp.Token
import com.zirakusa.clima.mcp.WeatherData
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Clima's MCP: tools list, good calls, bad arguments, not found, offline, read-only tokens, wrong tokens, hub link. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class McpTest {
    private val values = MapValues()
    private val places = Places(values)
    private val settings = com.zirakusa.clima.data.Settings(values)
    private var allowed = true
    private var changed = 0
    private var answer = com.zirakusa.clima.data.Asked.WAITING
    private val asked = mutableListOf<Long>()
    private val net = Fixtures.Internet()
    private val service = WeatherService(places, net) { 1_000L }
    private val data = object : WeatherData {
        override fun places() = Places.shown(places.list(), places.here?.takeIf { settings.here })
        override fun selected() = places.list().firstOrNull()
        override suspend fun forecast(city: City) = service.forecast(city)
        override suspend fun search(words: String) = service.search(words, "es")
        override fun add(city: City) = places.add(city)
        override fun ask(ask: com.zirakusa.clima.data.Ask) = answer.also { if (it == com.zirakusa.clima.data.Asked.WAITING) asked += com.zirakusa.clima.mcp.Proposals.city(ask)!!.id }
        override fun move(id: Long, to: Int) = places.list().any { it.id == id }.also { if (it) places.move(id, to) }
        override fun settings() = settings
        override fun notificationsAllowed() = allowed
        override fun settingsChanged() { changed++ }
    }
    private val writer = Token("cli_" + "w".repeat(40), Access.WRITE)
    private val reader = Token("cli_" + "r".repeat(40), Access.READ)
    private val handler = McpHandler({ listOf(writer, reader) }, data, "0.1.0")

    private fun rpc(token: Token, method: String, params: JSONObject = JSONObject()) = runBlocking {
        JSONObject(handler.handle("POST", "/mcp", mapOf("Authorization" to "Bearer ${token.secret}"), emptyMap(),
            JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method).put("params", params).toString()).body).getJSONObject("result")
    }
    private fun tool(name: String, args: JSONObject, token: Token = writer) = rpc(token, "tools/call", JSONObject().put("name", name).put("arguments", args))
    private fun ok(name: String, args: JSONObject = JSONObject()) =
        tool(name, args).also { assertFalse(it.toString(), it.optBoolean("isError")) }.getJSONObject("structuredContent")
    private fun code(name: String, args: JSONObject = JSONObject(), token: Token = writer) = tool(name, args, token).also { assertTrue(it.optBoolean("isError")) }
        .getJSONObject("structuredContent").getJSONObject("error").getString("code")
    private fun names(token: Token) = rpc(token, "tools/list").getJSONArray("tools").let { t -> (0 until t.length()).map { t.getJSONObject(it).getString("name") } }
    private fun addQuito() = ok("weather_place_add", JSONObject().put("id", 3652462).put("name", "Quito").put("latitude", -0.2299).put("longitude", -78.5249).put("country", "Ecuador"))

    @Test fun listsTheTools() {
        assertEquals(listOf("weather_places", "weather_now", "weather_forecast", "weather_search", "weather_place_add", "weather_place_remove",
            "weather_place_move", "weather_rain_next", "weather_sun", "weather_indices", "weather_settings", "weather_alert_set"), names(writer))
        assertEquals(listOf("weather_places", "weather_now", "weather_forecast", "weather_search", "weather_rain_next", "weather_sun",
            "weather_indices", "weather_settings"), names(reader))
        assertTrue(names(writer).all { it.startsWith("weather_") })
        val tools = rpc(writer, "tools/list").getJSONArray("tools")
        val hints = (0 until tools.length()).associate { tools.getJSONObject(it).let { t -> t.getString("name") to t.getJSONObject("annotations").getBoolean("readOnlyHint") } }
        assertEquals(false, hints["weather_alert_set"]); assertEquals(false, hints["weather_place_move"]); assertEquals(true, hints["weather_sun"])
        val init = rpc(writer, "initialize")
        assertEquals("clima", init.getJSONObject("serverInfo").getString("name"))
        assertEquals("redirect", init.getJSONObject("_meta").getJSONObject(McpHandler.TOKEN_META).getString("kind"))
    }

    @Test fun searchAddReadAndRemove() {
        assertEquals("NO_PLACES", code("weather_now"))
        val found = ok("weather_search", JSONObject().put("query", "Cuenca")).getJSONArray("places")
        assertEquals("Azuay", found.getJSONObject(0).getString("admin"))
        addQuito()
        assertEquals("Quito", ok("weather_places").getJSONArray("places").getJSONObject(0).getString("name"))
        val now = ok("weather_now")
        assertEquals(14.2, now.getDouble("temp_c"), 0.0); assertEquals("partly_cloudy", now.getString("sky"))
        assertEquals(19.4, now.getJSONObject("today").getDouble("max_c"), 0.0); assertEquals("umbrella", now.getJSONArray("tips").getString(0))
        assertEquals("Quito", ok("weather_now", JSONObject().put("place", "quito")).getJSONObject("place").getString("name"))
        val f = ok("weather_forecast", JSONObject().put("place", 3652462).put("days", 3).put("hours", 2))
        assertEquals(3, f.getJSONArray("days").length()); assertEquals(2, f.getJSONArray("hours").length())
        assertEquals("2026-11-22", f.getJSONArray("days").getJSONObject(1).getString("date"))
        val remove = ok("weather_place_remove", JSONObject().put("id", 3652462))          // it only asks on the phone
        assertTrue(remove.getBoolean("needs_confirmation")); assertFalse(remove.getBoolean("done"))
        assertEquals(listOf(3652462L), asked); assertEquals(1, places.list().size)
        assertTrue(net.asked.all { it.startsWith("https://api.open-meteo.com/") || it.startsWith("https://geocoding-api.open-meteo.com/") })
    }

    /** «Mi ubicación» gives its weather, never where it is: 1.0.0 told its coordinates. */
    @Test fun whereThePhoneIsNeverLeaves() {
        addQuito(); places.here = City(City.HERE, "Mi ubicación", -3.98765, -79.12345); settings.here = true
        for ((name, args) in listOf("weather_places" to JSONObject(), "weather_now" to JSONObject().put("place", City.HERE), "weather_forecast" to JSONObject().put("place", City.HERE),
            "weather_rain_next" to JSONObject().put("place", City.HERE), "weather_sun" to JSONObject().put("place", City.HERE), "weather_indices" to JSONObject().put("place", City.HERE),
            "weather_place_move" to JSONObject().put("id", 3652462).put("position", 0))) {
            val out = ok(name, args).toString(); assertFalse("$name: $out", "3.98" in out || "79.12" in out)
        }
        val list = ok("weather_places").getJSONArray("places"); assertTrue(list.getJSONObject(0).getBoolean("here")); assertTrue(list.getJSONObject(0).isNull("latitude"))
        assertEquals(-0.2299, list.getJSONObject(1).getDouble("latitude"), 1e-9)
    }

    @Test fun badArgumentsAreRefused() {
        addQuito()
        assertEquals("BAD_ARGUMENT", code("weather_forecast", JSONObject().put("days", 17)))
        assertEquals("BAD_ARGUMENT", code("weather_forecast", JSONObject().put("hours", "12")))
        assertEquals("BAD_ARGUMENT", code("weather_now", JSONObject().put("url", "https://evil.example")))
        assertEquals("BAD_ARGUMENT", code("weather_search", JSONObject().put("query", "Q")))
        assertEquals("BAD_ARGUMENT", code("weather_place_add", JSONObject().put("id", 1).put("name", "X").put("latitude", 95).put("longitude", 0)))
        assertEquals("BAD_ARGUMENT", code("weather_place_add", JSONObject().put("id", 1).put("name", " ").put("latitude", 0).put("longitude", 0)))
        assertEquals("BAD_ARGUMENT", code("weather_place_add", JSONObject().put("id", 1).put("name", "X").put("latitude", "0").put("longitude", 0)))
        assertEquals("BAD_ARGUMENT", code("weather_place_remove", JSONObject().put("id", City.HERE)))
        assertEquals(1, places.list().size)
    }

    @Test fun notFoundOfflineFullAndReadOnly() {
        addQuito()
        assertEquals("NOT_FOUND", code("weather_now", JSONObject().put("place", "Lima")))
        assertEquals("NOT_FOUND", code("weather_place_remove", JSONObject().put("id", 99)))
        answer = com.zirakusa.clima.data.Asked.TOO_MANY; assertEquals("TOO_MANY", code("weather_place_remove", JSONObject().put("id", 3652462)))
        answer = com.zirakusa.clima.data.Asked.SILENT                                                                          // notifications off
        assertEquals("NOTIFICATIONS_OFF", code("weather_place_remove", JSONObject().put("id", 3652462)))
        answer = com.zirakusa.clima.data.Asked.WAITING; assertTrue(asked.isEmpty()); assertEquals(1, places.list().size)
        assertEquals("UNKNOWN_TOOL", code("weather_fetch_url"))
        assertEquals("READ_ONLY", code("weather_place_remove", JSONObject().put("id", 3652462), reader))
        assertEquals("READ_ONLY", code("weather_place_add", JSONObject().put("id", 1).put("name", "X").put("latitude", 0).put("longitude", 0), reader))
        ok("weather_now")                                                                      // Quito's forecast is saved
        net.online = false
        assertEquals("OFFLINE", code("weather_search", JSONObject().put("query", "Lima")))
        ok("weather_place_add", JSONObject().put("id", 7).put("name", "Loja").put("latitude", -4.0).put("longitude", -79.2))
        assertEquals("OFFLINE", code("weather_now", JSONObject().put("place", "Loja")))
        assertEquals(14.2, ok("weather_now", JSONObject().put("place", "Quito")).getDouble("temp_c"), 0.0) // the saved forecast
        repeat(Places.MAX) { places.add(City(100L + it, "C$it", 0.0, 0.0)) }
        assertEquals("FULL", code("weather_place_add", JSONObject().put("id", 5).put("name", "Ambato").put("latitude", -1.2).put("longitude", -78.6)))
    }

    /** 1.0: 16 days with rain in mm, the rain coming, the sun, the everyday advice, the settings, the alerts and the order. */
    @Test fun newToolsGoodCalls() {
        addQuito()
        ok("weather_place_add", JSONObject().put("id", 7).put("name", "Loja").put("latitude", -4.0).put("longitude", -79.2))
        val f = ok("weather_forecast", JSONObject().put("place", "Quito").put("days", 16).put("hours", 48))
        assertEquals(16, f.getJSONArray("days").length()); assertEquals(48, f.getJSONArray("hours").length())
        assertEquals(12.6, f.getJSONArray("days").getJSONObject(2).getDouble("precipitation_mm"), 0.0)
        assertEquals(41.0, f.getJSONArray("days").getJSONObject(2).getDouble("wind_max_kmh"), 0.0)
        val now = ok("weather_now", JSONObject().put("place", "Quito"))
        assertEquals(2, now.getJSONObject("levels").getInt("wind_force")); assertEquals(3, now.getJSONObject("levels").getInt("rain"))
        val rain = ok("weather_rain_next", JSONObject().put("place", "Quito"))
        assertTrue(rain.isNull("rain_soon")); assertEquals("rain_starts", rain.getJSONObject("next_24h").getString("kind"))
        assertEquals("2026-11-21T14:00", rain.getJSONObject("next_24h").getString("time"))
        val sun = ok("weather_sun", JSONObject().put("place", 3652462))
        assertTrue(sun.getBoolean("sun_up")); assertEquals(732, sun.getLong("daylight_minutes")); assertEquals("2026-11-21T18:14", sun.getString("sunset"))
        val idx = ok("weather_indices").getJSONArray("indices")
        assertEquals(9, idx.length()); assertEquals("sun_protection", idx.getJSONObject(0).getString("key")); assertEquals(3, idx.getJSONObject(0).getInt("level"))
        val s = ok("weather_settings")
        assertEquals("°C", s.getString("temperature_unit")); assertFalse(s.getJSONObject("alerts").getBoolean("rain")); assertTrue(s.getBoolean("update_on_mobile_data"))
        val set = ok("weather_alert_set", JSONObject().put("rain", true).put("morning", true))
        assertTrue(set.getJSONObject("alerts").getBoolean("rain")); assertTrue(settings.morning); assertFalse(settings.evening); assertEquals(1, changed)
        assertTrue(set.isNull("note"))
        allowed = false
        assertTrue(ok("weather_alert_set", JSONObject().put("evening", false)).getString("note").contains("Ajustes"))
        val moved = ok("weather_place_move", JSONObject().put("id", 7).put("position", 0)).getJSONArray("places")
        assertEquals("Loja", moved.getJSONObject(0).getString("name")); assertEquals(listOf(7L, 3652462L), places.list().map { it.id })
    }

    @Test fun newToolsBadArgumentsNotFoundAndReadOnly() {
        assertEquals("NO_PLACES", code("weather_sun")); assertEquals("NO_PLACES", code("weather_rain_next")); assertEquals("NO_PLACES", code("weather_indices"))
        addQuito()
        assertEquals("BAD_ARGUMENT", code("weather_alert_set"))
        assertEquals("BAD_ARGUMENT", code("weather_alert_set", JSONObject().put("rain", "yes")))
        assertEquals("BAD_ARGUMENT", code("weather_alert_set", JSONObject().put("hour", 7)))
        assertEquals("BAD_ARGUMENT", code("weather_place_move", JSONObject().put("id", 3652462).put("position", -1)))
        assertEquals("BAD_ARGUMENT", code("weather_place_move", JSONObject().put("id", City.HERE).put("position", 0)))
        assertEquals("BAD_ARGUMENT", code("weather_place_move", JSONObject().put("id", "x").put("position", 0)))
        assertEquals("BAD_ARGUMENT", code("weather_sun", JSONObject().put("place", true)))
        assertEquals("BAD_ARGUMENT", code("weather_settings", JSONObject().put("x", 1)))
        assertEquals("NOT_FOUND", code("weather_place_move", JSONObject().put("id", 99).put("position", 0)))
        assertEquals("NOT_FOUND", code("weather_sun", JSONObject().put("place", "Lima")))
        assertEquals("NOT_FOUND", code("weather_rain_next", JSONObject().put("place", "Lima")))
        assertEquals("NOT_FOUND", code("weather_indices", JSONObject().put("place", "Lima")))
        assertEquals("READ_ONLY", code("weather_alert_set", JSONObject().put("rain", true), reader))
        assertEquals("READ_ONLY", code("weather_place_move", JSONObject().put("id", 3652462).put("position", 0), reader))
        assertFalse(settings.rainAlert); assertEquals(0, changed)
        net.online = false
        ok("weather_place_add", JSONObject().put("id", 7).put("name", "Loja").put("latitude", -4.0).put("longitude", -79.2))
        assertEquals("OFFLINE", code("weather_sun", JSONObject().put("place", "Loja")))
    }

    @Test fun wrongAndPausedTokensAreRefused() = runBlocking {
        val body = """{"jsonrpc":"2.0","id":1,"method":"tools/list"}"""
        assertEquals(401, handler.handle("POST", "/mcp", mapOf("Authorization" to "Bearer wrong_xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"), emptyMap(), body).status)
        assertEquals(401, handler.handle("POST", "/mcp", mapOf("Authorization" to "Bearer cli_wrong"), emptyMap(), body).status)
        assertEquals(401, handler.handle("POST", "/mcp", emptyMap(), emptyMap(), body).status)
        assertEquals(200, handler.handle("POST", "/mcp", emptyMap(), mapOf("token" to reader.secret), body).status)
        assertEquals(404, handler.handle("POST", "/other", emptyMap(), emptyMap(), body).status)
        assertTrue(Token.secret().startsWith("cli_"))
    }

    /** Arka runs the tools through the signed IPC door (`familia` › hub): only Arka, only with the switch on, no public link. */
    @Test fun arkaRunsToolsOverIpc() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        com.zirakusa.clima.mcp.McpMode.load(app)
        val list = JSONObject(com.zirakusa.clima.mcp.McpMode.local("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")!!)
        assertTrue(list.getJSONObject("result").getJSONArray("tools").length() > 0)
        com.zirakusa.familia.hub.HubIpc.load(app)
        fun ask(method: String, arka: Boolean = true) = com.zirakusa.familia.hub.HubIpc.answer(method,
            android.os.Bundle().apply { putString("request", """{"jsonrpc":"2.0","id":2,"method":"tools/list"}""") }, arka, "com.zirakusa.gatewayhub", run = { com.zirakusa.clima.mcp.McpMode.local(it) })
        com.zirakusa.familia.hub.HubIpc.enable(false)
        assertEquals("NOT_SAME_DEVELOPER", ask("tool", arka = false).getString("error"))
        assertEquals("IPC_OFF", ask("tool").getString("error"))
        com.zirakusa.familia.hub.HubIpc.enable(true)
        // Without a signed session nothing runs, not even with the switch on (1.0.0 let the first ones through).
        assertEquals("NO_SESSION", ask("tool").getString("error"))
        val key = ByteArray(32) { 9 }
        val hub = com.zirakusa.familia.hub.HubIpc
        fun send(method: String, extras: android.os.Bundle) = hub.answer(method, extras, true, "com.zirakusa.gatewayhub", run = { com.zirakusa.clima.mcp.McpMode.local(it) })
        send("handshake", android.os.Bundle().apply { putString("key", com.zirakusa.familia.hub.HubSession.encode(key)) })
        assertEquals("BAD_NONCE", ask("tool").getString("error"))
        val request = """{"jsonrpc":"2.0","id":2,"method":"tools/list"}"""
        fun signed(n: Int, at: Long, body: String = request, sent: String = body) = android.os.Bundle().apply {
            val nonce = com.zirakusa.familia.hub.HubSession.encode(ByteArray(16) { n.toByte() })
            putString("request", sent); putString("nonce", nonce); putLong("at", at)
            putString("mac", com.zirakusa.familia.hub.HubSession.run { encode(hmac(key, request(nonce, at, body))) })
        }
        val now = System.currentTimeMillis()
        assertEquals(2, JSONObject(send("tool", signed(1, now)).getString("response")!!).getInt("id"))
        assertEquals("REPLAY", send("tool", signed(1, now)).getString("error"))
        assertEquals("STALE", send("tool", signed(2, now - 120_000)).getString("error"))
        assertEquals("BAD_MAC", send("tool", signed(3, now, sent = request.replace("list", "call"))).getString("error"))
        // Off, Arka can only ask: a notification, never the switch.
        hub.enable(false)
        assertEquals("NEEDS_PERSON", send("connect", android.os.Bundle()).getString("error")); assertFalse(hub.enabled)
    }
}
