package com.zirakusa.clima.mcp

import com.zirakusa.clima.data.Ask
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.KeyValues
import com.zirakusa.clima.data.Places
import org.json.JSONObject

/** The only thing the AI asks the person for: to take one saved place out, the very one there was when it asked. */
object Proposals {
    const val REMOVE = "weather_place_remove"

    fun remove(city: City) = Ask(REMOVE, city.json().toString())

    /** The place [ask] would take out, or null when it isn't a request this app knows. */
    fun city(ask: Ask): City? = if (ask.kind != REMOVE) null
        else runCatching { City.from(JSONObject(ask.args)) }.getOrNull()?.takeIf { it.id != City.HERE }

    fun still(ask: Ask, kv: KeyValues) = city(ask)?.let { it in Places(kv).list() } == true

    fun apply(ask: Ask, kv: KeyValues): Boolean = still(ask, kv) && Places(kv).remove(city(ask)!!.id)
}
