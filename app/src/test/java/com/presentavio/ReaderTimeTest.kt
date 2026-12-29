package com.presentavio

import androidx.compose.runtime.snapshots.Snapshot
import org.junit.Assert.*
import org.junit.Test

class ReaderTimeTest {
    @Test fun subsecondUpdatesDoNotWriteComposeState() {
        val clock = ReaderTime()
        val writes = mutableListOf<Any>()
        Snapshot.observe(readObserver = null, writeObserver = { writes.add(it) }) {
            clock.millis = 1
            assertTrue(clock.started)
            writes.clear()
            for (tick in 50L..950L step 50) clock.millis = tick
            assertEquals(950L, clock.millis)
            assertEquals(0L, clock.displayMillis)
            assertTrue(writes.isEmpty())
            clock.millis = 1000
            assertEquals(1, writes.size)
            assertEquals(1000L, clock.displayMillis)
        }
    }

    @Test fun restoreAndRestartPreserveTheVisibleSecond() {
        val clock = requireNotNull(ReaderTime.saver.restore(59999L))
        assertEquals(59999L, clock.millis)
        assertEquals(59000L, clock.displayMillis)
        assertTrue(clock.started)
        clock.millis++
        assertEquals(60000L, clock.displayMillis)
        clock.millis = 0
        assertFalse(clock.started)
        assertEquals(0L, clock.displayMillis)
    }
}
