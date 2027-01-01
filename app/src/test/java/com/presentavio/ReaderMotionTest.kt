package com.presentavio

import org.junit.Assert.*
import org.junit.Test

class ReaderMotionTest {
    @Test fun readerTimestampMatchesLocalizedClockAcrossRollovers() {
        for (tag in listOf("en-GB", "ar", "hi-IN", "hi-IN-u-nu-deva", "ja-JP", "fr-CA")) {
            val locale = java.util.Locale.forLanguageTag(tag)
            val clock = ReaderTimestamp(locale)
            for (seconds in (0L..120L) + listOf(3599L, 3600L, 5999L, 6000L, 7200L, 60123L)) {
                assertEquals(
                    String.format(locale, "%02d:%02d", seconds / 60, seconds % 60),
                    clock.format(seconds * 1000 + 999),
                )
            }
        }
    }

    @Test fun durationSamplingPreservesCadenceAndInterpolation() {
        val full = ReaderBufferPacing()
        val light = ReaderBufferPacing()
        val tick = 16_666_667L
        for (i in 1..144) {
            val frame = tick * i
            val duration = if (i in 25..96) tick * 2 else tick / 2
            full.observe(frame, duration, 0, 0)
            light.observeDuration(duration)
            assertEquals(full.interpolate, light.interpolate)
            assertEquals(full.travelNanos(frame, tick, 34f), light.travelNanos(frame, tick, 34f))
            assertEquals(full.idleMillis(34f, frame), light.idleMillis(34f, frame))
        }
    }

    @Test fun skipOnlyRedundantCallbacksWhileSpacingUpdates() {
        val tick = 16_666_667L
        val pacing = ReaderBufferPacing()
        val start = 25 * tick
        assertEquals(0L, pacing.idleMillis(34f, start))
        repeat(24) { pacing.observe((it + 1) * tick, tick * 2, 0, 0) }
        assertEquals(tick, pacing.travelNanos(start, tick, 34f))
        assertEquals(17L, pacing.idleMillis(34f, start))
        assertEquals(5L, pacing.idleMillis(34f, start + 12_000_000L))
        assertEquals(0L, pacing.idleMillis(34f, start + tick))
        assertEquals(0L, pacing.idleMillis(34f, start - 1))
        assertEquals(0L, pacing.idleMillis(61f, start))
        assertEquals(2 * tick, pacing.travelNanos(start + 2 * tick, 2 * tick, 34f))
        repeat(24) { pacing.observe(start + (it + 3) * tick, tick / 2, 0, 0) }
        val recovered = start + 27 * tick
        pacing.travelNanos(recovered, tick, 34f)
        assertEquals(0L, pacing.idleMillis(34f, recovered))
    }

    @Test fun saturatedRendererSpacesUpdatesWithoutLosingTravel() {
        val tick = 16_666_667L
        val pacing = ReaderBufferPacing()
        var now = tick
        fun sample(duration: Long) {
            repeat(24) {
                now += tick
                pacing.observe(now, duration, 0, 0)
            }
        }
        fun travel(ticks: Int = 1, rate: Float = 34f): Long {
            now += ticks * tick
            return pacing.travelNanos(now, ticks * tick, rate)
        }
        sample(tick * 2)
        assertEquals(tick, travel())
        assertEquals(0L, travel())
        assertEquals(2 * tick, travel())
        assertEquals(2 * tick, travel(2))
        assertEquals(0L, travel())
        assertEquals(2 * tick, travel(rate = 90f))
        sample(tick / 2)
        assertEquals(tick, travel())
        assertEquals(tick, travel())
    }

    @Test fun otherRefreshRatesKeepNativeCadenceUnderLoad() {
        for (hz in listOf(30, 90, 120)) {
            val pacing = ReaderBufferPacing(hz.toFloat())
            val tick = 1_000_000_000L / hz
            for (i in 1..100) {
                pacing.observe(i * tick, tick * 2, 0, 0)
                assertEquals(tick, pacing.travelNanos(i * tick, tick, 34f))
            }
        }
    }

