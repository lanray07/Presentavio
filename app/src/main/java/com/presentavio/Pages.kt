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
    if (Wide.current)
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
        Art(i, Modifier.fillMaxWidth(if (Wide.current) .35f else .32f).height(256.dp))
    }
}

@Composable
fun Target(m: Model) {
    Field("Your objective", m.get("goal")) { m.put("goal", it) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("target", "pace").forEach { k ->
            Box(Modifier.weight(1f)) {
                Field(
                    if (k == "target") Tr("Target in seconds") + " · " + m.seconds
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
                    Tr(
                        "Microphone access is only needed for recording or voice commands. Ask permission before recording anyone else."
                    )
                )
                Text(Tr("Your recordings and text stay on this device unless you export them."))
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
        TextButton({ m.open("Voice commands") }) { Text(Tr("Voice commands")) }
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
                if (scripts.isEmpty()) Text(Tr("Create your first script"))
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
                TextButton({ m.open("Practise") }) { Text(Tr("Choose a mode") + "  ›") }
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
            Text(Tr(obj.getString("guide")), fontSize = 14.sp, lineHeight = 18.sp)
        }
        Text(if (i > 2 && !m.pro) "✦" else "›", fontSize = 22.sp)
    }
}

@Composable
fun Modes(m: Model) {
    Title("Practice modes")
    Text("✦  " + Tr("Premium"))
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
    val act = LocalContext.current as MainActivity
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
                if (audience) {
                    Actions {
                        listOf("Supportive listener", "Sceptical listener").forEachIndexed { i, k ->
                            Act(k, m.question == i + 1) { m.question = i + 1 }
                        }
                    }
                    Field("Your answer", m.answer, 3) { m.answer = it }
                    Actions {
                        Act("Save", true, m.answer.isNotBlank()) {
                            val e =
                                Entry(
                                    kind = "answer",
                                    title = m.title,
                                    body = m.answer,
                                    prompt = m.prompt,
                                    mode = m.mode,
                                    lang = m.speaking,
                                )
                            m.work {
                                m.dao.save(e)
                                m.message = "Answer saved"
                            }
                        }
                        Act("Follow-up") {
                            m.prior = m.answer
                            m.answer = ""
                            m.question = 3
                        }
                    }
                    if (m.question == 3 && m.prior.isNotBlank()) {
                        Text(m.prior)
                        Act("Previous") {
                            m.answer = m.prior
                            m.question = 0
                        }
                    }
                    list
                        .filter { it.kind == "answer" && it.mode == m.mode }
                        .forEach { e ->
                            Text(e.prompt + "\n" + e.body)
                            Delete(m, e)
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
                    Act((m.selected?.title ?: Tr("Select a script")) + " ▾") { show = true }
                    DropdownMenu(show, { show = false }) {
                        DropdownMenuItem(
                            { Text(Tr("Without a script")) },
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
                Actions {
                    Act("Record", true, click = RecordAction.current)
                    Act(if (m.selected == null) "Timer" else "Teleprompter") {
                        m.open("Teleprompter")
                    }
                    Act("New script") { m.edit(Entry(mode = m.mode)) }
                }
                Text(Tr("Recording stops when you leave the studio."))
                Text(Tr("Use a quiet room. Each minute needs about 2 MB. Maximum two hours."))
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
            title = { Title("Delete permanently?") },
            text = { Text(Tr("This cannot be undone.")) },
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
    var q by rememberSaveable { mutableStateOf("") }
    Actions {
        Act("New script", true) { m.edit(Entry(mode = m.mode)) }
        Import(m, false)
    }
    Field("Search", q) { q = it }
    Panel {
        if (scripts.isEmpty()) Text(Tr("Create your first script"))
        scripts.filter { (it.title + it.body + it.note).contains(q, true) }.forEach { Item(m, it) }
    }
}

@Composable
fun Editor(m: Model) {
    val e = m.draft
    val all by m.entries.collectAsState()
    val saved = all.firstOrNull { it.id == e.id }
    Title(if (saved == null) "New script" else "Edit")
    Field("Title", e.title) { m.draft = e.copy(title = it) }
    Field("Script", e.body, 7) { m.draft = e.copy(body = it) }
    Field("Notes", e.note, 2) { m.draft = e.copy(note = it) }
    Actions {
        Act("Save", true, e.body.isNotBlank()) {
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
        Act("Outline") {
            if (!m.pro) m.open("Premium")
            else
                m.draft =
                    e.copy(
                        body =
                            e.body +
                                "\n" +
                                listOf("Opening", "Main points", "Conclusion").joinToString(
                                    "\n\n"
                                ) {
                                    m.t(it) + "  ·  " + m.num(m.seconds / 3) + " s\n"
                                }
                    )
        }
        if (e.original.isNotBlank())
            Act("Your previous version") { m.draft = e.copy(body = e.original) }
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
        Text(Tr("Five recordings and three scripts are free."))
        Text(Tr("Limited by device storage."))
        val store = m.store
        if (m.pro) Label("Premium")
        else if (store.checking || store.buying) LinearProgressIndicator()
        else if (store.price.isNotBlank()) Act(store.price, true) { store.buy() }
        else Text(Tr("Store unavailable"))
        Act("Restore purchases") { store.connect(true) }
        Text(Tr(store.status))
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
                Text(Tr("Your recordings and text stay on this device unless you export them."))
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
                Text(Tr("Separate phrases with commas"))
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
                    Tr(
                        "Estimates use sound level and the text you provide. Background noise can affect results."
                    )
                )
                SpeechPanel(m, m.speaking)
            }
        },
    )
}
