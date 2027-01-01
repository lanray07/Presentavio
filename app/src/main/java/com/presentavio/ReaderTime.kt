package com.presentavio

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Reuse localized pairs instead of parsing a format string on each clock tick. */
internal class ReaderTimestamp(private val locale: Locale) {
    private val zero = DecimalFormatSymbols.getInstance(locale).zeroDigit
    private val pairs = Array(100) { value ->
        "${zero + value / 10}${zero + value % 10}"
    }

    fun format(millis: Long): String {
        if (millis < 0) return String.format(locale, "%02d:%02d", millis / 60_000, millis / 1000 % 60)
        val minutes = millis / 60_000
        val mm = if (minutes < 100) pairs[minutes.toInt()] else String.format(locale, "%d", minutes)
        return "$mm:${pairs[(millis / 1000 % 60).toInt()]}"
    }
}

/** Main-thread playback time. Save the precise position but publish only visible changes. */
internal class ReaderTime(initial: Long = 0L) {
    var started by mutableStateOf(initial > 0)
        private set
    var displayMillis by mutableLongStateOf(initial / 1000 * 1000)
        private set
    var millis: Long = initial
        set(value) {
            if ((field > 0) != (value > 0)) started = value > 0
            if (field / 1000 != value / 1000) displayMillis = value / 1000 * 1000
            field = value
        }

    companion object {
        val saver = Saver<ReaderTime, Long>(save = { it.millis }, restore = { ReaderTime(it) })
    }
}
