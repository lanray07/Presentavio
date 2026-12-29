package com.presentavio

import androidx.core.graphics.withTranslation

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.io.OutputStream
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.*

val reportNames =
    listOf(
        "Rehearsal performance",
        "Presentation timing",
        "Speaking pace analysis",
        "Filler word analysis",
        "Pause analysis",
        "Rehearsal comparison",
        "Practice progress",
        "Practice objectives",
        "Interview summary",
        "Audience simulation summary",
    )
val privacyFields =
    listOf(
        "Include transcript",
        "Include notes",
        "Include script",
        "Include titles and objectives",
        "Include questions and answers",
        "Include detected phrases",
    )

data class SheetRow(
    val key: String,
    val value: String = "",
    val style: Int = 0,
    val fraction: Float? = null,
)

data class Sheet(val name: String, val generated: String, val rows: List<SheetRow>)

fun csvField(text: String): String {
    val clean = text.replace('\u0000', ' ').replace('\r', ' ').replace('\n', ' ')
    val first =
        clean
            .dropWhile {
                it.isWhitespace() || it.category == CharCategory.FORMAT || it.isISOControl()
            }
            .firstOrNull()
    val safe =
        if (first in listOf('=', '+', '-', '@', '＝', '＋', '－', '＠') || clean.startsWith("\t"))
            "'" + clean
        else clean
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

fun Sheet.writeText(out: OutputStream, csv: Boolean) {
    val writer = out.bufferedWriter()
    if (csv) writer.write("\uFEFF")
    val records =
        sequenceOf(SheetRow("Presentavio", name), SheetRow("", generated)) + rows.asSequence()
    for (row in records) {
        writer.write(
            if (csv) csvField(row.key) + "," + csvField(row.value) + "\r\n"
            else (if (row.style == 1) "\n" else "") + row.key + "    " + row.value + "\n"
        )
    }
    writer.flush()
}

fun Model.sheet(
    items: List<Entry>,
    type: Int,
    include: Set<Int> = emptySet(),
    history: List<Entry> = entries.value,
): Sheet {
    require(items.isNotEmpty() && type in reportNames.indices)
    val rows = mutableListOf<SheetRow>()
    fun add(k: String, v: String, bar: Float? = null) {
        rows.add(SheetRow(t(k), v, 0, bar))
    }
    fun label(k: String, v: String = "") {
        rows.add(SheetRow(t(k), v, 1))
    }
    val maxDuration = items.maxOf { it.duration }.coerceAtLeast(1)
    val audio = items.filter { it.kind == "take" }
    if (items.size > 1) {
        label("Summary")
        add("Count", num(items.size))
        if (audio.isNotEmpty()) add("Total time", clock(audio.sumOf { it.duration }))
        if (type == 5 && items.size == 2) {
            val a = items.first()
            val b = items.last()
            val first = Metrics(a)
            val second = Metrics(b)
            label("Compare", "01                 /                 02")
            fun pair(key: String, left: String, right: String) {
                add(key, left + "          /          " + right)
            }
            pair("Duration", clock(a.duration), clock(b.duration))
            pair("Estimated active time", clock(first.active), clock(second.active))
            pair("Words", num(first.count), num(second.count))
            pair("Words per minute", num(first.wpm), num(second.wpm))
            pair("Active words per minute", num(first.activeWpm), num(second.activeWpm))
            pair("Possible fillers", num(first.fillers), num(second.fillers))
            pair("Fillers per minute", num(first.fillerRate), num(second.fillerRate))
            pair("Pauses", num(first.pauses.size), num(second.pauses.size))
            pair("Script vocabulary covered", num(first.coverage), num(second.coverage))
            if (comparable(a, b) && a.threshold == b.threshold && a.gap == b.gap) {
                add("Difference in seconds", num((b.duration - a.duration) / 1000.0))
                change(Metrics(a).fillerRate, Metrics(b).fillerRate)?.let {
                    add("Fillers per minute", "Δ " + num(it) + " %")
                }
            } else label("Different settings. Compare with care.")
        }
    }
    for ((i, e) in items.withIndex()) {
        val modeLabel = t(modes.getJSONObject(e.mode).getString("name"))
        label(num(i + 1) + "   " + modeLabel, e.lang + "    " + date(e))
        if (3 in include) {
            add("Title", e.title)
            if (e.goal.isNotBlank()) add("Your objective", e.goal)
        }
        if (type == 7) {
            val total = e.value("count").toIntOrNull()?.coerceAtLeast(1) ?: 1
            val n = progressFor(e, history)
            add("Status", t(e.value("state")))
            add("Start date", e.value("start"))
            if (e.value("end").isNotBlank()) add("Target date", e.value("end"))
            add(
                "Target",
                t(e.source) +
                    when (e.source) {
                        "Duration" -> " ≤ " + clock(e.target * 1000L)
                        "Words per minute" -> " " + num(e.pace) + " ±5"
                        else -> ""
                    },
            )
            add("Progress", num(n) + " / " + num(total), n.toFloat() / total)
        } else {
            val a = Metrics(e)
            val recorded = e.duration > 0 && e.kind == "take"
            val signal = recorded && e.levels.isNotEmpty()
            if (recorded) {
                add("Duration", clock(e.duration), e.duration.toFloat() / maxDuration)
                if (e.target > 0) {
                    add("Target", clock(e.target * 1000L))
                    add("Difference in seconds", num(variance(e.duration, e.target)))
                }
                if (signal)
                    add("Estimated active time", clock(a.active), a.active.toFloat() / e.duration)
            }
            if (type != 1) {
                add("Words", num(a.count))
                if (e.body.isNotBlank())
                    add(
                        "Transcript",
                        t(
                            if (e.confirmed) "User confirmed"
                            else if (e.timing.isBlank()) "Manual transcript"
                            else if (e.body == e.original) "Automatic estimates"
                            else "Corrected text"
                        ),
                    )
            }
            if (type !in listOf(1, 3, 4) && recorded) {
                add("Words per minute", num(a.wpm))
                add("Active words per minute", num(a.activeWpm))
                if (e.pace > 0) add("Target words per minute", num(e.pace))
                if (type == 2) {
                    val minutes =
                        if (e.body == e.original)
                            marks(e.timing).groupingBy { it.start / 60000 }.eachCount()
                        else emptyMap()
                    if (minutes.isEmpty()) label("No speech timing available")
                    minutes.forEach { (i, n) ->
                        val duration = minOf(60000L, e.duration - i * 60000L)
                        if (duration >= 10000) add(clock(i * 60000L), num(rate(n, duration)))
                    }
                }
            }
            if (type !in listOf(1, 2, 4)) {
                add("Possible fillers", num(a.fillers))
                if (recorded) add("Fillers per minute", num(a.fillerRate))
                if (5 in include && type == 3)
                    a.hits
                        .groupingBy { it }
                        .eachCount()
                        .forEach { (phrase, n) -> add(phrase, num(n)) }
            }
            if (signal && type !in listOf(1, 2, 3)) {
                add("Estimated silence", clock(e.duration - a.active))
                add("Pauses", num(a.pauses.size))
                val lengths = a.pauses.map { (it.last - it.first + 1) / 1000.0 }
                add("Long pauses", num(lengths.count { it >= (get("long").toIntOrNull() ?: 2) }))
                if (type == 4) {
                    add("Minimum pause in milliseconds", num(e.gap))
                    add("Longest pause", num(lengths.maxOrNull()) + " s")
                    add("Average pause", num(lengths.average().takeIf { it.isFinite() }) + " s")
                    a.pauses.take(500).forEachIndexed { j, r ->
                        add(clock(r.first.toLong()), num(lengths[j]) + " s")
                    }
                }
            }
            if (type in listOf(0, 5, 8, 9) && e.script.isNotBlank() && e.body.isNotBlank()) {
                val c = coverage(e.script, e.body, e.lang)
                add(
                    "Exact match",
                    num(c.points.count { it.status == "Exact match" }) + " / " + num(c.points.size),
                )
                add(
                    "User confirmed",
                    num(e.value("checks").split(",").count { it.toIntOrNull() in c.points.indices }),
                )
            }
            if (type in listOf(8, 9)) {
                label("Feedback")
                suggestions(e, "Structure").forEach { add("Reflection", t(it)) }
            }
            if (4 in include && e.prompt.isNotBlank()) add("Question", e.prompt)
            if (0 in include && e.body.isNotBlank()) add("Transcript", e.body)
            if (2 in include && e.script.isNotBlank()) add("Script", e.script)
        }
        if (1 in include && e.note.isNotBlank()) add("Notes", e.note)
    }
    label("Measurements")
    listOf(
            "Words divided by total minutes.",
            "Active pace excludes low-level audio.",
            "Pauses are quiet gaps between louder sounds.",
            "Possible fillers are dictionary matches. Review them in context.",
            "Estimates use sound level and the text you provide. Background noise can affect results.",
            "Coverage is an estimate.",
        )
        .forEach { rows.add(SheetRow(t(it), style = 2)) }
    return Sheet(
        t(reportNames[type]),
        DateFormat.getDateTimeInstance(2, 3, locale).format(Date()),
        rows,
    )
}

fun Model.writePdf(sheet: Sheet, out: OutputStream) {
    val doc = PdfDocument()
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val navy = Color.rgb(21, 44, 62)
    val green = Color.rgb(12, 103, 94)
    val gold = Color.rgb(255, 203, 130)
    val pale = Color.rgb(232, 244, 241)
    var page: PdfDocument.Page? = null
    var n = 0
    var y = 0
    fun layout(
        str: String,
        width: Int,
        size: Float,
        color: Int,
        bold: Boolean = false,
    ): StaticLayout {
        val ink =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        return StaticLayout.Builder.obtain(str, 0, str.length, ink, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
    }
    fun block(l: StaticLayout, x: Int, top: Int, from: Int = 0, to: Int = l.height) {
        val c = page!!.canvas
        c.withTranslation(x.toFloat(), top.toFloat()) {
            clipRect(0, 0, l.width, to - from)
            translate(0f, -from.toFloat())
            l.draw(this)
        }
    }
    fun rect(x: Float, t: Float, right: Float, b: Float, col: Int) {
        paint.color = col
        page!!.canvas.drawRect(x, t, right, b, paint)
    }
    fun fresh() {
        page?.let { doc.finishPage(it) }
        page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create())
        rect(0f, 0f, 595f, 108f, navy)
        rect(35f, 26f, 40f, 43f, gold)
        block(layout("Presentavio", 245, 15f, gold, true), 49, 24)
        block(layout(sheet.generated, 210, 10f, Color.WHITE), 350, 28)
        block(layout(sheet.name, 522, 19f, Color.WHITE, true), 36, 53)
        rect(36f, 792f, 559f, 793f, green)
        block(layout("Presentavio     /     " + t("Reports"), 392, 10f, green, true), 36, 804)
        block(layout(t("Page") + "  " + num(n), 110, 10f, navy), 449, 804)
        y = 126
    }
    try {
        fresh()
        sheet.rows.forEach { row ->
            val section = row.style == 1
            val full = row.style == 2 || row.value.isEmpty()
            val a =
                layout(
                    row.key,
                    if (full) 504 else 211,
                    if (section) 12f else 10.5f,
                    if (section) Color.WHITE else navy,
                    section,
                )
            val b = layout(row.value, 282, 10.5f, if (section) Color.WHITE else green, !section)
            val lines = maxOf(a.lineCount, b.lineCount)
            if (section && y > 700) fresh()
            if (section) y += 5
            var first = 0
            while (first < lines) {
                if (y > 747) fresh()
                val topA = a.getLineTop(minOf(first, a.lineCount))
                val topB = b.getLineTop(minOf(first, b.lineCount))
                fun height(end: Int) =
                    maxOf(
                        a.getLineTop(minOf(end, a.lineCount)) - topA,
                        b.getLineTop(minOf(end, b.lineCount)) - topB,
                    )
                var end = first + 1
                while (end < lines && y + height(end + 1) + 19 < 779) end++
                val h = height(end) + 17
                if (section) rect(36f, y.toFloat(), 559f, (y + h).toFloat(), navy)
                else rect(36f, (y + h - 1).toFloat(), 559f, (y + h).toFloat(), pale)
                if (first < a.lineCount)
                    block(a, 46, y + 7, topA, a.getLineTop(minOf(end, a.lineCount)))
                if (!full && first < b.lineCount)
                    block(b, 267, y + 7, topB, b.getLineTop(minOf(end, b.lineCount)))
                row.fraction?.let {
                    rect(
                        267f,
                        (y + h - 5).toFloat(),
                        267f + 282f * it.coerceIn(0f, 1f),
                        (y + h - 2).toFloat(),
                        green,
                    )
                }
                y += h
                first = end
            }
        }
        doc.finishPage(page!!)
        page = null
        doc.writeTo(out)
    } finally {
        page?.let { doc.finishPage(it) }
        doc.close()
    }
}

fun Model.reports(items: List<Entry>, type: Int) {
    if (!pro) {
        open("Premium")
        return
    }
    reporting = items
    reportType = type
    open("Reports")
}

@Composable
fun ReportStudio(m: Model) {
    val items = m.reporting
    if (items.isEmpty()) {
        Text(tr("No data"))
        return
    }
    val types =
        when (m.reportType) {
            7,
            9 -> listOf(m.reportType)
            5,
            6 ->
                listOfNotNull(
                    6,
                    5.takeIf { items.size == 2 },
                    8.takeIf { items.all { it.mode == 0 } },
                )
            else -> listOfNotNull(0, 1, 2, 3, 4, 8.takeIf { items.first().mode == 0 })
        }
    var type by rememberSaveable { mutableIntStateOf(m.reportType) }
    var bits by rememberSaveable { mutableIntStateOf(0) }
    var request by rememberSaveable { mutableStateOf("") }
    val selected = privacyFields.indices.filter { bits and (1 shl it) != 0 }.toSet()
    Title("Reports")
    Panel {
        Pick("Select a report", types.map { reportNames[it] }, types.indexOf(type)) {
            type = types[it]
            bits = 0
        }
        Stat("Count", m.num(items.size))
        items.take(6).forEach { Text(m.date(it) + "  ·  " + it.lang) }
        Text(tr("Reports exclude private text unless selected."))
        privacyFields.forEachIndexed { i, name ->
            if (
                (type != 7 || i == 1 || i == 3) &&
                    (i != 4 || type in listOf(8, 9)) &&
                    (i != 5 || type == 3)
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                        i in selected,
                        role = Role.Checkbox,
                    ) {
                        bits = bits xor (1 shl i)
                    },
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Checkbox(i in selected, null)
                    Text(tr(if (i == 4) "Include question text" else name))
                }
            }
        }
        Actions {
            listOf("pdf", "csv", "txt").forEach { ext ->
                val chooser =
                    rememberLauncherForActivityResult(
                        CreateDocument(
                            when (ext) {
                                "pdf" -> "application/pdf"
                                "csv" -> "text/csv"
                                else -> "text/plain"
                            }
                        )
                    ) { uri ->
                        if (uri != null && m.pro)
                            m.work {
                                withContext(Dispatchers.IO) {
                                    val sheet = m.sheet(items, type, selected)
                                    m.app.contentResolver.openOutputStream(uri, "wt")!!.use {
                                        if (ext == "pdf") m.writePdf(sheet, it)
                                        else sheet.writeText(it, ext == "csv")
                                    }
                                }
                                m.message = "Saved locally"
                            }
                    }
                Act("Save " + ext.uppercase(), ext == "pdf", !m.busy) { request = ext }
                if (request == ext)
                    AlertDialog(
                        { request = "" },
                        title = { Title("Export private data?") },
                        text = {
                            Text(
                                tr(
                                    "Anyone with access to the exported file may be able to read it."
                                )
                            )
                        },
                        confirmButton = {
                            Act("Confirm") {
                                request = ""
                                chooser.launch("Presentavio-" + (type + 1) + "." + ext)
                            }
                        },
                        dismissButton = { Act("Cancel") { request = "" } },
                    )
            }
        }
    }
}
