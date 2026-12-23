package com.macrotracker.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val dateTimeShortFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())
private val dateShortFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
private val timeShortFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

fun formatCalories(value: Double): String = value.roundToInt().toString()

fun formatMacro(value: Double): String {
    val safe = if (value.isFinite()) value else 0.0
    val roundedTenth = (safe * 10.0).roundToInt() / 10.0
    return if (abs(roundedTenth - roundedTenth.roundToInt()) < 0.05) {
        roundedTenth.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", roundedTenth)
    }
}

fun formatCompactNumber(value: Double): String {
    val safe = if (value.isFinite()) value else 1.0
    val roundedHundredth = (safe * 100.0).roundToInt() / 100.0
    return if (abs(roundedHundredth - roundedHundredth.roundToInt()) < 0.005) {
        roundedHundredth.roundToInt().toString()
    } else {
        roundedHundredth.toString().trimEnd('0').trimEnd('.')
    }
}

fun formatTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeShortFormatter)
}

fun formatDateShort(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(dateShortFormatter)
}

fun epochToLocalDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate {
    return Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
}

fun formatDuration(durationMillis: Long): String {
    val totalMinutes = (durationMillis.coerceAtLeast(0L) / 60_000L)
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val minutes = totalMinutes % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

fun formatSessionRange(
    startedAt: Long,
    endedAt: Long?,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val startText = Instant.ofEpochMilli(startedAt).atZone(zoneId).format(dateTimeShortFormatter)
    return if (endedAt == null) {
        val elapsed = formatDuration(nowMillis - startedAt)
        "Started $startText · $elapsed"
    } else {
        val endZoned = Instant.ofEpochMilli(endedAt).atZone(zoneId)
        val startDate = epochToLocalDate(startedAt, zoneId)
        val endText = if (endZoned.toLocalDate() == startDate) {
            endZoned.format(timeShortFormatter)
        } else {
            endZoned.format(dateTimeShortFormatter)
        }
        val duration = formatDuration(endedAt - startedAt)
        "$startText – $endText · $duration"
    }
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
