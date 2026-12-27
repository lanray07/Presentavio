package com.presentavio

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.*
import org.junit.Test

class RecognitionTest {
    @Test
    fun offlineRehearsal() =
        runBlocking<Unit> {
            val inst = InstrumentationRegistry.getInstrumentation()
            val app = inst.targetContext
            val page = android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE)
            Log.i("PresentavioASR", "runtimePageBytes=$page")
            InstrumentationRegistry.getArguments().getString("expectedPageBytes")?.let {
                assertEquals(it.toLong(), page)
            }
            val engine = OfflineSpeech(app)
            val pack = engine.pack("en-GB")!!
            val file = File(app.cacheDir, "garden.wav")
            inst.context.assets.open("sample.wav").use { src ->
                file.outputStream().use { src.copyTo(it) }
            }
            try {
                val reference =
                    "Today I want to tell you about our community garden. We started with one empty plot. Um, we asked our neighbours to join us. Now we share seeds, stories and a place to meet."
                val expected = tokens(reference, "en-GB")
                val start = SystemClock.elapsedRealtime()
                engine.prepare(pack)
                val ready = SystemClock.elapsedRealtime()
                val before = Debug.getPss()
                val result = engine.process(file, "en-GB")
                if (result is Processing.Error) throw result.cause
                val transcript = (result as Processing.Complete).result
                val end = SystemClock.elapsedRealtime()
                val e = transcript.applyTo(Entry(duration = (file.length() - 44) / 32))
                val actual = tokens(e.body, e.lang)
                val dp = Array(expected.size + 1) { i -> IntArray(actual.size + 1) { j -> i + j } }
                for (i in 1..expected.size) for (j in 1..actual.size) dp[i][j] =
                    minOf(
                        dp[i - 1][j] + 1,
                        dp[i][j - 1] + 1,
                        dp[i - 1][j - 1] + if (expected[i - 1] == actual[j - 1]) 0 else 1,
                    )
                val errors = dp.last().last()
                Log.i("PresentavioASR", "synthetic text=" + e.body)
                Log.i(
                    "PresentavioASR",
                    "installMs=${ready-start} decodeMs=${end-ready} durationMs=${e.duration} reference=${expected.size} errors=$errors WER=${errors.toDouble()/expected.size} words=${actual.size} marks=${marks(e.timing).size} beforeKB=$before afterKB=${Debug.getPss()}",
                )
                assertTrue(actual.contains("garden"))
                assertTrue(actual.size > 15)
                assertEquals(actual.size, marks(e.timing).size)
                assertTrue(marks(e.timing).zipWithNext().all { it.first.start <= it.second.start })
                assertEquals(e.timing, unpack(com.presentavio.pack(e)).timing)
                assertTrue(engine.process(file, "sv-SE") is Processing.Unsupported)
                val align = ScriptAlignment(reference, "en-GB")
                val frames = Channel<ShortArray>(100)
                val positions = mutableListOf<Int>()
                val feed =
                    launch(Dispatchers.IO) {
                        val b = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
                        b.position(44)
                        while (b.remaining() >= 640) {
                            frames.send(ShortArray(320) { b.short })
                        }
                        frames.close()
                    }
                engine.follow(pack, frames) { text, confidence ->
                    align.advance(text, confidence)?.let { positions.add(it) }
                }
                feed.join()
                Log.i("PresentavioASR", "follow offsets=$positions cursor=${align.cursor}")
                assertTrue(positions.size >= 2)
                assertTrue(positions.zipWithNext().all { it.first < it.second })
                assertTrue(align.cursor >= 12)
            } finally {
                file.delete()
            }
        }
}
