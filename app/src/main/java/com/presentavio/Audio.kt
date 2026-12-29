package com.presentavio

import android.annotation.SuppressLint
import android.content.Context
import android.media.*
import android.os.StatFs
import java.io.*
import java.nio.*
import kotlin.math.sqrt
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

fun header(bytes: Int): ByteArray =
    ByteBuffer.allocate(44)
        .order(ByteOrder.LITTLE_ENDIAN)
        .apply {
            put("RIFF".toByteArray())
            putInt(bytes + 36)
            put("WAVEfmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(16000)
            putInt(32000)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(bytes)
        }
        .array()

fun rms(buffer: ShortArray, n: Int): Int {
    var sum = 0.0
    for (i in 0 until n) sum += buffer[i].toDouble() * buffer[i]
    return (sqrt(sum / n) / 128).toInt().coerceIn(0, 255)
}

const val MAX_FRAMES = 360000
const val FRAME_BYTES = 640
const val CHECKPOINT_FRAMES = 750

// Only publish whole PCM frames. Return to the append position even after updating the header.
fun RandomAccessFile.checkpoint(frames: Int) {
    require(frames in 0..MAX_FRAMES)
    val bytes = frames * FRAME_BYTES
    require(length() >= 44L + bytes)
    seek(0)
    write(header(bytes))
    fd.sync()
    seek(44L + bytes)
}

fun recover(f: File, e: Entry): Entry {
    require(f.length() in 684L..(44L + FRAME_BYTES * MAX_FRAMES))
    RandomAccessFile(f, "rw").use { out ->
        val frames = ((out.length() - 44) / FRAME_BYTES).toInt()
        val levels = ByteArray(frames)
        val chunk = ByteArray(128 * FRAME_BYTES)
        val pcm = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val samples = ShortArray(320)
        out.seek(44)
        var index = 0
        while (index < frames) {
            val count = minOf(128, frames - index)
            out.readFully(chunk, 0, count * FRAME_BYTES)
            pcm.rewind()
            repeat(count) {
                pcm.get(samples)
                levels[index++] = rms(samples, samples.size).toByte()
            }
        }
        out.setLength(44L + frames * FRAME_BYTES)
        out.checkpoint(frames)
        return e.copy(duration = frames * 20L, levels = levels)
    }
}

// Use only space currently available to this app. Counting reclaimable cache
// could overstate the safe budget for a live recording or a streaming restore.
internal fun File.availableBytesNow(): Long =
    try {
        StatFs(absolutePath).availableBytes
    } catch (_: IllegalArgumentException) {
        0L // The storage path is no longer available.
    }

class RecordingSpaceException : IOException()

fun requireRecordingSpace(available: Long, starting: Boolean) {
    val reserve = if (starting) 8_000_000L else 4_000_000L
    if (available <= reserve) throw RecordingSpaceException()
}

enum class CaptureState { RECORDING, WAITING_FOR_FOCUS, PAUSED }

class Capture(val ctx: Context, val file: File, val feed: ((ShortArray) -> Unit)? = null) {
    @Volatile var stop = false
    @Volatile
    var interrupted = false
        private set

    fun interrupt() {
        if (!stop) {
            interrupted = true
            stop = true
        }
    }

    private val state = MutableStateFlow(CaptureState.RECORDING)
    val playback: kotlinx.coroutines.flow.StateFlow<CaptureState> = state
    val paused get() = state.value != CaptureState.RECORDING

    // Both UI actions and focus callbacks run on the main thread. Focus gain
    // only enables Resume. Never restart the microphone without a new tap.
    internal fun focusChanged(change: Int) {
        if (stop) return
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> interrupt()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
                state.value = CaptureState.WAITING_FOR_FOCUS
            AudioManager.AUDIOFOCUS_GAIN ->
                state.compareAndSet(CaptureState.WAITING_FOR_FOCUS, CaptureState.PAUSED)
        }
    }

    fun togglePause() {
        if (stop) return
        when (state.value) {
            CaptureState.RECORDING -> state.value = CaptureState.PAUSED
            CaptureState.PAUSED -> state.value = CaptureState.RECORDING
            CaptureState.WAITING_FOR_FOCUS -> return
        }
    }
    @Volatile var discard = false
    val meter = MutableStateFlow(0 to 0)

    @SuppressLint("MissingPermission")
    fun run(e: Entry): Entry {
        requireRecordingSpace(file.parentFile!!.availableBytesNow(), starting = true)
        val manager = ctx.getSystemService(AudioManager::class.java)
        val focus =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setOnAudioFocusChangeListener(::focusChanged)
                .build()
        require(manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        try {
            val rec =
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    16000,
                    16,
                    2,
                    maxOf(32768, AudioRecord.getMinBufferSize(16000, 16, 2) * 2),
                )
            try {
                RandomAccessFile(file, "rw").use { out ->
                    out.write(header(0))
                    val raw = ShortArray(320)
                    val b = ByteBuffer.allocate(FRAME_BYTES).order(ByteOrder.LITTLE_ENDIAN)
                    val pcm = b.asShortBuffer()
                    var filled = 0
                    val levels = ByteArrayOutputStream()
                    SessionWriter(out).use { writer ->
                        while (!stop && levels.size() < MAX_FRAMES) {
                            if (paused) {
                                feed?.invoke(shortArrayOf())
                                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) rec.stop()
                                filled = 0
                                writer.pause()
                                while (paused && !stop) {
                                    writer.checkHealth()
                                    Thread.sleep(40)
                                }
                                continue
                            }
                            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                                rec.startRecording()
                                check(rec.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                            }
                            val n = rec.read(raw, filled, raw.size - filled)
                            if (stop) break
                            check(n > 0)
                            if (paused) {
                                filled = 0
                                continue
                            }
                            filled += n
                            if (filled < raw.size) continue
                            filled = 0
                            pcm.rewind()
                            pcm.put(raw)
                            writer.append(b.array())
                            if (feed != null) feed.invoke(raw.copyOf())
                            val level = rms(raw, raw.size)
                            levels.write(level)
                            if (levels.size() % 5 == 0) meter.value = levels.size() * 20 to level

                            if (levels.size() % 50 == 0)
                                requireRecordingSpace(
                                    file.parentFile!!.availableBytesNow(),
                                    starting = false,
                                )
                        }
                        require(levels.size() > 0)
                    }
                    return e.copy(levels = levels.toByteArray(), duration = levels.size() * 20L)
                }
            } finally {
                rec.release()
            }
        } finally {
            manager.abandonAudioFocusRequest(focus)
        }
    }
}
