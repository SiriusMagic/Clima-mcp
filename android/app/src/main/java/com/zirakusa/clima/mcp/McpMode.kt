package com.zirakusa.clima.mcp

import com.zirakusa.clima.AskNotes
import com.zirakusa.clima.data.Ask
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import com.zirakusa.clima.BuildConfig
import com.zirakusa.clima.Net
import com.zirakusa.clima.background.Jobs
import com.zirakusa.clima.background.Notices
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.Settings
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.data.WeatherService
import java.util.Locale

/**
 * This app's tools for Arka (Gateway Hub), answered on the phone over Android IPC only (FAMILIA.md §3): no server, port,
 * relay or stored token. [HubLinkProvider] (module `familia` › hub) checks it is Arka, the switch and the signature.
 */
object McpMode {
    /** Called on the main thread after a tool changed the places or got a new forecast, so the screen reloads them. */
    var onChanged: () -> Unit = {}

    private var prefs: android.content.SharedPreferences? = null
    /** The handler's key, made fresh in memory each start: it never leaves the app (Arka is checked by `familia` › hub). */
    private val token = Token(Token.secret())

    fun load(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        val p = app.getSharedPreferences("mcp", Context.MODE_PRIVATE)
        prefs = p
        // The old Modo MCP kept a hub token, the relay key and the device id here: gone with it.
        p.edit { listOf("arka", "relay", "device", "redirect", "tokens", "enabled").forEach(::remove) }
        data = LiveData(app)
    }

    private var data: WeatherData? = null

    /** One JSON-RPC request from Arka (through [HubLinkProvider]). Null before [load]. */
    fun local(body: String): String? {
        val d = data ?: return null
        return kotlinx.coroutines.runBlocking {
            McpHandler({ listOf(token) }, d, BuildConfig.VERSION_NAME).handle("POST", "/mcp", mapOf("Authorization" to "Bearer ${token.secret}"), emptyMap(), body).body
        }
    }

}

/** The real places and Open‑Meteo for the tools: the same preferences as the screens; every change is shown. */
class LiveData(context: Context) : WeatherData {
    private val app = context.applicationContext
    private val values = SharedValues(context)
    private val places = Places(values)
    private val service = WeatherService(places, Net)
    private val main = Handler(Looper.getMainLooper())
    override fun places() = Places.shown(places.list(), places.here?.takeIf { Settings(values).here })
    override fun selected() = places.selected?.let { id -> places().firstOrNull { it.id == id } } ?: places().firstOrNull()
    override suspend fun forecast(city: City) = service.forecast(city).also { if (!it.failed) changed() }
    override suspend fun search(words: String) = service.search(words, Locale.getDefault().language)
    override fun add(city: City) = places.add(city).also { if (it) changed() }
    override fun ask(ask: Ask) = AskNotes.propose(app, ask)
    override fun move(id: Long, to: Int): Boolean {
        if (places.list().none { it.id == id }) return false
        places.move(id, to); changed(); return true
    }
    override fun settings() = Settings(values)
    override fun notificationsAllowed() = Notices.allowed(app)
    override fun settingsChanged() { Jobs.schedule(app); changed() }
    private fun changed() = main.post { McpMode.onChanged() }
}
