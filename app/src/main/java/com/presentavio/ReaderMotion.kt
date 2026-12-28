package com.presentavio

/**
 * Smooth irregular animation timestamps without accumulating an unbounded
 * catch-up jump. Each scroll gesture gets its own filter, so a pause, drag or
 * reflow cannot carry time into the next automatic movement.
 */
internal class ReaderMotion {
    private var interval = 0L

    fun step(nanos: Long): Long {
        if (nanos <= 0L) return 0L
        val bounded = nanos.coerceAtMost(50_000_000L)
        if (interval == 0L) interval = bounded.coerceAtMost(16_666_667L)
        interval += (bounded - interval) / 4
        return interval
    }
}
