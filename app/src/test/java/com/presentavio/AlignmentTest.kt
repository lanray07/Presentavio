package com.presentavio

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AlignmentTest {
    @Test
    fun stablePartial() {
        val a = ScriptAlignment("One day we walked to a new village.", "en-GB")
        assertNull(a.advance("one day we", null))
        assertEquals(11, a.advance("one day we walked", null))
        assertNull(a.advance("we walked to a new village", .2f))
        assertEquals(4, a.cursor)
    }

    @Test
    fun boundedMatching() {
        val a =
            ScriptAlignment(
                "The light is on. " + "skipped ".repeat(23) + "we meet at noon.",
                "en-US",
            )
        assertNull(a.advance("we meet at noon", .95f))
        assertNull(a.advance("these words are unrelated", .9f))
        a.reposition(200)
        assertNotNull(a.advance("we meet at noon", .95f))
    }

    @Test
    fun repeatedPhrase() {
        val a =
            ScriptAlignment(
                "Follow the river now. Follow the river now. The village is ahead.",
                "en-GB",
            )
        assertNull(a.advance("follow the river now", .99f))
        assertNotNull(a.advance("the village is ahead", .94f))
    }

    @Test
    fun skipAndRecover() {
        val a = ScriptAlignment("Opening line. The project starts on Monday at six.", "en")
        assertNotNull(a.advance("the project starts on Tuesday at six", .9f))
        assertNull(a.advance("the project starts on Monday at six", .95f))
    }

    @Test
    fun badModel() {
        val tmp = File.createTempFile("bad", "zip")
        try {
            assertTrue(
                runCatching {
                        runBlocking {
                            checkedZip(
                                "bad".byteInputStream(),
                                tmp,
                                Pack("en", "demo", 3, 3, "00".repeat(32)),
                            )
                        }
                    }
                    .isFailure
            )
        } finally {
            tmp.delete()
        }
    }
}
