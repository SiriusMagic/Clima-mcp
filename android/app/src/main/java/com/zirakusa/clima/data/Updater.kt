package com.zirakusa.clima.data

/** Something the background update wants to tell, for one place. */
sealed interface Notice {
    val city: City
    data class Daily(override val city: City, val brief: Brief) : Notice
    data class Rain(override val city: City, val soon: RainSoon) : Notice
}

/**
 * The background update (an hourly job while there is a widget or the rain alert, and the morning and evening
 * summaries): refreshes the places the widgets show and the alerts' place (the one shown in Clima, else the first),
 * only through [fetch] (Open‑Meteo's fixed address) and only when the saved forecast is old; then says which
 * notifications to post, each once. Without internet it works from the saved forecasts. Pure (tests use saved answers).
 */
class Updater(private val kv: KeyValues, fetch: Fetch, now: () -> Long = System::currentTimeMillis, country: String = "") {
    enum class Kind { REFRESH, MORNING, EVENING }

    private val settings = Settings(kv, country)
    private val places = Places(kv)
    private val service = WeatherService(places, fetch, now)

    /** The places shown, «Mi ubicación» first when it is on (its last known coordinates: no location is asked here). */
    fun shown() = Places.shown(places.list(), places.here.takeIf { settings.here })

    /** The place the alerts speak about. */
    fun alertPlace() = WidgetModel.place(null, shown(), places.selected)

    suspend fun run(kind: Kind, widgetPlaces: List<Long?>): List<Notice> {
        val shown = shown()
        val alert = alertPlace()
        val wanted = (widgetPlaces.mapNotNull { WidgetModel.place(it, shown, places.selected) } + listOfNotNull(alert.takeIf { settings.anyAlert }))
            .distinctBy { it.id }
        val fresh = wanted.associate { it.id to service.forecast(it).forecast }
        val f = alert?.let { fresh[it.id] ?: places.cached(it.id) } ?: return emptyList()
        return buildList {
            val evening = kind == Kind.EVENING
            if ((kind == Kind.MORNING && settings.morning) || (evening && settings.evening)) {
                Brief.of(f, evening)?.takeIf { it.key != settings.lastBrief }?.let { settings.lastBrief = it.key; add(Notice.Daily(alert, it)) }
            }
            RainSoon.toAnnounce(f, settings.rainAlert, settings.lastRain)?.let { settings.lastRain = it.key; add(Notice.Rain(alert, it)) }
        }
    }
}
