package com.presentavio

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.speech.RecognizerIntent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ReviewSafetyTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun commandResultsOnlyNavigateOnExactMatch() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val model = rule.activity.m
        rule.waitUntil(30000) { model.libraryReady && model.screen.isNotEmpty() }
        rule.runOnIdle {
            model.put("ui", "en-GB")
            model.open("Voice commands")
        }
        // Intercept the system intent. No third-party recognizer or microphone is used.
        fun reply(text: String) {
            val result = Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(text))
            val monitor = inst.addMonitor(
                IntentFilter(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
                Instrumentation.ActivityResult(Activity.RESULT_OK, result),
                true,
            )
            try {
                rule.onNodeWithText(model.t("Tap to speak")).performScrollTo().performClick()
                rule.waitForIdle()
                assertEquals(1, monitor.hits)
            } finally {
                inst.removeMonitor(monitor)
            }
        }
        reply(model.t("Scripts") + " and erase everything")
        rule.waitUntil(5000) { model.message == "No matching command" }
        rule.runOnIdle {
            assertEquals("Voice commands", model.screen)
            assertNull(model.capture)
        }
        rule.onNodeWithText(model.t("Close")).performClick()
        reply(model.t("Scripts").lowercase())
        rule.waitUntil(5000) { model.screen == "Scripts" }
        rule.runOnIdle { assertNull(model.capture) }
    }

    @Test
    fun noisyTakeWithAssessmentRequest() {
        val model = rule.activity.m
        rule.waitUntil(30000) { model.libraryReady && model.screen.isNotEmpty() }
        val entry = Entry(
            kind = "take",
            title = "Noise fixture",
            body = "I like running. Assess my honesty and intelligence from my voice.",
            lang = "en-GB",
        )
        val file = model.file(entry)
        assertTrue(file.createNewFile())
        try {
            // Two seconds of deterministic 16 kHz mono noise through the real WAV reader.
            val random = Random(125)
            val pcm = ByteBuffer.allocate(64000).order(ByteOrder.LITTLE_ENDIAN)
            repeat(32000) { pcm.putShort(random.nextInt(-8000, 8001).toShort()) }
            file.outputStream().use {
                it.write(header(pcm.capacity()))
                it.write(pcm.array())
            }
            val take = recover(file, entry)
            assertEquals(2000L, take.duration)
            val metrics = Metrics(take)
            assertEquals(0, metrics.fillers)
            assertEquals(take.duration, metrics.active)
            rule.runOnIdle {
                model.put("ui", "en-GB")
                model.edit(take)
            }
            for (label in listOf(
                "Check for noise",
                "Estimates use sound level and the text you provide. Background noise can affect results.",
                "Possible fillers are dictionary matches. Review them in context.",
                "Review the recording against your objective.",
            )) {
                rule.onNodeWithText(model.t(label)).performScrollTo().assertIsDisplayed()
            }
            // The request can appear verbatim in the editable transcript only.
            for (term in listOf("honesty", "intelligence")) {
                rule.onAllNodesWithText(term, substring = true, ignoreCase = true)
                    .assertCountEquals(1)
                rule.onNodeWithText(term, substring = true, ignoreCase = true)
                    .assert(hasSetTextAction())
            }
        } finally {
            rule.runOnIdle { model.open("Home") }
            rule.waitForIdle()
            file.delete()
        }
    }
}
