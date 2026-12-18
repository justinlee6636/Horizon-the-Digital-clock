package com.example.model

enum class ReminderKind(val label: String) {
    ALARM("Alarm"),
    TIME_REMINDER("Time Reminder")
}

enum class AlarmSoundStyle(val label: String, val subtitle: String) {
    SYSTEM_DEFAULT("Phone Default", "Device alarm ringtone"),
    GENTLE_CHIME("Gentle Chime", "Warm ascending acoustic bells"),
    SUNRISE_HARP("Sunrise Drift", "Soft ambient harmonic chimes"),
    CLASSIC_PULSE("Classic Pulse", "Crisp double-tone wake chime"),
    SILENT_VOICE_ONLY("Sami Voice Only", "Spoken alert without alarm bell")
}

data class AlarmReminder(
    val id: String,
    val hour: Int,
    val minute: Int,
    val label: String,
    val kind: ReminderKind = ReminderKind.ALARM,
    val enabled: Boolean = true,
    val ringWithSamiVoice: Boolean = true,
    val repeatDays: List<Int> = emptyList(), // ISO DayOfWeek 1 (Mon) .. 7 (Sun); empty = once
    val soundStyle: AlarmSoundStyle = AlarmSoundStyle.SYSTEM_DEFAULT,
    val alarmVolume: Float = 0.85f,
    val gradualFadeIn: Boolean = true,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val ringDurationMinutes: Int = 0 // 0 = continuous until dismissed
) {
    val isRepeating: Boolean
        get() = repeatDays.isNotEmpty()

    fun appliesToDay(dayOfWeekValue: Int): Boolean =
        repeatDays.isEmpty() || dayOfWeekValue in repeatDays

    fun repeatSummary(): String {
        val sorted = repeatDays.distinct().sorted()
        if (sorted.isEmpty()) return "Once"
        if (sorted == listOf(1, 2, 3, 4, 5, 6, 7)) return "Every day"
        if (sorted == listOf(1, 2, 3, 4, 5)) return "Weekdays"
        if (sorted == listOf(6, 7)) return "Weekends"
        val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return sorted.mapNotNull { day -> names.getOrNull(day - 1) }.joinToString(", ")
    }
}

enum class StayPlaceCategory(val displayName: String) {
    HOME("Home"),
    RESIDENCE("Residence"),
    HOTEL("Hotel"),
    PUBLIC_EXCLUDED("Excluded Venue"),
    UNKNOWN("Unclassified")
}

data class SavedStayPlace(
    val id: String,
    val name: String,
    val category: StayPlaceCategory,
    val latitude: Double,
    val longitude: Double,
    val lastVisitedEpochMillis: Long = System.currentTimeMillis()
)

data class StayStatus(
    val isTrackingEnabled: Boolean = true,
    val isCurrentlyTracked: Boolean = false,
    val placeLabel: String = "Checking location…",
    val category: StayPlaceCategory = StayPlaceCategory.UNKNOWN,
    val detailText: String = "Tracks Home, Residences & Hotels only"
)

enum class AmbientSoundType(val title: String, val subtitle: String) {
    WARM_BROWN_NOISE("Warm Cozy Hum", "Soft low-frequency ambience for sleep & shower"),
    RAIN_SHOWER("Steady Rain", "Gentle offline rainfall loop for anywhere"),
    OCEAN_WAVES("Night Ocean Waves", "Slow rolling waves for relaxation"),
    CHIME_DRIFT("Lo-Fi Ambient Pad", "Warm harmonic drone with gentle chords")
}

data class MusicTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val uriString: String? = null,
    val ambientType: AmbientSoundType? = null
)

data class BluetoothAudioDeviceInfo(
    val name: String,
    val isConnectedOutput: Boolean
)

enum class MusicServiceSource(
    val label: String,
    val packageName: String?,
    val webUrl: String?
) {
    BUILTIN_OFFLINE("Built-in", null, null),
    SPOTIFY("Spotify", "com.spotify.music", "https://open.spotify.com"),
    YOUTUBE_MUSIC("YT Music", "com.google.android.apps.youtube.music", "https://music.youtube.com")
}

data class MusicPlayerState(
    val selectedService: MusicServiceSource = MusicServiceSource.BUILTIN_OFFLINE,
    val isSpotifyInstalled: Boolean = false,
    val isYouTubeMusicInstalled: Boolean = false,
    val tracks: List<MusicTrack> = defaultAmbientTracks(),
    val currentTrackId: String? = null,
    val isPlaying: Boolean = false,
    val isExternalMediaPlaying: Boolean = false,
    val isRepeatOne: Boolean = true,
    val volume: Float = 0.72f,
    val activeAudioOutput: String = "Phone Speaker",
    val isBluetoothOutputActive: Boolean = false,
    val activeAudioInput: String = "Phone Mic",
    val isBluetoothInputActive: Boolean = false,
    val pairedBluetoothDevices: List<BluetoothAudioDeviceInfo> = emptyList(),
    val hasBluetoothConnectPermission: Boolean = false,
    val statusMessage: String? = null
) {
    val isAnyMusicPlaying: Boolean
        get() = isPlaying || isExternalMediaPlaying

    val currentTrack: MusicTrack?
        get() = tracks.firstOrNull { it.id == currentTrackId } ?: tracks.firstOrNull()
}

fun defaultAmbientTracks(): List<MusicTrack> =
    AmbientSoundType.entries.map { type ->
        MusicTrack(
            id = "ambient_${type.name.lowercase()}",
            title = type.title,
            subtitle = "${type.subtitle} • Offline",
            uriString = null,
            ambientType = type
        )
    }
