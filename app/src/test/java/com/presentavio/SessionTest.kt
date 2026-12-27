package com.presentavio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    @Test
    fun lowStorageFailsBeforeTheReserveIsSpent() {
        assertThrows(RecordingSpaceException::class.java) { requireRecordingSpace(8000000, true) }
        requireRecordingSpace(8000001, true)
        requireRecordingSpace(4000001, false)
        assertThrows(RecordingSpaceException::class.java) { requireRecordingSpace(4000000, false) }
    }

    private fun fixture(test: (File) -> Unit) {
        val file = File.createTempFile("pv-session", ".wav")
        try {
            test(file)
        } finally {
            file.delete()
        }
    }

    @Test
    fun checkpointThenInterruptedWrite() = fixture { file ->
        RandomAccessFile(file, "rw").use { out ->
            out.write(header(0))
            repeat(CHECKPOINT_FRAMES) { out.write(ByteArray(640)) }
            out.checkpoint(CHECKPOINT_FRAMES)
            assertEquals(out.length(), out.filePointer)
            out.write(ByteArray(640) { 64 })
            out.write(ByteArray(639))
        }
        val take = recover(file, Entry())
        assertEquals(15020L, take.duration)
        assertTrue(take.levels.last() != 0.toByte())
        assertEquals(44L + 751 * 640, file.length())
        assertArrayEquals(take.levels, recover(file, take).levels)
        val bytes = file.inputStream().use { it.readNBytes(44) }
        assertEquals(751 * 640, ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).getInt(40))
    }

    @Test
    fun invalidCheckpointPreservesFile() = fixture { file ->
        RandomAccessFile(file, "rw").use { out ->
            out.write(header(0))
            assertThrows(IllegalArgumentException::class.java) { out.checkpoint(2) }
        }
        assertArrayEquals(header(0), file.readBytes())
    }

    @Test
    fun twoHoursAtFrameResolution() {
        val levels = ByteArray(MAX_FRAMES) { if (it % 100 < 50) 80 else 0 }
        val take = Entry(duration = 7200000, levels = levels, threshold = 500, gap = 500)
        val metrics = Metrics(take)
        assertEquals(3600000L, metrics.active)
        assertEquals(3599, metrics.pauses.size)
        assertEquals(200, waveform(levels, 200).size)
        assertEquals(7198000, metrics.pauses.last().last + 1)
    }
}
