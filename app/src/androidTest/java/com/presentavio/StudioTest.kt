package com.presentavio

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*

class StudioTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    val m
        get() = rule.activity.m

    val inst
        get() = InstrumentationRegistry.getInstrumentation()

    fun ready() {
        rule.waitUntil(30000) { m.screen != "" }
    }

    fun fixture(): Entry {
        val e =
            Entry(
                kind = "take",
                title = "Community garden",
                body =
                    "Today I want to tell you about our community garden. We started with one empty plot. Um, we asked our neighbours to join us. Now we share seeds, stories and a place to meet.",
                target = 20,
                created = 1768204800000,
            )
        inst.context.assets.open("sample.wav").use { src ->
            m.file(e).outputStream().use { src.copyTo(it) }
        }
        return recover(m.file(e), e)
    }

    @Test
    fun navigation() {
        ready()
        rule.runOnIdle {
            m.put("ui", "en-GB")
            m.open("Welcome")
        }
        rule.onNodeWithText("Continue").performScrollTo().performClick()
        rule.onNodeWithText("Start rehearsal").performScrollTo().performClick()
        rule.onNodeWithText("Record").assertExists()
        rule.onNodeWithText("Timer").performScrollTo().performClick()
        rule.onNodeWithText("Start").assertExists()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Start").performClick()
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("Pause").performClick()
        rule.mainClock.autoAdvance = true
        rule.onNodeWithText("Start").assertExists()
    }

    @Test
    fun recordsAndAudio() {
        ready()
        val e = fixture()
        assertTrue(e.duration > 10000)
        val p = MediaPlayer()
        try {
            p.setDataSource(m.file(e).path)
            p.prepare()
            p.start()
            rule.waitUntil(5000) { p.currentPosition > 0 }
            assertTrue(p.currentPosition > 0)
            p.pause()
            val completion = java.util.concurrent.CountDownLatch(1)
            p.setOnSeekCompleteListener { completion.countDown() }
            p.seekTo(5000, MediaPlayer.SEEK_CLOSEST)
            assertTrue(completion.await(5, java.util.concurrent.TimeUnit.SECONDS))
            assertTrue("Seek landed at ${p.currentPosition}", p.currentPosition in 4800..5200)
            p.pause()
        } finally {
            p.release()
        }
        val script = Entry(title = "Private", body = "secret test")
        val bytes = ByteArrayOutputStream()
        m.backup(listOf(e, script), "test password", bytes)
        assertFalse(String(bytes.toByteArray()).contains(script.body))
        runBlocking {
            val before = m.dao.all().first().map { it.id }
            assertTrue(
                runCatching { m.restore("bad password", bytes.toByteArray().inputStream()) }
                    .isFailure
            )
            m.restore("test password", bytes.toByteArray().inputStream())
            val restored = m.dao.all().first().filter { it.id !in before }
            assertEquals(2, restored.size)
            assertEquals(script.body, restored.first { it.kind == "script" }.body)
            assertArrayEquals(e.levels, restored.first { it.kind == "take" }.levels)
            restored.forEach {
                m.dao.remove(it)
                m.file(it).delete()
            }
        }
        File(m.app.filesDir, "report.pdf").outputStream().use { m.pdf(e, false, it) }
        m.file(e).delete()
    }

    // Copy only our own window. A display capture could include notifications
    // or other apps on a physical tablet.
    private fun copyAppWindow(): Bitmap {
        val window = rule.activity.window
        val decor = window.decorView
        check(decor.isAttachedToWindow && decor.isShown)
        val image = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        val result = CompletableFuture<Int>()
        PixelCopy.request(window, image, { result.complete(it) }, Handler(Looper.getMainLooper()))
        val status = result.get(10, TimeUnit.SECONDS)
        check(status == PixelCopy.SUCCESS) { "PixelCopy failed with status $status" }
        return image
    }

    @Test
    fun captures() {
        ready()
        val args = InstrumentationRegistry.getArguments()
        if (args.getString("capture") != "yes") return
        val windowOnly = args.getString("windowOnly") == "yes"
        val fire = windowOnly &&
            Build.MANUFACTURER == "Amazon" && Build.MODEL == "KFTRWI"
        require(
            fire || Build.FINGERPRINT.contains("generic") || Build.MODEL.contains("sdk", true)
        )
        rule.waitUntil(30000) { m.libraryReady }
        require(m.entries.value.isEmpty())
        val e = fixture()
        val short = e.copy(id = Entry().id, created = e.created - 86400000, body = "")
        m.file(e).copyTo(m.file(short))
        RandomAccessFile(m.file(short), "rw").use { it.setLength(320044) }
        val first = recover(m.file(short), short)
        val script = Entry(title = "Studio 01", body = "Practice")
        try {
            val redo = InstrumentationRegistry.getArguments().getString("redo")?.split(",")
            for (lang in m.langs) {
                if (redo != null && redo.none { it.startsWith(lang + "_") }) continue
                rule.runOnIdle {
                    m.put("ui", lang)
                    m.put("speech", lang)
                    m.choose(2)
                }
                val local =
                    script.copy(
                        title = m.title,
                        body =
                            (0..5).joinToString("\n\n") {
                                m.t(m.detail.getJSONArray("tasks").getString(it))
                            },
                    )
                val take = e.copy(title = m.title)
                runBlocking { m.dao.save(local, take, first.copy(title = m.title)) }
                rule.waitUntil(15000) {
                    m.entries.value.any { it.kind == "script" && it.body == local.body }
                }
                val dir = File(m.app.filesDir, "screens/$lang").apply { mkdirs() }
                listOf(
                        "Home",
                        "Speech studio",
                        "Review",
                        "Speech studio",
                        "Teleprompter",
                        "Audience",
                        "Insights",
                        "Voice commands",
                    )
                    .forEachIndexed { i, s ->
                        if (redo != null && lang + "_" + (i + 1) !in redo) return@forEachIndexed
                        rule.runOnIdle {
                            m.choose(if (i == 3) 0 else if (i == 5) 1 else 2)
                            m.selected = if (i == 4) local else null
                            m.draft = take
                            m.open(s)
                        }
                        rule.waitForIdle()
                        Thread.sleep(950)
                        val bitmap = if (windowOnly) copyAppWindow() else inst.uiAutomation.takeScreenshot()
                        File(dir, "0${i+1}.png").outputStream().use {
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                        bitmap.recycle()
                    }
            }
        } finally {
            runBlocking {
                listOf(e, first, script).forEach {
                    m.dao.remove(it)
                    m.file(it).delete()
                }
            }
        }
    }
}
