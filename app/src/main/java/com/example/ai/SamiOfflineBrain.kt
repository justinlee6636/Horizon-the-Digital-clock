package com.example.ai

import com.example.model.AlarmReminder
import com.example.model.AppSettings
import com.example.model.LocationInfo
import com.example.model.MusicPlayerState
import com.example.model.MusicServiceSource
import com.example.model.ReminderKind
import com.example.model.StayStatus
import com.example.model.WeatherData
import com.example.ui.Formatters
import java.time.ZonedDateTime
import kotlin.math.roundToInt

sealed interface SamiOfflineAction {
    data class CreateAlarmOrReminder(
        val hour: Int,
        val minute: Int,
        val label: String,
        val kind: ReminderKind
    ) : SamiOfflineAction

    data object PreviewAlarmRing : SamiOfflineAction
    data object PlayMusic : SamiOfflineAction
    data object PauseMusic : SamiOfflineAction
    data object NextTrack : SamiOfflineAction
    data class OpenMusicService(
        val service: MusicServiceSource,
        val query: String = ""
    ) : SamiOfflineAction
}

data class SamiOfflineResponse(
    val replyText: String,
    val action: SamiOfflineAction? = null,
    val handledCompletelyOffline: Boolean = true
)

object SamiOfflineBrain {

    private val alarmKeywords = listOf(
        "alarm", "wake me", "wake up", "set an alarm", "set alarm",
        "闹钟", "叫醒", "定个闹钟", "设个闹钟", "设置闹钟", "定闹钟", "设闹钟"
    )
    private val reminderKeywords = listOf(
        "remind", "reminder", "ring me", "alert me", "ping me", "notify me",
        "提醒", "记一下", "别忘了", "叫我"
    )
    private val previewKeywords = listOf(
        "preview alarm", "preview reminder", "test alarm", "test ring", "what does the alarm look like",
        "预览闹钟", "测试闹钟", "预览提醒"
    )
    private val musicPlayKeywords = listOf(
        "play music", "play song", "start music", "music on", "play rain", "play ocean",
        "放音乐", "播放音乐", "听歌", "放歌", "开音乐"
    )
    private val musicPauseKeywords = listOf(
        "stop music", "pause music", "turn off music", "mute music",
        "暂停音乐", "停止音乐", "关掉音乐", "别放了"
    )
    private val nextTrackKeywords = listOf(
        "next song", "next track", "skip song", "skip track", "下一首", "换一首"
    )

