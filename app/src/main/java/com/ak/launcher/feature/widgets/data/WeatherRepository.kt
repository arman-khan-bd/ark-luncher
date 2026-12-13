package com.ak.launcher.feature.widgets.data

import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.system.DeviceActionController
import com.ak.launcher.core.system.LocateResult
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface WeatherUiState {
    data object Unconfigured : WeatherUiState
    data object Loading : WeatherUiState
    data class Ready(
        val locationLabel: String,
        val temperatureC: Double,
        val windKmh: Double,
        val condition: String,
        val updatedAtEpochMs: Long,
    ) : WeatherUiState

    data class Error(val message: String) : WeatherUiState
}

@Singleton
class WeatherRepository @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val actionController: DeviceActionController,
) {
    private val _state = MutableStateFlow<WeatherUiState>(WeatherUiState.Unconfigured)
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    suspend fun refreshWeather() {
        val prefs = preferencesManager.preferencesFlow.first()
        val gps = actionController.readLastKnownLocation()
        val target: Triple<Double, Double, String>? = when (gps) {
            is LocateResult.Coordinates -> Triple(gps.lat, gps.lon, "GPS FIX")
            else -> if (prefs.weatherLat != null && prefs.weatherLon != null) {
                Triple(prefs.weatherLat, prefs.weatherLon, prefs.weatherCityLabel ?: "SAVED LOC")
            } else {
                null
            }
        }

        if (target == null) {
            _state.value = WeatherUiState.Unconfigured
            return
        }

        _state.value = WeatherUiState.Loading
        _state.value = fetchOpenMeteo(target.first, target.second, target.third)
    }

    suspend fun setCityAndRefresh(cityQuery: String): Boolean {
        val clean = cityQuery.trim()
        if (clean.isEmpty()) return false
        _state.value = WeatherUiState.Loading
        val resolved = geocodeCity(clean)
        if (resolved == null) {
            _state.value = WeatherUiState.Error("City not found or offline")
            return false
        }
        preferencesManager.setWeatherLocation(resolved.first, resolved.second, resolved.third)
        _state.value = fetchOpenMeteo(resolved.first, resolved.second, resolved.third)
        return true
    }

    private suspend fun geocodeCity(query: String): Triple<Double, Double, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            try {
                if (conn.responseCode != 200) return@withContext null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val results = root.optJSONArray("results") ?: return@withContext null
                if (results.length() == 0) return@withContext null
                val first = results.getJSONObject(0)
                val name = first.optString("name", query).uppercase(Locale.US)
                Triple(first.getDouble("latitude"), first.getDouble("longitude"), name)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private suspend fun fetchOpenMeteo(lat: Double, lon: Double, label: String): WeatherUiState =
        withContext(Dispatchers.IO) {
            runCatching {
                val urlStr = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,wind_speed_10m",
                    lat,
                    lon,
                )
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                try {
                    if (conn.responseCode != 200) {
                        return@withContext WeatherUiState.Error("HTTP ${conn.responseCode}")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val current = JSONObject(body).getJSONObject("current")
                    val temp = current.getDouble("temperature_2m")
                    val wind = current.getDouble("wind_speed_10m")
                    val code = current.getInt("weather_code")
                    WeatherUiState.Ready(
                        locationLabel = label,
                        temperatureC = temp,
                        windKmh = wind,
                        condition = mapWeatherCode(code),
                        updatedAtEpochMs = System.currentTimeMillis(),
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrElse { err ->
                WeatherUiState.Error(err.message ?: "Offline")
            }
        }

    private fun mapWeatherCode(code: Int): String = when (code) {
        0 -> "CLEAR"
        in 1..3 -> "CLOUDY"
        45, 48 -> "FOG"
        in 51..67, in 80..82 -> "RAIN"
        in 71..77, 85, 86 -> "SNOW"
        in 95..99 -> "STORM"
        else -> "CODE $code"
    }
}
