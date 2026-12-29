package com.presentavio

import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.*

@Composable
fun Split(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    if (LocalWide.current)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1.18f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                left()
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                right()
            }
        }
    else {
        left()
        right()
    }
}

@Composable
fun Hero(m: Model, i: Int, title: String, sub: String, button: String, action: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(navy, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "P R E S E N T A V I O",
                color = gold,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
            Text(
                m.t(title),
                color = Color.White,
                fontFamily = FontFamily.Serif,
                fontSize = 30.sp,
                lineHeight = 34.sp,
            )
            Text(m.t(sub), color = mint)
            Button(
                action,
                colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = navy),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(m.t(button))
            }
        }
        Art(i, Modifier.fillMaxWidth(if (LocalWide.current) .35f else .32f).height(256.dp))
    }
}

@Composable
fun Target(m: Model) {
    Field("Your objective", m.get("goal")) { m.put("goal", it) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("target", "pace").forEach { k ->
            Box(Modifier.weight(1f)) {
                Field(
                    if (k == "target") tr("Target in seconds") + " · " + m.seconds
                    else "Target words per minute",
                    m.get(k),
                ) {
                    if (it.isEmpty() || it.toIntOrNull() in 1..7200) m.put(k, it)
                }
            }
        }
    }
}

@Composable
fun Welcome(m: Model) {
    fun finish() {
        m.put("ready", "1")
        m.open("Home")
    }
    Split(
        {
            Hero(
                m,
                1,
                "Welcome to Presentavio",
                "Practise a talk, review the recording and try again.",
                "Continue",
            ) {
                finish()
            }
            Panel {
                Actions {
                    Language("ui")
                    Language("speech")
                }
                Text(
                    tr(
                        "Microphone access is only needed for recording or voice commands. Ask permission before recording anyone else."
                    )
                )
                Text(tr("Your recordings and text stay on this device unless you export them."))
            }
        },
        {
            Panel {
                Title("Practice settings")
                ChooseMode(m)
                Target(m)
                Actions {
                    Act("Save", true) { finish() }
                    Act("Skip") { finish() }
                }
            }
        },
    )
}

@Composable
fun Home(m: Model, scripts: List<Entry>, takes: List<Entry>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Title("Speech studio")
        Spacer(Modifier.weight(1f))
        TextButton({ m.open("Voice commands") }) { Text(tr("Voice commands")) }
    }
    Split(
        {
            Hero(
                m,
                m.mode,
                "Rehearse in private",
                m.get("goal").ifBlank { m.title },
                "Start rehearsal",
            ) {
                m.open("Speech studio")
            }
            Actions {
                Act("Teleprompter") {
                    if (scripts.isEmpty()) m.edit(Entry())
                    else {
                        m.selected = scripts.first()
                        m.open("Teleprompter")
                    }
                }
                Act("Audience questions") { m.open("Audience") }
                Act("New script") { m.edit(Entry()) }
            }
            Panel {
                Title("Saved scripts")
                if (scripts.isEmpty()) Text(tr("Create your first script"))
                scripts.take(3).forEach { Item(m, it) }
            }
        },
        {
            Panel {
                Title("Speaking progress")
                Summary(m, takes)
                takes.firstOrNull()?.let { Item(m, it) }
            }
            Panel {
                Title("Practice modes")
                listOf(0, 1, 2).forEach { ModeRow(m, it) }
                TextButton({ m.open("Practise") }) { Text(tr("Choose a mode") + "  ›") }
            }
        },
    )
}

