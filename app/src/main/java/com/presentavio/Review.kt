package com.presentavio

import android.media.MediaPlayer
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.*
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.*

@Composable
fun Stat(name: String, value: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(Tr(name), Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Summary(m: Model, takes: List<Entry>) {
    Stat("Total time", m.clock(takes.sumOf { it.duration }))
    if (takes.isEmpty()) {
        Text(Tr("No recordings yet"))
        return
    }
    val recent = takes.take(12).reversed()
    val color = MaterialTheme.colorScheme.primary
    Label("Duration")
    val historyDescription =
        remember(recent, m.locale) {
            recent.joinToString(", ") { m.date(it) + " " + m.clock(it.duration) }
        }
    Canvas(
        Modifier.fillMaxWidth().height(74.dp).semantics { contentDescription = historyDescription }
    ) {
        val w = size.width / recent.size
        val scale = size.height / recent.maxOf { it.duration }.coerceAtLeast(1)
        recent.forEachIndexed { i, e ->
            drawLine(
                color,
                Offset(w * (i + .5f), size.height),
                Offset(w * (i + .5f), size.height - e.duration * scale),
                min(w * .58f, 32f),
            )
        }
    }
    val latest = takes.first()
    val summary by produceState<Metrics?>(null, latest) {
        value = null
        value = withContext(Dispatchers.Default) { Metrics(latest) }
    }
    Stat("Words per minute", m.num(summary?.wpm))
    Stat("Possible fillers", m.num(summary?.fillers))
}

@Composable
fun History(m: Model, takes: List<Entry>) {
    Title("Speaking progress")
    Actions {
        Act("Practice plans") { m.open("Practice plans") }
        if (takes.isNotEmpty()) Act("Reports") { m.reports(takes.reversed(), 6) }
    }
    var q by rememberSaveable { mutableStateOf("") }
    Split(
        {
            Panel {
                Summary(m, takes)
                if (takes.size > 1)
                    Act("Compare", true) { m.open(if (m.pro) "Compare" else "Premium") }
            }
        },
        {
            Panel {
                Title("Recording library")
                Field("Search", q) { q = it }
                LibraryResults(m, takes, q, false)
            }
        },
    )
}

@Composable
fun Compare(m: Model, takes: List<Entry>) {
    if (takes.size < 2) return
    var i by remember { mutableIntStateOf(1) }
    var j by remember { mutableIntStateOf(0) }
    i = i.coerceAtMost(takes.lastIndex)
    j = j.coerceAtMost(takes.lastIndex)
    if (i == j) i = (j + 1) % takes.size
    val a = remember(takes[i]) { Metrics(takes[i]) }
    val b = remember(takes[j]) { Metrics(takes[j]) }
    Title("Compare")
    Act("Reports") { m.reports(listOf(a.e, b.e), 5) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(a, b).forEachIndexed { k, x ->
            Panel(Modifier.weight(1f)) {
                Text(x.e.title)
                Text(m.date(x.e))
                Stat("Duration", m.clock(x.e.duration))
                Stat("Words per minute", m.num(x.wpm))
                Stat("Fillers per minute", m.num(x.fillerRate))
                Stat("Pauses", m.num(x.pauses.size))
                Stat("Estimated active time", m.clock(x.active))
                Stat("Words", m.num(x.count))
                Stat("Active words per minute", m.num(x.activeWpm))
                Stat("Possible fillers", m.num(x.fillers))
                Stat(
                    "Long pauses",
                    m.num(
                        x.pauses.count {
                            (it.last - it.first + 1) >= (m.get("long").toIntOrNull() ?: 2) * 1000
                        }
                    ),
                )
                if (x.e.target > 0)
                    Stat("Difference in seconds", m.num(variance(x.e.duration, x.e.target)))
                x.coverage?.let { Stat("Script vocabulary covered", m.num(it) + " %") }
                Text(x.e.goal)
                Text(x.e.note)
                Act("Play") { m.edit(x.e) }
                Pick(
                    "Select a recording",
                    takes.map { it.title + "  ·  " + m.date(it) },
                    if (k == 0) i else j,
                ) { idx ->
                    if (k == 0 && idx != j) i = idx
                    if (k == 1 && idx != i) j = idx
                }
                Act("Next") { if (k == 0) i = (i + 1) % takes.size else j = (j + 1) % takes.size }
            }
        }
    }
    if (!comparable(a.e, b.e) || a.e.threshold != b.e.threshold || a.e.gap != b.e.gap)
        Label("Different settings. Compare with care.")
    else {
        Stat("Fillers per minute", m.num(change(a.fillerRate, b.fillerRate)) + " %")
        Stat("Difference in seconds", m.num((b.e.duration - a.e.duration) / 1000.0))
    }
}

@Composable
fun Playback(m: Model, e: Entry, a: Metrics) {
    var pos by remember { mutableIntStateOf(0) }
    var begin by remember { mutableIntStateOf(0) }
    var end by remember { mutableIntStateOf(e.duration.toInt()) }
    var playing by remember { mutableStateOf(false) }
    var loop by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    val p =
        remember(e.id) {
            runCatching {
                    val player = MediaPlayer()
                    try {
                        player.setDataSource(m.file(e).path)
                        player.prepare()
                        player
                    } catch (error: Exception) {
                        player.release()
                        throw error
                    }
                }
                .getOrNull()
        }
    if (p == null) {
        Text(Tr(errorText))
        return
    }
    val life = LocalActivity.current as MainActivity
    DisposableEffect(p) {
        val o = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                p.pause()
                playing = false
            }
        }
        life.lifecycle.addObserver(o)
        p.setOnCompletionListener {
            if (loop && playing) {
                p.seekTo(begin.toLong(), MediaPlayer.SEEK_CLOSEST)
                p.start()
                pos = begin
            } else {
                playing = false
                pos = end
            }
        }
        onDispose {
            life.lifecycle.removeObserver(o)
            p.release()
        }
    }
    fun seek(ms: Int) {
        pos = ms.coerceIn(0, e.duration.toInt())
        p.seekTo(pos.toLong(), MediaPlayer.SEEK_CLOSEST)
    }
    fun play() {
        p.start()
        p.playbackParams = p.playbackParams.setSpeed(speed)
        playing = true
    }
    LaunchedEffect(playing) {
        while (playing) {
            delay(75)
            pos = p.currentPosition
            if (pos >= end) {
                if (loop) {
                    seek(begin)
                    if (!p.isPlaying) p.start()
                } else {
                    p.pause()
                    playing = false
                }
            }
        }
    }
    val peaks = remember(e.id) { waveform(e.levels, 200) }
    val desc = Tr("Audio waveform")
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxWidth()
            .height(100.dp)
            .semantics { contentDescription = desc }
            .pointerInput(e.id) {
                detectTapGestures { seek((it.x / size.width * e.duration).toInt()) }
            }
    ) {
        // The waveform and pause marks do not move. Only repaint the playhead on a tick.
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            val step = size.width / peaks.size.coerceAtLeast(1)
            a.pauses.forEach {
                drawRect(
                    gold.copy(alpha = .45f),
                    Offset(it.first.toFloat() / e.duration * size.width, 0f),
                    androidx.compose.ui.geometry.Size(
                        (it.last - it.first + 1f) / e.duration * size.width,
                        size.height,
                    ),
                )
            }
            peaks.forEachIndexed { i, v ->
                val h = sqrt(v / 255f) * size.height / 2
                drawLine(
                    color,
                    Offset(step * i, center.y - h),
                    Offset(step * i, center.y + h),
                    step * .7f,
                )
            }
        }
        Canvas(Modifier.matchParentSize()) {
            val x = size.width * pos / e.duration
            drawLine(Color(0xffdd5737), Offset(x, 0f), Offset(x, size.height), 4f)
        }
    }
    // Keep playback time moving in the same direction as the waveform.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Slider(
            pos.toFloat(),
            { seek(it.toInt()) },
            Modifier.semantics {
                contentDescription = desc
                stateDescription = m.clock(pos.toLong()) + " / " + m.clock(e.duration)
            },
            valueRange = 0f..e.duration.toFloat(),
        )
        Stat(m.clock(pos.toLong()), m.clock(e.duration))
    }
    Actions {
        Act(if (playing) "Pause" else "Play", true) {
            if (playing) {
                p.pause()
                playing = false
            } else {
                if (pos >= end) seek(begin)
                play()
            }
        }
        Act(Tr("Speed") + " " + m.num(speed) + "×") {
            speed = if (speed >= 2) .75f else speed + .25f
            if (playing) play()
        }
        Act(Tr("Start") + " " + m.clock(begin.toLong())) { if (pos < end) begin = pos }
        Act(Tr("End") + " " + m.clock(end.toLong())) { if (pos > begin) end = pos }
        Act(if (loop) "Stop repeating" else "Repeat section", loop) { loop = !loop }
        Act("Replay section") {
            seek(begin)
            play()
        }
        Act("Reset") {
            begin = 0
            end = e.duration.toInt()
            seek(0)
        }
        Act("Bookmark") { m.draft = e.copy(marks = e.marks + "$pos " + m.t("Bookmark") + "\n") }
    }
    WordTimeline(m, e, pos) { seek(it) }
    if (e.marks.isNotBlank()) {
        Field("Bookmark", e.marks, 2) { m.draft = e.copy(marks = it) }
        Actions {
            e.marks.lines().forEach { line ->
                line.substringBefore(' ').toIntOrNull()?.let { ms ->
                    Act(m.clock(ms.toLong()) + " " + line.substringAfter(' ')) { seek(ms) }
                }
            }
        }
    }
    Actions {
        a.pauses.take(8).forEach { r ->
            Act(Tr("Pause") + " " + m.clock(r.first.toLong())) { seek(r.first) }
        }
    }
}

