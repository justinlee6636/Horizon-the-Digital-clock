package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AlarmRingingOverlay
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.LowBatteryBanner
import com.example.ui.components.NightUnpluggedOverlay
import com.example.ui.components.SamiAssistantOverlay
import com.example.ui.components.SamiFloatingOrbButton
import com.example.ui.components.SamiUiState
import com.example.ui.screens.AlarmsMusicScreen
import com.example.ui.screens.AlwaysOnDisplayScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ClockScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WeatherScreen
import kotlinx.coroutines.launch

private data class NavTabMeta(
    val tab: HorizonTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navTabs = listOf(
    NavTabMeta(
        tab = HorizonTab.CLOCK,
        labelRes = R.string.nav_clock,
        selectedIcon = Icons.Rounded.Schedule,
        unselectedIcon = Icons.Outlined.Schedule,
        testTag = "nav_tab_clock"
    ),
    NavTabMeta(
        tab = HorizonTab.WEATHER,
        labelRes = R.string.nav_weather,
        selectedIcon = Icons.Rounded.Cloud,
        unselectedIcon = Icons.Outlined.Cloud,
        testTag = "nav_tab_weather"
    ),
    NavTabMeta(
        tab = HorizonTab.CALENDAR,
        labelRes = R.string.nav_calendar,
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_tab_calendar"
    ),
    NavTabMeta(
        tab = HorizonTab.ALARMS,
        labelRes = R.string.nav_alarms,
        selectedIcon = Icons.Rounded.Alarm,
        unselectedIcon = Icons.Outlined.Alarm,
        testTag = "nav_tab_alarms"
    ),
    NavTabMeta(
        tab = HorizonTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

@Composable
fun HorizonApp(
    uiState: HorizonUiState,
    samiState: SamiUiState,
    viewModel: HorizonViewModel,
    onRequestLocationPermission: () -> Unit,
    onRequestMicPermission: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = uiState.ringingAlarm != null) {
        viewModel.dismissRingingAlarm()
    }
    BackHandler(enabled = uiState.ringingAlarm == null && uiState.showNightUnpluggedPopup) {
        viewModel.dismissNightUnpluggedPopup()
    }
    BackHandler(enabled = uiState.ringingAlarm == null && !uiState.showNightUnpluggedPopup && samiState.isOpen) {
        viewModel.closeSamiAssistant()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed && !it.previousPressed }) {
                            viewModel.triggerNightDimPeek()
                        }
                    }
                }
            }
    ) {
        AnimatedContent(
            targetState = uiState.isAodMode,
            transitionSpec = {
                (fadeIn(tween(380)) + scaleIn(initialScale = 0.96f, animationSpec = tween(380))) togetherWith
                    (fadeOut(tween(280)) + scaleOut(targetScale = 1.03f, animationSpec = tween(280)))
            },
            label = "aodModeTransition",
            modifier = Modifier.fillMaxSize()
        ) { isAod ->
            if (isAod) {
                AlwaysOnDisplayScreen(
                    uiState = uiState,
                    samiState = samiState,
                    onOpenSami = { viewModel.openSamiAssistant(autoListen = false) },
                    onToggleWhisperMode = viewModel::toggleWhisperMode,
                    onToggleLandscape = viewModel::toggleLandscapeFullscreen,
                    onToggleMusicPlayPause = viewModel::toggleMusicPlayPause,
                    onNextTrack = viewModel::nextMusicTrack,
                    onPreviousTrack = viewModel::previousMusicTrack,
                    onExit = { viewModel.setAodMode(false) }
                )
            } else {
                DashboardShell(
                    uiState = uiState,
                    samiState = samiState,
                    viewModel = viewModel,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onRequestMicPermission = onRequestMicPermission,
                    onRequestBluetoothPermission = onRequestBluetoothPermission
                )
            }
        }

        val isAlwaysListeningActive = uiState.settings.samiWakeWordEnabled && samiState.hasMicPermission

        // Floating cute Sami Siri-like orb button on Dashboard & Landscape (AOD has its own bouncing Sami logo)
        if (!samiState.isOpen && !uiState.isAodMode) {
            val orbPaddingBottom = if (!uiState.isLandscapeFullscreen) 92.dp else 20.dp
            SamiFloatingOrbButton(
                mood = samiState.orbMood,
                voiceRms = samiState.voiceRms,
                wakeWordEnabled = isAlwaysListeningActive &&
                    !uiState.isSamiNightMicMuted &&
                    !uiState.isSamiMusicMicPaused,
                recognitionSupported = samiState.isRecognitionSupported,
                onClick = { viewModel.openSamiAssistant(autoListen = false) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = orbPaddingBottom)
            )
        }

        // Full Sami Assistant Overlay
        SamiAssistantOverlay(
            samiState = samiState,
            wakeWordEnabled = isAlwaysListeningActive,
            isOfflineMode = uiState.isOfflineMode,
            isNightMicMuted = uiState.isSamiNightMicMuted,
            isMusicMicPaused = uiState.isSamiMusicMicPaused,
            speakRepliesEnabled = uiState.settings.samiSpeakReplies,
            voicePitch = uiState.settings.samiVoicePitch,
            voiceSpeed = uiState.settings.samiVoiceSpeed,
            selectedVoiceName = uiState.settings.samiVoiceName,
            selectedLanguage = uiState.settings.samiLanguage,
            onDismiss = { viewModel.closeSamiAssistant() },
            onOrbTap = {
                viewModel.onSamiOrbTap {
                    onRequestMicPermission(true)
                }
            },
            onToggleWakeWord = {
                viewModel.setSamiWakeWordEnabled(!uiState.settings.samiWakeWordEnabled) {
                    onRequestMicPermission(false)
                }
            },
            onToggleSpeakReplies = {
                viewModel.setSamiSpeakReplies(!uiState.settings.samiSpeakReplies)
            },
            onApplyVoicePreset = viewModel::applySamiVoicePreset,
            onVoicePitchChange = viewModel::setSamiVoicePitch,
            onVoiceSpeedChange = viewModel::setSamiVoiceSpeed,
            onVoiceNameSelect = viewModel::setSamiVoiceName,
            onLanguageSelect = viewModel::setSamiLanguage,
            onPreviewVoice = viewModel::previewSamiVoice,
            onStopSpeaking = viewModel::stopSamiSpeaking,
            onSendText = viewModel::askSami
        )

        val nightScrimAlpha by animateFloatAsState(
            targetValue = uiState.effectiveNightScrimAlpha,
            animationSpec = tween(durationMillis = if (uiState.isNightDimPeek) 280 else 1_100),
            label = "nightDimScrim"
        )
        if (nightScrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0501).copy(alpha = nightScrimAlpha))
            )
        }

        LowBatteryBanner(
            message = uiState.lowBatteryBannerMessage,
            onDismiss = viewModel::dismissLowBatteryBanner,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        NightUnpluggedOverlay(
            visible = uiState.showNightUnpluggedPopup && uiState.ringingAlarm == null,
            batteryPercent = uiState.batteryPercent,
            onDismiss = viewModel::dismissNightUnpluggedPopup
        )

        AlarmRingingOverlay(
            alarm = uiState.ringingAlarm,
            isPreview = uiState.isRingingPreview,
            use24Hour = uiState.settings.use24HourFormat,
            onSnooze = { viewModel.snoozeRingingAlarm() },
            onDismiss = viewModel::dismissRingingAlarm
        )
    }
}

