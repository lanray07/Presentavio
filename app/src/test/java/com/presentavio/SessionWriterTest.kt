package com.presentavio

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import org.junit.Assert.*
import org.junit.Test

class SessionWriterTest {
    @Test fun preservesOrderAcrossPauseAndShortTail() {
        val file = File.createTempFile("writer", ".wav")
        try {
            RandomAccessFile(file, "rw").use { out ->
                out.write(header(0))
                SessionWriter(out).use { writer ->
                    val data = ByteArray(FRAME_BYTES)
                    repeat(132) {
                        data.fill(it.toByte())
                        writer.append(data)
                        if (it == 52) writer.pause()
                    }
                }
            }
            val all = file.readBytes()
            assertArrayEquals(header(132 * FRAME_BYTES), all.copyOfRange(0, 44))
            repeat(132) {
                val start = 44 + it * FRAME_BYTES
                assertArrayEquals(ByteArray(FRAME_BYTES) { _ -> it.toByte() },
                    all.copyOfRange(start, start + FRAME_BYTES))
            }
        } finally { file.delete() }
    }

    @Test(timeout=5000) fun diskFailurePropagatesWithoutDeadlock() {
        val file = File.createTempFile("writer", ".wav")
        try {
            RandomAccessFile(file, "r").use { out ->
                assertThrows(IOException::class.java) {
                    SessionWriter(out).use { it.append(ByteArray(FRAME_BYTES)) }
                }
            }
        } finally { file.delete() }
    }
}
