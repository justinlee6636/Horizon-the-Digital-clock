package com.example.model

import java.time.ZoneId

enum class LocationSource {
    GPS_LOCATION,
    DEVICE_DEFAULT
}

data class LocationInfo(
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val countryName: String,
    val countryCode: String,
    val timezoneId: String,
    val timezoneAbbreviation: String,
    val utcOffsetSeconds: Int,
    val source: LocationSource,
    val placeHint: String = ""
) {
    val zoneId: ZoneId
        get() = runCatching { ZoneId.of(timezoneId) }.getOrElse { ZoneId.systemDefault() }

    val displayLocation: String
        get() = listOf(cityName, countryName)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { "Current Location" }
}
