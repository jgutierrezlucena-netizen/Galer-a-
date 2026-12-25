package com.example.data.media

import com.example.data.model.AppLanguage
import com.example.ui.i18n.AppStrings
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object MediaFormatUtils {
    private val oneDecimal = DecimalFormat("0.#")

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> "${oneDecimal.format(gb)} GB"
            mb >= 1.0 -> "${oneDecimal.format(mb)} MB"
            else -> "${oneDecimal.format(kb.coerceAtLeast(1.0))} KB"
        }
    }

    fun formatDuration(durationMillis: Long): String {
        if (durationMillis <= 0L) return "0:00"
        val totalSeconds = durationMillis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatDetailDate(millis: Long, language: AppLanguage): String {
        val locale = if (language == AppLanguage.ES) Locale("es", "ES") else Locale.ENGLISH
        val pattern = if (language == AppLanguage.ES) {
            "d 'de' MMMM 'de' yyyy · HH:mm"
        } else {
            "MMM d, yyyy · HH:mm"
        }
        return SimpleDateFormat(pattern, locale).format(Date(millis))
    }

    fun formatSearchableDate(millis: Long): String {
        val esFormat = SimpleDateFormat("MMMM yyyy dd/MM/yyyy", Locale("es", "ES"))
        val enFormat = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH)
        return "${esFormat.format(Date(millis))} ${enFormat.format(Date(millis))}".lowercase(Locale.ROOT)
    }

    fun formatSectionLabel(millis: Long, strings: AppStrings, language: AppLanguage): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = millis }

        val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return strings.dateToday

        now.add(Calendar.DAY_OF_YEAR, -1)
        val isYesterday = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
        if (isYesterday) return strings.dateYesterday

        val locale = if (language == AppLanguage.ES) Locale("es", "ES") else Locale.ENGLISH
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val pattern = if (target.get(Calendar.YEAR) == currentYear) "MMMM" else "MMMM yyyy"
        val formatted = SimpleDateFormat(pattern, locale).format(Date(millis))
        return formatted.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    fun daysAgo(millis: Long): Int {
        val diff = (System.currentTimeMillis() - millis).coerceAtLeast(0L)
        return (diff / (1000L * 60L * 60L * 24L)).toInt()
    }
}
