package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyForecastItem
import com.example.model.HourlyForecastItem
import com.example.ui.Formatters
import com.example.ui.HorizonUiState
import com.example.ui.components.LocationPermissionBanner
import com.example.ui.components.WeatherConditionIcon
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WeatherScreen(
    uiState: HorizonUiState,
    onRequestLocation: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val weather = uiState.weatherData
    val location = uiState.locationInfo
    val settings = uiState.settings

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = location?.displayLocation ?: stringResource(R.string.nav_weather),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.activeZoneId.id.replace('_', ' ')} • ${Formatters.formatHourMinute(uiState.activeLocalDateTime, settings.use24HourFormat)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_weather_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.refresh_location),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (!uiState.hasLocationPermission) {
                Spacer(modifier = Modifier.height(14.dp))
                LocationPermissionBanner(onGrantClick = onRequestLocation)
            }

            Spacer(modifier = Modifier.height(16.dp))

            when {
                weather == null && uiState.isWeatherLoading -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.weather_loading),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                weather == null && uiState.weatherError != null -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = uiState.weatherError,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = onRefresh) {
                                Text(stringResource(R.string.weather_error_retry))
                            }
                        }
                    }
                }

                weather != null -> {
                    // Hero Current Weather Card
                    val todayDaily = weather.daily.firstOrNull()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.80f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = Formatters.formatTemperature(
                                            weather.temperatureCelsius,
                                            settings.temperatureUnit
                                        ),
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = weather.condition.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                WeatherConditionIcon(
                                    condition = weather.condition,
                                    isDay = weather.isDay,
                                    size = 64.dp
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${stringResource(R.string.weather_feels_like)} ${
                                        Formatters.formatTemperature(
                                            weather.feelsLikeCelsius,
                                            settings.temperatureUnit
                                        )
                                    }",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (todayDaily != null) {
                                    Text(
                                        text = "H: ${
                                            Formatters.formatTemperature(
                                                todayDaily.maxTempCelsius,
                                                settings.temperatureUnit,
                                                includeUnit = false
                                            )
                                        }  L: ${
                                            Formatters.formatTemperature(
                                                todayDaily.minTempCelsius,
                                                settings.temperatureUnit,
                                                includeUnit = false
                                            )
                                        }",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Atmospheric Metrics Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WeatherMetricTile(
                            icon = Icons.Rounded.WaterDrop,
                            label = stringResource(R.string.weather_humidity),
                            value = "${weather.humidityPercent}%",
                            modifier = Modifier.weight(1f)
                        )
                        WeatherMetricTile(
                            icon = Icons.Rounded.Air,
                            label = stringResource(R.string.weather_wind),
                            value = Formatters.formatWind(weather.windSpeedKmh, settings.windUnit),
                            modifier = Modifier.weight(1f)
                        )
                        WeatherMetricTile(
                            icon = Icons.Rounded.Compress,
                            label = stringResource(R.string.weather_pressure),
                            value = "${weather.pressureHpa.toInt()} hPa",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Sunrise & Sunset Card
                    val sunrise = todayDaily?.sunriseIso.orEmpty()
                    val sunset = todayDaily?.sunsetIso.orEmpty()
                    if (sunrise.isNotBlank() && sunset.isNotBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WbTwilight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.weather_sunrise),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = Formatters.formatIsoTime(sunrise, settings.use24HourFormat),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = stringResource(R.string.weather_sunset),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Formatters.formatIsoTime(sunset, settings.use24HourFormat),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Hourly Outlook
                    val currentLocalTime = uiState.activeLocalDateTime.toLocalDateTime()
                    val upcomingHourly = weather.hourly.filter { item ->
                        runCatching {
                            !LocalDateTime.parse(item.isoTime).isBefore(currentLocalTime.minusHours(1))
                        }.getOrDefault(true)
                    }.take(24)

                    if (upcomingHourly.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        SectionTitle(stringResource(R.string.weather_hourly))
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(upcomingHourly, key = { it.isoTime }) { item ->
                                HourlyCard(
                                    item = item,
                                    use24Hour = settings.use24HourFormat,
                                    tempUnit = settings.temperatureUnit
                                )
                            }
                        }
                    }

                    // 7-Day Forecast
                    if (weather.daily.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))
                        SectionTitle(stringResource(R.string.weather_weekly))
                        Spacer(modifier = Modifier.height(10.dp))
                        val weekMin = weather.daily.minOf { it.minTempCelsius }
                        val weekMax = weather.daily.maxOf { it.maxTempCelsius }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                weather.daily.forEachIndexed { index, day ->
                                    DailyRow(
                                        item = day,
                                        isToday = index == 0,
                                        weekMin = weekMin,
                                        weekMax = weekMax,
                                        tempUnit = settings.temperatureUnit
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun WeatherMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HourlyCard(
    item: HourlyForecastItem,
    use24Hour: Boolean,
    tempUnit: com.example.model.TemperatureUnit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = Formatters.formatIsoHourShort(item.isoTime, use24Hour),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WeatherConditionIcon(
                condition = item.condition,
                isDay = item.isDay,
                size = 24.dp
            )
            Text(
                text = Formatters.formatTemperature(item.temperatureCelsius, tempUnit, includeUnit = false),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun DailyRow(
    item: DailyForecastItem,
    isToday: Boolean,
    weekMin: Double,
    weekMax: Double,
    tempUnit: com.example.model.TemperatureUnit
) {
    val dayLabel = if (isToday) {
        stringResource(R.string.calendar_today)
    } else {
        runCatching {
            LocalDate.parse(item.isoDate)
                .format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        }.getOrElse { item.isoDate }
    }

    val span = (weekMax - weekMin).coerceAtLeast(1.0)
    val startFraction = ((item.minTempCelsius - weekMin) / span).toFloat().coerceIn(0f, 1f)
    val endFraction = ((item.maxTempCelsius - weekMin) / span).toFloat().coerceIn(startFraction, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dayLabel,
            style = MaterialTheme.typography.titleSmall,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(56.dp)
        )
        WeatherConditionIcon(
            condition = item.condition,
            isDay = true,
            size = 22.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (item.precipitationProbability >= 15) "${item.precipitationProbability}%" else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.width(34.dp)
        )
        Text(
            text = Formatters.formatTemperature(item.minTempCelsius, tempUnit, includeUnit = false),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(34.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (startFraction > 0f) {
                    Spacer(modifier = Modifier.weight(startFraction))
                }
                Box(
                    modifier = Modifier
                        .weight((endFraction - startFraction).coerceAtLeast(0.08f))
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                if (1f - endFraction > 0f) {
                    Spacer(modifier = Modifier.weight((1f - endFraction).coerceAtLeast(0.001f)))
                }
            }
        }
        Text(
            text = Formatters.formatTemperature(item.maxTempCelsius, tempUnit, includeUnit = false),
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
