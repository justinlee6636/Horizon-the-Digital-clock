package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SamiLanguage
import com.example.model.SamiVoicePreset
import com.example.model.TemperatureUnit
import com.example.model.ThemeMode
import com.example.model.WindUnit
import com.example.ui.Formatters
import com.example.ui.HorizonUiState
import com.example.ui.components.SamiUiState
import com.example.ui.components.SamiVoiceCustomizer
import java.time.ZoneId

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material3.OutlinedButton
import com.example.model.StayPlaceCategory

@Composable
fun SettingsScreen(
    uiState: HorizonUiState,
    samiState: SamiUiState,
    onEnterAod: () -> Unit,
    onToggleLandscapeFullscreen: () -> Unit,
    onOpenSami: () -> Unit,
    onSamiWakeWordChange: (Boolean) -> Unit,
    onSamiMuteMicAtNightChange: (Boolean) -> Unit,
    onSamiMusicPauseChange: (Boolean) -> Unit,
    onSamiSpeakRepliesChange: (Boolean) -> Unit,
    onWhisperModeChange: (Boolean) -> Unit,
    onApplySamiVoicePreset: (SamiVoicePreset) -> Unit,
    onSamiVoicePitchChange: (Float) -> Unit,
    onSamiVoiceSpeedChange: (Float) -> Unit,
    onSamiVoiceNameSelect: (String) -> Unit,
    onSamiLanguageSelect: (SamiLanguage) -> Unit,
    onPreviewSamiVoice: () -> Unit,
    onRequestLocation: () -> Unit,
    onRefreshLocation: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAlwaysOnChange: (Boolean) -> Unit,
    onAutoNightDimChange: (Boolean) -> Unit,
    onNightDimBrightnessChange: (Float) -> Unit,
    onNightDimStartHourChange: (Int) -> Unit,
    onNightDimEndHourChange: (Int) -> Unit,
    onAutoNightDarkModeChange: (Boolean) -> Unit,
    onPreviewNightDim: () -> Unit,
    onLowBatteryNightToneChange: (Boolean) -> Unit,
    onUnpluggedNightPopupChange: (Boolean) -> Unit,
    onPreviewNightUnpluggedPopup: () -> Unit,
    onStayResidencesOnlyChange: (Boolean) -> Unit,
    onSaveCurrentSpotAsStay: (StayPlaceCategory) -> Unit,
    onClearSavedStays: () -> Unit,
    onImmersiveFullscreenChange: (Boolean) -> Unit,
    onAutoLocationTimezoneChange: (Boolean) -> Unit,
    onUse24HourChange: (Boolean) -> Unit,
    onShowSecondsChange: (Boolean) -> Unit,
    onTemperatureUnitChange: (TemperatureUnit) -> Unit,
    onWindUnitChange: (WindUnit) -> Unit,
    onHomeTimezoneChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    var showTimezonePicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Display & Always-On Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_display)) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Bedtime,
                    title = stringResource(R.string.settings_always_on_title),
                    subtitle = stringResource(R.string.settings_always_on_subtitle),
                    checked = settings.alwaysOnKeepScreenAwake,
                    onCheckedChange = onAlwaysOnChange,
                    testTag = "settings_always_on_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                val brightnessPercent = (settings.nightDimBrightness * 100f).toInt()
                val scheduleSummary = "${formatHourLabel(settings.nightDimStartHour, settings.use24HourFormat)} – ${
                    formatHourLabel(settings.nightDimEndHour, settings.use24HourFormat)
                } • $brightnessPercent%"
                val nightDimSubtitle = when {
                    uiState.isNightDimPreview -> "$scheduleSummary • Previewing now"
                    uiState.nightDimStage == com.example.ui.NightDimStage.EVENING_9PM ->
                        "$scheduleSummary • Active now (Evening dim)"
                    uiState.nightDimStage == com.example.ui.NightDimStage.MIDNIGHT ->
                        "$scheduleSummary • Active now (Midnight deep dim)"
                    settings.autoNightDimEnabled ->
                        "$scheduleSummary • ${stringResource(R.string.settings_auto_night_dim_subtitle)}"
                    else -> stringResource(R.string.settings_auto_night_dim_subtitle)
                }
                SettingsSwitchRow(
                    icon = Icons.Rounded.BrightnessLow,
                    title = stringResource(R.string.settings_auto_night_dim_title),
                    subtitle = nightDimSubtitle,
                    checked = settings.autoNightDimEnabled,
                    onCheckedChange = onAutoNightDimChange,
                    testTag = "settings_auto_night_dim_switch"
                )

                AnimatedVisibility(visible = settings.autoNightDimEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_night_dim_brightness),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$brightnessPercent%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onPreviewNightDim,
                                    modifier = Modifier.testTag("settings_night_dim_preview_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (uiState.isNightDimPreview) {
                                                R.string.settings_night_dim_preview_active
                                            } else {
                                                R.string.settings_night_dim_preview
                                            }
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }

                            Slider(
                                value = settings.nightDimBrightness,
                                onValueChange = onNightDimBrightnessChange,
                                valueRange = 0.02f..0.55f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_night_dim_slider")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NightHourStepperCard(
                                    label = stringResource(R.string.settings_night_dim_start),
                                    hourLabel = formatHourLabel(
                                        hour = settings.nightDimStartHour,
                                        use24Hour = settings.use24HourFormat
                                    ),
                                    onDecrement = { onNightDimStartHourChange(settings.nightDimStartHour - 1) },
                                    onIncrement = { onNightDimStartHourChange(settings.nightDimStartHour + 1) },
                                    testTagPrefix = "settings_night_start",
                                    modifier = Modifier.weight(1f)
                                )
                                NightHourStepperCard(
                                    label = stringResource(R.string.settings_night_dim_end),
                                    hourLabel = formatHourLabel(
                                        hour = settings.nightDimEndHour,
                                        use24Hour = settings.use24HourFormat
                                    ),
                                    onDecrement = { onNightDimEndHourChange(settings.nightDimEndHour - 1) },
                                    onIncrement = { onNightDimEndHourChange(settings.nightDimEndHour + 1) },
                                    testTagPrefix = "settings_night_end",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAutoNightDarkModeChange(!settings.autoNightDarkMode) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DarkMode,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_night_dim_dark_theme),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_night_dim_dark_theme_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = settings.autoNightDarkMode,
                                    onCheckedChange = onAutoNightDarkModeChange,
                                    modifier = Modifier.testTag("settings_night_dark_theme_switch")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.BatteryAlert,
                    title = stringResource(R.string.settings_low_battery_night_title),
                    subtitle = stringResource(R.string.settings_low_battery_night_subtitle),
                    checked = settings.lowBatteryNightToneEnabled,
                    onCheckedChange = onLowBatteryNightToneChange,
                    testTag = "settings_low_battery_night_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.PowerOff,
                    title = stringResource(R.string.settings_unplugged_night_title),
                    subtitle = stringResource(R.string.settings_unplugged_night_subtitle),
                    checked = settings.unpluggedNightPopupEnabled,
                    onCheckedChange = onUnpluggedNightPopupChange,
                    testTag = "settings_unplugged_night_switch"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onPreviewNightUnpluggedPopup,
                        modifier = Modifier.testTag("settings_preview_unplugged_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_preview_unplugged_popup))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onEnterAod,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_launch_aod_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.aod_enter_button),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onToggleLandscapeFullscreen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_landscape_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.fullscreen_landscape_button),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.Fullscreen,
                    title = stringResource(R.string.settings_fullscreen_title),
                    subtitle = stringResource(R.string.settings_fullscreen_subtitle),
                    checked = settings.immersiveFullscreen,
                    onCheckedChange = onImmersiveFullscreenChange,
                    testTag = "settings_fullscreen_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val themeModes = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                        ThemeMode.DARK to stringResource(R.string.settings_theme_dark)
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        themeModes.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = themeModes.size
                                ),
                                modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Sami Voice Assistant Section
            SettingsSectionCard(title = stringResource(R.string.sami_section_title)) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = stringResource(R.string.sami_wake_word_title),
                    subtitle = stringResource(R.string.sami_wake_word_subtitle),
                    checked = settings.samiWakeWordEnabled,
                    onCheckedChange = onSamiWakeWordChange,
                    testTag = "settings_sami_wake_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.MicOff,
                    title = stringResource(R.string.sami_pause_night_wake_title),
                    subtitle = if (uiState.isSamiNightMicMuted) {
                        "Active now (9 PM – 6 AM): wake mic is OFF"
                    } else {
                        stringResource(R.string.sami_pause_night_wake_subtitle)
                    },
                    checked = settings.samiMuteMicAtNight,
                    onCheckedChange = onSamiMuteMicAtNightChange,
                    testTag = "settings_sami_night_mute_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.MusicNote,
                    title = stringResource(R.string.sami_pause_music_mic_title),
                    subtitle = if (uiState.isSamiMusicMicPaused) {
                        "Music playing now — Sami mic temporarily paused"
                    } else {
                        stringResource(R.string.sami_pause_music_mic_subtitle)
                    },
                    checked = settings.pauseMicWhileMusicPlaying,
                    onCheckedChange = onSamiMusicPauseChange,
                    testTag = "settings_sami_music_pause_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = stringResource(R.string.sami_speak_replies_title),
                    subtitle = stringResource(R.string.sami_speak_replies_subtitle),
                    checked = settings.samiSpeakReplies,
                    onCheckedChange = onSamiSpeakRepliesChange,
                    testTag = "settings_sami_speak_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.VolumeDown,
                    title = stringResource(R.string.sami_whisper_mode_title),
                    subtitle = stringResource(R.string.sami_whisper_mode_subtitle),
                    checked = settings.whisperModeEnabled,
                    onCheckedChange = onWhisperModeChange,
                    testTag = "settings_sami_whisper_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SamiVoiceCustomizer(
                    pitch = settings.samiVoicePitch,
                    speed = settings.samiVoiceSpeed,
                    selectedVoiceName = settings.samiVoiceName,
                    selectedLanguage = settings.samiLanguage,
                    availableVoices = samiState.availableVoices,
                    onApplyPreset = onApplySamiVoicePreset,
                    onPitchChange = onSamiVoicePitchChange,
                    onSpeedChange = onSamiVoiceSpeedChange,
                    onVoiceSelect = onSamiVoiceNameSelect,
                    onLanguageSelect = onSamiLanguageSelect,
                    onPreviewVoice = onPreviewSamiVoice,
                    onDarkSurface = false,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )

                Button(
                    onClick = onOpenSami,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("settings_open_sami_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sami_open_button))
                }
            }

            // Location & World Time Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_location)) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Public,
                    title = stringResource(R.string.settings_auto_location_title),
                    subtitle = stringResource(R.string.settings_auto_location_subtitle),
                    checked = settings.autoLocationTimezone,
                    onCheckedChange = onAutoLocationTimezoneChange,
                    testTag = "settings_auto_timezone_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = if (uiState.hasLocationPermission) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (uiState.hasLocationPermission) {
                                    stringResource(R.string.settings_location_status_granted)
                                } else {
                                    stringResource(R.string.settings_location_status_denied)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = uiState.locationInfo?.let {
                                    "${it.displayLocation} (${it.timezoneId})"
                                } ?: uiState.activeZoneId.id,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    FilledTonalButton(
                        onClick = if (uiState.hasLocationPermission) onRefreshLocation else onRequestLocation,
                        modifier = Modifier.testTag("settings_location_action_button")
                    ) {
                        Text(
                            if (uiState.hasLocationPermission) {
                                stringResource(R.string.refresh_location)
                            } else {
                                stringResource(R.string.grant_location)
                            }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimezonePicker = true }
                        .padding(16.dp)
                        .testTag("settings_home_timezone_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_home_timezone_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_home_timezone_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = settings.homeTimezoneId.substringAfterLast('/').replace('_', ' '),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.Hotel,
                    title = stringResource(R.string.settings_stay_only_title),
                    subtitle = "${uiState.stayStatus.placeLabel} • ${uiState.stayStatus.detailText}",
                    checked = settings.stayTrackingResidencesOnly,
                    onCheckedChange = onStayResidencesOnlyChange,
                    testTag = "settings_stay_residences_switch"
                )

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onSaveCurrentSpotAsStay(StayPlaceCategory.HOME) },
                        modifier = Modifier.testTag("settings_save_home_stay_button")
                    ) {
                        Text("Save as Home")
                    }
                    FilledTonalButton(
                        onClick = { onSaveCurrentSpotAsStay(StayPlaceCategory.RESIDENCE) },
                        modifier = Modifier.testTag("settings_save_residence_stay_button")
                    ) {
                        Text("Save Residence")
                    }
                    FilledTonalButton(
                        onClick = { onSaveCurrentSpotAsStay(StayPlaceCategory.HOTEL) },
                        modifier = Modifier.testTag("settings_save_hotel_stay_button")
                    ) {
                        Text("Save Hotel")
                    }
                    if (uiState.savedStays.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearSavedStays,
                            modifier = Modifier.testTag("settings_clear_stays_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear (${uiState.savedStays.size})")
                        }
                    }
                }
            }

            // Clock & Units Section
            SettingsSectionCard(title = stringResource(R.string.settings_section_units)) {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(R.string.settings_24h_title),
                    subtitle = stringResource(R.string.settings_24h_subtitle),
                    checked = settings.use24HourFormat,
                    onCheckedChange = onUse24HourChange,
                    testTag = "settings_24h_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(R.string.settings_seconds_title),
                    subtitle = stringResource(R.string.settings_seconds_subtitle),
                    checked = settings.showSeconds,
                    onCheckedChange = onShowSecondsChange,
                    testTag = "settings_seconds_switch"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_temp_unit_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SingleChoiceSegmentedButtonRow {
                            TemperatureUnit.entries.forEachIndexed { index, unit ->
                                SegmentedButton(
                                    selected = settings.temperatureUnit == unit,
                                    onClick = { onTemperatureUnitChange(unit) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = TemperatureUnit.entries.size
                                    ),
                                    modifier = Modifier.testTag("settings_temp_${unit.name.lowercase()}")
                                ) {
                                    Text(unit.symbol)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_wind_unit_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SingleChoiceSegmentedButtonRow {
                            WindUnit.entries.forEachIndexed { index, unit ->
                                SegmentedButton(
                                    selected = settings.windUnit == unit,
                                    onClick = { onWindUnitChange(unit) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = WindUnit.entries.size
                                    ),
                                    modifier = Modifier.testTag("settings_wind_${unit.name.lowercase()}")
                                ) {
                                    Text(unit.label)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(76.dp))
        }
    }

    if (showTimezonePicker) {
        HomeTimezonePickerDialog(
            currentZoneId = settings.homeTimezoneId,
            uiState = uiState,
            onSelect = { zoneId ->
                onHomeTimezoneChange(zoneId)
                showTimezonePicker = false
            },
            onDismiss = { showTimezonePicker = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun HomeTimezonePickerDialog(
    currentZoneId: String,
    uiState: HorizonUiState,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val allZones = remember {
        ZoneId.getAvailableZoneIds()
            .filter { it.contains('/') && !it.startsWith("Etc/") }
            .sorted()
    }
    val filtered = remember(query, allZones) {
        if (query.isBlank()) allZones
        else {
            val q = query.trim().lowercase()
            allZones.filter { it.lowercase().contains(q) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.settings_home_timezone_title))
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search city or region…") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(filtered, key = { it }) { id ->
                        val zone = remember(id) { ZoneId.of(id) }
                        val offsetLabel = Formatters.formatUtcOffset(zone, uiState.nowInstant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(id) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = id.replace('_', ' '),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = offsetLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (id == currentZoneId) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun NightHourStepperCard(
    label: String,
    hourLabel: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.testTag("${testTagPrefix}_minus")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "$label earlier",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = hourLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.testTag("${testTagPrefix}_plus")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "$label later",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun formatHourLabel(hour: Int, use24Hour: Boolean): String {
    val normalized = ((hour % 24) + 24) % 24
    return if (use24Hour) {
        String.format("%02d:00", normalized)
    } else {
        val period = if (normalized < 12) "AM" else "PM"
        val h12 = when (normalized % 12) {
            0 -> 12
            else -> normalized % 12
        }
        "$h12 $period"
    }
}
