package com.example.ui

import com.example.model.TemperatureUnit
import com.example.model.WindUnit
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object Formatters {

    fun formatTemperature(celsius: Double, unit: TemperatureUnit, includeUnit: Boolean = true): String {
        val value = when (unit) {
            TemperatureUnit.CELSIUS -> celsius
            TemperatureUnit.FAHRENHEIT -> (celsius * 9.0 / 5.0) + 32.0
        }.roundToInt()
        return if (includeUnit) "$value${unit.symbol}" else "$value°"
    }

    fun formatWind(kmh: Double, unit: WindUnit): String {
        val value = when (unit) {
            WindUnit.KMH -> kmh
            WindUnit.MPH -> kmh * 0.621371
        }.roundToInt()
        return "$value ${unit.label}"
    }

    fun formatHourMinute(dateTime: ZonedDateTime, use24Hour: Boolean): String {
        val pattern = if (use24Hour) "HH:mm" else "h:mm"
        return dateTime.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    fun formatAmPm(dateTime: ZonedDateTime): String {
        return dateTime.format(DateTimeFormatter.ofPattern("a", Locale.getDefault())).uppercase(Locale.getDefault())
    }

    fun formatSeconds(dateTime: ZonedDateTime): String {
        return dateTime.format(DateTimeFormatter.ofPattern("ss", Locale.getDefault()))
    }

    fun formatFullDate(dateTime: ZonedDateTime): String {
        return dateTime.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault()))
    }

    fun formatShortDate(date: LocalDate): String {
        return date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }

    fun formatIsoTime(isoLocal: String, use24Hour: Boolean): String {
        return runCatching {
            val ldt = LocalDateTime.parse(isoLocal)
            val pattern = if (use24Hour) "HH:mm" else "h:mm a"
            ldt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
        }.getOrElse { isoLocal.takeLast(5) }
    }

    fun formatIsoHourShort(isoLocal: String, use24Hour: Boolean): String {
        return runCatching {
            val ldt = LocalDateTime.parse(isoLocal)
            val pattern = if (use24Hour) "HH:mm" else "ha"
            ldt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())).lowercase(Locale.getDefault())
        }.getOrElse { isoLocal.takeLast(5) }
    }

    fun formatUtcOffset(zoneId: ZoneId, instant: Instant): String {
        val offset = zoneId.rules.getOffset(instant)
        val id = offset.id
        return if (id == "Z") "UTC+0" else "UTC$id"
    }

    fun formatTimeDifference(localZone: ZoneId, homeZone: ZoneId, instant: Instant): String {
        val localOffset = localZone.rules.getOffset(instant).totalSeconds
        val homeOffset = homeZone.rules.getOffset(instant).totalSeconds
        val diffMinutes = (localOffset - homeOffset) / 60
        if (diffMinutes == 0) return "Same as Home"
        val absMinutes = kotlin.math.abs(diffMinutes)
        val hours = absMinutes / 60
        val mins = absMinutes % 60
        val dir = if (diffMinutes > 0) "ahead of Home" else "behind Home"
        return if (mins == 0) {
            "${hours}h $dir"
        } else {
            "${hours}h ${mins}m $dir"
        }
    }
}
