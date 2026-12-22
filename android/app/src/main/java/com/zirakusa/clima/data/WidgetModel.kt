package com.zirakusa.clima.data

/** The home-screen widgets, by size: what each shows (painted from the saved forecasts only). */
enum class WidgetKind(val key: String) {
    MINI("mini"), NOW("now"), TOMORROW("tomorrow"), HOURLY("hourly"), DAYS("days"), CLOCK("clock"), TWO("two"), LIFE("life")
}

/**
 * What a widget shows for one place, from the saved forecast: never the internet. Without a place it asks to pick one;
 * without a forecast it asks to open Clima; an old forecast still shows, with its age. Pure.
 */
sealed interface WidgetModel {
    data object NoPlace : WidgetModel
    data class NoData(val city: City) : WidgetModel
    data class Ready(val city: City, val f: Forecast, val ageMinutes: Long, val stale: Boolean) : WidgetModel {
        val here get() = city.id == City.HERE
        /** The next [count] hours after «Ahora». */
        fun hours(count: Int = 6) = f.nextHours(count + 1).drop(1)
        /** The days after today. */
        fun days(count: Int = 3) = f.days.filter { it.date.isAfter(f.now.time.toLocalDate()) }.take(count)
    }

    companion object {
        /** Older than this, a widget says how old its forecast is. */
        const val STALE_MS = 3 * 3_600_000L

        /** The place of a widget: the one chosen for it, else the place shown in Clima, else the first. */
        fun place(chosen: Long?, shown: List<City>, selected: Long?): City? =
            chosen?.let { id -> shown.firstOrNull { it.id == id } } ?: selected?.let { id -> shown.firstOrNull { it.id == id } } ?: shown.firstOrNull()

        fun of(city: City?, f: Forecast?, now: Long): WidgetModel = when {
            city == null -> NoPlace
            f == null -> NoData(city)
            else -> Ready(city, f, f.age(now), now - f.fetchedAt > STALE_MS)
        }
    }
}