@Composable
fun Item(m: Model, e: Entry) {
    Row(
        Modifier.fillMaxWidth().clickable { m.edit(e) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Art(e.mode, Modifier.size(55.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, fontWeight = FontWeight.Bold, maxLines = 2)
            Text(m.date(e), fontSize = 13.sp)
        }
        if (e.kind == "take") Text(m.clock(e.duration))
        Text("›", fontSize = 22.sp)
    }
}

fun Model.choose(i: Int) {
    if (mode != i) {
        if (selected?.kind == "template" || selected?.meta?.contains("parts") == true)
            selected = null
        simulation = null
    }
    mode = i
    put("mode", "$i")
    task = if (i == 7) (0..9).random() else 0
    question = 0
    answer = ""
}

@Composable
fun ModeRow(m: Model, i: Int) {
    val obj = m.modes.getJSONObject(i)
    Row(
        Modifier.fillMaxWidth().clickable {
            if (i > 2 && !m.pro) m.open("Premium")
            else {
                m.choose(i)
                m.open("Speech studio")
            }
        },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Art(i, Modifier.size(70.dp))
        Column(Modifier.weight(1f)) {
            Label(obj.getString("name"))
            Text(tr(obj.getString("guide")), fontSize = 14.sp, lineHeight = 18.sp)
        }
        Text(if (i > 2 && !m.pro) "✦" else "›", fontSize = 22.sp)
    }
}

@Composable
fun Modes(m: Model) {
    Title("Practice modes")
    Text("✦  " + tr("Premium"))
    Split(
        { Panel { (0..4).forEach { ModeRow(m, it) } } },
        { Panel { (5..9).forEach { ModeRow(m, it) } } },
    )
}

@Composable
fun ChooseMode(m: Model) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Act(m.title + "  ▾") { expanded = true }
        DropdownMenu(expanded, { expanded = false }) {
            repeat(if (m.pro) 10 else 3) { i ->
                DropdownMenuItem(
                    { Text(m.t(m.modes.getJSONObject(i).getString("name"))) },
                    {
                        m.choose(i)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun Practice(m: Model, scripts: List<Entry>) {
    val audience = m.screen == "Audience"
    val act = LocalActivity.current as MainActivity
    val list by m.entries.collectAsState()
    Title(if (audience) "Audience questions" else "Speech studio")
    Split(
        {
            Panel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Art(m.mode, Modifier.size(88.dp))
                    Column(Modifier.weight(1f)) {
                        ChooseMode(m)
                        Text(m.t(m.detail.getString("guide")))
                    }
                }
                Label(if (audience) "Local questions based on your practice mode." else "Exercises")
                Title(if (audience) m.prompt else m.exercise)
                Actions {
                    Act("Read aloud") { act.say(if (audience) m.prompt else m.exercise) }
                    Act(if (m.mode == 7) "Random topic" else "Next") {
                        m.task =
                            if (m.mode == 7) (0..9).filter { it != m.task }.random()
                            else (m.task + 1) % 10
                        m.question = 0
                        m.answer = ""
                    }
                    if (!audience)
                        Act("Audience questions") {
                            m.question = 0
                            m.open("Audience")
                        }
                }
                if (!audience) ExerciseTools(m)
            }
            if (audience) {
                SimulationSetup(m, list)
                val legacy =
                    list.filter { it.kind == "answer" && it.mode == m.mode && it.session.isBlank() }
                if (legacy.isNotEmpty())
                    Panel {
                        legacy.forEach {
                            Text(it.prompt + "\n" + it.body)
                            Delete(m, it)
                        }
                    }
            }
        },
        {
            Panel {
                Language("speech")
                Target(m)
                Field("Your role or topic", m.get("role" + m.mode)) { m.put("role" + m.mode, it) }
                if (m.mode == 7)
                    Field("Preparation in seconds", m.get("prep", "30")) {
                        if (it.isEmpty() || it.toIntOrNull() in 1..600) m.put("prep", it)
                    }
                var show by remember { mutableStateOf(false) }
                Box {
                    Act((m.selected?.title ?: tr("Select a script")) + " ▾") { show = true }
                    DropdownMenu(show, { show = false }) {
                        DropdownMenuItem(
                            { Text(tr("Without a script")) },
                            {
                                m.selected = null
                                show = false
                            },
                        )
                        scripts.forEach {
                            DropdownMenuItem(
                                { Text(it.title) },
                                {
                                    m.selected = it
                                    show = false
                                },
                            )
                        }
                    }
                }
                if (!audience)
                    Actions {
                        Act("Record", true, click = LocalRecordAction.current)
                        Act(if (m.selected == null) "Timer" else "Teleprompter") {
                            m.open("Teleprompter")
                        }
                        Act("New script") { m.edit(Entry(mode = m.mode)) }
                    }
                Text(tr("Recording stops when you leave the studio."))
                Text(tr("Use a quiet room. Each minute needs about 2 MB. Maximum two hours."))
            }
        },
    )
}

@Composable
fun Delete(m: Model, e: Entry) {
    var show by remember { mutableStateOf(false) }
    Act("Delete") { show = true }
    if (show)
        AlertDialog(
            { show = false },
            title = {
                Title(
                    if (e.kind == "simulation") "Delete the session and its answers?"
                    else "Delete permanently?"
                )
            },
            text = {
                Text(
                    tr(
                        if (e.kind == "simulation") "Linked recordings will be kept."
                        else "This cannot be undone."
                    )
                )
            },
            dismissButton = { Act("Cancel") { show = false } },
            confirmButton = {
                Act("Delete") {
                    show = false
                    m.delete(e)
                }
            },
        )
}

@Composable
fun Library(m: Model, scripts: List<Entry>) {
    Title("Script library")
    val items by m.entries.collectAsState()
    val templates = items.filter { it.kind == "template" }
    if (templates.isNotEmpty())
        Panel {
            Label("Saved templates")
            templates.forEach { p ->
                Text(p.title)
                Actions {
                    Act("Use template") { if (m.pro) m.newPlan(p) else m.open("Premium") }
                    Delete(m, p)
                }
            }
        }
    var q by rememberSaveable { mutableStateOf("") }
    Actions {
        Act("Build a rehearsal") { m.newPlan() }
        Act("New script", true) { m.edit(Entry(mode = m.mode)) }
        Import(m, false)
    }
    Field("Search", q) { q = it }
    Panel {
        if (scripts.isEmpty()) Text(tr("Create your first script"))
        LibraryResults(m, scripts, q, true)
    }
}

@Composable
fun Editor(m: Model) {
    val e = m.draft
    val all by m.entries.collectAsState()
    val saved = all.firstOrNull { it.id == e.id }
    Title(if (saved == null) "New script" else "Edit")
    Field("Title", e.title) { m.draft = e.copy(title = it) }
    Field("Script", e.body, 7) {
        m.draft = e.copy(body = it, meta = e.info().apply { remove("parts") }.toString())
    }
    Field("Notes", e.note, 2) { m.draft = e.copy(note = it) }
    Details(m, e)
    Actions {
        Act(
            "Save",
            true,
            e.body.isNotBlank() && (e.value("date").isBlank() || goalDates(e.value("date"), "")),
        ) {
            if (saved == null && !m.pro && all.count { it.kind == "script" } >= 3) m.open("Premium")
            else {
                val updated =
                    e.copy(
                        title = e.title.ifBlank { e.body.take(32) },
                        original = saved?.body.orEmpty(),
                    )
                m.selected = updated
                m.save(updated, "Scripts")
            }
        }
        Act("Teleprompter", enabled = e.body.isNotBlank()) {
            m.selected = e
            m.open("Teleprompter")
        }
        Act("Outline") { m.newPlan(e) }
        if (e.original.isNotBlank())
            Act("Your previous version") {
                m.draft =
                    e.copy(body = e.original, meta = e.info().apply { remove("parts") }.toString())
            }
        Import(m, false)
        Export(m, e, "Export text")
        if (saved != null) {
            Act("Duplicate") {
                m.draft = e.copy(id = Entry().id, created = System.currentTimeMillis())
            }
            Delete(m, e)
        }
    }
}

@Composable
fun Shop(m: Model) {
    Hero(
        m,
        4,
        "Premium",
        "Unlock all practice modes, unlimited local recordings and scripts, comparisons and PDF reports.",
        "Close",
    ) {
        m.open(m.previous)
    }
    Panel {
        Title("One-time purchase")
        Text(tr("Five recordings and three scripts are free."))
        Text(tr("Limited by device storage."))
        val store = m.store
        if (m.pro) Label("Premium")
        else if (store.checking || store.buying) LinearProgressIndicator()
        else if (store.price.isNotBlank()) Act(store.price, true) { store.buy() }
        else Text(tr("Store unavailable"))
        Act("Restore purchases") { store.connect(true) }
        Text(tr(store.status))
    }
}

@Composable
fun Settings(m: Model) {
    Title("More")
    Split(
        {
            Panel {
                Title("Language and voice")
                Actions {
                    Language("ui")
                    Language("speech")
                    Act("Voice commands") { m.open("Voice commands") }
                    Act("Audience questions") { m.open("Audience") }
                }
                Option("dark", "Dark theme")
                Option("contrast", "High contrast")
                Option("reduce", "Reduce motion")
                Act("Premium", true) { m.open("Premium") }
                Reminder(m)
            }
            Panel {
                Title("Privacy")
                Text(tr("Your recordings and text stay on this device unless you export them."))
                Backup(m)
            }
        },
        {
            Panel {
                Title("Practice settings")
                Target(m)
                val key = "dict" + m.speaking
                Field(
                    "Filler dictionary",
                    m.get(key, dictionaries[m.speaking.substringBefore('-')].orEmpty()),
                ) {
                    if (it.length < 600) m.put(key, it)
                }
                Text(tr("Separate phrases with commas"))
                listOf(
                        "gap" to "Minimum pause in milliseconds",
                        "threshold" to "Sensitivity",
                        "long" to "Long pause in seconds",
                    )
                    .forEach { (k, label) ->
                        Field(
                            label,
                            m.get(
                                k,
                                when (k) {
                                    "gap" -> "500"
                                    "threshold" -> "400"
                                    else -> "2"
                                },
                            ),
                        ) {
                            if (it == "" || it.toIntOrNull() in 1..10000) m.put(k, it)
                        }
                    }
                Text(
                    tr(
                        "Estimates use sound level and the text you provide. Background noise can affect results."
                    )
                )
                SpeechPanel(m, m.speaking)
            }
        },
    )
}
