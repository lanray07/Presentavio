package com.presentavio

import org.junit.Assert.*
import org.junit.Test

class ReaderMotionTest {
    @Test fun isolatedStallIsRepaidEvenlyInEightFrames() {
        val motion = ReaderMotion()
        val frame = 16_666_667L
        repeat(8) { motion.step(frame) }
        val steps = List(8) { motion.step(if (it == 0) 50_000_000L else frame) }
        assertTrue(steps.all { it in 20_833_333L..20_833_334L })
        assertEquals(7 * frame + 50_000_000L, steps.sum())
        assertEquals(frame, motion.step(frame))
    }

    @Test fun alternatingRefreshJitterDoesNotModulateReadingSpeed() {
        val motion = ReaderMotion()
        repeat(240) {
            val delta = motion.step(if (it % 2 == 0) 14_000_000L else 19_000_000L)
            if (it >= 8) assertEquals(16_500_000L, delta)
        }
    }

    @Test fun fractionalTravelSkipsIdleFramesWithoutDrift() {
        for (speed in listOf(5f, 34f, 127.5f)) {
            val motion = ReaderMotion()
            var distance = 0
            var elapsed = 0L
            repeat(7200) {
                val delta = motion.step(if (it % 3 == 0) 17_000_000L else 16_500_000L)
                elapsed += delta
                val pixels = motion.advance(speed, delta)
                assertTrue(pixels >= 0)
                distance += pixels
                assertEquals(speed.toDouble() * elapsed / 1e9, distance.toDouble(), 0.500001)
            }
        }
    }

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
