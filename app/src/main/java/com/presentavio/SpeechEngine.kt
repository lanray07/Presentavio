package com.presentavio

import android.content.Context
import java.io.*
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model as AcousticModel
import org.vosk.Recognizer

data class Pack(
    val code: String,
    val id: String,
    val bytes: Long,
    val installed: Long,
    val sha256: String,
) {
    val url
        get() = "https://alphacephei.com/vosk/models/$id.zip"
}

fun packs(json: String): Map<String, Pack> {
    val obj = JSONObject(json)
    return obj.keys().asSequence().associateWith { code ->
        val p = obj.getJSONObject(code)
        Pack(
            code,
            p.getString("id"),
            p.getLong("bytes"),
            p.getLong("installed"),
            p.getString("sha256"),
        )
    }
}

suspend fun checkedZip(input: InputStream, file: File, pack: Pack) {
    val hash = MessageDigest.getInstance("SHA-256")
    var total = 0L
    file.outputStream().buffered().use { out ->
        val buffer = ByteArray(65536)
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            require(total <= pack.bytes)
            hash.update(buffer, 0, n)
            out.write(buffer, 0, n)
        }
    }
    require(
        total == pack.bytes && hash.digest().joinToString("") { "%02x".format(it) } == pack.sha256
    )
}

class OfflineSpeech(val ctx: Context) : Transcriber {
    val catalog = packs(ctx.assets.open("speech-packs.json").bufferedReader().use { it.readText() })
    private val root = File(ctx.noBackupFilesDir, "speech")
    private val lock = Mutex()

    fun pack(lang: String) = catalog[lang.substringBefore("-")]

    fun dir(p: Pack) = File(root, p.id)

    fun installed(p: Pack) =
        File(dir(p), ".verified").isFile && File(dir(p), "am/final.mdl").length() > 0

    suspend fun remove(p: Pack) =
        withContext(Dispatchers.IO) { lock.withLock { check(dir(p).deleteRecursively()) } }

