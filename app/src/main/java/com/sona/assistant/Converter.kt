package com.sona.assistant

import java.util.Locale
import kotlin.math.round

/** Offline unit and currency conversion. Pure Kotlin, unit-tested. */
object Converter {

    data class Result(val value: Double, val from: String, val to: String, val text: String)

    // Rates to INR, refreshed only when the user is online in a future update.
    // Cached snapshot; the reply names this date so a stale rate is visible.
    private const val RATES_DATE = "Dec 2026"
    private val currencyToInr = mapOf(
        "usd" to 83.0, "dollar" to 83.0, "dollars" to 83.0,
        "eur" to 90.0, "euro" to 90.0, "euros" to 90.0,
        "gbp" to 105.0, "pound" to 105.0, "pounds" to 105.0,
        "jpy" to 0.56, "yen" to 0.56,
        "inr" to 1.0, "rupee" to 1.0, "rupees" to 1.0
    )

    private val unitAliases = mapOf(
        "kg" to "kg", "kilogram" to "kg", "kilograms" to "kg",
        "lb" to "lb", "lbs" to "lb", "pound" to "lb", "pounds" to "lb",
        "km" to "km", "kilometer" to "km", "kilometers" to "km", "kilometre" to "km", "kilometres" to "km",
        "mile" to "mile", "miles" to "mile", "mi" to "mile",
        "m" to "m", "meter" to "m", "meters" to "m", "metre" to "m", "metres" to "m",
        "cm" to "cm", "centimeter" to "cm", "centimeters" to "cm", "centimetre" to "cm",
        "mm" to "mm",
        "inch" to "inch", "inches" to "inch", "in" to "inch",
        "ft" to "ft", "foot" to "ft", "feet" to "ft",
        "liter" to "liter", "liters" to "liter", "litre" to "liter", "litres" to "liter", "l" to "liter",
        "ml" to "ml", "milliliter" to "ml", "millilitre" to "ml",
        "celsius" to "c", "centigrade" to "c",
        "fahrenheit" to "f"
    )

    fun isConversion(raw: String): Boolean = convert(raw) != null

    fun convert(raw: String): Result? {
        val t = raw.lowercase(Locale.US)
            .replace("convert ", "")
            .replace("how much is ", "")
            .replace("how many ", "")
            .trim().trim('?', '!')
        // Pattern: <number> <from> (in|to) <to>
        val m = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([a-z]+)\\s+(?:in|to|as)\\s+([a-z]+)").find(t)
        val amount = m?.groupValues?.get(1)?.toDoubleOrNull()
        val fromRaw = m?.groupValues?.get(2)?.trim().orEmpty()
        val toRaw = m?.groupValues?.get(3)?.trim().orEmpty()
        if (amount == null || fromRaw.isBlank() || toRaw.isBlank()) return null

        currencyToInr[fromRaw]?.let { fromRate ->
            val toRate = currencyRates()[toRaw] ?: return null
            val value = amount * fromRate / toRate
            val r = result(value, fromRaw, toRaw)
            return r.copy(text = "${r.text} (rate from $RATES_DATE)")
        }
        val from = unitAliases[fromRaw] ?: return null
        val to = unitAliases[toRaw] ?: return null
        val value = convertUnit(amount, from, to) ?: return null
        return result(value, from, to)
    }

    private fun currencyRates(): Map<String, Double> = currencyToInr

    private fun result(value: Double, from: String, to: String): Result {
        val rounded = round(value * 100.0) / 100.0
        val display = if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
        return Result(rounded, from, to, "$display $to")
    }

    private fun convertUnit(v: Double, from: String, to: String): Double? {
        if (from == to) return v
        // Temperature is special.
        if (from == "c" && to == "f") return v * 9.0 / 5.0 + 32.0
        if (from == "f" && to == "c") return (v - 32.0) * 5.0 / 9.0
        val toBase = baseFactor(from) ?: return null
        val fromBase = baseFactor(to) ?: return null
        return v * toBase / fromBase
    }

    private fun baseFactor(unit: String): Double? = when (unit) {
        "kg" -> 1.0; "lb" -> 0.453592
        "km" -> 1000.0; "mile" -> 1609.34; "m" -> 1.0; "cm" -> 0.01; "mm" -> 0.001
        "inch" -> 0.0254; "ft" -> 0.3048
        "liter" -> 1.0; "ml" -> 0.001
        else -> null
    }
}
