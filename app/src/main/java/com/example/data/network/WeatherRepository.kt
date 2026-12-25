package com.example.data.network

import com.example.data.model.CityOption
import com.example.data.model.DailyForecastPoint
import com.example.data.model.HourlyForecastPoint
import com.example.data.model.WeatherReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class WeatherRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchWeather(
        cityName: String,
        region: String,
        latitude: Double,
        longitude: Double
    ): Result<WeatherReport> = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code,precipitation_probability" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max" +
                "&timezone=auto&forecast_days=7"

            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("Error del servicio meteorológico (HTTP ${response.code})."))
                }
                val root = JSONObject(response.body?.string().orEmpty())
                val current = root.getJSONObject("current")
                val code = current.optInt("weather_code", 0)

                val hourlyObj = root.getJSONObject("hourly")
                val hTimes = hourlyObj.getJSONArray("time")
                val hTemps = hourlyObj.getJSONArray("temperature_2m")
                val hCodes = hourlyObj.getJSONArray("weather_code")
                val hRain = hourlyObj.getJSONArray("precipitation_probability")
                val currentIsoHour = current.optString("time").take(13)
                var startIdx = 0
                for (i in 0 until hTimes.length()) {
                    if (hTimes.getString(i).startsWith(currentIsoHour)) {
                        startIdx = i
                        break
                    }
                }
                val hourlyPoints = mutableListOf<HourlyForecastPoint>()
                for (i in startIdx until minOf(startIdx + 12, hTimes.length())) {
                    val tStr = hTimes.getString(i)
                    val hh = tStr.substringAfter("T", "00:00").take(5)
                    hourlyPoints.add(
                        HourlyForecastPoint(
                            hourLabel = if (i == startIdx) "Ahora" else hh,
                            temperatureC = hTemps.optDouble(i, 0.0),
                            weatherCode = hCodes.optInt(i, 0),
                            precipitationProb = hRain.optInt(i, 0)
                        )
                    )
                }

                val dailyObj = root.getJSONObject("daily")
                val dTimes = dailyObj.getJSONArray("time")
                val dCodes = dailyObj.getJSONArray("weather_code")
                val dMax = dailyObj.getJSONArray("temperature_2m_max")
                val dMin = dailyObj.getJSONArray("temperature_2m_min")
                val dRain = dailyObj.getJSONArray("precipitation_probability_max")
                val dUv = dailyObj.getJSONArray("uv_index_max")

                val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val dayFmt = SimpleDateFormat("EEE", Locale("es", "ES"))
                val dailyPoints = mutableListOf<DailyForecastPoint>()
                for (i in 0 until dTimes.length()) {
                    val dateStr = dTimes.getString(i)
                    val label = if (i == 0) "Hoy" else {
                        val d = try { parser.parse(dateStr) } catch (_: Exception) { null }
                        if (d != null) dayFmt.format(d).replaceFirstChar { it.uppercase() }.trimEnd('.') else dateStr
                    }
                    dailyPoints.add(
                        DailyForecastPoint(
                            dayLabel = label,
                            weatherCode = dCodes.optInt(i, 0),
                            tempMaxC = dMax.optDouble(i, 0.0),
                            tempMinC = dMin.optDouble(i, 0.0),
                            precipitationProb = dRain.optInt(i, 0)
                        )
                    )
                }

                val updatedFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                Result.success(
                    WeatherReport(
                        cityName = cityName,
                        region = region,
                        currentTempC = current.optDouble("temperature_2m", 0.0),
                        apparentTempC = current.optDouble("apparent_temperature", 0.0),
                        windSpeedKmh = current.optDouble("wind_speed_10m", 0.0),
                        humidityPercent = current.optInt("relative_humidity_2m", 0),
                        uvIndex = dUv.optDouble(0, 0.0),
                        weatherCode = code,
                        conditionLabel = wmoCodeToSpanish(code),
                        hourly = hourlyPoints,
                        daily = dailyPoints,
                        updatedTimeLabel = updatedFmt.format(Date())
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchCities(query: String): List<CityOption> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=es&format=json"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val root = JSONObject(response.body?.string().orEmpty())
                val arr = root.optJSONArray("results") ?: return@withContext emptyList()
                val out = mutableListOf<CityOption>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val admin = obj.optString("admin1").takeIf { it.isNotBlank() }
                    val country = obj.optString("country").takeIf { it.isNotBlank() }
                    val region = listOfNotNull(admin, country).joinToString(", ")
                    out.add(
                        CityOption(
                            name = obj.optString("name"),
                            region = region,
                            latitude = obj.optDouble("latitude", 40.4168),
                            longitude = obj.optDouble("longitude", -3.7038)
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        fun wmoCodeToSpanish(code: Int): String = when (code) {
            0 -> "Despejado"
            1 -> "Mayormente despejado"
            2 -> "Parcialmente nublado"
            3 -> "Nublado"
            45, 48 -> "Niebla"
            51, 53, 55 -> "Llovizna"
            56, 57 -> "Llovizna helada"
            61 -> "Lluvia ligera"
            63 -> "Lluvia moderada"
            65 -> "Lluvia fuerte"
            71, 73, 75, 77 -> "Nieve"
            80, 81, 82 -> "Chubascos"
            85, 86 -> "Chubascos de nieve"
            95, 96, 99 -> "Tormenta"
            else -> "Variable"
        }
    }
}
