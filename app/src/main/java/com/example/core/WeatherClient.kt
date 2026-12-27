package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WeatherSnapshot(
    val locationLabel: String = "Dhaka",
    val tempC: Int = 0,
    val feelsLikeC: Int = 0,
    val humidityPercent: Int = 0,
    val windKmh: Int = 0,
    val conditionEn: String = "Checking…",
    val conditionBn: String = "যাচাই হচ্ছে…",
    val highC: Int = 0,
    val lowC: Int = 0,
    val isLoaded: Boolean = false
)

class WeatherClient(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    @SuppressLint("MissingPermission")
    suspend fun fetchLiveWeather(cityQuery: String? = null): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        try {
            val (lat, lon, resolvedCity) = if (!cityQuery.isNullOrBlank()) {
                geocodeCity(cityQuery.trim())
            } else {
                resolveDeviceCoords()
            }

            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=1"

            val request = Request.Builder().url(url).get().build()
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful || body.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Weather HTTP ${response.code}"))
                }
                val root = JSONObject(body)
                val current = root.getJSONObject("current")
                val daily = root.optJSONObject("daily")

                val temp = current.optDouble("temperature_2m", 0.0).toInt()
                val feels = current.optDouble("apparent_temperature", temp.toDouble()).toInt()
                val humidity = current.optInt("relative_humidity_2m", 0)
                val wind = current.optDouble("wind_speed_10m", 0.0).toInt()
                val code = current.optInt("weather_code", 0)
                val high = daily?.optJSONArray("temperature_2m_max")?.optDouble(0)?.toInt() ?: temp
                val low = daily?.optJSONArray("temperature_2m_min")?.optDouble(0)?.toInt() ?: temp
                val (condEn, condBn) = describeWmoCode(code)

                Result.success(
                    WeatherSnapshot(
                        locationLabel = resolvedCity,
                        tempC = temp,
                        feelsLikeC = feels,
                        humidityPercent = humidity,
                        windKmh = wind,
                        conditionEn = condEn,
                        conditionBn = condBn,
                        highC = high,
                        lowC = low,
                        isLoaded = true
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun geocodeCity(city: String): Triple<Double, Double, String> {
        val encoded = URLEncoder.encode(city, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
        http.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful && body.isNotBlank()) {
                val results = JSONObject(body).optJSONArray("results")
                if (results != null && results.length() > 0) {
                    val first = results.getJSONObject(0)
                    return Triple(
                        first.getDouble("latitude"),
                        first.getDouble("longitude"),
                        first.optString("name", city)
                    )
                }
            }
        }
        return Triple(23.8103, 90.4125, city)
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun resolveDeviceCoords(): Triple<Double, Double, String> {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCoarse) {
            try {
                val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                val providers = lm?.getProviders(true).orEmpty()
                val loc = providers.firstNotNullOfOrNull { p ->
                    runCatching { lm?.getLastKnownLocation(p) }.getOrNull()
                }
                if (loc != null) {
                    val cityName = runCatching {
                        Geocoder(context, Locale.getDefault())
                            .getFromLocation(loc.latitude, loc.longitude, 1)
                            ?.firstOrNull()
                            ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
                    }.getOrNull().orEmpty().ifBlank { "Local" }
                    return Triple(loc.latitude, loc.longitude, cityName)
                }
            } catch (_: Exception) {
            }
        }
        return Triple(23.8103, 90.4125, "Dhaka")
    }

    private fun describeWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "Clear Sky" to "পরিষ্কার আকাশ"
        1, 2 -> "Partly Cloudy" to "হালকা মেঘলা"
        3 -> "Overcast" to "মেঘাচ্ছন্ন"
        45, 48 -> "Foggy" to "কুয়াশাচ্ছন্ন"
        51, 53, 55, 56, 57 -> "Drizzle" to "গুঁড়ি গুঁড়ি বৃষ্টি"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Rainy" to "বৃষ্টি"
        71, 73, 75, 77, 85, 86 -> "Snowy" to "তুষারপাত"
        95, 96, 99 -> "Thunderstorm" to "বজ্রসহ বৃষ্টি"
        else -> "Clear" to "স্বাভাবিক আবহাওয়া"
    }
}
