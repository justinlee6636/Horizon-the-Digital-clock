package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LocationSource
import com.example.ui.Formatters
import com.example.ui.HorizonTab
import com.example.ui.HorizonUiState
import com.example.ui.components.LocationPermissionBanner
import com.example.ui.components.WeatherConditionIcon
import com.example.ui.theme.OutfitFontFamily
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun ClockScreen(
    uiState: HorizonUiState,
    onEnterAod: () -> Unit,
    onToggleLandscapeFullscreen: () -> Unit,
    onNavigateTab: (HorizonTab) -> Unit,
    onRequestLocation: () -> Unit,
    onRefreshLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLandscape = maxWidth > maxHeight && maxWidth >= 520.dp

        if (isWideLandscape) {
            LandscapeDeskClockLayout(
                uiState = uiState,
                onEnterAod = onEnterAod,
                onToggleLandscapeFullscreen = onToggleLandscapeFullscreen,
                onNavigateTab = onNavigateTab,
                onRefreshLocation = onRefreshLocation
            )
        } else {
            PortraitClockLayout(
                uiState = uiState,
                onEnterAod = onEnterAod,
                onToggleLandscapeFullscreen = onToggleLandscapeFullscreen,
                onNavigateTab = onNavigateTab,
                onRequestLocation = onRequestLocation,
                onRefreshLocation = onRefreshLocation
            )
        }
    }
}

