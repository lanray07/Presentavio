package com.presentavio

import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.RandomAccessFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class FocusDeviceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun exercise(resume: Boolean) {
        require(InstrumentationRegistry.getArguments().getString("mutedEmulator") == "yes")
        require(android.os.Build.MODEL.contains("sdk", true))
        val m = rule.activity.m
        rule.waitUntil(30000) { m.libraryReady && m.screen.isNotEmpty() }
        require(m.entries.value.isEmpty())
        rule.runOnIdle { m.choose(2); m.open("Speech studio"); m.start() }
        val c = requireNotNull(m.capture)
        val manager = rule.activity.getSystemService(AudioManager::class.java)
        val assistant = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setOnAudioFocusChangeListener { }.build()
        fun bytes() = RandomAccessFile(c.file, "r").use {
            it.seek(40)
            Integer.reverseBytes(it.readInt()).toLong()
        }
        try {
            rule.waitUntil(20000) { c.meter.value.first >= 1200 }
            assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, manager.requestAudioFocus(assistant))
            rule.waitUntil(8000) { c.playback.value == CaptureState.WAITING_FOR_FOCUS }
            rule.onNodeWithText(m.t("Resume")).assertIsNotEnabled()
            rule.waitUntil(5000) { bytes() > 0 && bytes() + 44 == c.file.length() }
            val length = c.file.length()
            rule.runOnIdle { c.togglePause() }
            assertTrue(c.paused)
            manager.abandonAudioFocusRequest(assistant)
            rule.waitUntil(8000) { c.playback.value == CaptureState.PAUSED }
            Thread.sleep(500)
            assertEquals(length, c.file.length())
            if (resume) {
                rule.onNodeWithText(m.t("Resume")).performClick()
                rule.waitUntil(10000) { c.file.length() >= length + 32000 }
                rule.runOnIdle { c.focusChanged(AudioManager.AUDIOFOCUS_LOSS) }
            } else {
                rule.onNodeWithText(m.t("Finish and save")).performClick()
            }
            rule.waitUntil(30000) { m.capture == null && m.screen == "Review" }
            val saved = runBlocking { m.dao.all().first().single() }
            assertEquals(c.file, m.file(saved))
            assertEquals(saved.duration * 32L, bytes())
            assertEquals(bytes() + 44, c.file.length())
            if (!resume) assertEquals(length, c.file.length())
            assertEquals(resume, c.interrupted)
            assertFalse(sessionFile(c.file).exists())
        } finally {
            manager.abandonAudioFocusRequest(assistant)
            c.stop = true
            rule.waitUntil(30000) { m.capture == null }
            runBlocking { m.dao.remove(Entry(id = c.file.nameWithoutExtension)) }
            c.file.delete()
            sessionFile(c.file).delete()
        }
    }

    @Test fun resumeThenPermanentLoss() = exercise(true)
    @Test fun finishWhilePaused() = exercise(false)
}
