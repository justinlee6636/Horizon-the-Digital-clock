package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AlarmReminder
import com.example.model.AppSettings
import com.example.model.LocationInfo
import com.example.model.MusicTrack
import com.example.model.SamiLanguage
import com.example.model.SavedStayPlace
import com.example.model.TemperatureUnit
import com.example.model.ThemeMode
import com.example.model.WeatherData
import com.example.model.WindUnit
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.TimeZone

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "horizon_settings")

class SettingsRepository(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val alarmsAdapter = moshi.adapter<List<AlarmReminder>>(
        Types.newParameterizedType(List::class.java, AlarmReminder::class.java)
    )
    private val staysAdapter = moshi.adapter<List<SavedStayPlace>>(
        Types.newParameterizedType(List::class.java, SavedStayPlace::class.java)
    )
    private val tracksAdapter = moshi.adapter<List<MusicTrack>>(
        Types.newParameterizedType(List::class.java, MusicTrack::class.java)
    )
    private val weatherAdapter = moshi.adapter(WeatherData::class.java)
    private val locationAdapter = moshi.adapter(LocationInfo::class.java)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ALWAYS_ON_AWAKE = booleanPreferencesKey("always_on_keep_screen_awake")
        val AOD_BRIGHTNESS = floatPreferencesKey("aod_brightness")
        val IMMERSIVE_FULLSCREEN = booleanPreferencesKey("immersive_fullscreen")
        val AUTO_LOCATION_TIMEZONE = booleanPreferencesKey("auto_location_timezone")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val SHOW_SECONDS = booleanPreferencesKey("show_seconds")
        val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
        val WIND_UNIT = stringPreferencesKey("wind_unit")
        val HOME_TIMEZONE_ID = stringPreferencesKey("home_timezone_id")
        val SAMI_WAKE_WORD = booleanPreferencesKey("sami_wake_word_enabled")
        val SAMI_MUTE_MIC_AT_NIGHT = booleanPreferencesKey("sami_mute_mic_at_night")
        val PAUSE_MIC_WHILE_MUSIC = booleanPreferencesKey("pause_mic_while_music_playing")
        val SAMI_SPEAK_REPLIES = booleanPreferencesKey("sami_speak_replies")
        val SAMI_VOICE_PITCH = floatPreferencesKey("sami_voice_pitch")
        val SAMI_VOICE_SPEED = floatPreferencesKey("sami_voice_speed")
        val SAMI_VOICE_NAME = stringPreferencesKey("sami_voice_name")
        val SAMI_LANGUAGE = stringPreferencesKey("sami_language")
        val AUTO_NIGHT_DIM = booleanPreferencesKey("auto_night_dim_enabled")
        val NIGHT_DIM_BRIGHTNESS = floatPreferencesKey("night_dim_brightness")
        val NIGHT_DIM_START_HOUR = intPreferencesKey("night_dim_start_hour")
        val NIGHT_DIM_END_HOUR = intPreferencesKey("night_dim_end_hour")
        val AUTO_NIGHT_DARK_MODE = booleanPreferencesKey("auto_night_dark_mode")
        val WHISPER_MODE = booleanPreferencesKey("whisper_mode_enabled")
        val LOW_BATTERY_NIGHT_TONE = booleanPreferencesKey("low_battery_night_tone")
        val UNPLUGGED_NIGHT_POPUP = booleanPreferencesKey("unplugged_night_popup")
        val STAY_RESIDENCES_ONLY = booleanPreferencesKey("stay_residences_only")
        val USE_BLUETOOTH_MIC_INPUT = booleanPreferencesKey("use_bluetooth_mic_input")
        val ALARMS_JSON = stringPreferencesKey("alarms_json")
        val SAVED_STAYS_JSON = stringPreferencesKey("saved_stays_json")
        val USER_TRACKS_JSON = stringPreferencesKey("user_tracks_json")
        val CACHED_WEATHER_JSON = stringPreferencesKey("cached_weather_json")
        val CACHED_LOCATION_JSON = stringPreferencesKey("cached_location_json")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            alwaysOnKeepScreenAwake = prefs[Keys.ALWAYS_ON_AWAKE] ?: true,
            aodBrightness = (prefs[Keys.AOD_BRIGHTNESS] ?: 0.72f).coerceIn(0.25f, 1.0f),
            immersiveFullscreen = prefs[Keys.IMMERSIVE_FULLSCREEN] ?: false,
            autoLocationTimezone = prefs[Keys.AUTO_LOCATION_TIMEZONE] ?: true,
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: false,
            showSeconds = prefs[Keys.SHOW_SECONDS] ?: true,
            temperatureUnit = prefs[Keys.TEMPERATURE_UNIT]?.let {
                runCatching { TemperatureUnit.valueOf(it) }.getOrNull()
            } ?: TemperatureUnit.CELSIUS,
            windUnit = prefs[Keys.WIND_UNIT]?.let {
                runCatching { WindUnit.valueOf(it) }.getOrNull()
            } ?: WindUnit.KMH,
            homeTimezoneId = prefs[Keys.HOME_TIMEZONE_ID] ?: TimeZone.getDefault().id,
            samiWakeWordEnabled = prefs[Keys.SAMI_WAKE_WORD] ?: false,
            samiMuteMicAtNight = prefs[Keys.SAMI_MUTE_MIC_AT_NIGHT] ?: true,
            pauseMicWhileMusicPlaying = prefs[Keys.PAUSE_MIC_WHILE_MUSIC] ?: true,
            samiSpeakReplies = prefs[Keys.SAMI_SPEAK_REPLIES] ?: true,
            samiVoicePitch = (prefs[Keys.SAMI_VOICE_PITCH] ?: 1.06f).coerceIn(0.70f, 1.45f),
            samiVoiceSpeed = (prefs[Keys.SAMI_VOICE_SPEED] ?: 1.02f).coerceIn(0.75f, 1.40f),
            samiVoiceName = prefs[Keys.SAMI_VOICE_NAME] ?: "",
            samiLanguage = prefs[Keys.SAMI_LANGUAGE]?.let {
                runCatching { SamiLanguage.valueOf(it) }.getOrNull()
            } ?: SamiLanguage.AUTO,
            autoNightDimEnabled = prefs[Keys.AUTO_NIGHT_DIM] ?: true,
            nightDimBrightness = (prefs[Keys.NIGHT_DIM_BRIGHTNESS] ?: 0.14f).coerceIn(0.02f, 0.55f),
            nightDimStartHour = (prefs[Keys.NIGHT_DIM_START_HOUR] ?: 21).coerceIn(0, 23),
            nightDimEndHour = (prefs[Keys.NIGHT_DIM_END_HOUR] ?: 6).coerceIn(0, 23),
            autoNightDarkMode = prefs[Keys.AUTO_NIGHT_DARK_MODE] ?: true,
            whisperModeEnabled = prefs[Keys.WHISPER_MODE] ?: false,
            lowBatteryNightToneEnabled = prefs[Keys.LOW_BATTERY_NIGHT_TONE] ?: true,
            unpluggedNightPopupEnabled = prefs[Keys.UNPLUGGED_NIGHT_POPUP] ?: true,
            stayTrackingResidencesOnly = prefs[Keys.STAY_RESIDENCES_ONLY] ?: true,
            useBluetoothMicInput = prefs[Keys.USE_BLUETOOTH_MIC_INPUT] ?: true
        )
    }

    val alarmsFlow: Flow<List<AlarmReminder>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.ALARMS_JSON] ?: return@map emptyList()
        runCatching { alarmsAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    val savedStaysFlow: Flow<List<SavedStayPlace>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.SAVED_STAYS_JSON] ?: return@map emptyList()
        runCatching { staysAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    val userTracksFlow: Flow<List<MusicTrack>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.USER_TRACKS_JSON] ?: return@map emptyList()
        runCatching { tracksAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    val cachedWeatherFlow: Flow<WeatherData?> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.CACHED_WEATHER_JSON] ?: return@map null
        runCatching { weatherAdapter.fromJson(raw) }.getOrNull()
    }

    val cachedLocationFlow: Flow<LocationInfo?> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.CACHED_LOCATION_JSON] ?: return@map null
        runCatching { locationAdapter.fromJson(raw) }.getOrNull()
    }

    suspend fun saveAlarms(alarms: List<AlarmReminder>) {
        context.dataStore.edit { it[Keys.ALARMS_JSON] = alarmsAdapter.toJson(alarms) }
    }

    suspend fun saveStays(stays: List<SavedStayPlace>) {
        context.dataStore.edit { it[Keys.SAVED_STAYS_JSON] = staysAdapter.toJson(stays) }
    }

    suspend fun saveUserTracks(tracks: List<MusicTrack>) {
        context.dataStore.edit { it[Keys.USER_TRACKS_JSON] = tracksAdapter.toJson(tracks) }
    }

    suspend fun saveCachedWeatherAndLocation(location: LocationInfo?, weather: WeatherData?) {
        context.dataStore.edit { prefs ->
            location?.let { prefs[Keys.CACHED_LOCATION_JSON] = locationAdapter.toJson(it) }
            weather?.let { prefs[Keys.CACHED_WEATHER_JSON] = weatherAdapter.toJson(it) }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAlwaysOnKeepScreenAwake(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALWAYS_ON_AWAKE] = enabled }
    }

    suspend fun setAodBrightness(brightness: Float) {
        context.dataStore.edit { it[Keys.AOD_BRIGHTNESS] = brightness.coerceIn(0.25f, 1.0f) }
    }

    suspend fun setImmersiveFullscreen(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IMMERSIVE_FULLSCREEN] = enabled }
    }

    suspend fun setAutoLocationTimezone(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LOCATION_TIMEZONE] = enabled }
    }

    suspend fun setUse24HourFormat(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_24_HOUR] = enabled }
    }

    suspend fun setShowSeconds(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SECONDS] = enabled }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.dataStore.edit { it[Keys.TEMPERATURE_UNIT] = unit.name }
    }

    suspend fun setWindUnit(unit: WindUnit) {
        context.dataStore.edit { it[Keys.WIND_UNIT] = unit.name }
    }

    suspend fun setHomeTimezoneId(zoneId: String) {
        context.dataStore.edit { it[Keys.HOME_TIMEZONE_ID] = zoneId }
    }

    suspend fun setSamiWakeWordEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAMI_WAKE_WORD] = enabled }
    }

    suspend fun setSamiMuteMicAtNight(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAMI_MUTE_MIC_AT_NIGHT] = enabled }
    }

    suspend fun setPauseMicWhileMusicPlaying(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PAUSE_MIC_WHILE_MUSIC] = enabled }
    }

    suspend fun setSamiSpeakReplies(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAMI_SPEAK_REPLIES] = enabled }
    }

    suspend fun setSamiVoicePitch(pitch: Float) {
        context.dataStore.edit { it[Keys.SAMI_VOICE_PITCH] = pitch.coerceIn(0.70f, 1.45f) }
    }

    suspend fun setSamiVoiceSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.SAMI_VOICE_SPEED] = speed.coerceIn(0.75f, 1.40f) }
    }

    suspend fun setSamiVoiceName(name: String) {
        context.dataStore.edit { it[Keys.SAMI_VOICE_NAME] = name }
    }

    suspend fun applySamiVoicePreset(pitch: Float, speed: Float) {
        context.dataStore.edit {
            it[Keys.SAMI_VOICE_PITCH] = pitch.coerceIn(0.70f, 1.45f)
            it[Keys.SAMI_VOICE_SPEED] = speed.coerceIn(0.75f, 1.40f)
        }
    }

    suspend fun setSamiLanguage(language: SamiLanguage) {
        context.dataStore.edit {
            it[Keys.SAMI_LANGUAGE] = language.name
            it[Keys.SAMI_VOICE_NAME] = ""
        }
    }

    suspend fun setAutoNightDimEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_NIGHT_DIM] = enabled }
    }

    suspend fun setNightDimBrightness(brightness: Float) {
        context.dataStore.edit {
            it[Keys.NIGHT_DIM_BRIGHTNESS] = brightness.coerceIn(0.02f, 0.55f)
        }
    }

    suspend fun setNightDimStartHour(hour: Int) {
        context.dataStore.edit { it[Keys.NIGHT_DIM_START_HOUR] = ((hour % 24) + 24) % 24 }
    }

    suspend fun setNightDimEndHour(hour: Int) {
        context.dataStore.edit { it[Keys.NIGHT_DIM_END_HOUR] = ((hour % 24) + 24) % 24 }
    }

    suspend fun setAutoNightDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_NIGHT_DARK_MODE] = enabled }
    }

    suspend fun setWhisperModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WHISPER_MODE] = enabled }
    }

    suspend fun setLowBatteryNightToneEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOW_BATTERY_NIGHT_TONE] = enabled }
    }

    suspend fun setUnpluggedNightPopupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.UNPLUGGED_NIGHT_POPUP] = enabled }
    }

    suspend fun setStayTrackingResidencesOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STAY_RESIDENCES_ONLY] = enabled }
    }

    suspend fun setUseBluetoothMicInput(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_BLUETOOTH_MIC_INPUT] = enabled }
    }
}
