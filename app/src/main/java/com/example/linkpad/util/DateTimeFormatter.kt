package com.example.linkpad.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateTimeFormatter {

    private const val PATTERN = "MMM d, yyyy • h:mm a"

    private val threadLocalFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat(PATTERN, Locale.getDefault())
        }
    }

    fun formatTimestamp(epochMillis: Long): String {
        val formatter = threadLocalFormatter.get()
            ?: SimpleDateFormat(PATTERN, Locale.getDefault())
        return formatter.format(Date(epochMillis))
    }
}
