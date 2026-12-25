package com.sona.assistant

/** Plain-English words for every official WMO weather code that Open-Meteo returns. */
object WeatherCode {
    private val phrases: Map<Int, String> = mapOf(
        0 to "clear",
        1 to "mostly clear",
        2 to "partly cloudy",
        3 to "cloudy",
        45 to "foggy",
        48 to "foggy with frost",
        51 to "light drizzle",
        53 to "drizzle",
        55 to "heavy drizzle",
        56 to "freezing drizzle",
        57 to "heavy freezing drizzle",
        61 to "light rain",
        63 to "rain",
        65 to "heavy rain",
        66 to "light freezing rain",
        67 to "heavy freezing rain",
        71 to "light snow",
        73 to "snow",
        75 to "heavy snow",
        77 to "snow grains",
        80 to "light rain showers",
        81 to "rain showers",
        82 to "heavy rain showers",
        85 to "light snow showers",
        86 to "heavy snow showers",
        95 to "a thunderstorm",
        96 to "a thunderstorm with light hail",
        99 to "a thunderstorm with heavy hail"
    )

    /** Every code the list covers, sorted. */
    val knownCodes: List<Int> get() = phrases.keys.sorted()

    fun describe(code: Int): String = phrases[code] ?: "calm"
}
