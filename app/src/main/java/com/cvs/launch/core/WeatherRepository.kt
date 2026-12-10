package com.cvs.launch.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class WeatherData(
    val tempC: Double,
    val code: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

object WeatherRepository {

    suspend fun fetch(latitude: Double, longitude: Double): WeatherData? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast?latitude=" +
                    String.format(Locale.US, "%.4f", latitude) +
                    "&longitude=" + String.format(Locale.US, "%.4f", longitude) +
                    "&current=temperature_2m,weather_code&timezone=auto"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 12_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CVS-Launcher")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val current = JSONObject(body).getJSONObject("current")
                WeatherData(
                    tempC = current.getDouble("temperature_2m"),
                    code = current.getInt("weather_code")
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