    fun tryHandleLocally(
        prompt: String,
        localDateTime: ZonedDateTime,
        settings: AppSettings,
        location: LocationInfo?,
        weather: WeatherData?,
        batteryPercent: Int?,
        isCharging: Boolean,
        alarms: List<AlarmReminder>,
        musicState: MusicPlayerState,
        stayStatus: StayStatus,
        isOnline: Boolean
    ): SamiOfflineResponse? {
        val trimmed = prompt.trim()
        val lower = trimmed.lowercase()

        // 1. Preview alarm / reminder
        if (previewKeywords.any { it in lower }) {
            return SamiOfflineResponse(
                replyText = "Opening a live alarm & reminder preview right now so you can see and hear it.",
                action = SamiOfflineAction.PreviewAlarmRing
            )
        }

        // 2. Music service & playback controls
        detectMusicServiceCommand(trimmed)?.let { serviceCmd ->
            val out = if (musicState.isBluetoothOutputActive) {
                " (${musicState.activeAudioOutput})"
            } else {
                ""
            }
            val reply = if (serviceCmd.query.isBlank()) {
                "Opening ${serviceCmd.service.label}$out."
            } else {
                "Searching \"${serviceCmd.query}\" in ${serviceCmd.service.label}$out."
            }
            return SamiOfflineResponse(
                replyText = reply,
                action = serviceCmd
            )
        }
        if (musicPauseKeywords.any { it in lower }) {
            return SamiOfflineResponse(
                replyText = "Music paused.",
                action = SamiOfflineAction.PauseMusic
            )
        }
        if (nextTrackKeywords.any { it in lower }) {
            return SamiOfflineResponse(
                replyText = "Skipping to the next track.",
                action = SamiOfflineAction.NextTrack
            )
        }
        if (musicPlayKeywords.any { it in lower }) {
            val out = if (musicState.isBluetoothOutputActive) {
                " on ${musicState.activeAudioOutput}"
            } else {
                ""
            }
            val label = if (musicState.selectedService != MusicServiceSource.BUILTIN_OFFLINE) {
                musicState.selectedService.label
            } else {
                musicState.currentTrack?.title ?: "offline music"
            }
            return SamiOfflineResponse(
                replyText = "Playing $label$out.",
                action = SamiOfflineAction.PlayMusic
            )
        }

        // 4. Create Alarm or Time Reminder (works both online & offline!)
        val wantsAlarm = alarmKeywords.any { it in lower }
        val wantsReminder = reminderKeywords.any { it in lower }
        if (wantsAlarm || wantsReminder) {
            val kind = if (wantsReminder && !wantsAlarm) {
                ReminderKind.TIME_REMINDER
            } else {
                ReminderKind.ALARM
            }
            val parsedTime = parseTargetTime(trimmed, localDateTime)
            if (parsedTime != null) {
                val (hour, minute) = parsedTime
                val label = extractReminderLabel(trimmed, kind)
                val formatted = formatTime(hour, minute, settings.use24HourFormat)
                val kindWord = if (kind == ReminderKind.ALARM) "alarm" else "time reminder"
                return SamiOfflineResponse(
                    replyText = "Got it! I set a $kindWord for $formatted ($label).",
                    action = SamiOfflineAction.CreateAlarmOrReminder(
                        hour = hour,
                        minute = minute,
                        label = label,
                        kind = kind
                    )
                )
            } else if (!isOnline) {
                return SamiOfflineResponse(
                    replyText = "Tell me the time you want—for example, \"set alarm for 7:30 AM\" or \"remind me in 15 minutes\"."
                )
            }
        }

        // If device IS online and it's a general question/chat, let Gemini answer unless it's a pure direct hardware check
        if (isOnline) {
            return null
        }

        // 5. Offline-only local Q&A fallback (no SIM / no internet)
        if (lower.contains("what alarms") || lower.contains("my alarms") || lower.contains("list alarm") ||
            lower.contains("my reminders") || lower.contains("几个闹钟") || lower.contains("什么闹钟")
        ) {
            val enabled = alarms.filter { it.enabled }
            return if (enabled.isEmpty()) {
                SamiOfflineResponse("You don't have any active alarms or time reminders yet. Say \"set alarm for 7 AM\" to add one.")
            } else {
                val summary = enabled.joinToString(", ") {
                    "${formatTime(it.hour, it.minute, settings.use24HourFormat)} (${it.label})"
                }
                SamiOfflineResponse("You have ${enabled.size} active: $summary.")
            }
        }

        if (lower.contains("time") || lower.contains("两点") || lower.contains("几点") || lower.contains("时间")) {
            val t = Formatters.formatHourMinute(localDateTime, settings.use24HourFormat)
            val ampm = if (settings.use24HourFormat) "" else " ${Formatters.formatAmPm(localDateTime)}"
            val loc = location?.displayLocation ?: localDateTime.zone.id.substringAfterLast('/').replace('_', ' ')
            return SamiOfflineResponse("It is currently $t$ampm in $loc (running offline).")
        }

        if (lower.contains("date") || lower.contains("today") || lower.contains("day") ||
            lower.contains("星期") || lower.contains("几号") || lower.contains("日期")
        ) {
            return SamiOfflineResponse("Today is ${Formatters.formatFullDate(localDateTime)}.")
        }

        if (lower.contains("weather") || lower.contains("temperature") || lower.contains("hot") ||
            lower.contains("cold") || lower.contains("rain") || lower.contains("天气") || lower.contains("几度")
        ) {
            return if (weather != null) {
                val temp = Formatters.formatTemperature(weather.temperatureCelsius, settings.temperatureUnit)
                SamiOfflineResponse(
                    "Last saved local weather is $temp and ${weather.condition.label} (offline cache)."
                )
            } else {
                SamiOfflineResponse("I'm offline with no cached forecast saved yet. Weather updates automatically once Wi-Fi connects.")
            }
        }

        if (lower.contains("battery") || lower.contains("charge") || lower.contains("power") ||
            lower.contains("电量") || lower.contains("电") || lower.contains("充电")
        ) {
            val pctText = batteryPercent?.let { "$it%" } ?: "unknown"
            val chargeText = if (isCharging) "and currently charging" else "and unplugged"
            return SamiOfflineResponse("Battery is at $pctText, $chargeText.")
        }

        if (lower.contains("where am i") || lower.contains("hotel") || lower.contains("home") ||
            lower.contains("residence") || lower.contains("location") || lower.contains("在哪")
        ) {
            return SamiOfflineResponse("Stay status: ${stayStatus.placeLabel}. ${stayStatus.detailText}.")
        }

        tryEvaluateSimpleMath(trimmed)?.let { mathAnswer ->
            return SamiOfflineResponse(mathAnswer)
        }

        if (lower.contains("hi") || lower.contains("hello") || lower.contains("hey") ||
            lower.contains("你好") || lower.contains("嗨")
        ) {
            return SamiOfflineResponse("Hi! I'm running in offline mode without a SIM. I can still set alarms, time reminders, check battery or time, and play music!")
        }

        if (lower.contains("thank") || lower.contains("谢谢") || lower.contains("thanks")) {
            return SamiOfflineResponse("You're welcome! Sleep or travel safely.")
        }

        return SamiOfflineResponse(
            "I'm currently offline (no SIM/Wi-Fi). I can set alarms or time reminders, check the time, cached weather, battery, or play offline music!"
        )
    }

