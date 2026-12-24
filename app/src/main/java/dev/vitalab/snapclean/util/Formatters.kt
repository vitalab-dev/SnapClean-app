package dev.vitalab.snapclean.util

import android.content.Context
import dev.vitalab.snapclean.R
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {

    private fun oneDecimalFormat(locale: Locale): DecimalFormat {
        val symbols = DecimalFormatSymbols(locale).apply {
            decimalSeparator = if (locale.language.equals("ru", ignoreCase = true)) ',' else '.'
        }
        return DecimalFormat("0.#", symbols)
    }

    fun formatBytes(context: Context, bytes: Long): String {
        val locale = LocaleHelper.activeLocale(context)
        val formatter = oneDecimalFormat(locale)
        val safeBytes = bytes.coerceAtLeast(0L)
        return when {
            safeBytes < 1024L -> "$safeBytes ${context.getString(R.string.unit_bytes)}"
            safeBytes < 1024L * 1024L ->
                "${formatter.format(safeBytes / 1024.0)} ${context.getString(R.string.unit_kb)}"
            safeBytes < 1024L * 1024L * 1024L ->
                "${formatter.format(safeBytes / (1024.0 * 1024.0))} ${context.getString(R.string.unit_mb)}"
            else ->
                "${formatter.format(safeBytes / (1024.0 * 1024.0 * 1024.0))} ${context.getString(R.string.unit_gb)}"
        }
    }

    fun formatRemainingTime(context: Context, deleteAtTimestamp: Long?, nowMillis: Long): String {
        if (deleteAtTimestamp == null) return ""
        val diff = deleteAtTimestamp - nowMillis
        if (diff <= 0L) {
            return context.getString(R.string.badge_expired)
        }
        val totalMinutes = diff / (60L * 1000L)
        val totalHours = diff / (60L * 60L * 1000L)
        val totalDays = diff / (24L * 60L * 60L * 1000L)
        return when {
            totalDays >= 1L -> context.getString(R.string.badge_remaining_days, totalDays.toInt())
            totalHours >= 1L -> context.getString(R.string.badge_remaining_hours, totalHours.toInt())
            totalMinutes >= 1L -> context.getString(R.string.badge_remaining_minutes, totalMinutes.toInt())
            else -> context.getString(R.string.badge_remaining_soon)
        }
    }

    fun formatCaptureDate(
        context: Context,
        capturedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (capturedAtMillis <= 0L) return ""
        val locale = LocaleHelper.activeLocale(context)
        val targetCal = Calendar.getInstance().apply { timeInMillis = capturedAtMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val timeFormat = SimpleDateFormat("HH:mm", locale)
        val timePart = timeFormat.format(Date(capturedAtMillis))

        val isSameDay = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

        if (isSameDay) {
            return context.getString(R.string.date_today_time, timePart)
        }

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = targetCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

        if (isYesterday) {
            return context.getString(R.string.date_yesterday_time, timePart)
        }

        val dateFormat = SimpleDateFormat("d MMM, HH:mm", locale)
        return dateFormat.format(Date(capturedAtMillis))
    }
}