    @Test fun interpolationRequiresHeadroomAndStopsWhenFramesFallBehind() {
        for (hz in listOf(60, 90, 120)) {
            val pacing = ReaderBufferPacing(hz.toFloat())
            val period = 1_000_000_000L / hz
            var now = 0L
            fun frame(duration: Long) {
                now += period
                pacing.observe(now, duration, 0L, 0L)
            }
            repeat(23) { frame(period / 2) }
            assertFalse(pacing.interpolate)
            frame(period * 2)
            assertTrue(pacing.interpolate)
            repeat(24) { frame(if (it % 3 == 0) period * 2 else period / 2) }
            assertFalse(pacing.interpolate)
            repeat(60) { frame(period / 2) }
            assertFalse(pacing.interpolate)
        }
    }

    @Test fun limitedHeadroomKeepsIntegerScrolling() {
        val pacing = ReaderBufferPacing()
        repeat(72) { pacing.observe(it * 16_666_667L, 15_900_000L, 0L, 0L) }
        assertFalse(pacing.interpolate)
    }

    @Test fun layerCompletesEveryFrameAtSlowReadingSpeeds() {
        for (hz in listOf(30, 60, 90, 120)) for (speed in listOf(5f, 34f, 51f, 130f)) {
            val motion = ReaderMotion()
            var whole = 0
            var previous = 0.0
            repeat(hz * 60) {
                val delta = motion.step(1_000_000_000L / hz)
                whole += motion.advance(speed, delta)
                assertTrue(motion.fractionalPixels in -0.5f..0.5f)
                val current = whole + motion.fractionalPixels.toDouble()
                assertEquals(speed.toDouble() * delta / 1e9, current - previous, 0.000001)
                previous = current
            }
        }
    }

    @Test fun queueRecoveryIsBoundedAndRequiresSustainedBackpressure() {
        val pacing = ReaderBufferPacing()
        var time = 1_000_000_000L
        fun frame(total: Long = 26_000_000L, swap: Long = 13_000_000L): Boolean {
            time += 16_666_667L
            pacing.observe(time, total, 3_000_000L, swap)
            return pacing.yieldRefresh(time + 33_333_334L)
        }
        repeat(200) { assertFalse(frame(9_000_000L, 2_000_000L)) }
        repeat(20) { assertFalse(frame(31_000_000L, 11_000_000L)) }
        repeat(7) { assertFalse(frame()) }
        assertFalse(frame(12_000_000L, 3_000_000L))
        repeat(3) {
            repeat(7) { assertFalse(frame()) }
            assertTrue(frame())
            repeat(40) { assertFalse(frame()) }
            time += 3_000_000_000L
            assertFalse(frame())
        }
        repeat(240) { assertFalse(frame()) }
    }

    @Test fun staleOrLowRefreshMetricsDoNotDelayScrolling() {
        val pacing = ReaderBufferPacing()
        var time = 1_000_000_000L
        for (period in listOf(33_333_333L, 11_111_111L, 8_333_333L, 16_666_667L)) {
            repeat(30) {
                time += period
                pacing.observe(time, 26_000_000L, 3_000_000L, 13_000_000L)
                val delay = if (period == 16_666_667L) 100_000_000L else period
                assertFalse(pacing.yieldRefresh(time + delay))
            }
        }
    }

    @Test fun rendererCanBlockBeforeSwap() {
        val pacing = ReaderBufferPacing()
        val frame = 16_666_667L
        repeat(10) { pacing.observe((it + 1) * frame, 26_000_000L, 14_000_000L, 2_000_000L) }
        assertTrue(pacing.yieldRefresh(12 * frame))
        assertFalse(pacing.yieldRefresh(13 * frame))
    }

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
