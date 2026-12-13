package com.example.browser

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WeatherSnapshot(
    val temperatureC: Double,
    val windSpeedKmh: Double,
    val conditionLabel: String
)

object SearchEngineHelper {
    const val HOMEPAGE_URL = "nimact://home"
    const val PRIVATE_HOME_URL = "nimact://private"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    fun isInternalPage(url: String): Boolean =
        url.isBlank() || url.startsWith("nimact://")

    fun resolveInputToUrl(
        rawInput: String,
        engineKey: String,
        customSearchTemplate: String = ""
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return HOMEPAGE_URL
        if (trimmed.startsWith("nimact://") || trimmed == "about:blank") return trimmed

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }

        // Check if input looks like a domain, localhost, or IPv4 address (no spaces)
        val noSpaces = !trimmed.contains(" ")
        val ipv4Regex = Regex("""^\d{1,3}(\.\d{1,3}){3}(:\d+)?(/.*)?$""")
        val localhostRegex = Regex("""^localhost(:\d+)?(/.*)?$""", RegexOption.IGNORE_CASE)
        val domainRegex = Regex("""^[a-zA-Z0-9-]+(\.[a-zA-Z0-9-]+)+(:\d+)?(/.*)?$""")

        if (noSpaces && (ipv4Regex.matches(trimmed) || localhostRegex.matches(trimmed) || domainRegex.matches(trimmed))) {
            val scheme = if (localhostRegex.matches(trimmed) || ipv4Regex.matches(trimmed)) "http://" else "https://"
            return "$scheme$trimmed"
        }

        val encoded = Uri.encode(trimmed)
        return when (engineKey.lowercase()) {
            "bing" -> "https://www.bing.com/search?q=$encoded"
            "yahoo" -> "https://search.yahoo.com/search?p=$encoded"
            "duckduckgo" -> "https://duckduckgo.com/?q=$encoded"
            "custom" -> {
                val template = customSearchTemplate.trim()
                if (template.contains("%s")) template.replace("%s", encoded)
                else if (template.startsWith("http")) "$template$encoded"
                else "https://www.google.com/search?q=$encoded"
            }
            else -> "https://www.google.com/search?q=$encoded"
        }
    }

    fun getEngineDisplayName(engineKey: String): String = when (engineKey.lowercase()) {
        "bing" -> "Bing"
        "yahoo" -> "Yahoo"
        "duckduckgo" -> "DuckDuckGo"
        "custom" -> "Custom"
        else -> "Google"
    }

    suspend fun fetchLiveSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        return@withContext try {
            val url = "https://suggestqueries.google.com/complete/search?client=firefox&q=${Uri.encode(trimmed)}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "NIMACT-Browser/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string().orEmpty()
                val arr = JSONArray(body)
                if (arr.length() >= 2) {
                    val suggestions = arr.getJSONArray(1)
                    buildList {
                        for (i in 0 until minOf(suggestions.length(), 6)) {
                            add(suggestions.getString(i))
                        }
                    }
                } else emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchWeather(latitude: Double = 37.7749, longitude: Double = -122.4194): WeatherSnapshot? =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code,wind_speed_10m"
                val request = Request.Builder().url(url).build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val json = JSONObject(response.body?.string().orEmpty())
                    val current = json.getJSONObject("current")
                    val temp = current.getDouble("temperature_2m")
                    val wind = current.getDouble("wind_speed_10m")
                    val code = current.getInt("weather_code")
                    WeatherSnapshot(
                        temperatureC = temp,
                        windSpeedKmh = wind,
                        conditionLabel = weatherCodeToLabel(code)
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55, 61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }
}
