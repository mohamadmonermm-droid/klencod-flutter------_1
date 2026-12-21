package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {

    private val dateTimeFormatter = SimpleDateFormat("yyyy-MM-dd  HH:mm", Locale.US)
    private val dateOnlyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val fileStampFormatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    fun formatDateTime(timestamp: Long): String = dateTimeFormatter.format(Date(timestamp))

    fun formatDateOnly(timestamp: Long): String = dateOnlyFormatter.format(Date(timestamp))

    fun fileTimestamp(): String = fileStampFormatter.format(Date())

    fun formatPercent(ratio: Double?): String {
        if (ratio == null) return "—"
        return "${(ratio * 100.0).toInt().coerceIn(0, 100)}%"
    }

    fun formatStorageSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun formatCapacityKg(kg: Double): String {
        return if (kg % 1.0 == 0.0) {
            "${kg.toInt()} كجم"
        } else {
            String.format(Locale.US, "%.1f كجم", kg)
        }
    }
}