@Composable
private fun PortraitClockLayout(
    uiState: HorizonUiState,
    onEnterAod: () -> Unit,
    onToggleLandscapeFullscreen: () -> Unit,
    onNavigateTab: (HorizonTab) -> Unit,
    onRequestLocation: () -> Unit,
    onRefreshLocation: () -> Unit
) {
    val localDateTime = uiState.activeLocalDateTime
    val location = uiState.locationInfo
    val weather = uiState.weatherData
    val settings = uiState.settings

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Top Header: Location pill + Refresh + Fullscreen Landscape + Always-On
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (location?.source == LocationSource.GPS_LOCATION && settings.autoLocationTimezone) {
                                Icons.Rounded.Public
                            } else {
                                Icons.Rounded.LocationOn
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = location?.displayLocation
                                ?: uiState.activeZoneId.id.substringAfterLast('/').replace('_', ' '),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshLocation,
                        modifier = Modifier.testTag("clock_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.refresh_location),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleLandscapeFullscreen,
                        modifier = Modifier.testTag("landscape_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isLandscapeFullscreen) {
                                Icons.Rounded.FullscreenExit
                            } else {
                                Icons.Rounded.Fullscreen
                            },
                            contentDescription = stringResource(R.string.fullscreen_landscape_button),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    FilledTonalButton(
                        onClick = onEnterAod,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("enter_aod_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.aod_enter_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                        )
                    }
                }
            }

            if (!uiState.hasLocationPermission) {
                Spacer(modifier = Modifier.height(12.dp))
                LocationPermissionBanner(onGrantClick = onRequestLocation)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Hero Orbital Clock Face
            OrbitalClockFace(
                uiState = uiState,
                ringSize = 276.dp,
                hourFontSize = 66
            )

            AnimatedVisibility(
                visible = uiState.isCharging && uiState.batteryPercent != null,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut()
            ) {
                uiState.batteryPercent?.let { pct ->
                    ChargingStatusPill(
                        batteryPercent = pct,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Home vs Local Country Travel Comparison Card
            AnimatedVisibility(
                visible = uiState.isDifferentFromHome,
                enter = fadeIn() + slideInVertically { it / 4 },
                exit = fadeOut()
            ) {
                HomeComparisonCard(uiState = uiState)
            }

            // Quick Bento Row: Live Weather Card + Calendar Day Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WeatherSummaryCard(
                    uiState = uiState,
                    onClick = { onNavigateTab(HorizonTab.WEATHER) },
                    modifier = Modifier.weight(1f)
                )
                CalendarSummaryCard(
                    uiState = uiState,
                    onClick = { onNavigateTab(HorizonTab.CALENDAR) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LandscapeDeskClockLayout(
    uiState: HorizonUiState,
    onEnterAod: () -> Unit,
    onToggleLandscapeFullscreen: () -> Unit,
    onNavigateTab: (HorizonTab) -> Unit,
    onRefreshLocation: () -> Unit
) {
    val location = uiState.locationInfo
    val settings = uiState.settings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 18.dp)
    ) {
        // Top minimal controls bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (location?.source == LocationSource.GPS_LOCATION && settings.autoLocationTimezone) {
                                Icons.Rounded.Public
                            } else {
                                Icons.Rounded.LocationOn
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = location?.displayLocation
                                ?: uiState.activeZoneId.id.substringAfterLast('/').replace('_', ' '),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (uiState.isCharging && uiState.batteryPercent != null) {
                    ChargingStatusPill(batteryPercent = uiState.batteryPercent)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefreshLocation,
                    modifier = Modifier.testTag("clock_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.refresh_location),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                FilledTonalButton(
                    onClick = onEnterAod,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("enter_aod_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.aod_enter_button),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onToggleLandscapeFullscreen,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("landscape_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isLandscapeFullscreen) {
                            Icons.Rounded.FullscreenExit
                        } else {
                            Icons.Rounded.Fullscreen
                        },
                        contentDescription = stringResource(R.string.exit_landscape_fullscreen),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (uiState.isLandscapeFullscreen) {
                            stringResource(R.string.exit_landscape_fullscreen)
                        } else {
                            stringResource(R.string.fullscreen_landscape_button)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                    )
                }
            }
        }

        // Side-by-side Desk Clock & Info Cards
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                OrbitalClockFace(
                    uiState = uiState,
                    ringSize = 250.dp,
                    hourFontSize = 62
                )
            }

            Column(
                modifier = Modifier
                    .weight(0.9f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.isDifferentFromHome) {
                    HomeComparisonCard(uiState = uiState)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WeatherSummaryCard(
                        uiState = uiState,
                        onClick = { onNavigateTab(HorizonTab.WEATHER) },
                        modifier = Modifier.weight(1f)
                    )
                    CalendarSummaryCard(
                        uiState = uiState,
                        onClick = { onNavigateTab(HorizonTab.CALENDAR) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun OrbitalClockFace(
    uiState: HorizonUiState,
    ringSize: Dp,
    hourFontSize: Int
) {
    val localDateTime = uiState.activeLocalDateTime
    val location = uiState.locationInfo
    val settings = uiState.settings
    val secondsProgress = localDateTime.second / 60f
    val primaryRingColor = MaterialTheme.colorScheme.primary
    val trackRingColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Box(
        modifier = Modifier.padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(ringSize)) {
            val strokeWidth = 4.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = trackRingColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )

            if (settings.showSeconds) {
                drawArc(
                    color = primaryRingColor,
                    startAngle = -90f,
                    sweepAngle = secondsProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = Formatters.formatHourMinute(localDateTime, settings.use24HourFormat),
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = hourFontSize.sp,
                        lineHeight = (hourFontSize + 4).sp,
                        letterSpacing = (-2).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (settings.showSeconds || !settings.use24HourFormat) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        if (!settings.use24HourFormat) {
                            Text(
                                text = Formatters.formatAmPm(localDateTime),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (settings.showSeconds) {
                            Text(
                                text = Formatters.formatSeconds(localDateTime),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = Formatters.formatFullDate(localDateTime),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            val zoneLabel = buildString {
                if (settings.autoLocationTimezone && location?.source == LocationSource.GPS_LOCATION) {
                    append(location.timezoneAbbreviation)
                    append(" • ")
                }
                append(Formatters.formatUtcOffset(uiState.activeZoneId, uiState.nowInstant))
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
            ) {
                Text(
                    text = zoneLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeComparisonCard(uiState: HorizonUiState) {
    val settings = uiState.settings
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "${stringResource(R.string.home_time_label)} (${uiState.homeZoneId.id.substringAfterLast('/').replace('_', ' ')})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.formatTimeDifference(
                            uiState.activeZoneId,
                            uiState.homeZoneId,
                            uiState.nowInstant
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = buildString {
                    append(Formatters.formatHourMinute(uiState.homeDateTime, settings.use24HourFormat))
                    if (!settings.use24HourFormat) {
                        append(" ")
                        append(Formatters.formatAmPm(uiState.homeDateTime))
                    }
                },
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun WeatherSummaryCard(
    uiState: HorizonUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val weather = uiState.weatherData
    val settings = uiState.settings

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("clock_weather_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_weather),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (weather != null) {
                    WeatherConditionIcon(
                        condition = weather.condition,
                        isDay = weather.isDay,
                        size = 22.dp
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (weather != null) {
                Text(
                    text = Formatters.formatTemperature(
                        weather.temperatureCelsius,
                        settings.temperatureUnit
                    ),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = weather.condition.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = if (uiState.isWeatherLoading) "Updating…" else "--°",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (uiState.hasLocationPermission) "Tap for forecast" else "Grant location",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CalendarSummaryCard(
    uiState: HorizonUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayDate = uiState.activeLocalDateTime.toLocalDate()
    val weekNumber = todayDate.get(WeekFields.of(Locale.getDefault()).weekOfWeekBasedYear())

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("clock_calendar_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_calendar),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = todayDate.dayOfMonth.toString(),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${todayDate.month.name.lowercase().replaceFirstChar { it.uppercase() }} • ${stringResource(R.string.calendar_week_number, weekNumber)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChargingStatusPill(
    batteryPercent: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "clockChargeAnim")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "clockChargePulse"
    )
    val iconScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "clockChargeScale"
    )
    val accent = MaterialTheme.colorScheme.tertiary

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f + 0.10f * pulse),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f + 0.45f * pulse))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.BatteryChargingFull,
                contentDescription = "Charging",
                tint = accent,
                modifier = Modifier
                    .size(16.dp)
                    .scale(iconScale)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Charging $batteryPercent%",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
