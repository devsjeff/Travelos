// Live weather for a place from Open-Meteo (free, no key).
package com.travelos.india.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun fetch(url: String): JSONObject {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 6000
    connection.readTimeout = 6000
    return try {
        JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }
}

private fun label(code: Int) = when (code) {
    0 -> "Clear sky"
    1, 2 -> "Partly cloudy"
    3 -> "Cloudy"
    45, 48 -> "Foggy"
    in 51..67 -> "Rain"
    in 71..77 -> "Snow"
    in 80..82 -> "Showers"
    in 95..99 -> "Thunderstorm"
    else -> "Check local forecast"
}

private fun plain(region: String) = region.lowercase().replace("&", "and").trim()

/** Many Indian places share a name, so a search result counts only when its state matches. */
fun sameState(found: String, wanted: String): Boolean {
    val a = plain(found)
    val b = plain(wanted)
    return a.isNotEmpty() && b.isNotEmpty() && (a.contains(b) || b.contains(a))
}

/** "24°C · Clear sky", or null when the place cannot be found in that state. */
suspend fun weatherFor(place: String, state: String): String? = withContext(Dispatchers.IO) {
    runCatching {
        val name = URLEncoder.encode(place, "UTF-8")
        val results = fetch("https://geocoding-api.open-meteo.com/v1/search?name=$name&count=20&language=en&countryCode=IN")
            .getJSONArray("results")
        val hit = (0 until results.length()).map { results.getJSONObject(it) }.first { sameState(it.optString("admin1"), state) }
        val now = fetch(
            "https://api.open-meteo.com/v1/forecast?latitude=${hit.getDouble("latitude")}&longitude=${hit.getDouble("longitude")}&current=temperature_2m,weather_code",
        ).getJSONObject("current")
        "${now.getDouble("temperature_2m").roundToInt()}°C · ${label(now.getInt("weather_code"))}"
    }.getOrNull()
}
