package com.presentavio

/**
 * Detect a backed-up buffer queue on a 60 Hz reader. Ignore isolated stalls,
 * missed vsyncs and slow UI work. Fire OS can spend the wait issuing commands
 * or swapping buffers. Limit retries if the compositor never catches up.
 */
internal class ReaderBufferPacing {
    private var last = 0L
    private var consecutive = 0
    private var retryAfter = 0L
    private var recoveries = 0

    fun observe(vsync: Long, total: Long, commands: Long, swap: Long) {
        val interval = vsync - last
        last = vsync
        val wait = maxOf(commands, swap)
        if (interval !in 15_000_000L..18_000_000L || vsync < retryAfter ||
            total < 20_000_000L || wait < 10_000_000L || total - wait >= 16_666_667L
        ) {
            consecutive = 0
        } else if (consecutive < 8) {
            consecutive++
        }
    }

    fun yieldRefresh(frame: Long): Boolean {
        if (consecutive < 8 || recoveries >= 3 || frame - last !in 0L..60_000_000L) return false
        consecutive = 0
        recoveries++
        retryAfter = frame + 750_000_000L
        return true
    }
}

/**
 * Smooth irregular animation timestamps without accumulating an unbounded
 * catch-up jump. Each scroll gesture gets its own filter, so a pause, drag or
 * reflow cannot carry time into the next automatic movement.
 */
internal class ReaderMotion {
    private val intervals = LongArray(8)
    private var next = 0
    private var sum = 0L
    private var carry = 0L
    private var remainder = 0.0

    // ScrollState places text at integer coordinates. Accumulate fractional travel
    // locally so slow speeds can skip dispatch without losing reading distance.
    fun advance(pixelsPerSecond: Float, elapsedNanos: Long): Int {
        val distance = remainder + pixelsPerSecond.toDouble() * elapsedNanos / 1_000_000_000
        val pixels = (distance + 0.5).toInt()
        remainder = distance - pixels
        return pixels
    }

    fun step(nanos: Long): Long {
        if (nanos <= 0L) return 0L
        val bounded = nanos.coerceAtMost(50_000_000L)
        // Spread one missed refresh evenly over eight frames. At 60 Hz a
        // 50 ms stall now adds at most 4.17 ms per frame, with no long tail.
        if (sum == 0L) {
            val initial = bounded.coerceAtMost(16_666_667L)
            intervals.fill(initial)
            sum = initial * intervals.size
        }
        sum += bounded - intervals[next]
        intervals[next] = bounded
        next = (next + 1) % intervals.size
        val total = sum + carry
        carry = total % intervals.size
        return total / intervals.size
    }
}
