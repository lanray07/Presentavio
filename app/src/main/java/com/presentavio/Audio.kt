package com.presentavio

import android.annotation.SuppressLint
import android.content.Context
import android.media.*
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

fun recover(f: File, e: Entry): Entry {
    require(f.length() in 684L..230400044L)
    val levels = ByteArrayOutputStream()
    RandomAccessFile(f, "rw").use { out ->
        val bytes = (out.length() - 44).toInt() / 640 * 640
        out.setLength(bytes + 44L)
        out.write(header(bytes))
        val b = ByteArray(640)
        val s = ShortArray(320)
        repeat(bytes / 640) {
            out.readFully(b)
            ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(s)
            levels.write(rms(s, 320))
        }
    }
    return e.copy(duration = levels.size() * 20L, levels = levels.toByteArray())
}

class Capture(val ctx: Context, val file: File, val feed: ((ShortArray) -> Unit)? = null) {
    @Volatile var stop = false
    @Volatile var paused = false
    @Volatile var discard = false
    val meter = MutableStateFlow(0 to 0)

    @SuppressLint("MissingPermission")
    fun run(e: Entry): Entry {
        require(file.parentFile!!.usableSpace > 8000000)
        val manager = ctx.getSystemService(AudioManager::class.java)
        val focus =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setOnAudioFocusChangeListener { if (it < 0) stop = true }
                .build()
        require(manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        try {
            val rec =
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    16000,
                    16,
                    2,
                    maxOf(8192, AudioRecord.getMinBufferSize(16000, 16, 2) * 2),
                )
            try {
                RandomAccessFile(file, "rw").use { out ->
                    out.write(header(0))
                    val raw = ShortArray(320)
                    val b = ByteBuffer.allocate(640).order(ByteOrder.LITTLE_ENDIAN)
                    rec.startRecording()
                    check(rec.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                    val levels = ByteArrayOutputStream()
                    while (!stop && levels.size() < 360000) {
                        if (paused) {
                            feed?.invoke(shortArrayOf())
                            rec.stop()
                            while (paused && !stop) Thread.sleep(40)
                            if (stop) break
                            rec.startRecording()
                        }
                        val n = rec.read(raw, 0, 320)
                        check(n == 320)
                        if (paused) continue
                        b.clear()
                        b.asShortBuffer().put(raw)
                        out.write(b.array())
                        if (feed != null) feed.invoke(raw.copyOf())
                        val level = rms(raw, n)
                        levels.write(level)
                        if (levels.size() % 5 == 0) meter.value = levels.size() * 20 to level
                        if (levels.size() % 50 == 0) check(file.parentFile!!.usableSpace > 4000000)
                    }
                    require(levels.size() > 0)
                    out.seek(0)
                    out.write(header(levels.size() * 640))
                    out.fd.sync()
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
