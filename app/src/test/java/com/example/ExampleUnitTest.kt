package com.example

import com.example.ai.SamiOfflineAction
import com.example.ai.SamiOfflineBrain
import com.example.ai.SamiPhraseMatcher
import com.example.data.StayPlaceClassifier
import com.example.model.AlarmReminder
import com.example.model.AlarmSoundStyle
import com.example.model.AppSettings
import com.example.model.LocationInfo
import com.example.model.LocationSource
import com.example.model.MusicPlayerState
import com.example.model.MusicServiceSource
import com.example.model.ReminderKind
import com.example.model.SavedStayPlace
import com.example.model.StayPlaceCategory
import com.example.model.StayStatus
import com.example.model.TemperatureUnit
import com.example.model.ThemeMode
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import com.example.model.WindUnit
import com.example.ui.Formatters
import com.example.ui.HorizonUiState
import com.example.ui.NightDimStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class ExampleUnitTest {

    @Test
    fun temperatureFormatting_convertsCelsiusAndFahrenheit() {
        assertEquals("20°C", Formatters.formatTemperature(20.0, TemperatureUnit.CELSIUS))
        assertEquals("68°F", Formatters.formatTemperature(20.0, TemperatureUnit.FAHRENHEIT))
    }

    @Test
    fun windFormatting_convertsKmhAndMph() {
        assertEquals("100 km/h", Formatters.formatWind(100.0, WindUnit.KMH))
        assertEquals("62 mph", Formatters.formatWind(100.0, WindUnit.MPH))
    }

    @Test
    fun timezoneComparison_detectsTravelDifference() {
        val instant = Instant.parse("2026-12-17T12:00:00Z")
        val state = HorizonUiState(
            settings = AppSettings(homeTimezoneId = "America/New_York"),
            nowInstant = instant,
            activeZoneId = ZoneId.of("Asia/Tokyo")
        )
        assertTrue(state.isDifferentFromHome)
        val diff = Formatters.formatTimeDifference(
            localZone = state.activeZoneId,
            homeZone = state.homeZoneId,
            instant = instant
        )
        assertEquals("14h ahead of Home", diff)
    }

    @Test
    fun wmoWeatherCode_mapsCorrectly() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmoCode(0))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(63))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(95))
    }

    @Test
    fun nightDimStage_scheduleMatchesNinePmAndMidnight() {
        val utc = ZoneId.of("UTC")
        val evening = HorizonUiState(
            settings = AppSettings(autoNightDimEnabled = true),
            nowInstant = Instant.parse("2026-12-17T21:00:00Z"),
            activeZoneId = utc
        )
        val midnight = evening.copy(nowInstant = Instant.parse("2026-12-18T00:00:00Z"))
        val morning = evening.copy(nowInstant = Instant.parse("2026-12-18T06:00:00Z"))
        val disabled = midnight.copy(settings = AppSettings(autoNightDimEnabled = false))

        assertEquals(NightDimStage.EVENING_9PM, evening.nightDimStage)
        assertEquals(NightDimStage.MIDNIGHT, midnight.nightDimStage)
        assertEquals(NightDimStage.OFF, morning.nightDimStage)
        assertEquals(NightDimStage.OFF, disabled.nightDimStage)

        val midnightPeek = midnight.copy(isNightDimPeek = true)
        assertTrue(midnightPeek.effectiveWindowBrightness > midnight.effectiveWindowBrightness)
        assertTrue(midnightPeek.effectiveNightScrimAlpha < midnight.effectiveNightScrimAlpha)
    }

    @Test
    fun nightDim_adjustableScheduleBrightnessAndNightSafeTheme() {
        val utc = ZoneId.of("UTC")
        val customSettings = AppSettings(
            themeMode = ThemeMode.LIGHT,
            autoNightDimEnabled = true,
            nightDimBrightness = 0.05f,
            nightDimStartHour = 22,
            nightDimEndHour = 7,
            autoNightDarkMode = true
        )

        val beforeStart = HorizonUiState(
            settings = customSettings,
            nowInstant = Instant.parse("2026-12-17T21:30:00Z"),
            activeZoneId = utc
        )
        assertEquals(NightDimStage.OFF, beforeStart.nightDimStage)
        assertFalse(beforeStart.isNightThemeForced)
        assertEquals(ThemeMode.LIGHT, beforeStart.effectiveThemeMode)

        val lateNight = beforeStart.copy(nowInstant = Instant.parse("2026-12-18T06:30:00Z"))
        assertEquals(NightDimStage.MIDNIGHT, lateNight.nightDimStage)
        assertTrue(lateNight.isNightDimActive)
        assertTrue(lateNight.isNightThemeForced)
        assertEquals(ThemeMode.DARK, lateNight.effectiveThemeMode)
        assertEquals(0.05f, lateNight.effectiveWindowBrightness, 0.001f)

        val brighterNight = lateNight.copy(
            settings = customSettings.copy(nightDimBrightness = 0.40f, autoNightDarkMode = false)
        )
        assertTrue(brighterNight.effectiveWindowBrightness > lateNight.effectiveWindowBrightness)
        assertTrue(brighterNight.effectiveNightScrimAlpha < lateNight.effectiveNightScrimAlpha)
        assertFalse(brighterNight.isNightThemeForced)
        assertEquals(ThemeMode.LIGHT, brighterNight.effectiveThemeMode)

        val daytimePreview = beforeStart.copy(isNightDimPreview = true)
        assertEquals(NightDimStage.MIDNIGHT, daytimePreview.nightDimStage)
        assertTrue(daytimePreview.isNightDimActive)
        assertEquals(ThemeMode.DARK, daytimePreview.effectiveThemeMode)
    }

    @Test
    fun nightMicOffWindow_mutesFromNinePmToSixAm() {
        val utc = ZoneId.of("UTC")
        val beforeNinePm = HorizonUiState(
            settings = AppSettings(samiWakeWordEnabled = true, samiMuteMicAtNight = true),
            nowInstant = Instant.parse("2026-12-17T20:59:59Z"),
            activeZoneId = utc
        )
        assertFalse(beforeNinePm.isSamiNightMicMuted)
        assertTrue(beforeNinePm.isSamiWakeScheduledOn)

        val atNinePm = beforeNinePm.copy(nowInstant = Instant.parse("2026-12-17T21:00:00Z"))
        assertTrue(atNinePm.isSamiNightMicMuted)
        assertFalse(atNinePm.isSamiWakeScheduledOn)

        val overnight = beforeNinePm.copy(nowInstant = Instant.parse("2026-12-18T05:59:59Z"))
        assertTrue(overnight.isSamiNightMicMuted)
        assertFalse(overnight.isSamiWakeScheduledOn)

        val atSixAm = beforeNinePm.copy(nowInstant = Instant.parse("2026-12-18T06:00:00Z"))
        assertFalse(atSixAm.isSamiNightMicMuted)
        assertTrue(atSixAm.isSamiWakeScheduledOn)

        val unmutedOverride = atNinePm.copy(
            settings = AppSettings(samiWakeWordEnabled = true, samiMuteMicAtNight = false)
        )
        assertFalse(unmutedOverride.isSamiNightMicMuted)
        assertTrue(unmutedOverride.isSamiWakeScheduledOn)
    }

    @Test
    fun samiPhraseMatcher_detectsMultiLanguageWakeAndFarewell() {
        assertTrue(SamiPhraseMatcher.containsWakeWord("Sami"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("Sammy"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("Samie"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("サミー"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("さみ"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("새미"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("Hello, Sami, what's the weather"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("Hola Sami qué hora es"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("こんにちは サミ"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("مرحبا سامي"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("안녕하세요 사미"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("你好萨米"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("嘿，沙米"))
        assertTrue(SamiPhraseMatcher.containsWakeWord("塞米今天天气怎么样"))
        assertEquals("今天天气怎么样", SamiPhraseMatcher.extractAfterWake("塞米今天天气怎么样"))
        assertEquals("what's the weather", SamiPhraseMatcher.extractAfterWake("Hello, Sami, what's the weather"))
        assertEquals("what's the weather", SamiPhraseMatcher.stripLeadingWake("Hello, Sami, what's the weather"))

        assertTrue(SamiPhraseMatcher.isFarewellIntent("goodbye"))
        assertTrue(SamiPhraseMatcher.isFarewellIntent("Good night Sami"))
        assertTrue(SamiPhraseMatcher.isFarewellIntent("Buenas noches"))
        assertTrue(SamiPhraseMatcher.isFarewellIntent("おやすみ"))
        assertTrue(SamiPhraseMatcher.isFarewellIntent("晚安"))
        assertTrue(SamiPhraseMatcher.isFarewellIntent("再見"))
        assertFalse(SamiPhraseMatcher.isFarewellIntent("What does goodbye mean in Spanish?"))
        assertTrue(com.example.model.SamiLanguage.CHINESE.recognitionTagCandidates().contains("zh-CN"))
    }

    @Test
    fun samiOfflineBrain_setsAlarmsRemindersAndAnswersOffline() {
        val now = ZonedDateTime.ofInstant(Instant.parse("2026-12-18T10:00:00Z"), ZoneId.of("UTC"))
        val settings = AppSettings(use24HourFormat = false)
        val cachedWeather = WeatherData(
            temperatureCelsius = 22.0,
            feelsLikeCelsius = 21.0,
            humidityPercent = 55,
            windSpeedKmh = 10.0,
            pressureHpa = 1012.0,
            isDay = true,
            condition = WeatherCondition.PARTLY_CLOUDY,
            hourly = emptyList(),
            daily = emptyList(),
            updatedAtEpochMillis = 0L
        )

        val alarmRes = SamiOfflineBrain.tryHandleLocally(
            prompt = "Set an alarm for 7:30 am",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = cachedWeather,
            batteryPercent = 10,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = false
        )
        val alarmAction = alarmRes?.action as? SamiOfflineAction.CreateAlarmOrReminder
        assertEquals(7, alarmAction?.hour)
        assertEquals(30, alarmAction?.minute)
        assertEquals(ReminderKind.ALARM, alarmAction?.kind)

        val relReminder = SamiOfflineBrain.tryHandleLocally(
            prompt = "Remind me in 15 minutes to drink water",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = cachedWeather,
            batteryPercent = 10,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = false
        )
        val relAction = relReminder?.action as? SamiOfflineAction.CreateAlarmOrReminder
        assertEquals(10, relAction?.hour)
        assertEquals(15, relAction?.minute)
        assertEquals(ReminderKind.TIME_REMINDER, relAction?.kind)

        val zhAlarm = SamiOfflineBrain.tryHandleLocally(
            prompt = "设个晚上9点半的闹钟",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = cachedWeather,
            batteryPercent = 10,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = false
        )
        val zhAction = zhAlarm?.action as? SamiOfflineAction.CreateAlarmOrReminder
        assertEquals(21, zhAction?.hour)
        assertEquals(30, zhAction?.minute)

        val weatherAns = SamiOfflineBrain.tryHandleLocally(
            prompt = "What is the weather?",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = cachedWeather,
            batteryPercent = 10,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = false
        )
        assertTrue(weatherAns?.replyText?.contains("22") == true)
    }

    @Test
    fun stayPlaceClassifier_tracksHomesAndHotelsButExcludesDinersAndMalls() {
        val diner = LocationInfo(
            latitude = 37.77,
            longitude = -122.41,
            cityName = "San Francisco",
            countryName = "United States",
            countryCode = "US",
            timezoneId = "America/Los_Angeles",
            timezoneAbbreviation = "PST",
            utcOffsetSeconds = -28800,
            source = LocationSource.GPS_LOCATION,
            placeHint = "Sunny Side Diner"
        )
        val dinerResult = StayPlaceClassifier.classifyPlace(diner, emptyList(), residencesOnlyEnabled = true)
        assertFalse(dinerResult.shouldTrack)
        assertEquals(StayPlaceCategory.PUBLIC_EXCLUDED, dinerResult.category)

        val mall = diner.copy(placeHint = "Westfield Shopping Mall")
        val mallResult = StayPlaceClassifier.classifyPlace(mall, emptyList(), residencesOnlyEnabled = true)
        assertFalse(mallResult.shouldTrack)
        assertEquals(StayPlaceCategory.PUBLIC_EXCLUDED, mallResult.category)

        val hotel = diner.copy(placeHint = "Grand Harbor Hotel")
        val hotelResult = StayPlaceClassifier.classifyPlace(hotel, emptyList(), residencesOnlyEnabled = true)
        assertTrue(hotelResult.shouldTrack)
        assertEquals(StayPlaceCategory.HOTEL, hotelResult.category)

        val savedHome = SavedStayPlace(
            id = "home1",
            name = "My Home",
            category = StayPlaceCategory.HOME,
            latitude = 37.7701,
            longitude = -122.4101
        )
        val atHome = diner.copy(placeHint = "Oak Street")
        val homeResult = StayPlaceClassifier.classifyPlace(atHome, listOf(savedHome), residencesOnlyEnabled = true)
        assertTrue(homeResult.shouldTrack)
        assertEquals(StayPlaceCategory.HOME, homeResult.category)
    }

    @Test
    fun samiOfflineBrain_parsesSpotifyAndYouTubeMusicCommands() {
        val now = ZonedDateTime.ofInstant(Instant.parse("2026-12-18T14:00:00Z"), ZoneId.of("UTC"))
        val settings = AppSettings()

        val spotifyQuery = SamiOfflineBrain.tryHandleLocally(
            prompt = "Play lo-fi beats on Spotify",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = null,
            batteryPercent = 80,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = true
        )
        val spotifyAction = spotifyQuery?.action as? SamiOfflineAction.OpenMusicService
        assertEquals(MusicServiceSource.SPOTIFY, spotifyAction?.service)
        assertEquals("lo-fi beats", spotifyAction?.query)

        val spotifyOpen = SamiOfflineBrain.tryHandleLocally(
            prompt = "Open Spotify",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = null,
            batteryPercent = 80,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = false
        )
        val openAction = spotifyOpen?.action as? SamiOfflineAction.OpenMusicService
        assertEquals(MusicServiceSource.SPOTIFY, openAction?.service)
        assertEquals("", openAction?.query)

        val ytQuery = SamiOfflineBrain.tryHandleLocally(
            prompt = "Play smooth jazz on YouTube Music",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = null,
            batteryPercent = 80,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = true
        )
        val ytAction = ytQuery?.action as? SamiOfflineAction.OpenMusicService
        assertEquals(MusicServiceSource.YOUTUBE_MUSIC, ytAction?.service)
        assertEquals("smooth jazz", ytAction?.query)

        val zhSpotify = SamiOfflineBrain.tryHandleLocally(
            prompt = "用Spotify播放周杰伦",
            localDateTime = now,
            settings = settings,
            location = null,
            weather = null,
            batteryPercent = 80,
            isCharging = false,
            alarms = emptyList(),
            musicState = MusicPlayerState(),
            stayStatus = StayStatus(),
            isOnline = false
        )
        val zhAction = zhSpotify?.action as? SamiOfflineAction.OpenMusicService
        assertEquals(MusicServiceSource.SPOTIFY, zhAction?.service)
        assertEquals("周杰伦", zhAction?.query)
    }

    @Test
    fun nightBatteryStayAllowed_respectsResidencesAndHotelsOnly() {
        val dinerLoc = LocationInfo(
            latitude = 37.77,
            longitude = -122.41,
            cityName = "San Francisco",
            countryName = "United States",
            countryCode = "US",
            timezoneId = "America/Los_Angeles",
            timezoneAbbreviation = "PST",
            utcOffsetSeconds = -28800,
            source = LocationSource.GPS_LOCATION,
            placeHint = "Sunny Side Diner"
        )
        val atDiner = HorizonUiState(
            settings = AppSettings(stayTrackingResidencesOnly = true),
            locationInfo = dinerLoc,
            stayStatus = StayStatus(
                isTrackingEnabled = true,
                isCurrentlyTracked = false,
                placeLabel = "Sunny Side Diner",
                category = StayPlaceCategory.PUBLIC_EXCLUDED
            )
        )
        assertFalse(atDiner.isNightBatteryStayAllowed)

        val atHotel = HorizonUiState(
            settings = AppSettings(stayTrackingResidencesOnly = true),
            locationInfo = dinerLoc.copy(placeHint = "Grand Harbor Hotel"),
            stayStatus = StayStatus(
                isTrackingEnabled = true,
                isCurrentlyTracked = true,
                placeLabel = "Grand Harbor Hotel",
                category = StayPlaceCategory.HOTEL
            )
        )
        assertTrue(atHotel.isNightBatteryStayAllowed)

        val filterDisabledAtDiner = atDiner.copy(
            settings = AppSettings(stayTrackingResidencesOnly = false)
        )
        assertTrue(filterDisabledAtDiner.isNightBatteryStayAllowed)
    }

    @Test
    fun samiWakeMic_pausesTemporarilyWhileMusicPlays() {
        val utc = ZoneId.of("UTC")
        val daytime = Instant.parse("2026-12-18T14:00:00Z")

        val idleMusicState = HorizonUiState(
            settings = AppSettings(
                samiWakeWordEnabled = true,
                samiMuteMicAtNight = true,
                pauseMicWhileMusicPlaying = true
            ),
            nowInstant = daytime,
            activeZoneId = utc,
            musicState = MusicPlayerState(isPlaying = false, isExternalMediaPlaying = false)
        )
        assertFalse(idleMusicState.isSamiMusicMicPaused)
        assertTrue(idleMusicState.isSamiWakeScheduledOn)

        val spotifyPlaying = idleMusicState.copy(
            musicState = MusicPlayerState(isPlaying = false, isExternalMediaPlaying = true)
        )
        assertTrue(spotifyPlaying.isSamiMusicMicPaused)
        assertFalse(spotifyPlaying.isSamiWakeScheduledOn)

        val builtInPlaying = idleMusicState.copy(
            musicState = MusicPlayerState(isPlaying = true, isExternalMediaPlaying = false)
        )
        assertTrue(builtInPlaying.isSamiMusicMicPaused)
        assertFalse(builtInPlaying.isSamiWakeScheduledOn)

        val toggleDisabled = spotifyPlaying.copy(
            settings = spotifyPlaying.settings.copy(pauseMicWhileMusicPlaying = false)
        )
        assertFalse(toggleDisabled.isSamiMusicMicPaused)
        assertTrue(toggleDisabled.isSamiWakeScheduledOn)
    }

    @Test
    fun customizableAlarm_repeatDaysAndSummaryWorkProperly() {
        val onceAlarm = AlarmReminder(
            id = "a1",
            hour = 7,
            minute = 0,
            label = "Once"
        )
        assertFalse(onceAlarm.isRepeating)
        assertEquals("Once", onceAlarm.repeatSummary())
        assertTrue(onceAlarm.appliesToDay(1))
        assertTrue(onceAlarm.appliesToDay(7))
        assertEquals(AlarmSoundStyle.SYSTEM_DEFAULT, onceAlarm.soundStyle)
        assertEquals(5, onceAlarm.snoozeMinutes)

        val weekdayAlarm = onceAlarm.copy(
            repeatDays = listOf(5, 3, 1, 4, 2),
            soundStyle = AlarmSoundStyle.GENTLE_CHIME,
            snoozeMinutes = 10,
            gradualFadeIn = true,
            vibrate = false
        )
        assertTrue(weekdayAlarm.isRepeating)
        assertEquals("Weekdays", weekdayAlarm.repeatSummary())
        assertTrue(weekdayAlarm.appliesToDay(1))
        assertTrue(weekdayAlarm.appliesToDay(5))
        assertFalse(weekdayAlarm.appliesToDay(6))
        assertFalse(weekdayAlarm.appliesToDay(7))

        val customDays = onceAlarm.copy(repeatDays = listOf(1, 3, 6))
        assertEquals("Mon, Wed, Sat", customDays.repeatSummary())
        assertEquals("Every day", onceAlarm.copy(repeatDays = (1..7).toList()).repeatSummary())
        assertEquals("Weekends", onceAlarm.copy(repeatDays = listOf(6, 7)).repeatSummary())
    }
}
