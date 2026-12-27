package com.presentavio

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import java.io.*
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class AdvancedTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    val m
        get() = rule.activity.m

    @Before
    fun setup() {
        rule.waitUntil(30000) { m.screen != "" }
        rule.runOnIdle {
            m.put("ui", "en-GB")
            m.put("speech", "en-GB")
            m.choose(2)
            m.selected = null
            m.simulation = null
        }
    }

    fun click(s: String) {
        rule.onAllNodesWithText(s).onFirst().performScrollTo().performClick()
    }

    @Test
    fun plannerAndGoals() {
        rule.runOnIdle {
            m.choose(0)
            m.newPlan()
        }
        rule.onNodeWithText("Job title").assertExists()
        val plan = m.planner
        assertEquals(4, plan.parts().size)
        rule.runOnIdle {
            m.planner = plan.withParts(plan.parts().mapIndexed { i, p -> p.copy(text = "Part $i") })
        }
        click("Move down")
        assertEquals("Part 1", m.planner.parts().first().text)
        click("Add section")
        assertEquals(5, m.planner.parts().size)
        click("Start practice")
        rule.waitForIdle()
        assertEquals(m.planner.body, m.selected?.body)
        rule.runOnIdle { m.open("Practice plans") }
        click("New goal")
        rule.onNodeWithText("Save goal").assertIsNotEnabled()
        val index =
            TextIndex(listOf(plan.withValue("tags", "GARDEN").withValue("fav", "1"))) {
                "Interview"
            }
        assertEquals(1, index.find("garden", "Favourites").size)
        assertEquals(0, index.find("garden", "Business presentation").size)
        val goal =
            Entry(kind = "goal", mode = 0, target = 60, source = "Duration")
                .withValue("start", LocalDate.now().toString())
        val take = Entry(kind = "take", mode = 0, duration = 30000)
        assertEquals(
            1,
            progressFor(goal, listOf(take, take.copy(duration = 100000), take.copy(mode = 1))),
        )
    }

    @Test
    fun typedRound() {
        rule.runOnIdle { m.open("Audience") }
        click("Start simulation")
        rule.waitUntil(15000) { m.simulation != null }
        val group = m.simulation!!.session
        try {
            repeat(3) { i ->
                rule.runOnIdle { m.answer = "We planted ${i+3} trees in our community garden." }
                click("Review answer")
                rule.waitUntil(12000) {
                    m.entries.value.any {
                        it.session == group && it.turn == i && it.kind == "answer"
                    }
                }
                click("Confirm answer")
                rule.waitUntil(12000) { m.simulation!!.turn == i + 1 }
                if (i == 0) assertTrue(m.simulation!!.prompt.contains("3 trees"))
            }
            rule.onNodeWithText("Session summary").assertExists()
            val rows = runBlocking { m.dao.all().first() }.filter { it.session == group }
            assertEquals(3, rows.count { it.kind == "answer" && it.confirmed })
            val session = rows.single { it.kind == "simulation" }
            assertTrue(session.finished())
            rule.runOnIdle { m.continueRound(session) }
            rule.onNodeWithText("Answer history").assertExists()
        } finally {
            runBlocking {
                m.dao.all().first().filter { it.session == group }.forEach { m.dao.remove(it) }
            }
        }
    }

    @Test
    fun backupLinks() {
        val sim = Entry(kind = "simulation", session = "group", turn = 1).withValue("count", 4)
        val answer =
            Entry(kind = "answer", session = "group", turn = 0, body = "test", confirmed = true)
        val template =
            Entry(kind = "template")
                .withParts(listOf(Part("intro", "abc", note = "notes", seconds = 17)))
        val buf = ByteArrayOutputStream()
        m.backup(listOf(sim, answer, template), "long enough password", buf)
        runBlocking {
            val previous = m.dao.all().first().map { it.id }
            m.restore("long enough password", buf.toByteArray().inputStream())
            val copy = m.dao.all().first().filter { it.id !in previous }
            try {
                val s = copy.single { it.kind == "simulation" }
                assertNotEquals(sim.session, s.session)
                assertEquals(4, s.limit())
                assertEquals(s.session, copy.single { it.kind == "answer" }.session)
                assertEquals(template.parts(), copy.single { it.kind == "template" }.parts())
            } finally {
                copy.forEach { m.dao.remove(it) }
            }
        }
    }

    @Test
    fun reports() {
        val ctx = InstrumentationRegistry.getInstrumentation()
        val dir = File(m.app.filesDir, "examples").apply { mkdirs() }
        val take =
            Entry(
                kind = "take",
                mode = 0,
                title = "SECRET_TITLE",
                goal = "SECRET_GOAL",
                note = "SECRET_NOTE",
                prompt = "SECRET_QUESTION",
                script = "SECRET_SCRIPT",
                body = "SECRET_BODY",
            )
        val audio = m.file(take)
        ctx.context.assets.open("sample.wav").use { src ->
            audio.outputStream().use { src.copyTo(it) }
        }
        try {
            val hidden = recover(audio, take)
            val e =
                hidden.copy(
                    body =
                        "Today I want to tell you about our community garden. We started with one empty plot. Um, we asked our neighbours to join us. Now we share seeds, stories and a place to meet.",
                    target = 20,
                    pace = 125,
                )
            val goal =
                Entry(kind = "goal", mode = 0, source = "Sessions")
                    .withValue("start", LocalDate.now().toString())
                    .withValue("count", 3)
                    .withValue("state", "In progress")
            reportNames.indices.forEach { i ->
                val items =
                    when (i) {
                        7 -> listOf(goal)
                        5,
                        6 ->
                            listOf(
                                e,
                                e.copy(
                                    id = Entry().id,
                                    body = e.body.replace("Um, ", ""),
                                    source = "manual",
                                ),
                            )
                        9 ->
                            listOf(
                                e.copy(
                                    kind = "answer",
                                    duration = 0,
                                    levels = byteArrayOf(),
                                    confirmed = true,
                                )
                            )
                        else -> listOf(e)
                    }
                val sheet = m.sheet(items, i, history = listOf(e))
                assertFalse(sheet.rows.toString().contains("SECRET"))
                assertFalse(
                    m.sheet(if (i == 7) listOf(goal) else listOf(hidden), i)
                        .rows
                        .toString()
                        .contains("SECRET")
                )
                val file = File(dir, "report-${i+1}.pdf")
                file.outputStream().use { m.writePdf(sheet, it) }
                PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
                    .use { assertTrue(it.pageCount > 0) }
                File(dir, "report-${i+1}.csv").outputStream().use { sheet.writeText(it, true) }
                File(dir, "report-${i+1}.txt").outputStream().use { sheet.writeText(it, false) }
            }
            val long = hidden.copy(body = "A long section of rehearsal text. ".repeat(240))
            val sheet = m.sheet(listOf(long), 0, setOf(0))
            assertTrue(sheet.rows.any { it.value == long.body })
            assertFalse(sheet.rows.toString().contains("SECRET"))
            val file = File(m.app.cacheDir, "qa-long.pdf")
            file.outputStream().use { m.writePdf(sheet, it) }
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use {
                assertTrue(it.pageCount >= 3)
            }
            file.delete()
        } finally {
            audio.delete()
        }
    }
    @Test fun recordedRound(){
        require(android.os.Build.MODEL.contains("sdk",true))
        require(InstrumentationRegistry.getArguments().getString("mutedEmulator")=="yes")
        rule.runOnIdle{m.open("Audience")}
        click("Start simulation")
        rule.waitUntil(15000){m.simulation!=null}
        val group=m.simulation!!.session
        try{
            click("Record")
            rule.waitUntil(15000){(m.capture?.meter?.value?.first?:0)>450}
            click("Finish and save")
            rule.waitUntil(15000){m.screen=="Review"&&m.capture==null}
            val e=m.draft
            assertEquals(group,e.session)
            assertTrue(m.file(e).exists())
            rule.runOnIdle{m.draft=e.changedText("We shared the tools with four neighbours.")}
            click("Return to simulation")
            rule.waitUntil(15000){m.screen=="Audience"&&m.entries.value.any{it.id==e.id&&it.body.contains("tools")}}
            click("Confirm answer")
            rule.waitUntil(15000){m.simulation!!.turn==1}
            val linked=runBlocking{m.dao.all().first().single{it.id==e.id}}
            assertTrue(linked.confirmed)
            assertEquals(group,linked.session)
        }finally{
            runBlocking{m.dao.all().first().filter{it.session==group}.forEach{m.dao.remove(it);m.file(it).delete()}}
        }
    }

}
