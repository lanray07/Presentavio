package com.presentavio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import java.time.LocalDate
import java.util.Locale

@Composable
fun Pick(label: String, options: List<String>, selected: Int, change: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Label(label)
    Box {
        Act(tr(options.getOrNull(selected) ?: options.first()) + "  ▾") { open = true }
        DropdownMenu(open, { open = false }) {
            options.forEachIndexed { i, s ->
                DropdownMenuItem(
                    { Text(tr(s)) },
                    {
                        change(i)
                        open = false
                    },
                )
            }
        }
    }
}

fun Model.newPlan(script: Entry? = null) {
    val current =
        script
            ?: Entry(
                mode = mode,
                lang = speaking,
                title = title,
                goal = get("goal"),
                prompt = exercise,
            )
    put("speech", current.lang)
    val parts =
        distribute(current.mode, current.target.takeIf { it > 0 } ?: seconds) {
            t(it, Locale.forLanguageTag(current.lang))
        }
    planner =
        if (current.parts().isNotEmpty()) current
        else
            current.withParts(
                parts.mapIndexed { i, v -> if (i == 0) v.copy(text = current.body) else v }
            )
    open("Build a rehearsal")
}

fun Model.usePlan(p: Entry) {
    choose(p.mode)
    put("speech", p.lang)
    put("goal", p.goal)
    put("target", p.target.takeIf { it > 0 }?.toString().orEmpty())
    selected = p
}

@Composable
fun ExerciseTools(m: Model) {
    var details by rememberSaveable { mutableStateOf(false) }
    Actions {
        Act("Build a rehearsal", true) { m.newPlan() }
        Act("Exercise details", details) { details = !details }
    }
    if (m.mode == 7) {
        val categories = listOf("People", "Places", "Ideas")
        var cat by remember {
            mutableIntStateOf(topicGroups.indexOfFirst { m.task in it }.coerceAtLeast(0))
        }
        Pick("Topic category", categories, cat) {
            cat = it
            m.task = topicGroups[it].random()
        }
        Act("New topic") { m.task = topicGroups[cat].filter { it != m.task }.random() }
    }
    if (details) {
        Pick(
            "Question library",
            List(10) {
                m.t(m.detail.getJSONArray("tasks").getString(it), Locale.forLanguageTag(m.speaking))
            },
            m.task,
        ) {
            m.task = it
        }
        Label("PV-%02d-%02d  ·  %s  ·  v1".format(Locale.ROOT, m.mode + 1, m.task + 1, m.speaking))
        Stat("Difficulty", tr(levelsOfDifficulty[m.task / 4]))
        Stat("Preparation in seconds", m.num(30))
        Stat("Target in seconds", m.num(m.detail.getInt("seconds")))
        Label("Follow-up")
        Text(
            m.t(m.detail.getJSONArray("questions").getString(0), Locale.forLanguageTag(m.speaking))
        )
        Label("Reflection")
        Text(
            m.t(m.detail.getJSONArray("questions").getString(1), Locale.forLanguageTag(m.speaking))
        )
    }
}