    private fun detectMusicServiceCommand(rawPrompt: String): SamiOfflineAction.OpenMusicService? {
        val lower = rawPrompt.lowercase()
        val service = when {
            lower.contains("youtube music") ||
                lower.contains("yt music") ||
                lower.contains("ytmusic") ||
                lower.contains("油管音乐") -> MusicServiceSource.YOUTUBE_MUSIC

            lower.contains("spotify") || lower.contains("声破天") -> MusicServiceSource.SPOTIFY
            else -> return null
        }

        val cleanedQuery = rawPrompt
            .replace(Regex("(打开|用|播放|听|搜|在|声破天|油管音乐)"), " ")
            .replace(Regex("(?i)\\b(please|can you|could you|hey sami|sami)\\b"), " ")
            .replace(Regex("(?i)\\b(on|in|with|using|via|from|for)\\s+(youtube\\s+music|yt\\s+music|ytmusic|spotify)\\b"), " ")
            .replace(Regex("(?i)\\b(open|launch|start|use|switch to|play|listen to|search|find|put on|music|song|songs|tracks?)\\b"), " ")
            .replace(Regex("(?i)\\b(youtube\\s+music|yt\\s+music|ytmusic|spotify)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.', '!', '?')

        return SamiOfflineAction.OpenMusicService(
            service = service,
            query = cleanedQuery
        )
    }

    fun parseTargetTime(text: String, now: ZonedDateTime): Pair<Int, Int>? {
        val lower = text.lowercase()

        // Relative minutes/hours: "in 15 minutes", "10分钟后", "in 2 hours"
        Regex("(?:in\\s+)?(\\d{1,3})\\s*(?:minutes?|mins?|m\\b|分钟后?|分后)").find(lower)?.let { m ->
            val mins = m.groupValues[1].toLongOrNull() ?: return@let
            val target = now.plusMinutes(mins.coerceIn(1, 1440))
            return target.hour to target.minute
        }
        Regex("(?:in\\s+)?(\\d{1,2})\\s*(?:hours?|hrs?|小时后?)").find(lower)?.let { m ->
            val hrs = m.groupValues[1].toLongOrNull() ?: return@let
            val target = now.plusHours(hrs.coerceIn(1, 24))
            return target.hour to target.minute
        }

        // Chinese time: "早上7点30", "晚上9点半", "下午3点", "7点15分"
        Regex("(早上|上午|清晨|凌晨|中午|下午|晚上|今晚)?\\s*(\\d{1,2})\\s*[点时:]\\s*(\\d{1,2}|半)?").find(text)?.let { m ->
            val period = m.groupValues[1]
            var hour = m.groupValues[2].toIntOrNull() ?: return@let
            val minRaw = m.groupValues[3]
            val minute = when (minRaw) {
                "半" -> 30
                "" -> 0
                else -> (minRaw.toIntOrNull() ?: 0).coerceIn(0, 59)
            }
            if ((period == "下午" || period == "晚上" || period == "今晚") && hour in 1..11) {
                hour += 12
            } else if (period == "中午" && hour in 1..10) {
                hour += 12
            } else if ((period == "凌晨" || period == "早上" || period == "上午") && hour == 12) {
                hour = 0
            }
            if (hour in 0..23) {
                return hour to minute
            }
        }

        // English 12h/24h: "7:30 am", "7:30pm", "19:45", "7 am", "9 pm"
        Regex("\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?\\b", RegexOption.IGNORE_CASE)
            .findAll(lower)
            .forEach { m ->
                var hour = m.groupValues[1].toIntOrNull() ?: return@forEach
                val minPart = m.groupValues[2]
                val ampm = m.groupValues[3]
                if (minPart.isEmpty() && ampm.isEmpty()) return@forEach
                val minute = if (minPart.isNotEmpty()) minPart.toIntOrNull() ?: 0 else 0
                if (minute !in 0..59 || hour > 23) return@forEach
                if (ampm.startsWith("p") && hour in 1..11) hour += 12
                if (ampm.startsWith("a") && hour == 12) hour = 0
                return hour to minute
            }

        return null
    }

    private fun extractReminderLabel(text: String, kind: ReminderKind): String {
        Regex("(?:to|about|for)\\s+([a-zA-Z0-9 ,'\\-]{3,40})$", RegexOption.IGNORE_CASE)
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { !it.matches(Regex("\\d{1,2}(:\\d{2})?\\s*(am|pm)?", RegexOption.IGNORE_CASE)) }
            ?.let { return it.replaceFirstChar { c -> c.uppercase() } }

        Regex("提醒我(.{2,24})$").find(text)?.groupValues?.getOrNull(1)?.trim()?.let {
            if (it.isNotBlank()) return it
        }
        return if (kind == ReminderKind.ALARM) "Sami Alarm" else "Time Reminder"
    }

    private fun formatTime(hour: Int, minute: Int, use24Hour: Boolean): String {
        return if (use24Hour) {
            String.format("%02d:%02d", hour, minute)
        } else {
            val ampm = if (hour < 12) "AM" else "PM"
            val h12 = when (hour % 12) {
                0 -> 12
                else -> hour % 12
            }
            String.format("%d:%02d %s", h12, minute, ampm)
        }
    }

    private fun tryEvaluateSimpleMath(text: String): String? {
        val m = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x×÷])\\s*(-?\\d+(?:\\.\\d+)?)").find(text)
            ?: return null
        val a = m.groupValues[1].toDoubleOrNull() ?: return null
        val op = m.groupValues[2]
        val b = m.groupValues[3].toDoubleOrNull() ?: return null
        val res = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*", "x", "×" -> a * b
            "/", "÷" -> if (b == 0.0) return "You can't divide by zero." else a / b
            else -> return null
        }
        val formatted = if (res == res.roundToInt().toDouble()) {
            res.roundToInt().toString()
        } else {
            String.format("%.2f", res)
        }
        return "$a $op $b = $formatted."
    }
}
