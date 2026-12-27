package com.presentavio

import java.time.LocalDate
import org.json.JSONObject

val structures =
    listOf(
        listOf("Situation", "Task", "Action", "Result"),
        listOf("Decision", "Evidence", "Cost and risk", "Next steps"),
        listOf("Opening", "Key message", "Example", "Closing statement"),
        listOf("Research question", "Method", "Findings", "Limitations"),
        listOf(
            "Discovery question",
            "Customer need",
            "Demonstration",
            "Objection",
            "Call to action",
        ),
        listOf("Welcome the guests", "Personal memory", "Thank you", "Toast"),
        listOf("Opening hook", "Show one step", "Example", "Call to action"),
        listOf("Position", "Reason", "Example", "Conclusion"),
        listOf(
            "Guest introduction",
            "Interview question",
            "Transition",
            "Sponsor message",
            "Closing",
        ),
        listOf("Introduction", "Main objective", "Talking points", "Summary"),
    )
val profiles =
    listOf(
        "Hiring manager",
        "Business executive",
        "Investor",
        "Customer",
        "Academic examiner",
        "Conference attendee",
        "Teacher",
        "Podcast interviewer",
        "General audience",
        "Supportive listener",
        "Sceptical listener",
        "Custom audience",
    )
val profilePrompts =
    listOf(
        "What would you do differently in this role?",
        "Which decision do you need from us?",
        "What makes this worth the risk?",
        "How would this change my day?",
        "Which finding is hardest to explain?",
        "How could we apply this idea elsewhere?",
        "How would you teach this to a beginner?",
        "Can you describe a moment when this happened?",
        "What is the key takeaway?",
        "What helped you make progress?",
        "Which assumption would you challenge?",
        "What is another way to explain this?",
    )
val levelsOfDifficulty = listOf("Guided", "Standard", "Challenging")
val challenges =
    listOf(
        "Give one concrete example.",
        "Which detail matters most to your audience?",
        "What is the strongest counterargument?",
        "What is the first step?",
        "What is another way to explain this?",
        "What would happen if you did nothing?",
        "Which part is still uncertain?",
        "What evidence would change your mind?",
    )
val planStates = listOf("Planned", "In progress", "Completed", "Paused", "Archived")
val feedbackChoices = listOf("Structure", "Timing", "Specificity")
val topicGroups = listOf(listOf(3, 6, 8), listOf(0, 4, 7, 9), listOf(1, 2, 5))

fun Entry.info() = runCatching { JSONObject(meta) }.getOrElse { JSONObject() }

fun Entry.value(key: String) = info().optString(key, "")

fun Entry.withValue(key: String, v: Any) = copy(meta = info().put(key, v).toString())

fun Entry.limit() = info().optInt("count", 3).coerceIn(1, 10)

fun Entry.finished() = confirmed || turn >= limit()

data class Part(
    val title: String,
    val text: String = "",
    val points: String = "",
    val note: String = "",
    val seconds: Int = 0,
    val done: Boolean = false,
)

fun List<Part>.script() =
    joinToString("\n\n") { part ->
            listOf(part.text, part.points).filter { it.isNotBlank() }.joinToString("\n")
        }
        .trim()

fun List<Part>.reorder(index: Int, to: Int): List<Part> {
    if (index !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(index)) }
}

fun Entry.withParts(parts: List<Part>): Entry {
    val data = org.json.JSONArray()
    parts.forEach {
        data.put(
            JSONObject()
                .put("title", it.title)
                .put("text", it.text)
                .put("points", it.points)
                .put("note", it.note)
                .put("seconds", it.seconds)
                .put("done", it.done)
        )
    }
    return withValue("parts", data).copy(body = parts.script(), target = parts.sumOf { it.seconds })
}

fun Entry.parts(): List<Part> {
    val data = info().optJSONArray("parts") ?: return emptyList()
    return List(minOf(data.length(), 24)) { i ->
        val p = data.optJSONObject(i) ?: JSONObject()
        Part(
            p.optString("title"),
            p.optString("text"),
            p.optString("points"),
            p.optString("note"),
            p.optInt("seconds").coerceIn(0, 7200),
            p.optBoolean("done"),
        )
    }
}

fun distribute(mode: Int, seconds: Int, translate: (String) -> String): List<Part> {
    val names = structures[mode]
    return names.mapIndexed { i, k ->
        Part(translate(k), seconds = seconds / names.size + if (i < seconds % names.size) 1 else 0)
    }
}

