package com.presentavio

import android.media.MediaPlayer
import android.os.SystemClock
import androidx.compose.ui.semantics.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.*
import org.junit.Assert.*

class SessionDeviceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val m
        get() = rule.activity.m

    @Before
    fun ready() {
        rule.waitUntil(30000) { m.screen.isNotEmpty() }
        rule.runOnIdle { m.put("ui", "en-GB") }
    }

    @Test
    fun headingAndSwitch() {
        rule.runOnIdle { m.open("More") }
        rule
            .onNodeWithText("Language and voice")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        val option = rule.onNodeWithText("High contrast")
        option
            .performScrollTo()
            .assertIsDisplayed()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        val before = m.get("contrast") == "1"
        option.performClick()
        rule.waitUntil(5000) { (m.get("contrast") == "1") != before }
        option.performClick()
        rule.waitUntil(5000) { (m.get("contrast") == "1") == before }
    }

    @Test
    fun readerControlsAndLongScript() {
        rule.runOnIdle {
            m.selected = Entry(body = "Keep this thought in view. ".repeat(2100))
            m.open("Teleprompter")
        }
        rule.onNodeWithText("Options").performScrollTo().performClick()
        listOf("Line spacing", "Reading guide", "Side margins", "Speed", "Text size").forEach {
            rule
                .onNodeWithContentDescription(it)
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
                .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        }
        rule.onNodeWithText("Mirror").performScrollTo().performClick().assertIsOn()
        rule.onNodeWithText("Mirror").performClick().assertIsOff()
    }

    @Test
    fun recoverAndSeekTwoHourFixture() {
        val file = File.createTempFile("duration", ".wav", m.app.cacheDir)
        val player = MediaPlayer()
        try {
            RandomAccessFile(file, "rw").use {
                it.write(header(0))
                it.setLength(44L + 640L * MAX_FRAMES)
                it.seek(it.length() - 640)
                it.write(ByteArray(640) { 64 })
            }
            val start = SystemClock.elapsedRealtime()
            val take = recover(file, Entry(kind = "take"))
            android.util.Log.i(
                "PresentavioQA",
                "twoHourRecoveryMs=" + (SystemClock.elapsedRealtime() - start),
            )
            assertEquals(7200000L, take.duration)
            assertEquals(MAX_FRAMES, take.levels.size)
            assertTrue(take.levels.last() != 0.toByte())
            player.setDataSource(file.path)
            player.prepare()
            assertEquals(7200000, player.duration)
            val complete = CountDownLatch(1)
            player.setOnSeekCompleteListener { complete.countDown() }
            player.seekTo(7195000L, MediaPlayer.SEEK_CLOSEST)
            assertTrue(complete.await(10, TimeUnit.SECONDS))
            assertTrue(player.currentPosition in 7194800..7195200)
        } finally {
            player.release()
            file.delete()
        }
    }
}
