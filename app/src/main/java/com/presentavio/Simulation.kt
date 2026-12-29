package com.presentavio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.activity.compose.LocalActivity
import java.util.Locale
import java.util.UUID

fun Model.nextPrompt(s: Entry, answerText: String): String {
    val language = Locale.forLanguageTag(s.lang)
    val questions = modes.getJSONObject(s.mode).getJSONArray("questions")
    val personal = s.body.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(10)
    val q =
        questionAt(
            s.turn,
            s.info().optInt("profile"),
            s.info().optInt("difficulty"),
            List(questions.length()) { questions.getString(it) },
            personal,
            answerText,
            s.lang,
        ) {
            t(it, language)
        }
    return s.title.take(140) + "\n" + q
}

fun Model.continueRound(s: Entry) {
    choose(s.mode)
    simulation = s
    put("speech", s.lang)
    put("target", s.target.toString())
    answer = ""
    open("Audience")
}

fun Model.confirmRound(s: Entry, response: Entry) {
    if (
        busy ||
            response.session != s.session ||
            response.turn != s.turn ||
            s.finished() ||
            response.body.isBlank()
    )
        return
    work {
        val updated = s.copy(turn = s.turn + 1, updated = System.currentTimeMillis())
        val next =
            if (updated.finished()) updated.copy(confirmed = true)
            else updated.copy(prompt = nextPrompt(updated, response.body))
        dao.save(response.copy(confirmed = true, updated = System.currentTimeMillis()), next)
        simulation = next
        answer = ""
        open("Audience")
    }
}

@Composable
fun Feedback(m: Model, e: Entry, focus: String) {
    val a = remember(e) { Metrics(e) }
    Label("Feedback")
    Text(tr("Local feedback based on word matches. Check paraphrases yourself."))
    if (e.goal.isNotBlank()) Text(e.goal)
    if (e.duration > 0) {
        Stat("Duration", m.clock(e.duration))
        if (e.target > 0) Stat("Difference in seconds", m.num(variance(e.duration, e.target)))
        Stat("Words per minute", m.num(a.wpm))
        Stat("Possible fillers", m.num(a.fillers))
    }
    val shared = remember(e) { sharedTerms(e) }
    if (shared.isEmpty()) Label("No matching words")
    else Stat("Matching words", shared.joinToString(" · "))
    Text(m.t(m.modes.getJSONObject(e.mode).getString("guide")))
    suggestions(e, focus).forEach { Text("•  " + tr(it)) }
    if (e.script.isNotBlank()) {
        val matches = remember(e.script, e.body) { coverage(e.script, e.body, e.lang) }
        matches.points.take(4).forEach { Text(m.t(it.status) + "  ·  " + it.text.take(90)) }
    }
}

@Composable
fun SimulationSetup(m: Model, all: List<Entry>) {
    val source = m.selected
    var profile by
        rememberSaveable(m.mode) {
            mutableIntStateOf(listOf(0, 1, 5, 4, 3, 9, 8, 6, 7, 11)[m.mode])
        }
    var difficulty by rememberSaveable { mutableIntStateOf(1) }
    var number by rememberSaveable { mutableStateOf("3") }
    var topic by
        rememberSaveable(m.mode, source?.id) {
            mutableStateOf(source?.title ?: m.get("role" + m.mode))
        }
    var audience by
        rememberSaveable(source?.id) { mutableStateOf(source?.value("audience").orEmpty()) }
    var questions by
        rememberSaveable(m.mode, source?.id) { mutableStateOf(source?.prompt.orEmpty()) }
    var focus by
        rememberSaveable(source?.id) {
            mutableIntStateOf(feedbackChoices.indexOf(source?.value("focus")).coerceAtLeast(0))
        }
    Panel {
        Label("Questions are generated locally from templates.")
        Field("Presentation topic", topic) { topic = it.take(140) }
        Pick("Audience profile", profiles, profile) { profile = it }
        if (profile == 11) Field("Name your audience", audience) { audience = it.take(100) }
        Pick("Difficulty", levelsOfDifficulty, difficulty) { difficulty = it }
        Field(tr("Number of questions") + "  1–10", number) {
            if (it.isEmpty() || it.toIntOrNull() in 1..10) number = it
        }
        Field("Custom question", questions, 2) { questions = it.take(2500) }
        Pick("Feedback preferences", feedbackChoices, focus) { focus = it }
        Act(
            "Start simulation",
            true,
            !m.busy && number.isNotBlank() && (profile != 11 || audience.isNotBlank()),
        ) {
            if (m.mode > 2 && !m.pro) m.open("Premium")
            else {
                val base =
                    Entry(
                            kind = "simulation",
                            session = UUID.randomUUID().toString(),
                            mode = m.mode,
                            title = topic.ifBlank { m.exercise.take(120) },
                            body = questions,
                            lang = m.speaking,
                            target = m.seconds,
                            goal = m.get("goal"),
                            script = source?.body.orEmpty(),
                            source = feedbackChoices[focus],
                            note = if (profile == 11) audience else profiles[profile],
                        )
                        .withValue("count", number.toInt())
                        .withValue("profile", profile)
                        .withValue("difficulty", difficulty)
                val s = base.copy(prompt = m.nextPrompt(base, ""))
                m.work {
                    m.dao.save(s)
                    m.continueRound(s)
                }
            }
        }
    }
    val history = all.filter { it.kind == "simulation" }
    if (history.isNotEmpty())
        Panel {
            Label("Previous sessions")
            history.forEach { s ->
                Text(s.title + "  ·  " + m.date(s))
                Actions {
                    Act(if (s.finished()) "Session summary" else "Resume session") {
                        m.continueRound(s)
                    }
                    Delete(m, s)
                }
            }
        }
}

