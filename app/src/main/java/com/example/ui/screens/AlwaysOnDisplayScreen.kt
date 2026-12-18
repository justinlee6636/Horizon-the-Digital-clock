package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.R
import com.example.model.MusicPlayerState
import com.example.model.MusicServiceSource
import com.example.ui.Formatters
import com.example.ui.HorizonUiState
import com.example.ui.NightDimStage
import com.example.ui.components.SamiOrbFace
import com.example.ui.components.SamiUiState
import com.example.ui.components.weatherConditionIcon
import com.example.ui.theme.AodAmberAccent
import com.example.ui.theme.AodBlack
import com.example.ui.theme.AodDimWhite
import com.example.ui.theme.AuroraMint
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun AlwaysOnDisplayScreen(
    uiState: HorizonUiState,
    samiState: SamiUiState,
    onOpenSami: () -> Unit,
    onToggleWhisperMode: () -> Unit,
    onToggleLandscape: () -> Unit,
    onToggleMusicPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExit)

    val settings = uiState.settings
    val localDateTime = uiState.activeLocalDateTime
    val weather = uiState.weatherData
    val location = uiState.locationInfo

    // Anti-burn-in pixel shift cycle every 45 seconds
    var shiftStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(45_000L)
            shiftStep = (shiftStep + 1) % 6
        }
    }

    val density = LocalDensity.current
    val shiftDp = remember(shiftStep) {
        when (shiftStep) {
            0 -> Pair(0.dp, 0.dp)
            1 -> Pair(6.dp, (-10).dp)
            2 -> Pair((-8).dp, (-6).dp)
            3 -> Pair(8.dp, 8.dp)
            4 -> Pair((-6).dp, 10.dp)
            else -> Pair(0.dp, (-4).dp)
        }
    }
    val targetPx = with(density) {
        IntOffset(shiftDp.first.roundToPx(), shiftDp.second.roundToPx())
    }
    val animatedOffset by animateIntOffsetAsState(
        targetValue = targetPx,
        animationSpec = tween(durationMillis = 2_000),
        label = "aodBurnInDrift"
    )

    var showControls by remember { mutableStateOf(true) }
    LaunchedEffect(showControls) {
        if (showControls) {
            delay(4_500L)
            showControls = false
        }
    }

    val aodNightContentAlpha by animateFloatAsState(
        targetValue = when {
            uiState.nightDimStage == NightDimStage.OFF -> 1f
            uiState.isNightDimPeek -> 0.94f
            uiState.nightDimStage == NightDimStage.EVENING_9PM -> 0.72f
            else -> 0.56f
        },
        animationSpec = tween(durationMillis = if (uiState.isNightDimPeek) 260 else 900),
        label = "aodNightAlpha"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(AodBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                showControls = !showControls
            }
            .safeDrawingPadding()
            .padding(12.dp)
            .testTag("aod_screen")
    ) {
        val isLandscape = maxWidth > maxHeight
        val localDate = localDateTime.toLocalDate()
        val weekNum = localDate.get(WeekFields.of(Locale.getDefault()).weekOfWeekBasedYear())

        val orbSizeDp = 72.dp
        val orbSizePx = with(density) { orbSizeDp.toPx() }
        val maxBounceWidthPx = (constraints.maxWidth.toFloat() - orbSizePx).coerceAtLeast(0f)
        val maxBounceHeightPx = (constraints.maxHeight.toFloat() - orbSizePx).coerceAtLeast(0f)
        val speedXPxPerSec = with(density) { 82.dp.toPx() }
        val speedYPxPerSec = with(density) { 64.dp.toPx() }

        var posX by remember { mutableFloatStateOf(-1f) }
        var posY by remember { mutableFloatStateOf(-1f) }
        var velX by remember { mutableFloatStateOf(speedXPxPerSec) }
        var velY by remember { mutableFloatStateOf(speedYPxPerSec) }
        var impactSquish by remember { mutableFloatStateOf(0f) }

        // Classic DVD-logo diagonal bounce across the full safe screen bounds
        LaunchedEffect(maxBounceWidthPx, maxBounceHeightPx) {
            if (maxBounceWidthPx <= 0f || maxBounceHeightPx <= 0f) return@LaunchedEffect
            if (posX < 0f || posY < 0f) {
                posX = maxBounceWidthPx * 0.14f
                posY = maxBounceHeightPx * 0.12f
            } else {
                posX = posX.coerceIn(0f, maxBounceWidthPx)
                posY = posY.coerceIn(0f, maxBounceHeightPx)
            }

            var lastFrameNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastFrameNanos != 0L) {
                        val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        var nextX = posX + velX * dt
                        var nextY = posY + velY * dt
                        var hitEdge = false

                        if (nextX <= 0f) {
                            nextX = 0f
                            velX = abs(velX)
                            hitEdge = true
                        } else if (nextX >= maxBounceWidthPx) {
                            nextX = maxBounceWidthPx
                            velX = -abs(velX)
                            hitEdge = true
                        }

                        if (nextY <= 0f) {
                            nextY = 0f
                            velY = abs(velY)
                            hitEdge = true
                        } else if (nextY >= maxBounceHeightPx) {
                            nextY = maxBounceHeightPx
                            velY = -abs(velY)
                            hitEdge = true
                        }

                        posX = nextX
                        posY = nextY
                        impactSquish = if (hitEdge) {
                            1f
                        } else {
                            (impactSquish - dt * 4.5f).coerceAtLeast(0f)
                        }
                    }
                    lastFrameNanos = frameNanos
                }
            }
        }

        // DVD-style bouncing Sami orb traveling behind the clock across the entire screen
        if (posX >= 0f && posY >= 0f) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                    .graphicsLayer {
                        val s = 1f - 0.08f * impactSquish
                        scaleX = s
                        scaleY = s
                        alpha = if (uiState.nightDimStage == NightDimStage.OFF) 1f else aodNightContentAlpha * 0.86f
                    }
                    .size(orbSizeDp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenSami)
                    .testTag("aod_bouncing_sami")
            ) {
                SamiOrbFace(
                    mood = samiState.orbMood,
                    voiceRms = samiState.voiceRms,
                    size = orbSizeDp
                )
            }
        }

        if (isLandscape) {
            // Flat-down Landscape Always-On layout
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 12.dp)
                    .offset { animatedOffset }
                    .alpha(aodNightContentAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                AodClockReadout(
                    uiState = uiState,
                    fontSizeSp = 86
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    AodLocationLine(uiState = uiState)
                    Text(
                        text = "${Formatters.formatFullDate(localDateTime)} • W$weekNum",
                        style = MaterialTheme.typography.titleMedium,
                        color = AodDimWhite.copy(alpha = 0.88f)
                    )
                    if (uiState.isDifferentFromHome) {
                        Text(
                            text = "${stringResource(R.string.home_time_label)}: ${
                                Formatters.formatHourMinute(uiState.homeDateTime, settings.use24HourFormat)
                            }${if (!settings.use24HourFormat) " ${Formatters.formatAmPm(uiState.homeDateTime)}" else ""}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AodAmberAccent
                        )
                    }
                    AodWeatherBatteryRow(uiState = uiState)
                }
            }
        } else {
            // Portrait Always-On layout
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 12.dp)
                    .offset { animatedOffset }
                    .alpha(aodNightContentAlpha),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AodLocationLine(uiState = uiState)
                Spacer(modifier = Modifier.height(14.dp))
                AodClockReadout(
                    uiState = uiState,
                    fontSizeSp = 82
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${Formatters.formatFullDate(localDateTime)} • W$weekNum",
                    style = MaterialTheme.typography.titleMedium,
                    color = AodDimWhite.copy(alpha = 0.88f)
                )
                if (uiState.isDifferentFromHome) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${stringResource(R.string.home_time_label)}: ${
                            Formatters.formatHourMinute(uiState.homeDateTime, settings.use24HourFormat)
                        }${if (!settings.use24HourFormat) " ${Formatters.formatAmPm(uiState.homeDateTime)}" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AodAmberAccent
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
                AodWeatherBatteryRow(uiState = uiState)
            }
        }

        // Right-side horizontal (landscape) Always-On Music Control Bar
        AodRightMusicBar(
            musicState = uiState.musicState,
            onTogglePlayPause = onToggleMusicPlayPause,
            onNextTrack = onNextTrack,
            onPreviousTrack = onPreviousTrack,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 4.dp)
                .offset { animatedOffset }
                .alpha(aodNightContentAlpha)
        )

        if (settings.whisperModeEnabled) {
            Surface(
                onClick = onToggleWhisperMode,
                shape = CircleShape,
                color = AodBlack.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, AuroraMint.copy(alpha = 0.45f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 8.dp, start = 4.dp)
                    .testTag("aod_whisper_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeDown,
                        contentDescription = stringResource(R.string.aod_whisper_content_desc),
                        tint = AuroraMint,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.aod_whisper_on),
                        style = MaterialTheme.typography.labelMedium,
                        color = AuroraMint
                    )
                }
            }
        }

        // Tap-to-toggle overlay controls (Whisper Mode + Landscape toggle + Exit Always-On)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(400)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onToggleWhisperMode,
                        colors = if (settings.whisperModeEnabled) {
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = AuroraMint.copy(alpha = 0.24f),
                                contentColor = AuroraMint
                            )
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        },
                        modifier = Modifier.testTag("aod_whisper_button")
                    ) {
                        Icon(
                            imageVector = if (settings.whisperModeEnabled) {
                                Icons.Rounded.VolumeDown
                            } else {
                                Icons.Rounded.VolumeUp
                            },
                            contentDescription = stringResource(R.string.aod_whisper_content_desc),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (settings.whisperModeEnabled) R.string.aod_whisper_on else R.string.aod_whisper_off
                            )
                        )
                    }

                    FilledTonalButton(
                        onClick = onToggleLandscape,
                        modifier = Modifier.testTag("aod_landscape_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isLandscapeFullscreen) {
                                Icons.Rounded.FullscreenExit
                            } else {
                                Icons.Rounded.Fullscreen
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.fullscreen_landscape_button))
                    }

                    FilledTonalButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("aod_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.aod_exit_button))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.aod_exit_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = AodDimWhite.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
private fun AodLocationLine(uiState: HorizonUiState) {
    val location = uiState.locationInfo
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Public,
            contentDescription = null,
            tint = AodAmberAccent,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = buildString {
                append(
                    location?.displayLocation
                        ?: uiState.activeZoneId.id.substringAfterLast('/').replace('_', ' ')
                )
                append("  •  ")
                append(Formatters.formatUtcOffset(uiState.activeZoneId, uiState.nowInstant))
            },
            style = MaterialTheme.typography.labelMedium,
            color = AodDimWhite.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun AodClockReadout(
    uiState: HorizonUiState,
    fontSizeSp: Int
) {
    val localDateTime = uiState.activeLocalDateTime
    val settings = uiState.settings
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = Formatters.formatHourMinute(localDateTime, settings.use24HourFormat),
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Light,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 4).sp,
                letterSpacing = (-2.5).sp,
                fontFeatureSettings = "tnum"
            ),
            color = AodDimWhite
        )
        if (settings.showSeconds || !settings.use24HourFormat) {
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                if (!settings.use24HourFormat) {
                    Text(
                        text = Formatters.formatAmPm(localDateTime),
                        style = MaterialTheme.typography.labelLarge,
                        color = AodAmberAccent
                    )
                }
                if (settings.showSeconds) {
                    Text(
                        text = Formatters.formatSeconds(localDateTime),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = AodDimWhite.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AodWeatherBatteryRow(uiState: HorizonUiState) {
    val weather = uiState.weatherData
    val settings = uiState.settings
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (weather != null) {
            Surface(
                shape = CircleShape,
                color = AodBlack,
                border = BorderStroke(1.dp, AodDimWhite.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = weatherConditionIcon(weather.condition, weather.isDay),
                        contentDescription = weather.condition.label,
                        tint = AodAmberAccent,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = "${
                            Formatters.formatTemperature(
                                weather.temperatureCelsius,
                                settings.temperatureUnit
                            )
                        }  ${weather.condition.label}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = AodDimWhite
                    )
                }
            }
        }

        uiState.batteryPercent?.let { pct ->
            val infiniteTransition = rememberInfiniteTransition(label = "aodChargeAnim")
            val chargePulse by infiniteTransition.animateFloat(
                initialValue = 0.45f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1_100),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "chargePulse"
            )
            val iconScale by infiniteTransition.animateFloat(
                initialValue = 0.94f,
                targetValue = 1.12f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1_100),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "chargeScale"
            )

            val borderColor = if (uiState.isCharging) {
                AuroraMint.copy(alpha = 0.35f + 0.5f * chargePulse)
            } else {
                AodDimWhite.copy(alpha = 0.25f)
            }
            val bgColor = if (uiState.isCharging) {
                AuroraMint.copy(alpha = 0.12f * chargePulse)
            } else {
                AodBlack
            }

            Surface(
                shape = CircleShape,
                color = bgColor,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (uiState.isCharging) {
                            Icons.Rounded.BatteryChargingFull
                        } else {
                            Icons.Rounded.BatteryFull
                        },
                        contentDescription = if (uiState.isCharging) "Charging" else "Battery",
                        tint = if (uiState.isCharging) {
                            AuroraMint.copy(alpha = 0.7f + 0.3f * chargePulse)
                        } else {
                            AodDimWhite.copy(alpha = 0.85f)
                        },
                        modifier = Modifier
                            .size(16.dp)
                            .scale(if (uiState.isCharging) iconScale else 1f)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (uiState.isCharging) "Charging $pct%" else "$pct%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (uiState.isCharging) AuroraMint else AodDimWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun AodRightMusicBar(
    musicState: MusicPlayerState,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlaying = musicState.isAnyMusicPlaying
    val sourceTag = when {
        musicState.isExternalMediaPlaying &&
            musicState.selectedService == MusicServiceSource.BUILTIN_OFFLINE -> "LIVE"
        musicState.selectedService == MusicServiceSource.SPOTIFY -> "SPOT"
        musicState.selectedService == MusicServiceSource.YOUTUBE_MUSIC -> "YTM"
        isPlaying -> "PLAY"
        else -> "MUSIC"
    }
    val borderColor = if (isPlaying) {
        AuroraMint.copy(alpha = 0.55f)
    } else {
        AodDimWhite.copy(alpha = 0.22f)
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = AodBlack.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.testTag("aod_music_controls")
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = if (isPlaying) AuroraMint else AodAmberAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = sourceTag,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isPlaying) AuroraMint else AodDimWhite.copy(alpha = 0.78f),
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(2.dp))

            IconButton(
                onClick = onPreviousTrack,
                modifier = Modifier.testTag("aod_music_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.aod_music_previous),
                    tint = AodDimWhite.copy(alpha = 0.88f),
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("aod_music_play_pause_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isPlaying) {
                                AuroraMint.copy(alpha = 0.22f)
                            } else {
                                AodDimWhite.copy(alpha = 0.12f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.aod_music_pause else R.string.aod_music_play
                        ),
                        tint = if (isPlaying) AuroraMint else AodDimWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            IconButton(
                onClick = onNextTrack,
                modifier = Modifier.testTag("aod_music_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.aod_music_next),
                    tint = AodDimWhite.copy(alpha = 0.88f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

