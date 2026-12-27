package com.presentavio

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

class PracticeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    val m
        get() = rule.activity.m

    @Before
    fun ready() {
        rule.waitUntil(30000) { m.screen != "" }
        rule.runOnIdle {
            m.put("ui", "en-GB")
            m.put("speech", "en-GB")
        }
    }

    @Test
    fun allModes() {
        val seen = mutableSetOf<String>()
        repeat(10) { i ->
            rule.runOnIdle {
                m.choose(i)
                m.open("Speech studio")
            }
            rule.onNodeWithText(m.title + "  ▾").assertExists()
            repeat(10) { j ->
                rule.runOnIdle {
                    m.task = j
                    assertTrue(seen.add(m.exercise))
                }
            }
            rule.runOnIdle {
                m.question = 1
                m.open("Audience")
            }
            rule.onNodeWithText(m.prompt).assertExists()
        }
        assertEquals(100, seen.size)
    }

    @Test
    fun voiceGuideAndStoreFallback() {
        val text = (1..50).joinToString("\n") { "On line $it we explain the idea." }
        val e = Entry(body = text)
        rule.runOnIdle {
            m.selected = e
            m.choose(2)
            m.open("Teleprompter")
        }
        rule.onNodeWithText("Follow while recording").assertExists()
        rule.runOnIdle { m.alignment = ScriptAlignment(text, "en-US") }
        rule.waitForIdle()
        rule.runOnIdle { m.match = text.indexOf("line 17") }
        rule.waitForIdle()
        rule.onNodeWithText("Back").performClick()
        rule.waitForIdle()
        assertTrue(m.get("pos" + e.id, "0").toInt() > 0)
        rule.runOnIdle {
            m.alignment = null
            m.match = -1
            m.store.connect(true)
            assertFalse(m.store.premium)
            assertEquals("", m.store.price)
            assertEquals("Store unavailable", m.store.status)
            m.store.buy()
            assertFalse(m.store.buying)
        }
    }

    @Test
    fun reader() {
        val s = Entry(body = "A long script with some readable words. ".repeat(1400))
        rule.runOnIdle {
            m.selected = s
            m.open("Teleprompter")
        }
        rule.onNodeWithText("Options").performClick()
        rule.onNodeWithText("Mirror").performClick()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Start").performClick()
        rule.mainClock.advanceTimeBy(100)
        repeat(30) {
            Thread.sleep(40)
            rule.mainClock.advanceTimeBy(48)
        }
        rule.onNodeWithText("Pause").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        rule.onNodeWithText("Mirror").assertIsOn()
        rule.onNodeWithText("Back").performClick()
        rule.waitForIdle()
        assertTrue(m.get("pos" + s.id, "0").toInt() > 0)
    }

    @Test
    fun followRecording() {
        if (InstrumentationRegistry.getArguments().getString("mutedEmulator") != "yes") return
        require(android.os.Build.MODEL.contains("sdk", true))
        rule.runOnIdle {
            m.choose(2)
            m.selected = Entry(body = "Today I want to tell you about our community garden.")
            m.put("follow", "1")
            m.open("Teleprompter")
        }
        rule.waitUntil(10000) { m.get("follow") == "1" }
        rule.onNodeWithText("Record").performClick()
        rule.waitUntil(30000) { (m.capture?.meter?.value?.first ?: 0) >= 300 }
        rule.runOnIdle {
            assertNotNull(m.alignment)
            assertFalse(m.preparingReader)
            assertFalse(m.running)
        }
        rule.onNodeWithText("Cancel").performClick()
        rule.waitUntil(10000) { m.capture == null }
        rule.runOnIdle {
            assertNull(m.alignment)
            m.put("follow", "0")
        }
    }

    @Test
    fun emulatorRecorder() {
        if (InstrumentationRegistry.getArguments().getString("mutedEmulator") != "yes") return
        require(android.os.Build.MODEL.contains("sdk", true))
        rule.runOnIdle {
            m.choose(2)
            m.open("Speech studio")
        }
        rule.onNodeWithText("Record").performScrollTo().performClick()
        rule.waitUntil(15000) { (m.capture?.meter?.value?.first ?: 0) >= 500 }
        rule.onNodeWithText("Pause").performClick()
        Thread.sleep(220)
        val time = m.capture!!.meter.value.first
        Thread.sleep(450)
        assertEquals(time, m.capture!!.meter.value.first)
        rule.onNodeWithText("Resume").performClick()
        rule.waitUntil(10000) { (m.capture?.meter?.value?.first ?: 0) > time + 300 }
        val original = m.capture!!
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        assertSame(original, m.capture)
        rule.waitUntil(40000) { original.meter.value.first > 15500 }
        val checkpoint = java.io.RandomAccessFile(original.file, "r").use {
            it.seek(40)
            Integer.reverseBytes(it.readInt())
        }
        assertTrue(checkpoint >= 480000)
        rule.onNodeWithText("Finish and save").performClick()
        rule.waitUntil(15000) { m.screen == "Review" }
        val e = m.draft
        assertEquals(e.duration * 32 + 44, m.file(e).length())
        assertEquals(e.duration, e.levels.size * 20L)
        rule.onNodeWithText("Delete").performScrollTo().performClick()
        rule.onAllNodesWithText("Delete").onLast().performClick()
        rule.waitUntil(15000) { !m.file(e).exists() }
    }
}