@Composable
fun Simulation(m: Model, s: Entry, all: List<Entry>) {
    val act = LocalActivity.current as MainActivity
    val responses =
        all.filter { it.session == s.session && it.kind in listOf("take", "answer") }
            .sortedBy { it.turn }
    val done = responses.filter { it.turn < s.turn }
    val pending = responses.firstOrNull { it.turn == s.turn }
    val number = s.limit()
    val accent = MaterialTheme.colorScheme.primary
    Title(if (s.finished()) "Session summary" else "Audience questions")
    Text(
        m.t(s.note) +
            "  ·  " +
            m.t(levelsOfDifficulty[s.info().optInt("difficulty").coerceIn(0, 2)]) +
            "  ·  " +
            s.lang
    )
    LinearProgressIndicator(
        progress = { s.turn.toFloat() / number },
        modifier = Modifier.fillMaxWidth(),
    )
    Stat("Answered", m.num(done.size) + " / " + m.num(number))
    Split(
        {
            if (!s.finished())
                key(s.turn) {
                    Panel {
                        Label("Local questions based on your practice mode.")
                        Label(
                            tr(if (s.turn == 1) "Follow-up" else "Question") +
                                "  " +
                                m.num(s.turn + 1)
                        )
                        Title(s.prompt)
                        Actions {
                            Act("Read aloud") { act.say(s.prompt) }
                            if (pending == null) Act("Record", true, click = LocalRecordAction.current)
                        }
                        if (pending == null) {
                            Field("Your answer", m.answer, 4) { m.answer = it }
                            Act("Review answer", true, m.answer.isNotBlank() && !m.busy) {
                                val e =
                                    Entry(
                                        kind = "answer",
                                        session = s.session,
                                        turn = s.turn,
                                        mode = s.mode,
                                        lang = s.lang,
                                        goal = s.goal,
                                        title = s.title,
                                        prompt = s.prompt,
                                        script = s.script,
                                        body = m.answer,
                                        source = "manual",
                                    )
                                m.work { m.dao.save(e) }
                            }
                        } else {
                            var text by
                                rememberSaveable(pending.id, pending.body) {
                                    mutableStateOf(pending.body)
                                }
                            if (pending.kind == "take") Act("Review transcript") { m.edit(pending) }
                            Field("Your answer", text, 4) { text = it }
                            val reviewed = pending.changedText(text)
                            Text(tr("Review your answer before confirming."))
                            if (text.isNotBlank()) Feedback(m, reviewed, s.source)
                            Actions {
                                Act("Confirm answer", true, text.isNotBlank() && !m.busy) {
                                    m.confirmRound(s, reviewed)
                                }
                                Act("Try again", enabled = !m.busy) {
                                    m.work {
                                        if (pending.kind == "take")
                                            m.dao.save(pending.copy(session = "", turn = 0))
                                        else m.dao.remove(pending)
                                        m.answer = ""
                                    }
                                }
                            }
                        }
                    }
                }
            else
                Panel {
                    Title(s.title)
                    Stat("Total time", m.clock(done.sumOf { it.duration }))
                    Stat("Words", m.num(done.sumOf { tokens(it.body, it.lang).size }))
                    Text(s.goal)
                    Act("Reports", true, done.isNotEmpty()) { m.reports(done, 9) }
                }
            Actions {
                Act("Previous sessions") {
                    m.simulation = null
                    m.answer = ""
                }
                if (!s.finished() && pending == null && done.isNotEmpty())
                    Act("Finish session") {
                        val end = s.copy(confirmed = true)
                        m.work {
                            m.dao.save(end)
                            m.simulation = end
                        }
                    }
            }
        },
        {
            if (done.isNotEmpty()) {
                Label("Answer history")
                done.reversed().forEach { e ->
                    Panel {
                        Text(m.num(e.turn + 1) + "  ·  " + e.prompt, color = accent)
                        Text(e.body)
                        Feedback(m, e, s.source)
                        if (e.kind == "take") Act("Play") { m.edit(e) }
                    }
                }
            } else
                Panel {
                    Label("Your objective")
                    Text(s.goal.ifBlank { m.t(m.modes.getJSONObject(s.mode).getString("guide")) })
                    Stat("Target", m.clock(s.target * 1000L))
                    if (s.script.isNotBlank()) {
                        Label("Script")
                        Text(s.script)
                    }
                }
        },
    )
}

@Composable
fun CoveragePanel(m: Model, e: Entry) {
    if (e.script.isBlank() || e.body.isBlank()) return
    var visible by rememberSaveable(e.id) { mutableStateOf(false) }
    Act("Review coverage", visible) { visible = !visible }
    if (!visible) return
    val c = remember(e.body, e.script) { coverage(e.script, e.body, e.lang) }
    Text(tr("Coverage is an estimate."))
    Text(tr("Local feedback based on word matches. Check paraphrases yourself."))
    val checked = e.value("checks").split(",").mapNotNull { it.toIntOrNull() }.toSet()
    c.points.forEachIndexed { i, p ->
        Label(p.status)
        Text(p.text)
        Act(if (i in checked) "Confirmed" else "Confirm", i in checked) {
            val next = if (i in checked) checked - i else checked + i
            m.draft = e.withValue("checks", next.joinToString(","))
        }
    }
    if (c.extra.isNotEmpty()) {
        Label("Additional words")
        Text(c.extra.joinToString(" · "))
    }
}
