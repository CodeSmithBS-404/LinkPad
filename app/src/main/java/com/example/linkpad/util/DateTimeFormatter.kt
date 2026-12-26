package com.example.linkpad.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateTimeFormatter {

    private const val FULL_PATTERN = "MMM d, yyyy • h:mm a"
    private const val COMPACT_PATTERN = "MMM d • h:mm a"
    private const val TIME_ONLY_PATTERN = "h:mm a"

    private val fullFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat(FULL_PATTERN, Locale.getDefault())
    }
    private val compactFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat(COMPACT_PATTERN, Locale.getDefault())
    }
    private val timeOnlyFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat(TIME_ONLY_PATTERN, Locale.getDefault())
    }

    fun formatTimestamp(epochMillis: Long): String {
        val formatter = fullFormatter.get() ?: SimpleDateFormat(FULL_PATTERN, Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }

    fun formatRelativeAndExact(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diffMs = (nowMillis - epochMillis).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        val timeText = (timeOnlyFormatter.get() ?: SimpleDateFormat(TIME_ONLY_PATTERN, Locale.getDefault()))
            .format(Date(epochMillis))

        return when {
            minutes < 2 -> "Just now • $timeText"
            minutes < 60 -> "${minutes}m ago • $timeText"
            hours < 24 -> "${hours}h ago • $timeText"
            days < 7 -> "${days}d ago • $timeText"
            else -> (compactFormatter.get() ?: SimpleDateFormat(COMPACT_PATTERN, Locale.getDefault()))
                .format(Date(epochMillis))
        }
    }
}