@Composable
fun Planner(m: Model, all: List<Entry>) {
    val p = m.planner
    val parts = remember(p.meta) { p.parts() }
    var index by rememberSaveable(p.id) { mutableIntStateOf(0) }
    val i = index.coerceIn(0, parts.lastIndex.coerceAtLeast(0))
    fun set(items: List<Part>) {
        val updated = m.planner.withParts(items)
        if (updated.meta.length <= 140000 && updated.body.length <= 60000) m.planner = updated
        else m.message = errorText
    }
    fun edit(item: Part) {
        set(parts.toMutableList().apply { this[i] = item })
    }
    val ready = p.body.isNotBlank() && p.target in 1..7200 && p.title.isNotBlank()
    Title("Build a rehearsal")
    Text(m.t(m.modes.getJSONObject(p.mode).getString("guide")))
    Split(
        {
            Panel {
                Label(m.t(m.modes.getJSONObject(p.mode).getString("name")) + "  ·  " + p.lang)
                Field("Title", p.title) { m.planner = p.copy(title = it.take(140)) }
                Field(if (p.mode == 0) "Job title" else "Scenario", p.value("scenario")) {
                    m.planner = p.withValue("scenario", it.take(300))
                }
                if (p.mode == 0)
                    Field("Job description", p.note, 3) { m.planner = p.copy(note = it.take(4000)) }
                val modeData = m.modes.getJSONObject(p.mode)
                val exercises =
                    List(10) {
                        m.t(
                            modeData.getJSONArray("tasks").getString(it),
                            Locale.forLanguageTag(p.lang),
                        )
                    }
                Pick("Exercise", exercises, exercises.indexOf(p.prompt).coerceAtLeast(0)) {
                    m.planner = p.copy(prompt = exercises[it])
                }
                Field("Audience", p.value("audience")) {
                    m.planner = p.withValue("audience", it.take(200))
                }
                Field("Your objective", p.goal) { m.planner = p.copy(goal = it.take(500)) }
                Field(if (p.mode == 0) "Role-specific question" else "Questions", p.prompt, 2) {
                    m.planner = p.copy(prompt = it.take(2000))
                }
                Pick(
                    "Feedback preferences",
                    feedbackChoices,
                    feedbackChoices.indexOf(p.value("focus")).coerceAtLeast(0),
                ) {
                    m.planner = p.withValue("focus", feedbackChoices[it])
                }
                Language("speech")
                LaunchedEffect(m.speaking) {
                    if (p.lang != m.speaking) m.planner = m.planner.copy(lang = m.speaking)
                }
            }
            Panel {
                Label("Script outline")
                Stat("Total planned time", m.clock(p.target * 1000L) + " / 120:00")
                parts.forEachIndexed { j, v ->
                    Act(
                        (if (v.done) "✓ " else "") +
                            m.num(j + 1) +
                            "  " +
                            v.title +
                            "   " +
                            m.clock(v.seconds * 1000L),
                        j == i,
                    ) {
                        index = j
                    }
                }
                Act("Add section", enabled = parts.size < 24) {
                    set(parts + Part(m.t("Custom section"), seconds = 30))
                    index = parts.size
                }
            }
        },
        {
            if (parts.isNotEmpty()) {
                val item = parts[i]
                Panel {
                    Label(tr("Edit section") + "  " + m.num(i + 1) + " / " + m.num(parts.size))
                    LinearProgressIndicator(
                        progress = { parts.count { it.done }.toFloat() / parts.size },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Field("Title", item.title) { edit(item.copy(title = it.take(100))) }
                    Field("Script", item.text, 4) { edit(item.copy(text = it.take(12000))) }
                    Field("Talking points", item.points, 2) {
                        edit(item.copy(points = it.take(2000)))
                    }
                    Field("Supporting notes", item.note, 2) {
                        edit(item.copy(note = it.take(2000)))
                    }
                    Field(
                        "Target in seconds",
                        item.seconds.takeIf { it != 0 }?.toString().orEmpty(),
                    ) {
                        if (it.isBlank() || it.toIntOrNull() in 0..7200)
                            edit(item.copy(seconds = it.toIntOrNull() ?: 0))
                    }
                    Actions {
                        Act("Completed", item.done) { edit(item.copy(done = !item.done)) }
                        Act("Move up", enabled = i > 0) {
                            set(parts.reorder(i, i - 1))
                            index = i - 1
                        }
                        Act("Move down", enabled = i < parts.lastIndex) {
                            set(parts.reorder(i, i + 1))
                            index = i + 1
                        }
                        Act("Next", enabled = i < parts.lastIndex) { index = i + 1 }
                    }
                    var remove by remember(i, p.id) { mutableStateOf(false) }
                    if (parts.size > 1) Act("Remove section") { remove = true }
                    if (remove)
                        AlertDialog(
                            { remove = false },
                            title = { Title("Remove section") },
                            confirmButton = {
                                Act("Delete") {
                                    remove = false
                                    set(parts.filterIndexed { j, _ -> j != i })
                                    index = maxOf(0, i - 1)
                                }
                            },
                            dismissButton = { Act("Cancel") { remove = false } },
                        )
                    Act(
                        "Rehearse this section",
                        enabled = item.text.isNotBlank() || item.points.isNotBlank(),
                    ) {
                        m.usePlan(p.withParts(listOf(item)).copy(title = item.title))
                        m.open("Teleprompter")
                    }
                }
            }
            Panel {
                Label("Build script")
                Text(p.body.take(260))
                Actions {
                    Act("Save", true, ready && !m.busy) {
                        val script =
                            p.copy(
                                kind = "script",
                                id = if (p.kind == "template") Entry().id else p.id,
                            )
                        if (
                            !m.pro &&
                                all.none { it.id == script.id } &&
                                all.count { it.kind == "script" } >= 3
                        )
                            m.open("Premium")
                        else {
                            m.usePlan(script)
                            m.save(script, "Scripts")
                        }
                    }
                    Act("Save template", enabled = ready && !m.busy) {
                        if (!m.pro) m.open("Premium")
                        else
                            m.save(
                                p.copy(
                                    kind = "template",
                                    id = if (p.kind == "template") p.id else Entry().id,
                                ),
                                "Scripts",
                            )
                    }
                    Act("Start practice", enabled = ready) {
                        m.usePlan(p)
                        m.open("Speech studio")
                    }
                    Act("Teleprompter", enabled = ready) {
                        m.usePlan(p)
                        m.open("Teleprompter")
                    }
                    Act("Audience questions", enabled = ready) {
                        m.usePlan(p)
                        m.simulation = null
                        m.open("Audience")
                    }
                }
            }
        },
    )
}

@Composable
fun Plans(m: Model, all: List<Entry>) {
    var draft by remember { mutableStateOf<Entry?>(null) }
    val today = LocalDate.now().toString()
    Title("Practice plans")
    Act("New goal", true) {
        draft =
            Entry(
                    kind = "goal",
                    mode = m.mode,
                    lang = m.speaking,
                    target = m.seconds,
                    pace = 130,
                    source = "Sessions",
                )
                .withValue("start", today)
                .withValue("count", 3)
                .withValue("state", "Planned")
    }
    val e = draft
    if (e != null) {
        Panel {
            Field("Title", e.title) { draft = e.copy(title = it.take(140)) }
            Field("Your objective", e.goal, 2) { draft = e.copy(goal = it.take(500)) }
            Pick(
                "Choose a mode",
                List(10) { m.modes.getJSONObject(it).getString("name") },
                e.mode,
            ) {
                draft = e.copy(mode = it)
            }
            val metrics = listOf("Sessions", "Duration", "Words per minute", "Audience questions")
            Pick("Target", metrics, metrics.indexOf(e.source)) {
                draft = e.copy(source = metrics[it])
            }
            Field("Target sessions", e.value("count")) {
                if (it.isEmpty() || it.toIntOrNull() in 1..999) draft = e.withValue("count", it)
            }
            if (e.source == "Duration")
                Field("Target in seconds", e.target.takeIf { it > 0 }?.toString().orEmpty()) {
                    if (it.isEmpty() || it.toIntOrNull() in 1..7200)
                        draft = e.copy(target = it.toIntOrNull() ?: 0)
                }
            if (e.source == "Words per minute")
                Field(
                    tr("Target words per minute") + " ±5",
                    e.pace.takeIf { it > 0 }?.toString().orEmpty(),
                ) {
                    if (it.isEmpty() || it.toIntOrNull() in 1..900)
                        draft = e.copy(pace = it.toIntOrNull() ?: 0)
                }
            Field("Start date", e.value("start")) { draft = e.withValue("start", it.take(10)) }
            Field("Target date", e.value("end")) { draft = e.withValue("end", it.take(10)) }
            val valid = goalDates(e.value("start"), e.value("end"))
            if (!valid) Text(tr("The date must use YYYY-MM-DD."))
            Pick("Status", planStates, planStates.indexOf(e.value("state"))) {
                draft = e.withValue("state", planStates[it])
            }
            Field("Notes", e.note, 2) { draft = e.copy(note = it) }
            Actions {
                Act(
                    "Save goal",
                    true,
                    valid &&
                        e.title.isNotBlank() &&
                        e.value("count").isNotBlank() &&
                        e.target > 0 &&
                        e.pace > 0 &&
                        !m.busy,
                ) {
                    m.work {
                        m.dao.save(e)
                        draft = null
                    }
                }
                Act("Cancel") { draft = null }
            }
        }
    }
    all.filter { it.kind == "goal" }
        .forEach { g ->
            Panel {
                val n = remember(g, all) { progressFor(g, all) }
                val wanted = g.value("count").toIntOrNull()?.coerceAtLeast(1) ?: 1
                Label(g.title)
                Text(g.goal)
                Stat(g.value("state"), m.num(n) + " / " + m.num(wanted))
                LinearProgressIndicator(
                    progress = { (n.toFloat() / wanted).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(m.t(g.source) + "  ·  " + g.value("start") + "  " + g.value("end"))
                if (n >= wanted) Label("Target met")
                Actions {
                    Act("Start practice") {
                        if (g.mode > 2 && !m.pro) m.open("Premium")
                        else {
                            m.choose(g.mode)
                            m.put("goal", g.goal)
                            m.put("target", g.target.toString())
                            if (g.source == "Words per minute") m.put("pace", g.pace.toString())
                            m.open(
                                if (g.source == "Audience questions") "Audience"
                                else "Speech studio"
                            )
                        }
                    }
                    Act("Edit") { draft = g }
                    Act("Reports") { m.reports(listOf(g), 7) }
                    Delete(m, g)
                }
            }
        }
}
