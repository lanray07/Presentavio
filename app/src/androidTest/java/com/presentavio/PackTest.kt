package com.presentavio

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PackTest {
    @Test
    fun importAndOpen() =
        runBlocking<Unit> {
            val inst = InstrumentationRegistry.getInstrumentation()
            val code = requireNotNull(InstrumentationRegistry.getArguments().getString("pack"))
            require(android.os.Build.MODEL.contains("sdk", true) && code != "en")
            val engine = OfflineSpeech(inst.targetContext)
            val pack = requireNotNull(engine.pack(code))
            require(!engine.installed(pack))
            val archive = File(inst.targetContext.cacheDir, "qa-pack.zip")
            try {
                assertTrue(
                    runCatching { engine.install(pack) { byteArrayOf(1, 2).inputStream() } }
                        .isFailure
                )
                assertFalse(engine.installed(pack))
                engine.install(pack) { archive.inputStream() }
                assertTrue(engine.installed(pack))
                val channel = Channel<ShortArray>(25)
                repeat(25) { channel.trySend(ShortArray(320)).getOrThrow() }
                channel.close()
                engine.follow(pack, channel) { _, _ -> fail("Unexpected speech during silence") }
                Log.i("PresentavioASR", "Opened and decoded silence with " + pack.id)
            } finally {
                archive.delete()
                if (engine.installed(pack)) engine.remove(pack)
            }
            assertFalse(engine.installed(pack))
        }
}
