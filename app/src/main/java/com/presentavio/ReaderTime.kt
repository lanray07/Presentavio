package com.presentavio

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver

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
