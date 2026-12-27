package com.presentavio

import java.io.*
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    @Test
    fun followUps() {
        assertTrue(followUp("We expect 20 new members.", "en-GB") { it }.contains("20"))
        assertEquals("What is the main point?", followUp("", "en-GB") { it })
        assertFalse(followUp("Call the studio", "en-GB") { it }.contains("20"))
    }

    @Test
    fun signedVariance() {
        assertEquals(35.0, variance(155000, 120), 0.0)
        assertEquals(-15.0, variance(105000, 120), 0.0)
    }

    @Test
    fun pace() {
        val a =
            Metrics(
                Entry(
                    body = "word ".repeat(600),
                    duration = 300000,
                    levels = ByteArray(15000) { if (it < 12000) 20 else 0 },
                )
            )
        assertEquals(120.0, a.wpm!!, 0.001)
        assertEquals(150.0, a.activeWpm!!, 0.001)
    }

    @Test
    fun zero() {
        assertNull(rate(10, 0))
        assertNull(rate(null, 1000))
    }

    @Test
    fun missing() {
        val a = Metrics(Entry(duration = 4000))
        assertNull(a.wpm)
        assertNull(a.fillers)
        assertNull(a.fillerRate)
    }

    @Test
    fun boundaries() {
        assertEquals(0, Metrics(Entry(body = "umbrella summer I like running")).fillers)
    }

    @Test
    fun overlap() {
        assertEquals(
            2,
            Metrics(Entry(body = "UM you know", dictionary = "um,you,you know,know")).fillers,
        )
    }

    @Test
    fun fillers() {
        assertEquals(
            3.0,
            Metrics(Entry(body = "um ".repeat(12), duration = 240000)).fillerRate!!,
            0.01,
        )
    }

    @Test
    fun gaps() {
        val a =
            Metrics(
                Entry(
                    levels = ByteArray(200) { if (it in 10..29 || it in 130..155) 20 else 0 },
                    duration = 4000,
                )
            )
        assertEquals(listOf(600 until 2600), a.pauses)
        assertEquals(920L, a.active)
    }

    @Test
    fun shortGap() {
        assertTrue(Metrics(Entry(levels = byteArrayOf(7, 0, 0, 7), duration = 80)).pauses.isEmpty())
    }

    @Test
    fun repeats() {
        assertEquals(2, Metrics(Entry(body = "we can. We can!")).repeats["we can"])
    }

    @Test
    fun correction() {
        val e = Entry(original = "um yes", body = "um yes")
        val fixed = e.copy(body = "yes")
        assertEquals("um yes", fixed.original)
        assertEquals(0, Metrics(fixed).fillers)
    }

    @Test
    fun comparison() {
        assertEquals(-50.0, change(5.2, 2.6)!!, 0.01)
        assertFalse(comparable(Entry(), Entry(dictionary = "test")))
    }

    @Test
    fun privateReport() {
        assertFalse(
            report(Entry(body = "SECRET112233", note = "SECRET112233"), false)
                .toString()
                .contains("SECRET112233")
        )
    }

    @Test
    fun signal() {
        assertEquals(10, rms(ShortArray(320) { 1280 }, 320))
        assertEquals(listOf(4, 255), waveform(byteArrayOf(2, 4, -1, 1), 2))
    }

    @Test
    fun recoverFile() {
        val f = File.createTempFile("test", ".wav")
        try {
            f.writeBytes(ByteArray(44 + 1280 + 17))
            assertEquals(40L, recover(f, Entry()).duration)
            assertEquals(1324L, f.length())
        } finally {
            f.delete()
        }
    }

    @Test
    fun invalidImport() {
        assertTrue(runCatching { readText(byteArrayOf(0, 2).inputStream()) }.isFailure)
    }

    @Test
    fun textImport() {
        assertEquals("שלום", readText("שלום".byteInputStream()))
    }

    @Test
    fun gcm() {
        val k = derive("valid password", ByteArray(16))
        val ct = cipher(k, ByteArray(8), 1, 1).doFinal("data".toByteArray())
        assertEquals("data", cipher(k, ByteArray(8), 1, 2).doFinal(ct).decodeToString())
        ct[0] = 4
        assertTrue(runCatching { cipher(k, ByteArray(8), 1, 2).doFinal(ct) }.isFailure)
    }

    @Test
    fun target() {
        assertEquals(35L, 155000L / 1000 - 120)
    }

    @Test
    fun locale() {
        assertEquals(1, Metrics(Entry(body = "Euh merci", lang = "fr-CA")).fillers)
    }
}
