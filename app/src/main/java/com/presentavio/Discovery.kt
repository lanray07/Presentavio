package com.presentavio

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.text.BreakIterator
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.*

fun keySentences(text: String, lang: String): List<String> {
    val b = BreakIterator.getSentenceInstance(Locale.forLanguageTag(lang))
    b.setText(text)
    var start = b.first()
    val sentences = buildList {
        while (true) {
            val next = b.next()
            if (next == BreakIterator.DONE) break
            val s = text.substring(start, next).trim()
            if (s.isNotBlank()) add(s)
            start = next
        }
    }
    val example = sentences.indexOfFirst { s -> s.any { it.isDigit() } }
    return listOf(0, if (example > 0) example else sentences.size / 2, sentences.lastIndex)
        .distinct()
        .sorted()
        .mapNotNull { sentences.getOrNull(it) }
}

fun timerState(elapsed: Long, target: Long, warning: Int) =
    when {
        elapsed >= target + 1000 -> "Over target"
        elapsed >= target -> "Target reached"
        elapsed >= target - warning * 1000L -> "Approaching target"
        else -> "Within target"
    }

fun currentSection(times: List<Int>, ms: Long): Int {
    var end = 0L
    for ((i, t) in times.withIndex()) {
        end += t * 1000L
        if (ms < end) return i
    }
    return times.lastIndex
}

class TextIndex(entries: List<Entry>, description: (Entry) -> String) {
    private val rows =
        entries.map {
            it to
                listOf(
                        it.title,
                        it.body,
                        it.note,
                        it.prompt,
                        it.lang,
                        it.goal,
                        it.marks,
                        it.script,
                        it.value("tags"),
                        description(it),
                    )
                    .joinToString(" ")
                    .lowercase(Locale.ROOT)
        }
    private val byWord = mutableMapOf<String, MutableSet<Int>>()

    init {
        rows.forEachIndexed { i, row ->
            row.second.split(Regex("\\s+")).forEach { word ->
                if (word.isNotBlank()) byWord.getOrPut(word.take(3)) { mutableSetOf() }.add(i)
            }
        }
    }

    fun find(query: String, filter: String, now: Long = System.currentTimeMillis()): List<Entry> {
        val q = query.trim().lowercase(Locale.ROOT)
        val hits = byWord[q.take(3)].orEmpty()
        val today = LocalDate.now().toString()
        return rows
            .mapIndexedNotNull { i, (e, text) ->
                if (!text.contains(q)) null
                else
                    when (filter) {
                        "Recent rehearsals" -> now - e.created in 0L..604800000L
                        "Job interview" -> e.mode == 0
                        "Business presentation" -> e.mode == 1
                        "Awaiting transcription" -> e.body.isBlank()
                        "Corrected transcripts" -> e.original.isNotBlank() && e.original != e.body
                        "Recorded presentations" -> e.script.isNotBlank()
                        "Favourites" -> e.value("fav") == "1"
                        "Unfinished scripts" -> e.parts().any { !it.done } || e.body.isBlank()
                        "Upcoming presentations" -> e.value("date") >= today
                        else -> true
                    }.let { if (it) Pair(i in hits, e) else null }
            }
            .sortedByDescending { it.first }
            .map { it.second }
    }
}

@Composable
fun LibraryResults(m: Model, entries: List<Entry>, query: String, scripts: Boolean) {
    val filters =
        if (scripts) listOf("All", "Favourites", "Unfinished scripts", "Upcoming presentations")
        else
            listOf(
                "All",
                "Recent rehearsals",
                "Job interview",
                "Business presentation",
                "Recorded presentations",
                "Awaiting transcription",
                "Corrected transcripts",
                "Favourites",
            )
    val k = if (scripts) "scriptFilter" else "takeFilter"
    val selected = m.get(k).toIntOrNull()?.coerceIn(filters.indices) ?: 0
    var expand by rememberSaveable { mutableStateOf(false) }
    Act(tr("Filters") + "  ·  " + tr(filters[selected])) { expand = !expand }
    if (expand)
        Actions {
            filters.forEachIndexed { i, f ->
                Act(f, i == selected) {
                    m.put(k, i.toString())
                    expand = false
                }
            }
        }
    val index by
        produceState<TextIndex?>(null, entries, m.locale) {
            value = null
            value =
                withContext(Dispatchers.Default) {
                    TextIndex(entries) {
                        m.date(it) +
                            " " +
                            m.t(m.modes.getJSONObject(it.mode).getString("name")) +
                            " " +
                            Locale.forLanguageTag(it.lang).getDisplayName(m.locale)
                    }
                }
        }
    val found by
        produceState<List<Entry>?>(null, index, query, selected) {
            val built = index
            value =
                if (built == null) null
                else withContext(Dispatchers.Default) { built.find(query, filters[selected]) }
        }
    var limit by remember(query, selected) { mutableIntStateOf(30) }
    val result = found
    if (result == null) LinearProgressIndicator()
    else {
        if (result.isEmpty() && entries.isNotEmpty()) Text(tr("No results"))
        result.take(limit).forEach { Item(m, it) }
        if (result.size > limit) Act("More") { limit += 30 }
    }
}

@Composable
fun Details(m: Model, e: Entry) {
    var show by rememberSaveable(e.id) { mutableStateOf(false) }
    Actions {
        Act("Favourite", e.value("fav") == "1") {
            m.draft = e.withValue("fav", if (e.value("fav") == "1") "0" else "1")
        }
        Act("Tags", show) { show = !show }
    }
    if (show) {
        Field("Tags", e.value("tags")) { m.draft = e.withValue("tags", it.take(400)) }
        if (e.kind == "script") {
            Field(tr("Presentation date") + "  YYYY-MM-DD", e.value("date")) {
                m.draft = e.withValue("date", it.take(10))
            }
            if (e.value("date").isNotBlank() && !goalDates(e.value("date"), ""))
                Text(tr("The date must use YYYY-MM-DD."))
        }
    }
}

@Composable
fun TranscriptTools(m: Model, e: Entry) {
    if (e.body.isBlank()) return
    if (!e.confirmed) {
        Act("Confirm transcript") { m.draft = e.copy(confirmed = true) }
        return
    }
    val summary = remember(e.body, e.lang) { keySentences(e.body, e.lang).joinToString("\n\n") }
    Label("Key sentences")
    Text(tr("Only sentences from the confirmed transcript are shown."))
    Text(summary)
    val context = LocalContext.current
    var ask by remember { mutableStateOf(false) }
    Act("Share summary") { ask = true }
    if (ask)
        AlertDialog(
            { ask = false },
            title = { Title("Export private data?") },
            text = { Text(tr("Anyone with access to the exported file may be able to read it.")) },
            confirmButton = {
                Act("Confirm") {
                    ask = false
                    runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, summary)
                                    },
                                    m.t("Share summary"),
                                )
                            )
                        }
                        .onFailure { m.message = errorText }
                }
            },
            dismissButton = { Act("Cancel") { ask = false } },
        )
}

fun Entry.changedText(text: String) =
    if (body == text) this
    else copy(body = text, confirmed = false, meta = info().apply { remove("checks") }.toString())
