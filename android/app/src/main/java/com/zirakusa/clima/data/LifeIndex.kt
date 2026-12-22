package com.zirakusa.clima.data

/**
 * «Para tu día»: everyday advice from today's forecast, with our own simple rules (no provider). Each index has a
 * level 0–3: 0 good … 3 bad (for [SUN] and [COLD], 0 low risk … 3 high risk). Pure.
 */
enum class LifeIndex(val key: String) {
    SUN("sun_protection"), COMFORT("comfort"), SPORT("sport"), CLOTHES("clothes"), COLD("cold_risk"), TRAVEL("travel"),
    DRIVING("driving"), CAR_WASH("car_wash"), MOSQUITOES("mosquitoes");

    companion object {
        /** The four the «Índices de vida» widget shows. */
        val WIDGET = listOf(TRAVEL, COLD, CLOTHES, SPORT)

        fun all(f: Forecast): Map<LifeIndex, Int> = entries.associateWith { level(it, f) }

        fun level(index: LifeIndex, f: Forecast): Int {
            val t = f.today
            val uv = t?.uv ?: f.now.uv
            val feels = f.now.feels
            val rain = t?.rain ?: 0
            val wet = f.now.sky.wet || rain >= 60
            val wind = maxOf(f.now.wind, t?.windMax ?: 0.0)
            val swing = t?.let { it.max - it.min } ?: 0.0
            return when (index) {
                SUN -> when { uv < 3 -> 0; uv < 6 -> 1; uv < 8 -> 2; else -> 3 }
                COMFORT -> when {
                    feels in 18.0..26.0 && f.now.humidity <= 70 -> 0
                    feels in 12.0..30.0 -> 1
                    feels in 5.0..35.0 -> 2
                    else -> 3
                }
                SPORT -> when {
                    f.now.sky == Sky.STORM || wind >= 50 || feels >= 35 || feels <= 0 -> 3
                    wet || feels >= 30 || wind >= 30 -> 2
                    feels !in 10.0..26.0 || uv >= 8 -> 1
                    else -> 0
                }
                // Clothes: 0 light, 1 a layer, 2 a coat, 3 warm coat.
                CLOTHES -> when { feels >= 22 -> 0; feels >= 15 -> 1; feels >= 6 -> 2; else -> 3 }
                COLD -> when { swing >= 14 || feels <= 0 -> 3; swing >= 10 || feels <= 8 -> 2; swing >= 7 -> 1; else -> 0 }
                TRAVEL -> when { f.now.sky == Sky.STORM || wind >= 60 -> 3; wet || f.now.sky == Sky.FOG -> 2; rain >= 30 -> 1; else -> 0 }
                DRIVING -> when {
                    f.now.sky in setOf(Sky.STORM, Sky.SNOW) || f.now.sky == Sky.FOG -> 3
                    f.now.sky.wet -> 2
                    rain >= 40 || wind >= 40 -> 1
                    else -> 0
                }
                // Car wash: bad if it rains today or in the next two days.
                CAR_WASH -> f.days.take(3).maxOfOrNull { it.rain }.let { r -> when { r == null -> 1; r >= 70 -> 3; r >= 40 -> 2; r >= 20 -> 1; else -> 0 } }
                MOSQUITOES -> when {
                    f.now.temp >= 24 && f.now.humidity >= 70 -> 3
                    f.now.temp >= 18 && f.now.humidity >= 60 -> 2
                    f.now.temp >= 14 -> 1
                    else -> 0
                }
            }
        }
    }
}

/** «Ciudades populares» in «Añadir lugar»: a small list of our own by the phone's region; a tap searches the name. Pure. */
object Popular {
    private val BY_COUNTRY = mapOf(
        "EC" to listOf("Quito", "Guayaquil", "Cuenca", "Manta", "Loja", "Ambato"),
        "CO" to listOf("Bogotá", "Medellín", "Cali", "Barranquilla", "Cartagena"),
        "PE" to listOf("Lima", "Arequipa", "Cusco", "Trujillo", "Piura"),
        "MX" to listOf("Ciudad de México", "Guadalajara", "Monterrey", "Cancún", "Puebla"),
        "AR" to listOf("Buenos Aires", "Córdoba", "Rosario", "Mendoza", "Salta"),
        "CL" to listOf("Santiago", "Valparaíso", "Concepción", "Antofagasta"),
        "ES" to listOf("Madrid", "Barcelona", "Valencia", "Sevilla", "Bilbao", "Málaga"),
        "US" to listOf("New York", "Los Angeles", "Chicago", "Miami", "Houston"),
        "GB" to listOf("London", "Manchester", "Edinburgh", "Birmingham"),
    )
    private val WORLD = listOf("Madrid", "Ciudad de México", "Buenos Aires", "Bogotá", "Lima", "New York", "London", "Tokyo")

    fun forCountry(country: String): List<String> = BY_COUNTRY[country.uppercase()] ?: WORLD
}
