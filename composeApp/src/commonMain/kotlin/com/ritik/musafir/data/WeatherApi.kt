package com.ritik.musafir.data

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable

data class DayWeather(
    val date: String,
    val code: Int,
    val maxC: Double,
    val minC: Double,
    val rainMm: Double,
    val snowCm: Double,
) {
    val emoji: String
        get() = when (code) {
            0 -> "☀️"
            1, 2 -> "🌤️"
            3 -> "☁️"
            45, 48 -> "🌫️"
            in 51..67, in 80..82 -> "🌧️"
            in 71..77, 85, 86 -> "🌨️"
            in 95..99 -> "⛈️"
            else -> "🌥️"
        }

    /** Short day label from "2026-12-23". */
    val label: String get() = date.takeLast(5).let { "${it.takeLast(2)}/${it.take(2)}" }
}

/** A weather warning worth showing before a hill trip. */
data class WeatherAlert(val date: String, val text: String)

/** 3-day forecast from Open-Meteo (free, no key). */
class WeatherApi {
    @Serializable
    private data class Response(val daily: Daily? = null)

    @Serializable
    private data class Daily(
        val time: List<String> = emptyList(),
        val weather_code: List<Int?> = emptyList(),
        val temperature_2m_max: List<Double?> = emptyList(),
        val temperature_2m_min: List<Double?> = emptyList(),
        val precipitation_sum: List<Double?> = emptyList(),
        val snowfall_sum: List<Double?> = emptyList(),
    )

    suspend fun forecast(lat: Double, lng: Double, days: Int = 3): List<DayWeather> = try {
        val r = SharedHttp.get(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,snowfall_sum" +
                "&timezone=Asia%2FKolkata&forecast_days=$days",
        )
        if (!r.status.isSuccess()) emptyList()
        else {
            val d = r.body<Response>().daily
            d?.time?.indices?.map { i ->
                DayWeather(
                    date = d.time[i],
                    code = d.weather_code.getOrNull(i) ?: 0,
                    maxC = d.temperature_2m_max.getOrNull(i) ?: 0.0,
                    minC = d.temperature_2m_min.getOrNull(i) ?: 0.0,
                    rainMm = d.precipitation_sum.getOrNull(i) ?: 0.0,
                    snowCm = d.snowfall_sum.getOrNull(i) ?: 0.0,
                )
            }.orEmpty()
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        emptyList()
    }

    companion object {
        /** Thresholds chosen for mountain roads: heavy rain brings landslides, snow shuts passes. */
        fun alerts(days: List<DayWeather>): List<WeatherAlert> = days.mapNotNull { d ->
            when {
                d.snowCm >= 5 -> WeatherAlert(d.date, "Snow ${d.snowCm.toInt()} cm expected on ${d.label}: high roads and passes may close")
                d.rainMm >= 50 -> WeatherAlert(d.date, "Heavy rain (${d.rainMm.toInt()} mm) on ${d.label}: landslide risk on hill roads")
                d.code in 95..99 -> WeatherAlert(d.date, "Thunderstorms on ${d.label}: start treks early, avoid ridges in the afternoon")
                d.minC <= -10 -> WeatherAlert(d.date, "Severe cold on ${d.label} (${d.minC.toInt()}°C): black ice likely on roads")
                else -> null
            }
        }
    }
}