@Composable
private fun DashboardShell(
    uiState: HorizonUiState,
    samiState: SamiUiState,
    viewModel: HorizonViewModel,
    onRequestLocationPermission: () -> Unit,
    onRequestMicPermission: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { navTabs.size })
    val scope = rememberCoroutineScope()
    val currentTab = navTabs[pagerState.currentPage].tab

    BackHandler(enabled = !samiState.isOpen && uiState.isLandscapeFullscreen) {
        viewModel.setLandscapeFullscreen(false)
    }

    BackHandler(enabled = !samiState.isOpen && !uiState.isLandscapeFullscreen && currentTab != HorizonTab.CLOCK) {
        scope.launch {
            pagerState.animateScrollToPage(
                page = 0,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    fun navigateTo(tab: HorizonTab) {
        val index = navTabs.indexOfFirst { it.tab == tab }.coerceAtLeast(0)
        scope.launch {
            pagerState.animateScrollToPage(
                page = index,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val isDayAtLocation = uiState.weatherData?.isDay
        ?: (uiState.activeLocalDateTime.hour in 6..18)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && !uiState.isLandscapeFullscreen

        AtmosphericBackground(
            themeMode = uiState.effectiveThemeMode,
            isDayAtLocation = isDayAtLocation,
            weatherCondition = uiState.weatherData?.condition,
            isNightDimActive = uiState.isNightDimActive
        )

        if (uiState.isLandscapeFullscreen) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                ClockScreen(
                    uiState = uiState,
                    onEnterAod = { viewModel.setAodMode(true) },
                    onToggleLandscapeFullscreen = viewModel::toggleLandscapeFullscreen,
                    onNavigateTab = { tab ->
                        viewModel.setLandscapeFullscreen(false)
                        navigateTo(tab)
                    },
                    onRequestLocation = onRequestLocationPermission,
                    onRefreshLocation = { viewModel.refreshLocationAndWeather() },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        } else if (useRail) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navTabs.forEachIndexed { index, meta ->
                            val selected = pagerState.currentPage == index
                            val label = stringResource(meta.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(meta.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) meta.selectedIcon else meta.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(meta.testTag)
                            )
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) { page ->
                        PagerPageContent(
                            tab = navTabs[page].tab,
                            uiState = uiState,
                            samiState = samiState,
                            viewModel = viewModel,
                            onNavigateTab = ::navigateTo,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onRequestMicPermission = onRequestMicPermission,
                            onRequestBluetoothPermission = onRequestBluetoothPermission
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navTabs.forEachIndexed { index, meta ->
                            val selected = pagerState.currentPage == index
                            val label = stringResource(meta.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(meta.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) meta.selectedIcon else meta.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                ),
                                modifier = Modifier.testTag(meta.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        PagerPageContent(
                            tab = navTabs[page].tab,
                            uiState = uiState,
                            samiState = samiState,
                            viewModel = viewModel,
                            onNavigateTab = ::navigateTo,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onRequestMicPermission = onRequestMicPermission,
                            onRequestBluetoothPermission = onRequestBluetoothPermission
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PagerPageContent(
    tab: HorizonTab,
    uiState: HorizonUiState,
    samiState: SamiUiState,
    viewModel: HorizonViewModel,
    onNavigateTab: (HorizonTab) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestMicPermission: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit
) {
    when (tab) {
        HorizonTab.CLOCK -> ClockScreen(
            uiState = uiState,
            onEnterAod = { viewModel.setAodMode(true) },
            onToggleLandscapeFullscreen = viewModel::toggleLandscapeFullscreen,
            onNavigateTab = onNavigateTab,
            onRequestLocation = onRequestLocationPermission,
            onRefreshLocation = { viewModel.refreshLocationAndWeather() }
        )

        HorizonTab.WEATHER -> WeatherScreen(
            uiState = uiState,
            onRequestLocation = onRequestLocationPermission,
            onRefresh = { viewModel.refreshLocationAndWeather() }
        )

        HorizonTab.CALENDAR -> CalendarScreen(
            uiState = uiState,
            onSelectMonth = viewModel::selectMonth,
            onSelectDate = viewModel::selectDate,
            onJumpToToday = viewModel::jumpToToday
        )

        HorizonTab.ALARMS -> AlarmsMusicScreen(
            uiState = uiState,
            onAddAlarmReminder = { item ->
                viewModel.addAlarmReminder(
                    hour = item.hour,
                    minute = item.minute,
                    label = item.label,
                    kind = item.kind,
                    ringWithSamiVoice = item.ringWithSamiVoice,
                    repeatDays = item.repeatDays,
                    soundStyle = item.soundStyle,
                    alarmVolume = item.alarmVolume,
                    gradualFadeIn = item.gradualFadeIn,
                    vibrate = item.vibrate,
                    snoozeMinutes = item.snoozeMinutes,
                    ringDurationMinutes = item.ringDurationMinutes
                )
            },
            onUpdateAlarmReminder = viewModel::updateAlarmReminder,
            onToggleAlarm = viewModel::toggleAlarmEnabled,
            onDeleteAlarm = viewModel::deleteAlarmReminder,
            onPreviewRing = viewModel::previewAlarmRing,
            onPreviewAlarmSound = viewModel::previewAlarmSound,
            onStopAlarmSoundPreview = viewModel::stopAlarmSoundPreview,
            onSelectMusicService = viewModel::selectMusicService,
            onOpenMusicService = viewModel::openMusicService,
            onAddMusicUris = viewModel::addMusicUris,
            onSelectAndPlayTrack = viewModel::selectAndPlayTrack,
            onToggleMusicPlayPause = viewModel::toggleMusicPlayPause,
            onNextTrack = viewModel::nextMusicTrack,
            onPreviousTrack = viewModel::previousMusicTrack,
            onVolumeChange = viewModel::setMusicVolume,
            onToggleRepeat = viewModel::toggleMusicRepeat,
            onToggleBluetoothMicInput = viewModel::setUseBluetoothMicInput,
            onRequestBluetoothPermission = onRequestBluetoothPermission,
            onOpenBluetoothSettings = viewModel::openBluetoothSettings
        )

        HorizonTab.SETTINGS -> SettingsScreen(
            uiState = uiState,
            samiState = samiState,
            onEnterAod = { viewModel.setAodMode(true) },
            onToggleLandscapeFullscreen = viewModel::toggleLandscapeFullscreen,
            onOpenSami = { viewModel.openSamiAssistant(autoListen = false) },
            onSamiWakeWordChange = { enabled ->
                viewModel.setSamiWakeWordEnabled(enabled) {
                    onRequestMicPermission(false)
                }
            },
            onSamiMuteMicAtNightChange = viewModel::setSamiMuteMicAtNight,
            onSamiMusicPauseChange = viewModel::setPauseMicWhileMusicPlaying,
            onSamiSpeakRepliesChange = viewModel::setSamiSpeakReplies,
            onWhisperModeChange = viewModel::setWhisperModeEnabled,
            onApplySamiVoicePreset = viewModel::applySamiVoicePreset,
            onSamiVoicePitchChange = viewModel::setSamiVoicePitch,
            onSamiVoiceSpeedChange = viewModel::setSamiVoiceSpeed,
            onSamiVoiceNameSelect = viewModel::setSamiVoiceName,
            onSamiLanguageSelect = viewModel::setSamiLanguage,
            onPreviewSamiVoice = viewModel::previewSamiVoice,
            onRequestLocation = onRequestLocationPermission,
            onRefreshLocation = { viewModel.refreshLocationAndWeather() },
            onThemeModeChange = viewModel::setThemeMode,
            onAlwaysOnChange = viewModel::setAlwaysOnKeepScreenAwake,
            onAutoNightDimChange = viewModel::setAutoNightDimEnabled,
            onNightDimBrightnessChange = viewModel::setNightDimBrightness,
            onNightDimStartHourChange = viewModel::setNightDimStartHour,
            onNightDimEndHourChange = viewModel::setNightDimEndHour,
            onAutoNightDarkModeChange = viewModel::setAutoNightDarkMode,
            onPreviewNightDim = viewModel::triggerNightDimPreview,
            onLowBatteryNightToneChange = viewModel::setLowBatteryNightToneEnabled,
            onUnpluggedNightPopupChange = viewModel::setUnpluggedNightPopupEnabled,
            onPreviewNightUnpluggedPopup = viewModel::previewNightUnpluggedPopup,
            onStayResidencesOnlyChange = viewModel::setStayTrackingResidencesOnly,
            onSaveCurrentSpotAsStay = viewModel::saveCurrentSpotAsStay,
            onClearSavedStays = viewModel::clearSavedStays,
            onImmersiveFullscreenChange = viewModel::setImmersiveFullscreen,
            onAutoLocationTimezoneChange = viewModel::setAutoLocationTimezone,
            onUse24HourChange = viewModel::setUse24HourFormat,
            onShowSecondsChange = viewModel::setShowSeconds,
            onTemperatureUnitChange = viewModel::setTemperatureUnit,
            onWindUnitChange = viewModel::setWindUnit,
            onHomeTimezoneChange = viewModel::setHomeTimezoneId
        )
    }
}