fun questionAt(
    index: Int,
    profile: Int,
    difficulty: Int,
    modeQuestions: List<String>,
    custom: List<String>,
    answer: String,
    lang: String,
    t: (String) -> String,
): String {
    val difficultyKey = challenges[difficulty.coerceIn(0, 2)]
    val pool =
        (custom.filter { it.isNotBlank() }.map { it.trim() } +
                listOf(t(profilePrompts[profile.coerceIn(profiles.indices)]), t(difficultyKey)) +
                modeQuestions.map(t) +
                challenges.drop(3).map(t) +
                listOf(t("What is the main point?")))
            .distinct()
    if (index == 1 && answer.isNotBlank())
        return followUp(answer, lang, t) + "\n" + t(difficultyKey)
    val slot = if (index > 1) index - 1 else index
    val prompt = pool[slot % pool.size]
    return if (index == 0 && difficulty == 2) prompt + "\n" + t("Which part is still uncertain?")
    else prompt
}

data class PointMatch(val text: String, val status: String, val index: Int)

data class Coverage(val points: List<PointMatch>, val extra: List<String>)

fun coverage(script: String, body: String, lang: String): Coverage {
    val words = tokens(body, lang)
    val positions = words.indices.groupBy { words[it] }
    val reference = tokens(script, lang).toSet()
    var last = -1
    val points =
        script
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(80)
            .map { line ->
                val q = tokens(line, lang).take(48)
                val starts = q.firstOrNull()?.let { positions[it] }.orEmpty()
                val exact =
                    starts.firstOrNull { i ->
                        i + q.size <= words.size && words.subList(i, i + q.size) == q
                    }
                val candidates =
                    q.flatMapIndexed { i, s ->
                            positions[s].orEmpty().take(12).map { (it - i).coerceAtLeast(0) }
                        }
                        .distinct()
                val match =
                    exact
                        ?: candidates.firstOrNull { i ->
                            q.size >= 3 &&
                                q.indices.count { j -> words.getOrNull(i + j) == q[j] } * 3 >=
                                    q.size * 2
                        }
                val status =
                    when {
                        match == null -> "Check this point"
                        match < last -> "Different order"
                        exact == null || tokens(line, lang).size > q.size -> "Possible match"
                        else -> "Exact match"
                    }
                if (match != null) last = maxOf(last, match)
                PointMatch(line, status, match ?: -1)
            }
            .toList()
    return Coverage(points, words.distinct().filter { it !in reference }.take(16))
}

fun sharedTerms(e: Entry): List<String> {
    val terms = tokens(e.prompt + " " + e.goal, e.lang).filter { it.length >= 3 }.toSet()
    return tokens(e.body, e.lang).distinct().filter { it in terms }.take(10)
}

fun suggestions(e: Entry, focus: String): List<String> = buildList {
    if (e.body.isNotBlank()) {
        if (sharedTerms(e).isEmpty()) add("Check the question against your first sentence.")
        if (focus != "Timing")
            add(
                if (e.body.any { it.isDigit() }) "Explain what your example demonstrates."
                else "Name a specific action or example."
            )
        if (focus == "Structure") add("Check that your closing returns to your main point.")
    }
    if (e.duration > 0 && e.target > 0 && e.duration > e.target * 1000L)
        add("Try shortening one section.")
    if (isEmpty()) add("Review the recording against your objective.")
}

fun goalDates(start: String, end: String) =
    runCatching {
            val a = LocalDate.parse(start)
            end.isBlank() || !LocalDate.parse(end).isBefore(a)
        }
        .getOrDefault(false)

fun progressFor(goal: Entry, items: List<Entry>): Int {
    val zone = java.time.ZoneId.systemDefault()
    val start = goal.value("start")
    val end = goal.value("end")
    if (!goalDates(start, end)) return 0
    val low = LocalDate.parse(start).atStartOfDay(zone).toInstant().toEpochMilli()
    val high =
        if (end.isBlank()) Long.MAX_VALUE
        else LocalDate.parse(end).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return items.count {
        it.kind == "take" &&
            it.mode == goal.mode &&
            it.created in low until high &&
            when (goal.source) {
                "Duration" -> it.duration in 1..goal.target * 1000L
                "Words per minute" ->
                    Metrics(it).wpm?.let { w -> kotlin.math.abs(w - goal.pace) <= 5 } == true
                "Audience questions" -> it.session.isNotBlank() && it.confirmed
                else -> true
            }
    }
}
