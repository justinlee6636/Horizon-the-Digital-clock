package com.example.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.model.DailyForecastItem
import com.example.model.HourlyForecastItem
import com.example.model.LocationInfo
import com.example.model.LocationSource
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.coroutines.resume

sealed class HorizonDataResult {
    data class Success(
        val location: LocationInfo,
        val weather: WeatherData
    ) : HorizonDataResult()

    data class Error(
        val message: String,
        val location: LocationInfo?
    ) : HorizonDataResult()
}

class HorizonRepository(
    private val context: Context,
    private val api: WeatherApiService,
    val locationTracker: LocationTracker
) {

    suspend fun fetchWeatherAndLocation(overrideCoordinates: Coordinates? = null): HorizonDataResult =
        withContext(Dispatchers.IO) {
            val coords = overrideCoordinates ?: locationTracker.getCurrentCoordinates()
            if (coords == null) {
                val deviceZone = ZoneId.systemDefault()
                val now = ZonedDateTime.now(deviceZone)
                val fallbackLocation = LocationInfo(
                    latitude = 0.0,
                    longitude = 0.0,
                    cityName = deviceZone.id.substringAfterLast('/').replace('_', ' '),
                    countryName = Locale.getDefault().displayCountry.ifBlank { "Local Time" },
                    countryCode = Locale.getDefault().country,
                    timezoneId = deviceZone.id,
                    timezoneAbbreviation = deviceZone.rules.getOffset(now.toInstant()).id,
                    utcOffsetSeconds = deviceZone.rules.getOffset(now.toInstant()).totalSeconds,
                    source = LocationSource.DEVICE_DEFAULT
                )
                return@withContext HorizonDataResult.Error(
                    message = "Location permission required for automatic country timezone & local weather.",
                    location = fallbackLocation
                )
            }

            return@withContext runCatching {
                val forecast = api.getForecast(
                    latitude = coords.latitude,
                    longitude = coords.longitude
                )
                val place = resolvePlaceName(coords.latitude, coords.longitude)
                val zoneId = runCatching { ZoneId.of(forecast.timezone) }
                    .getOrElse { ZoneId.systemDefault() }
                val fallbackCity = zoneId.id.substringAfterLast('/').replace('_', ' ')

                val locationInfo = LocationInfo(
                    latitude = coords.latitude,
                    longitude = coords.longitude,
                    cityName = place.city.ifBlank { fallbackCity },
                    countryName = place.country,
                    countryCode = place.countryCode,
                    timezoneId = zoneId.id,
                    timezoneAbbreviation = forecast.timezoneAbbreviation,
                    utcOffsetSeconds = forecast.utcOffsetSeconds,
                    source = LocationSource.GPS_LOCATION,
                    placeHint = place.placeHint
                )

                val current = forecast.current
                val hourlyDto = forecast.hourly
                val dailyDto = forecast.daily

                val hourlyItems = if (hourlyDto != null) {
                    val count = minOf(
                        hourlyDto.time.size,
                        hourlyDto.temperature2m.size,
                        hourlyDto.weatherCode.size
                    )
                    (0 until count).map { idx ->
                        HourlyForecastItem(
                            isoTime = hourlyDto.time[idx],
                            temperatureCelsius = hourlyDto.temperature2m[idx],
                            condition = WeatherCondition.fromWmoCode(hourlyDto.weatherCode[idx]),
                            isDay = hourlyDto.isDay.getOrNull(idx) == 1
                        )
                    }
                } else emptyList()

                val dailyItems = if (dailyDto != null) {
                    val count = minOf(
                        dailyDto.time.size,
                        dailyDto.weatherCode.size,
                        dailyDto.temperature2mMax.size,
                        dailyDto.temperature2mMin.size
                    )
                    (0 until count).map { idx ->
                        DailyForecastItem(
                            isoDate = dailyDto.time[idx],
                            condition = WeatherCondition.fromWmoCode(dailyDto.weatherCode[idx]),
                            maxTempCelsius = dailyDto.temperature2mMax[idx],
                            minTempCelsius = dailyDto.temperature2mMin[idx],
                            sunriseIso = dailyDto.sunrise.getOrElse(idx) { "" },
                            sunsetIso = dailyDto.sunset.getOrElse(idx) { "" },
                            precipitationProbability = dailyDto.precipitationProbabilityMax.getOrElse(idx) { 0 }
                        )
                    }
                } else emptyList()

                val weatherData = WeatherData(
                    temperatureCelsius = current?.temperature2m ?: 0.0,
                    feelsLikeCelsius = current?.apparentTemperature ?: 0.0,
                    humidityPercent = current?.relativeHumidity2m ?: 0,
                    windSpeedKmh = current?.windSpeed10m ?: 0.0,
                    pressureHpa = current?.surfacePressure ?: 1013.0,
                    isDay = current?.isDay == 1,
                    condition = WeatherCondition.fromWmoCode(current?.weatherCode ?: 0),
                    hourly = hourlyItems,
                    daily = dailyItems,
                    updatedAtEpochMillis = System.currentTimeMillis()
                )

                HorizonDataResult.Success(
                    location = locationInfo,
                    weather = weatherData
                )
            }.getOrElse { err ->
                HorizonDataResult.Error(
                    message = err.localizedMessage ?: "Unable to fetch weather right now.",
                    location = null
                )
            }
        }

    private data class ResolvedPlace(
        val city: String,
        val country: String,
        val countryCode: String,
        val placeHint: String = ""
    )

    private suspend fun resolvePlaceName(lat: Double, lon: Double): ResolvedPlace {
        val geocoderPlace = resolveViaAndroidGeocoder(lat, lon)
        if (geocoderPlace != null && (geocoderPlace.city.isNotBlank() || geocoderPlace.country.isNotBlank())) {
            return geocoderPlace
        }
        return runCatching {
            val url =
                "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=en"
            val res = api.reverseGeocode(url)
            ResolvedPlace(
                city = res.city?.takeIf { it.isNotBlank() }
                    ?: res.locality?.takeIf { it.isNotBlank() }
                    ?: res.principalSubdivision.orEmpty(),
                country = res.countryName.orEmpty(),
                countryCode = res.countryCode.orEmpty(),
                placeHint = res.locality.orEmpty()
            )
        }.getOrElse {
            ResolvedPlace(city = "", country = "", countryCode = "")
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveViaAndroidGeocoder(lat: Double, lon: Double): ResolvedPlace? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        val addr = addresses.firstOrNull()
                        if (cont.isActive) {
                            cont.resume(addr?.toResolvedPlace())
                        }
                    }

                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(null)
                    }
                })
            }
        } else {
            runCatching {
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()?.toResolvedPlace()
            }.getOrNull()
        }
    }

    private fun Address.toResolvedPlace(): ResolvedPlace {
        val city = locality ?: subAdminArea ?: adminArea ?: ""
        val hint = listOfNotNull(featureName, premises, thoroughfare, subLocality)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        return ResolvedPlace(
            city = city,
            country = countryName ?: "",
            countryCode = countryCode ?: "",
            placeHint = hint
        )
    }
}
