package com.druk.lmplayground.download

import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import java.util.Locale

/**
 * Download progress as text that keeps its length while it counts up: one unit
 * and a fixed number of decimals throughout.
 */
object DownloadProgressText {

    /** "0.45 / 3.11 GB", both in the total's unit. */
    fun size(downloaded: Long, total: Long, locale: Locale = Locale.getDefault()): String {
        val gigabytes = total >= GB
        if (total <= 0) return measure(downloaded, gigabytes, locale)
        val done = number(gigabytes, locale).format(downloaded.toDouble() / if (gigabytes) GB else MB)
        return "$done / ${measure(total, gigabytes, locale)}"
    }

    /** "24.3 MB/s \u00B7 3m", or empty until the speed is known. */
    fun pace(bytesPerSec: Long, etaSeconds: Long, locale: Locale = Locale.getDefault()): String {
        if (bytesPerSec <= 0) return ""
        val speed = "${measure(bytesPerSec, gigabytes = false, locale)}/s"
        if (etaSeconds <= 0) return speed
        val eta = roundEta(etaSeconds)
        val time = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.NARROW)
        val hours = eta / 3600
        val minutes = eta % 3600 / 60
        val left = when {
            hours > 0 -> time.formatMeasures(Measure(hours, MeasureUnit.HOUR), Measure(minutes, MeasureUnit.MINUTE))
            minutes > 0 -> time.formatMeasures(Measure(minutes, MeasureUnit.MINUTE))
            else -> time.formatMeasures(Measure(eta, MeasureUnit.SECOND))
        }
        return "$speed \u00B7 $left"
    }

    /**
     * Whole minutes, then steps of five seconds: an estimate doesn't need to
     * change every second.
     */
    internal fun roundEta(seconds: Long): Long =
        if (seconds >= 60) (seconds + 30) / 60 * 60 else ((seconds + 4) / 5 * 5).coerceAtLeast(5)

    private fun measure(bytes: Long, gigabytes: Boolean, locale: Locale): String =
        MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT, number(gigabytes, locale))
            .format(
                Measure(
                    bytes.toDouble() / if (gigabytes) GB else MB,
                    if (gigabytes) MeasureUnit.GIGABYTE else MeasureUnit.MEGABYTE,
                )
            )

    private fun number(gigabytes: Boolean, locale: Locale): NumberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            val decimals = if (gigabytes) 2 else 1
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }

    private const val MB = 1_000_000L
    private const val GB = 1_000_000_000L
}
