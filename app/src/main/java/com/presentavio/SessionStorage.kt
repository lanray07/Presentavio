package com.presentavio

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

fun sessionFile(audio: File) = File(audio.parentFile, audio.nameWithoutExtension + ".pending")

// Private metadata only. Never include PCM in this sidecar. Create it before opening the
// microphone.
fun writeSession(audio: File, entry: Entry) {
    val metadata = pack(entry)
    require(metadata.size <= 2_000_000)
    sessionFile(audio).outputStream().use {
        it.write(metadata)
        it.fd.sync()
    }
}

fun readSession(audio: File, fallback: Entry): Entry {
    val file = sessionFile(audio)
    if (file.length() !in 1..2_000_000L) return fallback
    return try {
        unpack(file.readBytes()).also { require(it.kind == "take") }.copy(id = fallback.id)
    } catch (_: Exception) {
        fallback
    }
}

/**
 * One writer owns the file. The microphone thread batches five frames and never waits on fsync.
 * Four seconds of bounded backlog absorb periodic storage stalls. Stop on sustained overload
 * instead of silently dropping samples or growing the queue without a limit.
 */
class SessionWriter(private val out: RandomAccessFile) : Closeable {
    private val queue = ArrayBlockingQueue<ByteArray>(40)
    private val pause = ByteArray(0)
    private val finish = ByteArray(0)
    private var block = ByteArray(FRAME_BYTES * 5)
    private var used = 0
    @Volatile private var failure: Exception? = null
    private val worker =
        thread(name = "Presentavio WAV writer") {
            try {
                var frames = 0
                var synced = 0
                while (true) {
                    val bytes = queue.take()
                    if (bytes !== pause && bytes !== finish) {
                        out.write(bytes)
                        frames += bytes.size / FRAME_BYTES
                    }
                    if (
                        frames / CHECKPOINT_FRAMES > synced / CHECKPOINT_FRAMES ||
                            bytes === pause ||
                            bytes === finish
                    ) {
                        out.checkpoint(frames)
                        synced = frames
                    }
                    if (bytes === finish) break
                }
            } catch (problem: Exception) {
                failure = problem
            }
        }

    fun checkHealth() {
        failure?.let { throw IOException("WAV writer failed", it) }
    }

    fun append(frame: ByteArray) {
        require(frame.size == FRAME_BYTES)
        checkHealth()
        frame.copyInto(block, used)
        used += frame.size
        if (used == block.size) flush()
    }

    private fun flush() {
        if (used == 0) return
        if (!queue.offer(if (used == block.size) block else block.copyOf(used))) {
            throw IOException("Audio storage backlog")
        }
        block = ByteArray(FRAME_BYTES * 5)
        used = 0
    }

    fun pause() {
        flush()
        if (!queue.offer(pause)) throw IOException("Audio storage backlog")
    }

    override fun close() {
        // Drain every accepted frame before recovery, even after a full queue or input failure.
        if (used > 0) sendFinal(block.copyOf(used))
        sendFinal(finish)
        worker.join()
        checkHealth()
    }

    private fun sendFinal(bytes: ByteArray) {
        while (worker.isAlive && !queue.offer(bytes, 100, TimeUnit.MILLISECONDS)) checkHealth()
    }
}