@Composable
fun Review(m: Model) {
    val e = m.draft
    var a by remember(e.id) { mutableStateOf(Metrics(e)) }
    LaunchedEffect(e.body) {
        delay(180)
        a = withContext(Dispatchers.Default) { Metrics(e) }
    }
    Title(e.title)
    Text(m.date(e) + "  ·  " + e.lang + "  ·  " + e.goal)
    Actions {
        Act("Save", true) { m.save(e, "Insights") }
        Export(m, e, "Export audio")
        Export(m, e, "Export text")
        Act("Reports") { m.reports(listOf(e), 0) }
        if (e.session.isNotBlank()) {
            val all by m.entries.collectAsState()
            all.firstOrNull { it.kind == "simulation" && it.session == e.session }
                ?.let { s ->
                    Act("Return to simulation", true, m.recognition == null && !m.busy) {
                        m.work {
                            m.dao.save(e)
                            m.continueRound(s)
                        }
                    }
                }
        }
        if (m.recognition == null) Delete(m, e)
    }
    Split(
        {
            Panel { Playback(m, e, a) }
            Panel {
                Details(m, e)
                Field("Rename", e.title) { m.draft = e.copy(title = it) }
                Text(e.prompt)
                Field("Notes", e.note, 2) { m.draft = e.copy(note = it) }
                Label("Transcript")
                Text(
                    Tr(
                        "Add a transcript to calculate pace. Include hesitations for filler detection."
                    )
                )
                SpeechPanel(m, e.lang, e)
                Field(
                    if (e.source == "manual") "Manual transcript" else "Corrected text",
                    e.body,
                    5,
                ) {
                    m.draft = e.changedText(it)
                }
                Import(m, true)
                TranscriptTools(m, e)
                if (e.original.isNotBlank()) {
                    Label(e.source)
                    Text(e.original)
                    Act("Use the original text") { m.draft = e.changedText(e.original) }
                }
                Act("Save", true) { m.save(e, "Insights") }
            }
        },
        {
            Panel {
                Title("Detailed review")
                Stat("Duration", m.clock(e.duration))
                if (e.target > 0)
                    Stat("Difference in seconds", m.num(variance(e.duration, e.target)))
                Stat("Words", m.num(a.count))
                Stat("Words per minute", m.num(a.wpm))
                Stat("Active words per minute", m.num(a.activeWpm))
                Stat("Estimated active time", m.num(a.active / 1000.0) + " s")
                Stat("Estimated silence", m.num((e.duration - a.active) / 1000.0) + " s")
                Stat("Pauses", m.num(a.pauses.size))
                val lengths = a.pauses.map { (it.last - it.first + 1) / 1000.0 }
                Stat("Longest pause", m.num(lengths.maxOrNull()) + " s")
                Stat("Average pause", m.num(lengths.average().takeIf { it.isFinite() }) + " s")
                Stat(
                    "Long pauses",
                    m.num(lengths.count { it >= (m.get("long").toIntOrNull() ?: 2) }),
                )
                Stat("Possible fillers", m.num(a.fillers))
                Stat("Fillers per minute", m.num(a.fillerRate))
                if (a.hits.isNotEmpty()) Text(a.hits.take(20).joinToString(" · "))
                if (a.repeats.isNotEmpty()) {
                    Label("Repeated phrases")
                    Text(a.repeats.keys.take(10).joinToString(" · "))
                }
                if (a.coverage != null) Stat("Script vocabulary covered", m.num(a.coverage) + " %")
                if (a.active == 0L) Label("Low level")
                else if (a.active > e.duration * .97) Label("Check for noise")
                Text(
                    Tr(
                        "Estimates use sound level and the text you provide. Background noise can affect results."
                    )
                )
                Text(Tr("Possible fillers are dictionary matches. Review them in context."))
                CoveragePanel(m, e)
                Label("Reflection")
                val advice =
                    when {
                        e.target > 0 && e.duration > e.target * 1000L ->
                            "Try shortening one section."
                        e.pace > 0 && (a.wpm ?: 0.0) > e.pace ->
                            "Try slowing down for one sentence."
                        e.target > 0 && e.duration < e.target * 700L ->
                            "Try adding a concrete example."
                        else -> "Review the recording against your objective."
                    }
                Text(Tr(advice))
                val act = LocalActivity.current as MainActivity
                Act("Read aloud") { act.say(m.t(advice, Locale.forLanguageTag(m.speaking))) }
            }
        },
    )
}
