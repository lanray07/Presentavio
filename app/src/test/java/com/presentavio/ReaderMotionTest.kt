package com.presentavio

import org.junit.Assert.*
import org.junit.Test

class ReaderMotionTest {
    @Test fun smoothsStallsWithoutAJumpOrPersistentDrift() {
        val motion = ReaderMotion()
        val frame = 16_666_667L
        repeat(10) { assertEquals(frame, motion.step(frame)) }
        val stalled = motion.step(3 * frame)
        assertTrue(stalled in frame..25_000_001L)
        val total = stalled + (1..90).sumOf { motion.step(frame) }
        assertEquals(93 * frame.toDouble(), total.toDouble(), 500.0)
        assertTrue(motion.step(2_000_000_000L) <= 25_000_010L)
        assertEquals(0L, motion.step(-1L))
    }

    @Test fun tracksBothSlowAndFastDisplays() {
        for (hz in listOf(30, 60, 90, 120)) {
            val motion = ReaderMotion()
            val interval = 1_000_000_000L / hz
            repeat(100) { motion.step(interval) }
            assertEquals(interval.toDouble(), motion.step(interval).toDouble(), 4.0)
        }
    }
}
