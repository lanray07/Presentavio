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

/** Explicit opt-in only. The hardware path requires a fresh install and an authorized microphone. */
class EnduranceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun continuousCapture() {
        val args = InstrumentationRegistry.getArguments()
        val physical = args.getString("physicalMicrophone") == "authorized"
        if (physical) {
            require(android.os.Build.MANUFACTURER == "Amazon" && android.os.Build.MODEL == "KFTRWI")
            rule.runOnUiThread {
                rule.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
        } else {
            require(args.getString("mutedEmulator") == "yes" && android.os.Build.MODEL.contains("sdk",true))
        }
        val seconds = requireNotNull(args.getString("durationSeconds")).toInt()
        require(seconds in 30..7200)
        val m = rule.activity.m
        rule.waitUntil(30000) { m.screen.isNotEmpty() && m.libraryReady }
        require(m.entries.value.isEmpty())
        val reserve = 256L * 1024 * 1024
        if (physical) {
            require(m.app.filesDir.usableSpace > reserve + seconds * 32000L)
            val permission = android.Manifest.permission.RECORD_AUDIO
            fun allowed() = m.app.checkSelfPermission(permission) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!allowed()) {
                rule.runOnUiThread { rule.activity.requestPermissions(arrayOf(permission), 881) }
                val status = android.os.Bundle()
                status.putString("permission", "Waiting for the tablet microphone prompt")
                InstrumentationRegistry.getInstrumentation().sendStatus(2, status)
                rule.waitUntil(600000) { allowed() && m.allowCapture }
            }
            require(allowed())
        }
        rule.runOnIdle { m.choose(2); m.open("Speech studio"); m.start() }
        val recording = requireNotNull(m.capture)
        try {
            rule.waitUntil(20000) { recording.meter.value.first >= 100 }
            val start = SystemClock.elapsedRealtime()
            var last = 0
            var checkpoints = 0
            var previousHeader = 0
            var nextSample = 15000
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
                if (physical && current >= nextSample) {
                    check(m.app.filesDir.usableSpace > reserve) { "Low disk reserve" }
                    val length = recording.file.length()
                    val elapsed = (SystemClock.elapsedRealtime() - start) / 1000
                    val result = android.os.Bundle()
                    result.putString("sample", "$elapsed,${(length - 44) / FRAME_BYTES},$length")
                    InstrumentationRegistry.getInstrumentation().sendStatus(2, result)
                    nextSample += 60000
                }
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
            val summary = "durationMs=${take.duration} wallMs=$wall checkpoints=$checkpoints bytes=${recording.file.length()}"
            if (physical) {
                RandomAccessFile(recording.file, "r").use {
                    it.seek(40)
                    assertEquals(recording.file.length() - 44, Integer.reverseBytes(it.readInt()).toLong())
                }
                val result = android.os.Bundle()
                result.putString("capture", summary)
                InstrumentationRegistry.getInstrumentation().sendStatus(2, result)
            } else Log.i("PresentavioEndurance", summary)
        } finally {
            recording.stop = true
            rule.waitUntil(30000) { m.capture == null }
            val id = recording.file.nameWithoutExtension
            runBlocking { m.dao.remove(Entry(id=id)) }
            recording.file.delete()
            sessionFile(recording.file).delete()
            assertFalse(recording.file.exists())
            assertFalse(sessionFile(recording.file).exists())
        }
    }
}