    suspend fun install(p: Pack, source: () -> InputStream) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (installed(p)) return@withLock
                root.mkdirs()
                if (dir(p).exists()) check(dir(p).deleteRecursively())
                check(root.availableBytesNow() > p.installed + p.bytes + 16000000)
                val zip = File(root, "incoming.zip")
                val temp = File(root, "extracting")
                try {
                    source().use { checkedZip(it, zip, p) }
                    temp.deleteRecursively()
                    check(temp.mkdir())
                    var extracted = 0L
                    ZipInputStream(zip.inputStream().buffered()).use { stream ->
                        while (true) {
                            ensureActive()
                            val item = stream.nextEntry ?: break
                            if (item.isDirectory) continue
                            val relative = item.name.substringAfter('/')
                            require(
                                relative.isNotBlank() &&
                                    !relative.startsWith("/") &&
                                    ".." !in relative.split('/')
                            )
                            val out = File(temp, relative)
                            require(out.canonicalPath.startsWith(temp.canonicalPath + "/"))
                            out.parentFile!!.mkdirs()
                            out.outputStream().buffered().use { dest ->
                                val buffer = ByteArray(65536)
                                while (true) {
                                    ensureActive()
                                    val n = stream.read(buffer)
                                    if (n < 0) break
                                    extracted += n
                                    require(extracted <= p.installed)
                                    dest.write(buffer, 0, n)
                                }
                            }
                        }
                    }
                    require(extracted == p.installed && File(temp, "am/final.mdl").length() > 0)
                    File(temp, ".verified").writeText(p.sha256)
                    check(temp.renameTo(dir(p)))
                } finally {
                    zip.delete()
                    temp.deleteRecursively()
                }
            }
        }

    suspend fun prepare(p: Pack) {
        if (!installed(p) && p.code == "en") install(p) { ctx.assets.open("en.zip") }
        check(installed(p))
    }

    private suspend fun <T> decode(p: Pack, block: suspend (Recognizer) -> T): T =
        withContext(Dispatchers.Default) {
            prepare(p)
            lock.withLock {
                check(installed(p))
                val started = android.os.SystemClock.elapsedRealtime()
                AcousticModel(dir(p).absolutePath).use { model ->
                    if (BuildConfig.DEBUG)
                        android.util.Log.i(
                            "PresentavioASR",
                            "loadMs=" + (android.os.SystemClock.elapsedRealtime() - started),
                        )
                    ensureActive()
                    Recognizer(model, 16000f).use { r ->
                        r.setWords(true)
                        block(r)
                    }
                }
            }
        }

    override suspend fun process(wav: File, language: String) = process(wav, language) {}

    suspend fun process(wav: File, language: String, progress: (Int) -> Unit): Processing {
        val p = pack(language) ?: return Processing.Unsupported(language)
        if (p.code != "en" && !installed(p)) return Processing.Unsupported(language)
        return try {
            require(wav.length() in 684L..38400044L)
            val words = mutableListOf<Utterance>()
            decode(p) { r ->
                DataInputStream(wav.inputStream().buffered()).use { input ->
                    val size = wav.length().toInt() - 44
                    require(ByteArray(44).also(input::readFully).contentEquals(header(size)))
                    val buf = ByteArray(8000)
                    var read = 0
                    while (read < size) {
                        currentCoroutineContext().ensureActive()
                        val n = minOf(buf.size, size - read)
                        input.readFully(buf, 0, n)
                        if (r.acceptWaveForm(buf, n)) words.addAll(wordResults(r.result))
                        read += n
                        progress((read * 100L / size).toInt())
                    }
                    words.addAll(wordResults(r.finalResult))
                }
            }
            require(words.isNotEmpty())
            Processing.Complete(
                SpeechResult(
                    p.id.substringBeforeLast('-'),
                    p.id.substringAfterLast('-'),
                    language,
                    words,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: LinkageError) {
            Processing.Unsupported(language)
        } catch (e: Exception) {
            Processing.Error(e)
        }
    }

    suspend fun follow(
        p: Pack,
        frames: ReceiveChannel<ShortArray>,
        ready: () -> Unit = {},
        onMatch: (String, Float?) -> Unit,
    ) {
        decode(p) { r ->
            ready()
            var ticks = 0
            var previous = ""
            for (frame in frames) {
                currentCoroutineContext().ensureActive()
                if (frame.isEmpty()) {
                    r.reset()
                    previous = ""
                    continue
                }
                if (r.acceptWaveForm(frame, frame.size)) {
                    val words = wordResults(r.result)
                    if (words.isNotEmpty())
                        onMatch(
                            words.joinToString(" ") { it.text },
                            words
                                .mapNotNull { it.confidence }
                                .takeIf { it.isNotEmpty() }
                                ?.average()
                                ?.toFloat(),
                        )
                    previous = ""
                } else if (++ticks % 10 == 0) {
                    val partial = JSONObject(r.partialResult).optString("partial")
                    val stable =
                        partial
                            .split(" ")
                            .zip(previous.split(" "))
                            .takeWhile { it.first == it.second }
                            .joinToString(" ") { it.first }
                    if (stable.isNotBlank()) onMatch(stable, null)
                    previous = partial
                }
            }
        }
    }
}

fun wordResults(json: String): List<Utterance> {
    val obj = JSONObject(json)
    val a =
        obj.optJSONArray("result")
            ?: return obj.optString("text")
                .takeIf { it.isNotBlank() }
                ?.let { listOf(Utterance(it)) }
                .orEmpty()
    return List(a.length()) { i ->
        val w = a.getJSONObject(i)
        fun ms(k: String) = if (w.has(k)) (w.getDouble(k) * 1000).toLong() else null
        Utterance(
            w.getString("word"),
            ms("start"),
            ms("end"),
            if (w.has("conf")) w.getDouble("conf").toFloat() else null,
        )
    }
}

fun SpeechResult.applyTo(e: Entry): Entry {
    val text = segments.joinToString(" ") { it.text }
    require(text.length <= 60000)
    val timing = JSONArray()
    for (w in segments) if (w.startMs != null && w.endMs != null)
        timing.put(
            JSONArray().put(w.startMs).put(w.endMs).put(w.text).put(w.confidence?.toDouble())
        )
    require(timing.toString().length < 600000)
    return e.changedText(text)
        .copy(
            body = text,
            original = text,
            source = "$model-$version",
            timing = timing.toString(),
            updated = System.currentTimeMillis(),
        )
}
