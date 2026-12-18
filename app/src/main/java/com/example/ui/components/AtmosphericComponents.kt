package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ThemeMode
import com.example.model.WeatherCondition

@Composable
fun AtmosphericBackground(
    themeMode: ThemeMode,
    isDayAtLocation: Boolean,
    weatherCondition: WeatherCondition?,
    isNightDimActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val topTarget = when {
        isNightDimActive && isDark -> Color(0xFF030408)
        isDark && isDayAtLocation -> Color(0xFF0A1429)
        isDark -> Color(0xFF050812)
        isDayAtLocation && weatherCondition == WeatherCondition.RAIN -> Color(0xFFCFDCEB)
        isDayAtLocation -> Color(0xFFE7F0FD)
        else -> Color(0xFFDCE4F2)
    }

    val bottomTarget = when {
        isNightDimActive && isDark -> Color(0xFF070910)
        isDark && isDayAtLocation -> Color(0xFF142240)
        isDark -> Color(0xFF0C1326)
        isDayAtLocation -> Color(0xFFF7FAFF)
        else -> Color(0xFFEEF3FA)
    }

    val accentGlowTarget = when {
        isNightDimActive && isDark -> Color(0x18F59E0B)
        isDark && isDayAtLocation -> Color(0x33FBBF24)
        isDark -> Color(0x2B38BDF8)
        isDayAtLocation -> Color(0x33F59E0B)
        else -> Color(0x242563EB)
    }

    val topColor by animateColorAsState(topTarget, tween(700), label = "bgTop")
    val bottomColor by animateColorAsState(bottomTarget, tween(700), label = "bgBottom")
    val glowColor by animateColorAsState(accentGlowTarget, tween(700), label = "bgGlow")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_horizon_dawn_1797512243387),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(
                    when {
                        isNightDimActive -> 0.04f
                        isDark -> 0.14f
                        else -> 0.10f
                    }
                )
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.14f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.82f, size.height * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = glowColor.alpha * 0.6f), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.85f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.18f, size.height * 0.85f)
            )
        }
    }
}

fun weatherConditionIcon(condition: WeatherCondition, isDay: Boolean): ImageVector {
    return when (condition) {
        WeatherCondition.CLEAR -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
        WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama
        WeatherCondition.OVERCAST -> Icons.Rounded.Cloud
        WeatherCondition.FOG -> Icons.Rounded.Grain
        WeatherCondition.DRIZZLE -> Icons.Rounded.WaterDrop
        WeatherCondition.RAIN -> Icons.Rounded.Umbrella
        WeatherCondition.SHOWERS -> Icons.Rounded.Umbrella
        WeatherCondition.SNOW -> Icons.Rounded.AcUnit
        WeatherCondition.THUNDERSTORM -> Icons.Rounded.Thunderstorm
    }
}

@Composable
fun WeatherConditionIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val tint = when (condition) {
        WeatherCondition.CLEAR -> if (isDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
        WeatherCondition.PARTLY_CLOUDY -> MaterialTheme.colorScheme.primary
        WeatherCondition.RAIN, WeatherCondition.SHOWERS, WeatherCondition.DRIZZLE -> MaterialTheme.colorScheme.secondary
        WeatherCondition.THUNDERSTORM -> MaterialTheme.colorScheme.tertiary
        WeatherCondition.SNOW -> MaterialTheme.colorScheme.secondary
        WeatherCondition.OVERCAST, WeatherCondition.FOG -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Icon(
        imageVector = weatherConditionIcon(condition, isDay),
        contentDescription = condition.label,
        tint = tint,
        modifier = modifier.size(size)
    )
}

@Composable
fun LocationPermissionBanner(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.location_permission_needed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Button(
                onClick = onGrantClick,
                modifier = Modifier.testTag("enable_location_button")
            ) {
                Text(stringResource(R.string.grant_location))
            }
        }
    }
}
