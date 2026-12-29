package com.presentavio

import android.content.Intent
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.*
import org.json.JSONArray

@Composable
fun SpeechPanel(m: Model, language: String, take: Entry? = null) {
    val p = m.speech.pack(language)
    if (p == null) {
        Text(tr("Automatic transcription is unavailable."))
        return
    }
    val installed = remember(p, m.packRevision) { m.speech.installed(p) }
    val scope = rememberCoroutineScope()
    var task by remember(p) { mutableStateOf<Job?>(null) }
    var replacing by remember(take?.id) { mutableStateOf(false) }
    val importer =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null)
                task =
                    scope.launch {
                        try {
                            m.speech.install(p) { m.app.contentResolver.openInputStream(uri)!! }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            m.message = errorText
                        } finally {
                            task = null
                            m.packRevision++
                        }
                    }
        }
    Label("Offline speech")
    Text(p.id + " · " + m.num(p.bytes / 1e6) + " MB → " + m.num(p.installed / 1e6) + " MB")
    if (take == null) Text("Vosk · Alpha Cephei · Apache 2.0")
    if (task != null || m.recognition != null) {
        if (m.recognition != null)
            LinearProgressIndicator(
                progress = { m.progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        else LinearProgressIndicator()
        Act("Cancel") {
            task?.cancel()
            m.recognition?.cancel()
        }
        return
    }
    if (installed) Label("Saved locally")
    if (!installed && p.code != "en") {
        Text(tr("Import the downloaded ZIP"))
        Actions {
            Act("Download") {
                runCatching {
                        m.app.startActivity(
                            Intent(Intent.ACTION_VIEW, p.url.toUri())
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    .onFailure { m.message = errorText }
            }
            Act("Import ZIP") {
                importer.launch(
                    arrayOf(
                        "application/zip",
                        "application/octet-stream",
                        "application/x-zip-compressed",
                    )
                )
            }
        }
        return
    }
    if (take == null) {
        if (installed)
            Act("Delete") {
                task =
                    scope.launch {
                        try {
                            m.speech.remove(p)
                        } catch (e: Exception) {
                            m.message = errorText
                        } finally {
                            m.packRevision++
                            task = null
                        }
                    }
            }
        else
            Act("Install") {
                task =
                    scope.launch {
                        try {
                            m.speech.prepare(p)
                        } catch (e: Exception) {
                            m.message = errorText
                        } finally {
                            m.packRevision++
                            task = null
                        }
                    }
            }
        return
    }
    Text(tr("Check the text. Hesitations may be missing."))
    if (take.duration > 1200000L) {
        Text(tr("Automatic transcription is unavailable.") + " (≤ 20 min)")
        return
    }
    if (take.timing.isBlank()) {
        Act("Transcribe offline", true) {
            if (take.body.isNotBlank() || take.original.isNotBlank()) replacing = true
            else m.transcribe(take)
        }
        if (replacing)
            AlertDialog(
                onDismissRequest = { replacing = false },
                title = { Title("Replace transcript?") },
                text = { Text(tr("This cannot be undone.")) },
                confirmButton = {
                    Act("Confirm") {
                        replacing = false
                        m.transcribe(take)
                    }
                },
                dismissButton = { Act("Cancel") { replacing = false } },
            )
    }
}

data class WordMark(val start: Int, val end: Int, val token: String, val confidence: Double?)

fun marks(json: String) =
    runCatching {
            val a = JSONArray(json)
            List(a.length()) { i ->
                val w = a.getJSONArray(i)
                WordMark(
                    w.getInt(0),
                    w.getInt(1),
                    w.getString(2),
                    w.optDouble(3).takeIf { it.isFinite() },
                )
            }
        }
        .getOrDefault(emptyList())

@Composable
fun WordTimeline(m: Model, e: Entry, pos: Int, seek: (Int) -> Unit) {
    if (e.timing.isEmpty() || e.body != e.original) return
    val words = remember(e.timing) { marks(e.timing) }
    if (words.isEmpty()) return
    val index =
        words
            .binarySearchBy(pos) { it.start }
            .let { if (it < 0) (-it - 2).coerceAtLeast(0) else it }
    val current = words[index]
    val chunk = index / 8 * 8
    Label("Original text")
    Actions {
        words.subList(chunk, minOf(chunk + 8, words.size)).forEach { w ->
            Act(w.token, current == w && pos <= w.end) { seek(w.start) }
        }
    }
    current.confidence?.let {
        Text(
            tr("Word confidence") +
                " · " +
                java.text.NumberFormat.getPercentInstance(
                        java.util.Locale.forLanguageTag(m.get("ui", "en-GB"))
                    )
                    .format(it)
        )
    }
    val minutes = remember(words) { words.groupingBy { it.start / 60000 }.eachCount() }
    if (minutes.size > 1) {
        Label("Words per minute")
        Actions {
            minutes.forEach { (minute, count) ->
                val duration = minOf(60000L, e.duration - minute * 60000L)
                if (duration >= 10000)
                    Act(m.clock(minute * 60000L) + " · " + m.num(rate(count, duration))) {
                        seek(minute * 60000)
                    }
            }
        }
    }
}
