package com.dailycompanion.app.data.remote

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import com.dailycompanion.app.data.prefs.SettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

data class CityLocation(
    val name: String,
    val admin: String,
    val latitude: Double,
    val longitude: Double
)

data class WeatherInfo(
    val temperature: String,
    val description: String,
    val detail: String,
    val cityName: String,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val fromDeviceLocation: Boolean = false
)

object WeatherService {

    val PRESET_CITIES = listOf(
        CityLocation("北京", "中国", 39.9042, 116.4074),
        CityLocation("上海", "中国", 31.2304, 121.4737),
        CityLocation("广州", "广东", 23.1291, 113.2644),
        CityLocation("深圳", "广东", 22.5431, 114.0579),
        CityLocation("杭州", "浙江", 30.2741, 120.1551),
        CityLocation("成都", "四川", 30.5728, 104.0668),
        CityLocation("武汉", "湖北", 30.5928, 114.3055),
        CityLocation("南京", "江苏", 32.0603, 118.7969),
        CityLocation("西安", "陕西", 34.3416, 108.9398),
        CityLocation("重庆", "中国", 29.5630, 106.5516)
    )

    suspend fun fetchCurrentWeather(
        context: Context,
        settings: SettingsState
    ): Result<WeatherInfo> = withContext(Dispatchers.IO) {
        runCatching {
            var lat = settings.latitude
            var lon = settings.longitude
            var cityLabel = settings.cityName
            var fromDeviceLocation = false

            if (settings.autoLocationEnabled) {
                val deviceLoc = tryGetCoarseLocation(context)
                if (deviceLoc != null) {
                    lat = deviceLoc.first
                    lon = deviceLoc.second
                    // 把实际定位坐标反解成当前城市名，替换默认城市（如北京）
                    cityLabel = resolveCityName(context, lat, lon)
                    fromDeviceLocation = true
                }
            }

            val apiUrl = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=1"

            val responseText = httpGet(apiUrl)
            val root = JSONObject(responseText)
            val current = root.getJSONObject("current")
            val temp = current.optDouble("temperature_2m", Double.NaN)
            val humidity = current.optInt("relative_humidity_2m", -1)
            val code = current.optInt("weather_code", 0)
            val wind = current.optDouble("wind_speed_10m", 0.0)

            var minMaxText = ""
            val daily = root.optJSONObject("daily")
            if (daily != null) {
                val maxArr = daily.optJSONArray("temperature_2m_max")
                val minArr = daily.optJSONArray("temperature_2m_min")
                if (maxArr != null && minArr != null && maxArr.length() > 0 && minArr.length() > 0) {
                    val minT = minArr.optDouble(0)
                    val maxT = maxArr.optDouble(0)
                    minMaxText = "${minT.toInt()}°~${maxT.toInt()}°C"
                }
            }

            val tempStr = if (temp.isNaN()) "--" else "${temp.toInt()}°C"
            val desc = mapWeatherCode(code)
            val detailParts = mutableListOf<String>()
            if (minMaxText.isNotBlank()) detailParts.add("今日 $minMaxText")
            if (humidity >= 0) detailParts.add("湿度 $humidity%")
            detailParts.add("风速 ${wind.toInt()}km/h")

            WeatherInfo(
                temperature = tempStr,
                description = desc,
                detail = detailParts.joinToString(" · "),
                cityName = cityLabel,
                latitude = lat,
                longitude = lon,
                fromDeviceLocation = fromDeviceLocation
            )
        }
    }

    suspend fun searchCity(query: String): Result<List<CityLocation>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=zh&format=json"
            val json = JSONObject(httpGet(url))
            val arr = json.optJSONArray("results") ?: return@runCatching emptyList()
            val list = mutableListOf<CityLocation>()
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                list.add(
                    CityLocation(
                        name = item.optString("name", query),
                        admin = listOfNotNull(
                            item.optString("admin1").takeIf { it.isNotBlank() },
                            item.optString("country").takeIf { it.isNotBlank() }
                        ).joinToString(" "),
                        latitude = item.getDouble("latitude"),
                        longitude = item.getDouble("longitude")
                    )
                )
            }
            list
        }
    }

    private suspend fun tryGetCoarseLocation(context: Context): Pair<Double, Double>? {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                LocationManager.GPS_PROVIDER
            )
            val enabledProviders = providers.filter {
                runCatching { lm.isProviderEnabled(it) }.getOrDefault(false)
            }
            if (enabledProviders.isEmpty()) return null

            // 1. 优先使用 10 分钟内的最近已知位置，避免无谓等待
            val now = System.currentTimeMillis()
            for (provider in enabledProviders) {
                @Suppress("MissingPermission")
                val last = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                if (last != null && now - last.time <= 10 * 60 * 1000L) {
                    return last.latitude to last.longitude
                }
            }

            // 2. 主动请求一次当前位置（授权后系统往往还没有 lastKnownLocation）
            val freshProviders = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .filter { it in enabledProviders }
            for (provider in freshProviders) {
                val fresh = requestFreshLocation(context, lm, provider)
                if (fresh != null) return fresh
            }

            // 3. 兜底：使用任意缓存位置
            for (provider in enabledProviders) {
                @Suppress("MissingPermission")
                val last = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                if (last != null) return last.latitude to last.longitude
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun requestFreshLocation(
        context: Context,
        lm: LocationManager,
        provider: String
    ): Pair<Double, Double>? = withTimeoutOrNull(3500L) {
        suspendCancellableCoroutine<Pair<Double, Double>?> { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { runCatching { signal.cancel() } }
            try {
                @Suppress("MissingPermission")
                LocationManagerCompat.getCurrentLocation(
                    lm,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { location: Location? ->
                    if (cont.isActive) {
                        cont.resume(location?.let { it.latitude to it.longitude })
                    }
                }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    /** 坐标反解城市名：优先系统 Geocoder，失败则匹配最近的预设城市，再不行显示"当前位置"。 */
    private fun resolveCityName(context: Context, lat: Double, lon: Double): String {
        val geocoded = runCatching {
            val geocoder = Geocoder(context, Locale.CHINA)
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            addresses?.firstOrNull()?.let { addr ->
                listOfNotNull(addr.locality, addr.subAdminArea, addr.adminArea)
                    .map { it.trim() }
                    .firstOrNull { it.isNotBlank() }
            }
        }.getOrNull()
        if (!geocoded.isNullOrBlank()) {
            return geocoded.removeSuffix("市").ifBlank { geocoded }
        }
        val nearest = PRESET_CITIES.minByOrNull { abs(it.latitude - lat) + abs(it.longitude - lon) }
        return if (nearest != null && abs(nearest.latitude - lat) + abs(nearest.longitude - lon) < 3.0) {
            nearest.name
        } else {
            "当前位置"
        }
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "DailyCompanion-Android/1.0")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: $body")
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    fun mapWeatherCode(code: Int): String = when (code) {
        0 -> "☀️ 晴朗"
        1 -> "🌤️ 大部晴朗"
        2 -> "⛅ 多云"
        3 -> "☁️ 阴天"
        45, 48 -> "🌫️ 有雾"
        51, 53, 55, 56, 57 -> "🌦️ 毛毛雨"
        61, 63 -> "🌧️ 小到中雨"
        65, 66, 67 -> "🌧️ 大雨"
        71, 73, 75, 77 -> "❄️ 降雪"
        80, 81, 82 -> "🌦️ 阵雨"
        85, 86 -> "🌨️ 阵雪"
        95, 96, 99 -> "⛈️ 雷阵雨"
        else -> "🌤️ 晴间多云"
    }
}
