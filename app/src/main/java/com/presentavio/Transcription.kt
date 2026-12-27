package com.presentavio

import java.io.File
import java.io.InputStream
import kotlinx.coroutines.*

data class Utterance(
    val text: String,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val confidence: Float? = null,
)

data class SpeechResult(
    val model: String,
    val version: String,
    val language: String,
    val segments: List<Utterance>,
)

sealed interface Processing {
    data object Waiting : Processing

    data class Complete(val result: SpeechResult) : Processing

    data class Unsupported(val language: String) : Processing

    data class Error(val cause: Exception) : Processing
}

fun interface Transcriber {
    suspend fun process(wav: File, language: String): Processing
}

// File adapters cannot activate the microphone.
class TextImport(private val source: () -> InputStream) : Transcriber {
    override suspend fun process(wav: File, language: String): Processing =
        withContext(Dispatchers.IO) {
            try {
                val text = source().use { readText(it) }
                ensureActive()
                Processing.Complete(
                    SpeechResult("Imported text", "1", language, listOf(Utterance(text)))
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Processing.Error(e)
            }
        }
}
