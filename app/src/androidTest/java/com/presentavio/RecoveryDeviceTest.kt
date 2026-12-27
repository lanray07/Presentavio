package com.presentavio

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class RecoveryDeviceTest {
    @Test
    fun orphanSurvivesRestartOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val id = UUID.randomUUID().toString()
        val file = File(context.filesDir, "$id.wav")
        check(file.createNewFile())
        val pending = Entry(id=id, kind="take", title="Lost rehearsal", script="Our town", session="group", turn=2, lang="de-DE", target=95)
        writeSession(file, pending)
        var cleanup: Records? = null
        try {
            RandomAccessFile(file, "rw").use { out ->
                out.write(header(0))
                out.setLength(44 + 1500L * FRAME_BYTES + 197)
                out.checkpoint(750)
            }
            repeat(2) {
                ActivityScenario.launch(MainActivity::class.java).use { activity ->
                    lateinit var model: Model
                    activity.onActivity { model = it.m }
                    cleanup = model.dao
                    val take = runBlocking {
                        withTimeout(30000) {
                            model.entries
                                .first { list -> list.any { it.id == id } }
                                .single { it.id == id }
                        }
                    }
                    assertEquals(30000L, take.duration)
                    assertEquals(pending.title, take.title)
                    assertEquals(pending.script, take.script)
                    assertEquals(pending.session, take.session)
                    assertEquals(pending.turn, take.turn)
                    assertEquals(pending.lang, take.lang)
                    assertEquals(pending.target, take.target)
                    assertEquals(1500, take.levels.size)
                    assertEquals(960044L, file.length())
                    val data = ByteArray(44)
                    file.inputStream().use { stream ->
                        java.io.DataInputStream(stream).readFully(data)
                    }
                    assertArrayEquals(header(960000), data)
                }
            }
        } finally {
            sessionFile(file).delete()
            file.delete()
            runBlocking { cleanup?.remove(Entry(id = id)) }
        }
    }
}
