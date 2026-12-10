package com.cvs.launch.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {

    fun time(millis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

    fun date(millis: Long = System.currentTimeMillis(), language: String = "tr"): String {
        val locale = if (language == "de") Locale.GERMAN else Locale("tr", "TR")
        return SimpleDateFormat("dd.MM.yyyy HH:mm", locale).format(Date(millis))
    }

    fun dateShort(millis: Long): String {
        if (millis <= 0L) return "—"
        return SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun speed(speedKmh: Int): String = speedKmh.coerceIn(0, 999).toString()

    fun temperature(tempC: Double): String = String.format(Locale.getDefault(), "%.0f°", tempC)

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(1).uppercase(Locale.getDefault())
            else -> (parts[0].take(1) + parts.last().take(1)).uppercase(Locale.getDefault())
        }
    }

    fun bearingDirection(bearing: Float): String {
        if (bearing.isNaN()) return "N"
        val normalized = ((bearing % 360f) + 360f) % 360f
        return when {
            normalized < 22.5f || normalized >= 337.5f -> "N"
            normalized < 67.5f -> "NE"
            normalized < 112.5f -> "E"
            normalized < 157.5f -> "SE"
            normalized < 202.5f -> "S"
            normalized < 247.5f -> "SW"
            normalized < 292.5f -> "W"
            else -> "NW"
        }
    }

    fun apkSize(bytes: Long): String {
        if (bytes <= 0) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.getDefault(), "%.1f MB", mb)
    }
}
