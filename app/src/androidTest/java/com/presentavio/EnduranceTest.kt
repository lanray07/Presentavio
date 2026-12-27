package com.presentavio

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.RandomAccessFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Opt in on a muted test AVD. Supports real-time runs through the two-hour recorder limit. */
class EnduranceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun continuousCapture() {
        val args = InstrumentationRegistry.getArguments()
        require(args.getString("mutedEmulator") == "yes" && android.os.Build.MODEL.contains("sdk",true))
        val seconds = requireNotNull(args.getString("durationSeconds")).toInt()
        require(seconds in 30..7200)
        val m = rule.activity.m
        rule.waitUntil(30000) { m.screen.isNotEmpty() && m.libraryReady }
        require(m.entries.value.isEmpty())
        rule.runOnIdle { m.choose(2); m.open("Speech studio"); m.start() }
        val recording = requireNotNull(m.capture)
        try {
            rule.waitUntil(20000) { recording.meter.value.first >= 100 }
            val start = SystemClock.elapsedRealtime()
            var last = 0
            var checkpoints = 0
            var previousHeader = 0
            while (recording.meter.value.first < seconds * 1000) {
                Thread.sleep(1500)
                val current = recording.meter.value.first
                assertTrue("Capture stopped advancing at $last ms", current > last)
                last = current
                val header = RandomAccessFile(recording.file,"r").use {
                    it.seek(40)
                    Integer.reverseBytes(it.readInt())
                }
                assertTrue(header >= previousHeader && header % FRAME_BYTES == 0)
                if (header > previousHeader) checkpoints++
                previousHeader = header
            }
            recording.stop = true
            rule.waitUntil(30000) { m.capture == null && m.screen == "Review" }
            val wall = SystemClock.elapsedRealtime() - start
            val take = m.draft
            assertEquals(recording.file, m.file(take))
            assertTrue(take.duration >= seconds * 1000L)
            assertEquals(take.duration / 20, take.levels.size.toLong())
            assertEquals(44 + 32 * take.duration,recording.file.length())
            assertTrue(checkpoints >= seconds / 15 - 1)
            assertFalse(sessionFile(recording.file).exists())
            Log.i("PresentavioEndurance","durationMs=${take.duration} wallMs=$wall checkpoints=$checkpoints bytes=${recording.file.length()}")
        } finally {
            recording.stop = true
            rule.waitUntil(30000) { m.capture == null }
            val id = recording.file.nameWithoutExtension
            runBlocking { m.dao.remove(Entry(id=id)) }
            recording.file.delete()
            sessionFile(recording.file).delete()
        }
    }
}
