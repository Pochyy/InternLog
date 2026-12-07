package com.internlog.app.ui

internal val DATE_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}$")
internal val TIME_PATTERN = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

internal fun isValidDateInput(value: String): Boolean = DATE_PATTERN.matches(value.trim())

internal fun isValidTimeInput(value: String): Boolean = TIME_PATTERN.matches(value.trim())

internal fun formatHours(value: Double?): String {
    if (value == null) return "-"
    val rounded = kotlin.math.round(value * 100.0) / 100.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}
