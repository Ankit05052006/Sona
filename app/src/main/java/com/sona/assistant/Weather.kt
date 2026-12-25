package com.sona.assistant

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Live weather from Open-Meteo, a free service that needs no key.
 * It finds the city by name and asks for the current weather and today's high and low.
 */
object Weather {
    private const val TAG = "SonaWeather"

    fun current(c: Context, placeRaw: String, lang: String = "en-US"): String {
        val words = LocalText.phrases(lang)
        var place = placeRaw.trim().trim('?', '.', ',')
        if (place.isBlank()) place = Prefs.lastCity(c)
        if (place.isBlank()) return words.cityAsk
        try {
            var first = geocode(place)
            if (first == null && place.contains(",")) {
                // "Paris, France" or "Springfield, Illinois": try the part before the comma.
                first = geocode(place.substringBefore(",").trim())
            }
            if (first == null) return words.notFound + " " + place
            val name = first.optString("name", "").ifBlank { place }
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            Prefs.setLastCity(c, name)

            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,apparent_temperature,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"
            val json = JSONObject(get(url))
            val cur = json.optJSONObject("current")
                ?: return words.weatherFail
            val rawTemp = cur.optDouble("temperature_2m", Double.NaN)
            if (rawTemp.isNaN()) return words.weatherFail
            val temp = Math.round(rawTemp).toInt()
            val code = cur.optInt("weather_code", -1)
            val daily = json.optJSONObject("daily")
            val hi = readDay(daily, "temperature_2m_max")
            val lo = readDay(daily, "temperature_2m_min")
            return LocalText.weather(lang, name, temp, code, hi, lo)
        } catch (e: Exception) {
            Log.w(TAG, "weather failed", e)
            return words.weatherFail
        }
    }

    private fun geocode(query: String): JSONObject? {
        if (query.isBlank()) return null
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=" +
            URLEncoder.encode(query, "UTF-8") + "&count=1&language=en&format=json"
        val results = JSONObject(get(url)).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        return results.optJSONObject(0)
    }

    private fun readDay(daily: JSONObject?, key: String): Int? {
        val arr = daily?.optJSONArray(key) ?: return null
        if (arr.length() == 0) return null
        val v = arr.optDouble(0, Double.NaN)
        return if (v.isNaN()) null else Math.round(v).toInt()
    }

    private fun get(address: String): String {
        val conn = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("Weather error $code")
            return raw
        } finally {
            conn.disconnect()
        }
    }
}
