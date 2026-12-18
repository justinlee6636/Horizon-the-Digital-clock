package com.example.ui

import android.Manifest
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AlarmSoundPlayer
import com.example.ai.SamiAiService
import com.example.ai.SamiOfflineAction
import com.example.ai.SamiOfflineBrain
import com.example.ai.SamiPhraseMatcher
import com.example.ai.SamiStreamEvent
import com.example.ai.SamiVoiceManager
import com.example.ai.SamiVoiceMode
import com.example.ai.SamiVoiceOption
import com.example.audio.HorizonMusicManager
import com.example.data.HorizonDataResult
import com.example.data.HorizonRepository
import com.example.data.LocationTracker
import com.example.data.SettingsRepository
import com.example.data.StayPlaceClassifier
import com.example.data.WeatherApiService
import com.example.model.AlarmReminder
import com.example.model.AlarmSoundStyle
import com.example.model.AppSettings
import com.example.model.LocationInfo
import com.example.model.MusicPlayerState
import com.example.model.MusicServiceSource
import com.example.model.ReminderKind
import com.example.model.SamiLanguage
import com.example.model.SamiVoicePreset
import com.example.model.SavedStayPlace
import com.example.model.StayPlaceCategory
import com.example.model.StayStatus
import com.example.model.TemperatureUnit
import com.example.model.ThemeMode
import com.example.model.WeatherData
import com.example.model.WindUnit
import com.example.ui.components.SamiChatMessage
import com.example.ui.components.SamiOrbMood
import com.example.ui.components.SamiUiState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

private const val TAG = "HorizonViewModel"

enum class HorizonTab {
    CLOCK,
    WEATHER,
    CALENDAR,
    ALARMS,
    SETTINGS
}

enum class NightDimStage(
    val windowBrightness: Float,
    val scrimAlpha: Float
) {
    OFF(-1f, 0f),
    EVENING_9PM(0.18f, 0.22f),
    MIDNIGHT(0.06f, 0.40f)
}

data class HorizonUiState(
    val settings: AppSettings = AppSettings(),
    val nowInstant: Instant = Instant.now(),
    val activeZoneId: ZoneId = ZoneId.systemDefault(),
    val locationInfo: LocationInfo? = null,
    val weatherData: WeatherData? = null,
    val isWeatherLoading: Boolean = false,
    val weatherError: String? = null,
    val hasLocationPermission: Boolean = false,
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val isAodMode: Boolean = false,
    val isLandscapeFullscreen: Boolean = false,
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val isNightDimPeek: Boolean = false,
    val isNightDimPreview: Boolean = false,
    val alarms: List<AlarmReminder> = emptyList(),
    val ringingAlarm: AlarmReminder? = null,
    val isRingingPreview: Boolean = false,
    val showNightUnpluggedPopup: Boolean = false,
    val lowBatteryBannerMessage: String? = null,
    val musicState: MusicPlayerState = MusicPlayerState(),
    val stayStatus: StayStatus = StayStatus(),
    val savedStays: List<SavedStayPlace> = emptyList(),
    val isOfflineMode: Boolean = false
) {
    val activeLocalDateTime: ZonedDateTime
        get() = ZonedDateTime.ofInstant(nowInstant, activeZoneId)

    val homeZoneId: ZoneId
        get() = runCatching { ZoneId.of(settings.homeTimezoneId) }.getOrElse { ZoneId.systemDefault() }

    val homeDateTime: ZonedDateTime
        get() = ZonedDateTime.ofInstant(nowInstant, homeZoneId)

    val isDifferentFromHome: Boolean
        get() {
            val localOffset = activeZoneId.rules.getOffset(nowInstant).totalSeconds
            val homeOffset = homeZoneId.rules.getOffset(nowInstant).totalSeconds
            return localOffset != homeOffset || activeZoneId.id != homeZoneId.id
        }

    val nightDimStage: NightDimStage
        get() {
            if (isNightDimPreview) return NightDimStage.MIDNIGHT
            if (!settings.autoNightDimEnabled) return NightDimStage.OFF
            val hour = activeLocalDateTime.hour
            val start = settings.nightDimStartHour.coerceIn(0, 23)
            val end = settings.nightDimEndHour.coerceIn(0, 23)
            val inWindow = when {
                start == end -> true
                start < end -> hour in start until end
                else -> hour >= start || hour < end
            }
            if (!inWindow) return NightDimStage.OFF
            val hasEveningBeforeMidnight = start > end && start >= 18
            return if (hasEveningBeforeMidnight && hour >= start) {
                NightDimStage.EVENING_9PM
            } else {
                NightDimStage.MIDNIGHT
            }
        }

    val isNightDimActive: Boolean
        get() = nightDimStage != NightDimStage.OFF

    val isNightThemeForced: Boolean
        get() = isNightDimActive && settings.autoNightDarkMode

    val effectiveThemeMode: ThemeMode
        get() = if (isNightThemeForced) ThemeMode.DARK else settings.themeMode

    val effectiveWindowBrightness: Float
        get() {
            val base = settings.nightDimBrightness.coerceIn(0.02f, 0.55f)
            return when (nightDimStage) {
                NightDimStage.OFF -> -1f
                NightDimStage.EVENING_9PM -> {
                    val evening = (base + 0.12f).coerceIn(0.06f, 0.65f)
                    if (isNightDimPeek) (evening + 0.24f).coerceAtMost(0.75f) else evening
                }
                NightDimStage.MIDNIGHT -> {
                    if (isNightDimPeek) (base + 0.22f).coerceIn(0.28f, 0.65f) else base
                }
            }
        }

    val effectiveNightScrimAlpha: Float
        get() {
            val base = settings.nightDimBrightness.coerceIn(0.02f, 0.55f)
            return when (nightDimStage) {
                NightDimStage.OFF -> 0f
                NightDimStage.EVENING_9PM -> {
                    val eveningScrim = (0.38f - base * 0.45f).coerceIn(0.08f, 0.42f)
                    if (isNightDimPeek) 0.06f else eveningScrim
                }
                NightDimStage.MIDNIGHT -> {
                    val midnightScrim = (0.58f - base * 0.65f).coerceIn(0.14f, 0.60f)
                    if (isNightDimPeek) 0.10f else midnightScrim
                }
            }
        }

    val isSamiNightMicMuted: Boolean
        get() = settings.samiMuteMicAtNight && AppSettings.isInNightMicOffWindow(activeLocalDateTime)

    val isSamiMusicMicPaused: Boolean
        get() = settings.pauseMicWhileMusicPlaying && musicState.isAnyMusicPlaying

    val isSamiWakeScheduledOn: Boolean
        get() = settings.samiWakeWordEnabled && !isSamiNightMicMuted && !isSamiMusicMicPaused

    val isNightBatteryStayAllowed: Boolean
        get() {
            if (!settings.stayTrackingResidencesOnly) return true
            return when {
                stayStatus.category == StayPlaceCategory.PUBLIC_EXCLUDED -> false
                stayStatus.isCurrentlyTracked -> true
                locationInfo == null -> true
                else -> false
            }
        }
}

class HorizonViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val locationTracker = LocationTracker(application)
    private val repository = HorizonRepository(
        context = application,
        api = WeatherApiService.create(),
        locationTracker = locationTracker
    )
    private val samiAiService = SamiAiService()
    private val alarmSoundPlayer = AlarmSoundPlayer(application)
    private val musicManager = HorizonMusicManager(application)
    private val samiHistory = mutableListOf<Content>()
    private var samiRequestJob: Job? = null
    private var farewellCloseJob: Job? = null
    private var alarmAutoStopJob: Job? = null

    private val initialMicGranted = ContextCompat.checkSelfPermission(
        application,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    private val _samiIsOpen = MutableStateFlow(false)
    private val _samiMessages = MutableStateFlow<List<SamiChatMessage>>(emptyList())
    private val _samiStreamingReply = MutableStateFlow("")
    private val _samiIsThinking = MutableStateFlow(false)
    private val _samiError = MutableStateFlow<String?>(null)
    private val _hasMicPermission = MutableStateFlow(initialMicGranted)

    private val samiVoiceManager: SamiVoiceManager = SamiVoiceManager(
        context = application,
        onWakeTriggeredOnly = {
            farewellCloseJob?.cancel()
            triggerNightDimPeek(5_500L)
            _samiIsOpen.value = true
            _samiError.value = null
            samiVoiceManager.setKeepConversationActive(true)
        },
        onUserCommandCaptured = { command ->
            farewellCloseJob?.cancel()
            triggerNightDimPeek(5_500L)
            _samiIsOpen.value = true
            samiVoiceManager.setKeepConversationActive(true)
            askSami(command)
        }
    )

    private val _nowInstant = MutableStateFlow(Instant.now())
    private val _locationInfo = MutableStateFlow<LocationInfo?>(null)
    private val _weatherData = MutableStateFlow<WeatherData?>(null)
    private val _isWeatherLoading = MutableStateFlow(false)
    private val _weatherError = MutableStateFlow<String?>(null)
    private val _hasLocationPermission = MutableStateFlow(locationTracker.hasLocationPermission())
    private val _batteryPercent = MutableStateFlow<Int?>(readInitialBattery(application))
    private val _isCharging = MutableStateFlow(readInitialCharging(application))
    private val _isAodMode = MutableStateFlow(false)
    private val _isLandscapeFullscreen = MutableStateFlow(false)
    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _selectedDate = MutableStateFlow(LocalDate.now())
    private val _deviceZoneTick = MutableStateFlow(ZoneId.systemDefault())
    private val _isNightDimPeek = MutableStateFlow(false)
    private val _isNightDimPreview = MutableStateFlow(false)

    private val _ringingAlarm = MutableStateFlow<AlarmReminder?>(null)
    private val _isRingingPreview = MutableStateFlow(false)
    private val _showNightUnpluggedPopup = MutableStateFlow(false)
    private val _lowBatteryBannerMessage = MutableStateFlow<String?>(null)
    private val _stayStatus = MutableStateFlow(StayStatus())
    private val _isOfflineMode = MutableStateFlow(!isNetworkCurrentlyOnline(application))

    private var locationObserverJob: Job? = null
    private var nightPeekJob: Job? = null
    private var nightPreviewJob: Job? = null
    private var lastTriggeredMinuteKey: String? = null
    private var lowBatteryAlertedWhileUnplugged = false
    private var dismissedUnpluggedNightSession = false
    private var isUnpluggedPopupPreview = false
    private var wasChargingPrevious = _isCharging.value

    private val settingsFlow: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val alarmsFlow: StateFlow<List<AlarmReminder>> = settingsRepository.alarmsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val savedStaysFlow: StateFlow<List<SavedStayPlace>> = settingsRepository.savedStaysFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val uiState: StateFlow<HorizonUiState> = combine(
        settingsFlow,
        _nowInstant,
        _locationInfo,
        _weatherData,
        _isWeatherLoading,
        _weatherError,
        _hasLocationPermission,
        _batteryPercent,
        _isCharging,
        _isAodMode,
        _isLandscapeFullscreen,
        _selectedMonth,
        _selectedDate,
        _deviceZoneTick,
        _isNightDimPeek,
        _isNightDimPreview,
        alarmsFlow,
        _ringingAlarm,
        _isRingingPreview,
        _showNightUnpluggedPopup,
        _lowBatteryBannerMessage,
        musicManager.state,
        _stayStatus,
        savedStaysFlow,
        _isOfflineMode
    ) { values ->
        val settings = values[0] as AppSettings
        val instant = values[1] as Instant
        val loc = values[2] as LocationInfo?
        val weather = values[3] as WeatherData?
        val loading = values[4] as Boolean
        val error = values[5] as String?
        val hasPerm = values[6] as Boolean
        val battery = values[7] as Int?
        val charging = values[8] as Boolean
        val aod = values[9] as Boolean
        val landscapeFs = values[10] as Boolean
        val month = values[11] as YearMonth
        val date = values[12] as LocalDate
        val deviceZone = values[13] as ZoneId
        val nightPeek = values[14] as Boolean
        val nightPreview = values[15] as Boolean
        @Suppress("UNCHECKED_CAST")
        val alarms = values[16] as List<AlarmReminder>
        val ringing = values[17] as AlarmReminder?
        val ringPreview = values[18] as Boolean
        val nightUnplugged = values[19] as Boolean
        val lowBatMsg = values[20] as String?
        val music = values[21] as MusicPlayerState
        val stay = values[22] as StayStatus
        @Suppress("UNCHECKED_CAST")
        val stays = values[23] as List<SavedStayPlace>
        val offline = values[24] as Boolean

        val activeZone = if (settings.autoLocationTimezone && loc != null) {
            loc.zoneId
        } else {
            deviceZone
        }

        HorizonUiState(
            settings = settings,
            nowInstant = instant,
            activeZoneId = activeZone,
            locationInfo = loc,
            weatherData = weather,
            isWeatherLoading = loading,
            weatherError = error,
            hasLocationPermission = hasPerm,
            batteryPercent = battery,
            isCharging = charging,
            isAodMode = aod,
            isLandscapeFullscreen = landscapeFs,
            selectedMonth = month,
            selectedDate = date,
            isNightDimPeek = nightPeek,
            isNightDimPreview = nightPreview,
            alarms = alarms,
            ringingAlarm = ringing,
            isRingingPreview = ringPreview,
            showNightUnpluggedPopup = nightUnplugged,
            lowBatteryBannerMessage = lowBatMsg,
            musicState = music,
            stayStatus = stay,
            savedStays = stays,
            isOfflineMode = offline
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HorizonUiState())

    val samiUiState: StateFlow<SamiUiState> = combine(
        _samiIsOpen,
        samiVoiceManager.voiceMode,
        samiVoiceManager.liveTranscript,
        samiVoiceManager.voiceRms,
        samiVoiceManager.voiceError,
        _samiMessages,
        _samiStreamingReply,
        _samiIsThinking,
        _samiError,
        _hasMicPermission,
        samiVoiceManager.availableVoices,
        samiVoiceManager.isRecognitionSupported
    ) { values ->
        val isOpen = values[0] as Boolean
        val voiceMode = values[1] as SamiVoiceMode
        val transcript = values[2] as String
        val rms = values[3] as Float
        val voiceErr = values[4] as String?
        @Suppress("UNCHECKED_CAST")
        val messages = values[5] as List<SamiChatMessage>
        val streaming = values[6] as String
        val thinking = values[7] as Boolean
        val aiErr = values[8] as String?
        val hasMic = values[9] as Boolean
        @Suppress("UNCHECKED_CAST")
        val voices = values[10] as List<SamiVoiceOption>
        val recognitionSupported = values[11] as Boolean

        val combinedError = aiErr ?: voiceErr
        val mood = when {
            thinking -> SamiOrbMood.THINKING
            voiceMode == SamiVoiceMode.CAPTURING_COMMAND -> SamiOrbMood.LISTENING
            voiceMode == SamiVoiceMode.SPEAKING -> SamiOrbMood.SPEAKING
            combinedError != null -> SamiOrbMood.ERROR
            voiceMode == SamiVoiceMode.WAKE_LISTENING -> SamiOrbMood.WAKE_LISTENING
            else -> SamiOrbMood.IDLE
        }

        SamiUiState(
            isOpen = isOpen,
            orbMood = mood,
            voiceMode = voiceMode,
            liveTranscript = transcript,
            voiceRms = rms,
            messages = messages,
            streamingReply = streaming,
            isThinking = thinking,
            errorMessage = combinedError,
            hasMicPermission = hasMic,
            isRecognitionSupported = recognitionSupported,
            availableVoices = voices
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        SamiUiState(
            hasMicPermission = initialMicGranted,
            isRecognitionSupported = samiVoiceManager.isRecognitionAvailable()
        )
    )

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOfflineMode.value = false
        }

        override fun onLost(network: Network) {
            _isOfflineMode.value = !isNetworkCurrentlyOnline(getApplication())
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            _isOfflineMode.value = !online
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    if (level >= 0 && scale > 0) {
                        _batteryPercent.value = (level * 100) / scale
                    }
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    _isCharging.value = plugged != 0 ||
                        status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    evaluateBatteryAlerts()
                }
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    _deviceZoneTick.value = ZoneId.systemDefault()
                    refreshLocationAndWeather()
                }
            }
        }
    }

    init {
        _hasMicPermission.value = samiVoiceManager.hasMicPermission()
        loadOfflineCaches()
        startClockTicker()
        registerSystemReceivers()
        registerNetworkMonitor()

        viewModelScope.launch {
            settingsRepository.userTracksFlow.collect { userTracks ->
                musicManager.setSavedUserTracks(userTracks)
            }
        }

        viewModelScope.launch {
            settingsFlow.collect { settings ->
                samiVoiceManager.setSpeakReplies(settings.samiSpeakReplies)
                samiVoiceManager.setWhisperMode(settings.whisperModeEnabled)
                samiVoiceManager.setUseBluetoothMicInput(settings.useBluetoothMicInput)
                samiVoiceManager.setVoiceConfig(
                    pitch = settings.samiVoicePitch,
                    speed = settings.samiVoiceSpeed,
                    voiceName = settings.samiVoiceName,
                    language = settings.samiLanguage
                )
                evaluateBatteryAlerts()
            }
        }

        viewModelScope.launch {
            combine(_locationInfo, savedStaysFlow, settingsFlow) { loc, saved, settings ->
                Triple(loc, saved, settings.stayTrackingResidencesOnly)
            }.collect { (loc, saved, residencesOnly) ->
                updateStayClassification(loc, saved, residencesOnly)
            }
        }

        viewModelScope.launch {
            samiVoiceManager.voiceMode.collect { mode ->
                musicManager.setSuppressExternalPlaybackDetection(mode == SamiVoiceMode.SPEAKING)
            }
        }

        viewModelScope.launch {
            combine(uiState, _hasMicPermission) { state, hasMic ->
                state.isSamiWakeScheduledOn && hasMic
            }
                .distinctUntilChanged()
                .collect { shouldListenForWake ->
                    samiVoiceManager.setWakeWordEnabled(shouldListenForWake)
                }
        }

        if (_hasLocationPermission.value) {
            startLocationUpdates()
        }
        refreshLocationAndWeather()
        evaluateBatteryAlerts()
    }

    private fun loadOfflineCaches() {
        viewModelScope.launch {
            val cachedLoc = settingsRepository.cachedLocationFlow.first()
            val cachedWeather = settingsRepository.cachedWeatherFlow.first()
            if (_locationInfo.value == null && cachedLoc != null) {
                _locationInfo.value = cachedLoc
            }
            if (_weatherData.value == null && cachedWeather != null) {
                _weatherData.value = cachedWeather
            }
        }
    }

    private fun isNetworkCurrentlyOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun registerNetworkMonitor() {
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        }
    }

    private fun readInitialBattery(context: Context): Int? {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return if (pct in 0..100) pct else null
    }

    private fun readInitialCharging(context: Context): Boolean {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return false
        return bm.isCharging
    }

    private fun registerSystemReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        runCatching {
            getApplication<Application>().registerReceiver(systemReceiver, filter)
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                val now = Instant.now()
                _nowInstant.value = now
                musicManager.refreshExternalPlaybackState()
                checkDueAlarms(now)
                evaluateBatteryAlerts()
                val millisIntoSecond = now.toEpochMilli() % 1000L
                val sleepMillis = (1000L - millisIntoSecond).coerceIn(100L, 1000L)
                delay(sleepMillis)
            }
        }
    }

    private fun checkDueAlarms(now: Instant) {
        val current = uiState.value
        val ldt = ZonedDateTime.ofInstant(now, current.activeZoneId)
        val minuteKey = "${ldt.year}-${ldt.dayOfYear}-${ldt.hour}-${ldt.minute}"
        if (minuteKey == lastTriggeredMinuteKey) return
        lastTriggeredMinuteKey = minuteKey

        val dayOfWeek = ldt.dayOfWeek.value
        val matching = current.alarms.firstOrNull {
            it.enabled &&
                it.hour == ldt.hour &&
                it.minute == ldt.minute &&
                it.appliesToDay(dayOfWeek)
        } ?: return

        triggerAlarmRinging(matching, isPreview = false)
    }

    private fun triggerAlarmRinging(alarm: AlarmReminder, isPreview: Boolean) {
        alarmAutoStopJob?.cancel()
        _isRingingPreview.value = isPreview
        _ringingAlarm.value = alarm
        triggerNightDimPeek(8_000L)
        alarmSoundPlayer.startAlarmRing(
            soundStyle = alarm.soundStyle,
            volume = alarm.alarmVolume,
            gradualFadeIn = alarm.gradualFadeIn,
            vibrate = alarm.vibrate
        )
        if (!isPreview && alarm.ringDurationMinutes > 0) {
            alarmAutoStopJob = viewModelScope.launch {
                delay(alarm.ringDurationMinutes * 60_000L)
                dismissRingingAlarm()
            }
        }
        if (!isPreview && !alarm.isRepeating) {
            toggleAlarmEnabled(alarm.id, false)
        }
        if (alarm.ringWithSamiVoice && uiState.value.settings.samiSpeakReplies) {
            val prefix = if (alarm.kind == ReminderKind.ALARM) "Alarm" else "Time reminder"
            samiVoiceManager.speak(
                text = "$prefix: ${alarm.label}",
                resumeWakeAfter = false,
                forceSpeak = true
            )
        }
    }

    fun previewAlarmRing(alarm: AlarmReminder? = null) {
        val target = alarm ?: AlarmReminder(
            id = "preview_alarm",
            hour = uiState.value.activeLocalDateTime.hour,
            minute = uiState.value.activeLocalDateTime.minute,
            label = "Sami Reminder Ring Preview",
            kind = ReminderKind.TIME_REMINDER,
            enabled = true,
            ringWithSamiVoice = true
        )
        triggerAlarmRinging(target, isPreview = true)
    }

    fun previewAlarmSound(
        soundStyle: AlarmSoundStyle,
        volume: Float,
        gradualFadeIn: Boolean,
        vibrate: Boolean
    ) {
        alarmSoundPlayer.startAlarmRing(
            soundStyle = soundStyle,
            volume = volume,
            gradualFadeIn = gradualFadeIn,
            vibrate = vibrate
        )
    }

    fun stopAlarmSoundPreview() {
        if (_ringingAlarm.value == null) {
            alarmSoundPlayer.stopAlarmRing()
        }
    }

    fun dismissRingingAlarm() {
        alarmAutoStopJob?.cancel()
        alarmAutoStopJob = null
        alarmSoundPlayer.stopAlarmRing()
        samiVoiceManager.stopSpeaking()
        _ringingAlarm.value = null
        _isRingingPreview.value = false
    }

    fun snoozeRingingAlarm() {
        val current = _ringingAlarm.value
        val wasPreview = _isRingingPreview.value
        dismissRingingAlarm()
        if (current != null && !wasPreview) {
            val snoozeMins = current.snoozeMinutes.coerceIn(1, 30)
            val targetTime = uiState.value.activeLocalDateTime.plusMinutes(snoozeMins.toLong())
            addAlarmReminder(
                hour = targetTime.hour,
                minute = targetTime.minute,
                label = "${current.label} (Snooze)",
                kind = current.kind,
                ringWithSamiVoice = current.ringWithSamiVoice,
                repeatDays = emptyList(),
                soundStyle = current.soundStyle,
                alarmVolume = current.alarmVolume,
                gradualFadeIn = current.gradualFadeIn,
                vibrate = current.vibrate,
                snoozeMinutes = snoozeMins,
                ringDurationMinutes = current.ringDurationMinutes
            )
        }
    }

    fun addAlarmReminder(
        hour: Int,
        minute: Int,
        label: String,
        kind: ReminderKind,
        ringWithSamiVoice: Boolean = true,
        repeatDays: List<Int> = emptyList(),
        soundStyle: AlarmSoundStyle = AlarmSoundStyle.SYSTEM_DEFAULT,
        alarmVolume: Float = 0.85f,
        gradualFadeIn: Boolean = true,
        vibrate: Boolean = true,
        snoozeMinutes: Int = 5,
        ringDurationMinutes: Int = 0
    ) {
        val cleanHour = ((hour % 24) + 24) % 24
        val cleanMin = ((minute % 60) + 60) % 60
        val newItem = AlarmReminder(
            id = UUID.randomUUID().toString(),
            hour = cleanHour,
            minute = cleanMin,
            label = label.ifBlank { kind.label },
            kind = kind,
            enabled = true,
            ringWithSamiVoice = ringWithSamiVoice,
            repeatDays = repeatDays.distinct().sorted(),
            soundStyle = soundStyle,
            alarmVolume = alarmVolume.coerceIn(0.2f, 1.0f),
            gradualFadeIn = gradualFadeIn,
            vibrate = vibrate,
            snoozeMinutes = snoozeMinutes.coerceIn(1, 30),
            ringDurationMinutes = ringDurationMinutes.coerceIn(0, 15)
        )
        val updated = (alarmsFlow.value + newItem).sortedWith(compareBy({ it.hour }, { it.minute }))
        viewModelScope.launch { settingsRepository.saveAlarms(updated) }
    }

    fun updateAlarmReminder(updatedAlarm: AlarmReminder) {
        val normalized = updatedAlarm.copy(
            hour = ((updatedAlarm.hour % 24) + 24) % 24,
            minute = ((updatedAlarm.minute % 60) + 60) % 60,
            label = updatedAlarm.label.ifBlank { updatedAlarm.kind.label },
            repeatDays = updatedAlarm.repeatDays.distinct().sorted(),
            alarmVolume = updatedAlarm.alarmVolume.coerceIn(0.2f, 1.0f),
            snoozeMinutes = updatedAlarm.snoozeMinutes.coerceIn(1, 30),
            ringDurationMinutes = updatedAlarm.ringDurationMinutes.coerceIn(0, 15)
        )
        val updated = alarmsFlow.value
            .map { if (it.id == normalized.id) normalized else it }
            .sortedWith(compareBy({ it.hour }, { it.minute }))
        viewModelScope.launch { settingsRepository.saveAlarms(updated) }
    }

    fun toggleAlarmEnabled(id: String, enabled: Boolean) {
        val updated = alarmsFlow.value.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        viewModelScope.launch { settingsRepository.saveAlarms(updated) }
    }

    fun deleteAlarmReminder(id: String) {
        val updated = alarmsFlow.value.filterNot { it.id == id }
        viewModelScope.launch { settingsRepository.saveAlarms(updated) }
    }

    private fun evaluateBatteryAlerts() {
        val pct = _batteryPercent.value
        val charging = _isCharging.value
        val current = uiState.value
        val settings = current.settings
        val ldt = current.activeLocalDateTime
        val isNight = AppSettings.isInNightMicOffWindow(ldt)

        if (charging) {
            wasChargingPrevious = true
            lowBatteryAlertedWhileUnplugged = false
            dismissedUnpluggedNightSession = false
            if (!isUnpluggedPopupPreview) {
                _showNightUnpluggedPopup.value = false
            }
            _lowBatteryBannerMessage.value = null
            return
        }

        if (!wasChargingPrevious && charging) {
            dismissedUnpluggedNightSession = false
        }
        wasChargingPrevious = false

        // Stay-only gate: low-battery & night unplugged alerts apply at Home / Residence / Hotel only (not diners/malls)
        if (!current.isNightBatteryStayAllowed) {
            if (!isUnpluggedPopupPreview) {
                _showNightUnpluggedPopup.value = false
            }
            _lowBatteryBannerMessage.value = null
            return
        }

        // 9 PM - 6 AM giant bedside unplugged popup
        if (isNight && settings.unpluggedNightPopupEnabled && !dismissedUnpluggedNightSession) {
            if (!_showNightUnpluggedPopup.value) {
                isUnpluggedPopupPreview = false
                _showNightUnpluggedPopup.value = true
                triggerNightDimPeek(7_000L)
            }
        } else if (!isNight && !isUnpluggedPopupPreview) {
            _showNightUnpluggedPopup.value = false
        }

        // Battery at or below 11% reminder
        if (pct != null && pct <= 11) {
            _lowBatteryBannerMessage.value = if (isNight) {
                "Battery at $pct% (Night) — Plug in your phone so it doesn't die overnight."
            } else {
                "Battery low ($pct%) — Plug in your charger now."
            }

            if (!lowBatteryAlertedWhileUnplugged) {
                lowBatteryAlertedWhileUnplugged = true
                if (isNight && settings.lowBatteryNightToneEnabled) {
                    alarmSoundPlayer.playGentleBatteryChime(settings.whisperModeEnabled)
                    if (settings.samiSpeakReplies) {
                        samiVoiceManager.speak(
                            text = "Battery is at $pct percent. Please plug in your charger.",
                            resumeWakeAfter = true,
                            forceSpeak = false
                        )
                    }
                }
            }
        } else if (pct != null && pct > 15) {
            lowBatteryAlertedWhileUnplugged = false
            _lowBatteryBannerMessage.value = null
        }
    }

    fun previewNightUnpluggedPopup() {
        isUnpluggedPopupPreview = true
        _showNightUnpluggedPopup.value = true
        triggerNightDimPeek(7_000L)
    }

    fun dismissNightUnpluggedPopup() {
        isUnpluggedPopupPreview = false
        dismissedUnpluggedNightSession = true
        _showNightUnpluggedPopup.value = false
    }

    fun dismissLowBatteryBanner() {
        _lowBatteryBannerMessage.value = null
    }

    private fun updateStayClassification(
        loc: LocationInfo?,
        savedPlaces: List<SavedStayPlace>,
        residencesOnly: Boolean
    ) {
        val result = StayPlaceClassifier.classifyPlace(loc, savedPlaces, residencesOnly)
        _stayStatus.value = StayStatus(
            isTrackingEnabled = residencesOnly,
            isCurrentlyTracked = result.shouldTrack,
            placeLabel = result.placeLabel,
            category = result.category,
            detailText = result.detailText
        )

        // Update lastVisited timestamp ONLY if stay is Home / Residence / Hotel
        if (loc != null && result.shouldTrack &&
            (result.category == StayPlaceCategory.HOME ||
                result.category == StayPlaceCategory.RESIDENCE ||
                result.category == StayPlaceCategory.HOTEL)
        ) {
            val matched = result.matchedSavedPlace
            if (matched != null && System.currentTimeMillis() - matched.lastVisitedEpochMillis > 120_000L) {
                val updated = savedPlaces.map {
                    if (it.id == matched.id) it.copy(lastVisitedEpochMillis = System.currentTimeMillis()) else it
                }
                viewModelScope.launch { settingsRepository.saveStays(updated) }
            }
        }
    }

    fun saveCurrentSpotAsStay(category: StayPlaceCategory) {
        val loc = _locationInfo.value ?: return
        if (loc.latitude == 0.0 && loc.longitude == 0.0) return
        val label = loc.placeHint.ifBlank { loc.cityName.ifBlank { category.displayName } }
        val entry = SavedStayPlace(
            id = UUID.randomUUID().toString(),
            name = label,
            category = category,
            latitude = loc.latitude,
            longitude = loc.longitude,
            lastVisitedEpochMillis = System.currentTimeMillis()
        )
        val filtered = savedStaysFlow.value.filter {
            StayPlaceClassifier.distanceMeters(it.latitude, it.longitude, loc.latitude, loc.longitude) > 350.0
        }
        viewModelScope.launch { settingsRepository.saveStays(filtered + entry) }
    }

    fun clearSavedStays() {
        viewModelScope.launch { settingsRepository.saveStays(emptyList()) }
    }

    // Music & Bluetooth controls
    fun addMusicUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val updated = musicManager.addUserAudioUris(uris)
        viewModelScope.launch { settingsRepository.saveUserTracks(updated) }
    }

    fun selectMusicService(service: MusicServiceSource) = musicManager.selectMusicService(service)
    fun openMusicService(service: MusicServiceSource, query: String = "") =
        musicManager.openMusicService(service, query)
    fun selectAndPlayTrack(trackId: String) = musicManager.selectAndPlay(trackId)
    fun toggleMusicPlayPause() = musicManager.togglePlayPause()
    fun nextMusicTrack() = musicManager.nextTrack()
    fun previousMusicTrack() = musicManager.previousTrack()
    fun setMusicVolume(volume: Float) = musicManager.setVolume(volume)
    fun toggleMusicRepeat() = musicManager.toggleRepeatOne()
    fun refreshBluetoothDevices() = musicManager.refreshAudioAndBluetoothState()

    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { getApplication<Application>().startActivity(intent) }
    }

    fun onForegroundChanged(isForeground: Boolean) {
        samiVoiceManager.setForegroundActive(isForeground)
    }

    fun onLocationPermissionResult(granted: Boolean) {
        val actual = granted || locationTracker.hasLocationPermission()
        _hasLocationPermission.value = actual
        if (actual) {
            startLocationUpdates()
        }
        refreshLocationAndWeather()
    }

    fun onMicPermissionResult(
        granted: Boolean,
        startListeningNow: Boolean = false,
        showErrorOnDeny: Boolean = true
    ) {
        val actual = granted || samiVoiceManager.hasMicPermission()
        _hasMicPermission.value = actual
        if (actual) {
            samiVoiceManager.setWakeWordEnabled(uiState.value.isSamiWakeScheduledOn)
            if (startListeningNow) {
                samiVoiceManager.startManualCommandListening()
            }
        } else {
            viewModelScope.launch { settingsRepository.setSamiWakeWordEnabled(false) }
            if (showErrorOnDeny) {
                _samiError.value = "Microphone permission is needed for voice input, or you can type below."
            }
        }
    }

    fun syncPermissionState() {
        val actualLoc = locationTracker.hasLocationPermission()
        if (actualLoc != _hasLocationPermission.value) {
            _hasLocationPermission.value = actualLoc
            if (actualLoc) {
                startLocationUpdates()
                refreshLocationAndWeather()
            }
        }
        val actualMic = samiVoiceManager.hasMicPermission()
        if (actualMic != _hasMicPermission.value) {
            _hasMicPermission.value = actualMic
            samiVoiceManager.setWakeWordEnabled(
                uiState.value.isSamiWakeScheduledOn && actualMic
            )
        }
        musicManager.refreshAudioAndBluetoothState()
        musicManager.refreshExternalPlaybackState()
    }

    fun openSamiAssistant(autoListen: Boolean = false) {
        farewellCloseJob?.cancel()
        triggerNightDimPeek(5_500L)
        _samiIsOpen.value = true
        _samiError.value = null
        samiVoiceManager.setKeepConversationActive(true)
        if (autoListen && samiVoiceManager.hasMicPermission()) {
            samiVoiceManager.startManualCommandListening()
        }
    }

    fun closeSamiAssistant() {
        farewellCloseJob?.cancel()
        _samiIsOpen.value = false
        samiVoiceManager.setKeepConversationActive(false)
        samiVoiceManager.ensureWakeListening()
    }

    fun onSamiOrbTap(requestMicPermission: () -> Unit) {
        _samiError.value = null
        if (!samiVoiceManager.hasMicPermission()) {
            requestMicPermission()
            return
        }
        if (samiVoiceManager.voiceMode.value == SamiVoiceMode.CAPTURING_COMMAND) {
            samiVoiceManager.stopAllListening()
        } else {
            samiVoiceManager.startManualCommandListening()
        }
    }

    fun stopSamiSpeaking() {
        samiVoiceManager.stopSpeaking()
    }

    fun setSamiWakeWordEnabled(enabled: Boolean, requestMicPermission: () -> Unit) {
        if (enabled && !samiVoiceManager.hasMicPermission()) {
            viewModelScope.launch { settingsRepository.setSamiWakeWordEnabled(true) }
            requestMicPermission()
            return
        }
        viewModelScope.launch {
            settingsRepository.setSamiWakeWordEnabled(enabled)
        }
        val current = uiState.value
        val allowNow = !(current.settings.samiMuteMicAtNight &&
            AppSettings.isInNightMicOffWindow(current.activeLocalDateTime)) &&
            !(current.settings.pauseMicWhileMusicPlaying && current.musicState.isAnyMusicPlaying)
        samiVoiceManager.setWakeWordEnabled(enabled && allowNow && samiVoiceManager.hasMicPermission())
    }

    fun setSamiMuteMicAtNight(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSamiMuteMicAtNight(enabled)
        }
        val current = uiState.value
        val mutedNow = enabled && AppSettings.isInNightMicOffWindow(current.activeLocalDateTime)
        val pausedByMusic = current.settings.pauseMicWhileMusicPlaying && current.musicState.isAnyMusicPlaying
        val shouldListen = current.settings.samiWakeWordEnabled && !mutedNow && !pausedByMusic &&
            samiVoiceManager.hasMicPermission()
        samiVoiceManager.setWakeWordEnabled(shouldListen)
    }

    fun setPauseMicWhileMusicPlaying(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setPauseMicWhileMusicPlaying(enabled)
        }
        val current = uiState.value
        val pausedByMusic = enabled && current.musicState.isAnyMusicPlaying
        val shouldListen = current.settings.samiWakeWordEnabled && !current.isSamiNightMicMuted && !pausedByMusic &&
            samiVoiceManager.hasMicPermission()
        samiVoiceManager.setWakeWordEnabled(shouldListen)
    }

    fun setSamiSpeakReplies(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSamiSpeakReplies(enabled)
        }
        samiVoiceManager.setSpeakReplies(enabled)
    }

    fun setSamiVoicePitch(pitch: Float) {
        viewModelScope.launch { settingsRepository.setSamiVoicePitch(pitch) }
    }

    fun setSamiVoiceSpeed(speed: Float) {
        viewModelScope.launch { settingsRepository.setSamiVoiceSpeed(speed) }
    }

    fun setSamiVoiceName(name: String) {
        viewModelScope.launch { settingsRepository.setSamiVoiceName(name) }
    }

    fun applySamiVoicePreset(preset: SamiVoicePreset) {
        viewModelScope.launch {
            settingsRepository.applySamiVoicePreset(preset.pitch, preset.speed)
        }
    }

    fun setSamiLanguage(language: SamiLanguage) {
        viewModelScope.launch { settingsRepository.setSamiLanguage(language) }
    }

    fun previewSamiVoice() {
        samiVoiceManager.previewVoice()
    }

    fun askSami(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return

        farewellCloseJob?.cancel()
        samiRequestJob?.cancel()
        samiVoiceManager.stopSpeaking()

        _samiMessages.value = _samiMessages.value + SamiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed
        )
        _samiStreamingReply.value = ""
        _samiError.value = null

        val currentUi = uiState.value

        if (SamiPhraseMatcher.isFarewellIntent(trimmed)) {
            _samiIsThinking.value = false
            samiVoiceManager.setKeepConversationActive(false)
            val farewellReply = if (SamiPhraseMatcher.isNightFarewell(trimmed)) {
                if (currentUi.settings.samiLanguage == SamiLanguage.AUTO ||
                    currentUi.settings.samiLanguage == SamiLanguage.ENGLISH
                ) {
                    "Good night! Sleep well."
                } else {
                    currentUi.settings.samiLanguage.farewellText
                }
            } else {
                currentUi.settings.samiLanguage.farewellText
            }
            _samiMessages.value = _samiMessages.value + SamiChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = farewellReply
            )
            val spokeDelayNeeded = !currentUi.settings.samiSpeakReplies
            samiVoiceManager.speak(farewellReply, resumeWakeAfter = true) {
                farewellCloseJob?.cancel()
                farewellCloseJob = viewModelScope.launch {
                    if (spokeDelayNeeded) delay(750L)
                    closeSamiAssistant()
                }
            }
            return
        }

        val isOnline = isNetworkCurrentlyOnline(getApplication())
        _isOfflineMode.value = !isOnline

        val localHandled = SamiOfflineBrain.tryHandleLocally(
            prompt = trimmed,
            localDateTime = currentUi.activeLocalDateTime,
            settings = currentUi.settings,
            location = currentUi.locationInfo,
            weather = currentUi.weatherData,
            batteryPercent = currentUi.batteryPercent,
            isCharging = currentUi.isCharging,
            alarms = currentUi.alarms,
            musicState = currentUi.musicState,
            stayStatus = currentUi.stayStatus,
            isOnline = isOnline
        )

        if (localHandled != null) {
            _samiIsThinking.value = false
            executeOfflineAction(localHandled.action)
            deliverSamiFinalReply(localHandled.replyText)
            return
        }

        _samiIsThinking.value = true

        val contextSummary = buildString {
            val ldt = currentUi.activeLocalDateTime
            append("Local time=")
            append(Formatters.formatHourMinute(ldt, currentUi.settings.use24HourFormat))
            if (!currentUi.settings.use24HourFormat) {
                append(" ")
                append(Formatters.formatAmPm(ldt))
            }
            append(", Date=")
            append(Formatters.formatFullDate(ldt))
            append(", Location=")
            append(currentUi.locationInfo?.displayLocation ?: currentUi.activeZoneId.id)
            append(", Timezone=")
            append(currentUi.activeZoneId.id)
            currentUi.batteryPercent?.let { pct ->
                append(", Battery=${pct}% (${if (currentUi.isCharging) "Charging" else "Unplugged"})")
            }
            if (currentUi.settings.samiLanguage != SamiLanguage.AUTO) {
                append(", Preferred response language=")
                append(currentUi.settings.samiLanguage.displayName)
            }
            if (currentUi.settings.whisperModeEnabled) {
                append(", Whisper mode=ON (keep reply extra brief, gentle, and quiet for bedtime)")
            }
            if (currentUi.isDifferentFromHome) {
                append(", Home time=")
                append(Formatters.formatHourMinute(currentUi.homeDateTime, currentUi.settings.use24HourFormat))
                append(" (")
                append(currentUi.homeZoneId.id)
                append(")")
            }
            currentUi.weatherData?.let { w ->
                append(", Weather=")
                append(Formatters.formatTemperature(w.temperatureCelsius, currentUi.settings.temperatureUnit))
                append(" ")
                append(w.condition.label)
                append(", Humidity=")
                append("${w.humidityPercent}%")
                append(", Wind=")
                append(Formatters.formatWind(w.windSpeedKmh, currentUi.settings.windUnit))
            }
        }

        samiRequestJob = viewModelScope.launch {
            try {
                var finalReply = ""
                samiAiService.askSamiStream(
                    userRequest = trimmed,
                    ambientContextSummary = contextSummary,
                    history = samiHistory.toList()
                ).collect { event ->
                    when (event) {
                        is SamiStreamEvent.Chunk -> {
                            _samiIsThinking.value = false
                            _samiStreamingReply.value = stripActionTags(event.accumulatedText)
                        }
                        is SamiStreamEvent.Completed -> {
                            finalReply = event.fullText
                        }
                    }
                }

                _samiIsThinking.value = false
                _samiStreamingReply.value = ""
                if (finalReply.isNotBlank()) {
                    val cleanReply = processAiActionTagsAndClean(finalReply)
                    samiHistory.add(content("user") { text(trimmed) })
                    samiHistory.add(content("model") { text(cleanReply) })
                    if (samiHistory.size > 16) {
                        samiHistory.removeAt(0)
                        samiHistory.removeAt(0)
                    }
                    deliverSamiFinalReply(cleanReply)
                } else {
                    resumeFollowUpOrWake()
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Sami Gemini request timed out; falling back offline", e)
                fallbackOfflineReply(trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Sami Gemini request failed; falling back offline", e)
                fallbackOfflineReply(trimmed)
            }
        }
    }

    private fun fallbackOfflineReply(prompt: String) {
        _samiIsThinking.value = false
        _samiStreamingReply.value = ""
        val currentUi = uiState.value
        val offlineRes = SamiOfflineBrain.tryHandleLocally(
            prompt = prompt,
            localDateTime = currentUi.activeLocalDateTime,
            settings = currentUi.settings,
            location = currentUi.locationInfo,
            weather = currentUi.weatherData,
            batteryPercent = currentUi.batteryPercent,
            isCharging = currentUi.isCharging,
            alarms = currentUi.alarms,
            musicState = currentUi.musicState,
            stayStatus = currentUi.stayStatus,
            isOnline = false
        )
        if (offlineRes != null) {
            executeOfflineAction(offlineRes.action)
            deliverSamiFinalReply(offlineRes.replyText)
        } else {
            _samiError.value = "Offline mode active — ask about alarms, reminders, time, weather, or music."
            samiVoiceManager.ensureWakeListening()
        }
    }

    private fun executeOfflineAction(action: SamiOfflineAction?) {
        when (action) {
            is SamiOfflineAction.CreateAlarmOrReminder -> addAlarmReminder(
                hour = action.hour,
                minute = action.minute,
                label = action.label,
                kind = action.kind
            )
            is SamiOfflineAction.PreviewAlarmRing -> previewAlarmRing()
            is SamiOfflineAction.PlayMusic -> musicManager.playCurrent()
            is SamiOfflineAction.PauseMusic -> musicManager.pause()
            is SamiOfflineAction.NextTrack -> musicManager.nextTrack()
            is SamiOfflineAction.OpenMusicService ->
                musicManager.openMusicService(action.service, action.query)
            null -> Unit
        }
    }

    private fun stripActionTags(text: String): String =
        text.replace(Regex("\\[HORIZON_[A-Z_]+(?:\\|[^\\]]*)?\\]"), "").trim()

    private fun processAiActionTagsAndClean(raw: String): String {
        Regex("\\[HORIZON_ALARM\\|(\\d{1,2}):(\\d{2})\\|([^\\]]+)\\]").findAll(raw).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            val min = m.groupValues[2].toIntOrNull()
            val lbl = m.groupValues[3].trim()
            if (h != null && min != null) {
                addAlarmReminder(h, min, lbl, ReminderKind.ALARM)
            }
        }
        Regex("\\[HORIZON_REMINDER\\|(\\d{1,2}):(\\d{2})\\|([^\\]]+)\\]").findAll(raw).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            val min = m.groupValues[2].toIntOrNull()
            val lbl = m.groupValues[3].trim()
            if (h != null && min != null) {
                addAlarmReminder(h, min, lbl, ReminderKind.TIME_REMINDER)
            }
        }
        if (raw.contains("[HORIZON_PREVIEW_ALARM]")) {
            previewAlarmRing()
        }
        Regex("\\[HORIZON_MUSIC_SERVICE\\|([^|\\]]+)(?:\\|([^\\]]*))?\\]").findAll(raw).forEach { m ->
            val svcName = m.groupValues[1].trim().uppercase()
            val query = m.groupValues[2].trim()
            val service = when (svcName) {
                "SPOTIFY" -> MusicServiceSource.SPOTIFY
                "YOUTUBE_MUSIC", "YTMUSIC", "YT_MUSIC" -> MusicServiceSource.YOUTUBE_MUSIC
                "BUILTIN_OFFLINE", "BUILT_IN", "BUILTIN" -> MusicServiceSource.BUILTIN_OFFLINE
                else -> null
            }
            if (service != null) {
                musicManager.openMusicService(service, query)
            }
        }
        if (raw.contains("[HORIZON_PLAY_MUSIC]")) {
            musicManager.playCurrent()
        }
        return stripActionTags(raw)
    }

    private fun deliverSamiFinalReply(replyText: String) {
        _samiMessages.value = _samiMessages.value + SamiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = false,
            text = replyText
        )
        samiVoiceManager.speak(replyText, resumeWakeAfter = false) {
            resumeFollowUpOrWake()
        }
    }

    private fun resumeFollowUpOrWake() {
        if (uiState.value.isSamiMusicMicPaused) {
            return
        }
        if (_samiIsOpen.value) {
            samiVoiceManager.startFollowUpListening()
        } else {
            samiVoiceManager.ensureWakeListening()
        }
    }

    private fun startLocationUpdates() {
        locationObserverJob?.cancel()
        locationObserverJob = viewModelScope.launch {
            locationTracker.observeLocationChanges()
                .distinctUntilChanged { old, new ->
                    kotlin.math.abs(old.latitude - new.latitude) < 0.01 &&
                        kotlin.math.abs(old.longitude - new.longitude) < 0.01
                }
                .collect { coords ->
                    fetchForCoordinates(coords)
                }
        }
    }

    fun refreshLocationAndWeather() {
        viewModelScope.launch {
            _hasLocationPermission.value = locationTracker.hasLocationPermission()
            _isWeatherLoading.value = true
            _weatherError.value = null
            when (val result = repository.fetchWeatherAndLocation()) {
                is HorizonDataResult.Success -> {
                    _locationInfo.value = result.location
                    _weatherData.value = result.weather
                    _weatherError.value = null
                    settingsRepository.saveCachedWeatherAndLocation(result.location, result.weather)
                    val newLocalDate = ZonedDateTime.now(result.location.zoneId).toLocalDate()
                    _selectedDate.value = newLocalDate
                    _selectedMonth.value = YearMonth.from(newLocalDate)
                }
                is HorizonDataResult.Error -> {
                    if (_locationInfo.value == null) {
                        result.location?.let { _locationInfo.value = it }
                    }
                    if (_weatherData.value == null) {
                        _weatherError.value = result.message
                    }
                }
            }
            _isWeatherLoading.value = false
        }
    }

    private suspend fun fetchForCoordinates(coords: com.example.data.Coordinates) {
        _isWeatherLoading.value = true
        when (val result = repository.fetchWeatherAndLocation(coords)) {
            is HorizonDataResult.Success -> {
                _locationInfo.value = result.location
                _weatherData.value = result.weather
                _weatherError.value = null
                settingsRepository.saveCachedWeatherAndLocation(result.location, result.weather)
            }
            is HorizonDataResult.Error -> {
                if (_locationInfo.value == null) {
                    result.location?.let { _locationInfo.value = it }
                }
                if (_weatherData.value == null) {
                    _weatherError.value = result.message
                }
            }
        }
        _isWeatherLoading.value = false
    }

    fun setAodMode(active: Boolean) {
        _isAodMode.value = active
    }

    fun setLandscapeFullscreen(active: Boolean) {
        _isLandscapeFullscreen.value = active
    }

    fun toggleLandscapeFullscreen() {
        _isLandscapeFullscreen.value = !_isLandscapeFullscreen.value
    }

    fun selectMonth(month: YearMonth) {
        _selectedMonth.value = month
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        _selectedMonth.value = YearMonth.from(date)
    }

    fun jumpToToday() {
        val today = ZonedDateTime.ofInstant(_nowInstant.value, uiState.value.activeZoneId).toLocalDate()
        _selectedDate.value = today
        _selectedMonth.value = YearMonth.from(today)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setAlwaysOnKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAlwaysOnKeepScreenAwake(enabled) }
    }

    fun setAutoNightDimEnabled(enabled: Boolean) {
        if (!enabled) {
            nightPeekJob?.cancel()
            nightPreviewJob?.cancel()
            _isNightDimPeek.value = false
            _isNightDimPreview.value = false
        }
        viewModelScope.launch { settingsRepository.setAutoNightDimEnabled(enabled) }
    }

    fun setNightDimBrightness(brightness: Float) {
        viewModelScope.launch { settingsRepository.setNightDimBrightness(brightness) }
        if (_isNightDimPreview.value) {
            scheduleNightPreviewTimeout()
        }
    }

    fun setNightDimStartHour(hour: Int) {
        viewModelScope.launch { settingsRepository.setNightDimStartHour(hour) }
    }

    fun setNightDimEndHour(hour: Int) {
        viewModelScope.launch { settingsRepository.setNightDimEndHour(hour) }
    }

    fun setAutoNightDarkMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoNightDarkMode(enabled) }
    }

    fun triggerNightDimPreview() {
        if (_isNightDimPreview.value) {
            nightPreviewJob?.cancel()
            _isNightDimPreview.value = false
            return
        }
        _isNightDimPreview.value = true
        scheduleNightPreviewTimeout()
    }

    private fun scheduleNightPreviewTimeout() {
        nightPreviewJob?.cancel()
        nightPreviewJob = viewModelScope.launch {
            delay(5_000L)
            _isNightDimPreview.value = false
        }
    }

    fun setWhisperModeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWhisperModeEnabled(enabled) }
    }

    fun toggleWhisperMode() {
        val next = !uiState.value.settings.whisperModeEnabled
        viewModelScope.launch { settingsRepository.setWhisperModeEnabled(next) }
    }

    fun setLowBatteryNightToneEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLowBatteryNightToneEnabled(enabled) }
    }

    fun setUnpluggedNightPopupEnabled(enabled: Boolean) {
        if (!enabled) {
            _showNightUnpluggedPopup.value = false
        }
        viewModelScope.launch { settingsRepository.setUnpluggedNightPopupEnabled(enabled) }
    }

    fun setStayTrackingResidencesOnly(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setStayTrackingResidencesOnly(enabled) }
    }

    fun setUseBluetoothMicInput(enabled: Boolean) {
        samiVoiceManager.setUseBluetoothMicInput(enabled)
        viewModelScope.launch { settingsRepository.setUseBluetoothMicInput(enabled) }
    }

    fun triggerNightDimPeek(durationMs: Long = 4_500L) {
        if (uiState.value.nightDimStage == NightDimStage.OFF) return
        if (uiState.value.isNightDimPreview) return
        nightPeekJob?.cancel()
        _isNightDimPeek.value = true
        nightPeekJob = viewModelScope.launch {
            delay(durationMs)
            _isNightDimPeek.value = false
        }
    }

    fun setAodBrightness(brightness: Float) {
        viewModelScope.launch { settingsRepository.setAodBrightness(brightness) }
    }

    fun setImmersiveFullscreen(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setImmersiveFullscreen(enabled) }
    }

    fun setAutoLocationTimezone(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoLocationTimezone(enabled) }
    }

    fun setUse24HourFormat(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setUse24HourFormat(enabled) }
    }

    fun setShowSeconds(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowSeconds(enabled) }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch { settingsRepository.setTemperatureUnit(unit) }
    }

    fun setWindUnit(unit: WindUnit) {
        viewModelScope.launch { settingsRepository.setWindUnit(unit) }
    }

    fun setHomeTimezoneId(zoneId: String) {
        viewModelScope.launch { settingsRepository.setHomeTimezoneId(zoneId) }
    }

    override fun onCleared() {
        super.onCleared()
        samiVoiceManager.release()
        alarmSoundPlayer.stopAlarmRing()
        musicManager.release()
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        runCatching {
            getApplication<Application>().unregisterReceiver(systemReceiver)
        }
    }
}
