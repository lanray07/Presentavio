package com.presentavio

import android.app.Application
import android.content.Context
import androidx.compose.runtime.*
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.*
import androidx.room.withTransaction
import java.io.File
import java.util.Locale
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.*

val Context.settings by preferencesDataStore("settings")
const val errorText = "Could not complete this action. Check storage, permissions and file format."
val tabs = listOf("Home", "Practise", "Scripts", "Insights", "More")

fun Application.asset(name: String) = assets.open(name).bufferedReader().use { it.readText() }

class Model(val app: Application) : AndroidViewModel(app) {
    private val owner = app as PresentavioApp
    val db
        get() = owner.studio

    val dao
        get() = db.records()

    var libraryReady by mutableStateOf(false)
        private set

    private val settingsLoaded = CompletableDeferred<Unit>()
    private val recovered = CompletableDeferred<Unit>()

    suspend fun awaitSettings() = settingsLoaded.await()

    val entries =
        flow {
            val records = dao
            // Open and migrate Room on IO while preferences and assets load. Do
            // not publish any records until interrupted files are reconciled.
            db.openHelper.writableDatabase
            // The first published library must include recovered takes before checking quotas.
            recovered.await()
            emitAll(records.all())
        }
            .flowOn(Dispatchers.IO)
            .onEach { libraryReady = true }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val store
        get() = owner.billing

    val speech by lazy { OfflineSpeech(app) }
    var packRevision by mutableIntStateOf(0)
    var match by mutableIntStateOf(-1)
    var preparingReader by mutableStateOf(false)
    var alignment by mutableStateOf<ScriptAlignment?>(null)
    var recognition by mutableStateOf<Job?>(null)

    fun transcribe(take: Entry) {
        if (recognition != null || capture != null) return
        progress = 0
        recognition =
            viewModelScope.launch {
                try {
                    val result =
                        speech.process(file(take), take.lang) { n ->
                            if (n != progress) progress = n
                        }
                    when (result) {
                        is Processing.Complete -> {
                            if (
                                draft.id == take.id &&
                                    screen == "Review" &&
                                    draft.body == take.body &&
                                    draft.original == take.original
                            ) {
                                val updated = result.result.applyTo(draft)
                                draft = updated
                                dao.save(updated)
                            }
                        }
                        else -> message = "Automatic transcription is unavailable."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = errorText
                } finally {
                    recognition = null
                    packRevision++
                }
            }
    }

    fun followReady(): Boolean {
        val p = speech.pack(speaking) ?: return false
        return p.code == "en" || speech.installed(p)
    }

    val modes
        get() = owner.modes

    val langs
        get() = owner.languages

    val device = Locale.getDefault()
    val defaultLang by lazy {
        langs.firstOrNull { it == device.toLanguageTag() }
            ?: langs.firstOrNull { it.substringBefore('-') == device.language }
            ?: "en-GB"
    }
    var prefs by mutableStateOf(emptyPreferences())

    fun get(k: String, f: String = "") = prefs[stringPreferencesKey(k)] ?: f

    fun put(k: String, v: String) {
        prefs = prefs.toMutablePreferences().apply { this[stringPreferencesKey(k)] = v }
        viewModelScope.launch { app.settings.edit { it[stringPreferencesKey(k)] = v } }
    }

    val locale by derivedStateOf { Locale.forLanguageTag(get("ui", defaultLang)) }

    val speaking
        get() = get("speech", defaultLang)

    val translations
        get() = owner.translations

    private val regional = setOf("en-US", "en-AU", "es-419", "fr-CA", "pt-BR")

    fun t(key: String, language: Locale = locale): String {
        val code =
            language.toLanguageTag().takeIf {
                it in regional
            } ?: language.language.let { if (it == "in") "id" else it }
        return translations
            .getOrPut(code) {
                runCatching { JSONObject(app.asset(code + ".json")) }.getOrDefault(JSONObject())
            }
            .optString(key, key)
    }

    var screen by mutableStateOf("")
    var previous = "Home"
    var draft by mutableStateOf(Entry())
    var selected by mutableStateOf<Entry?>(null)
    var mode by mutableIntStateOf(2)
    var task by mutableIntStateOf(0)
    var simulation by mutableStateOf<Entry?>(null)
    var planner by mutableStateOf(Entry())
    var reporting by mutableStateOf(emptyList<Entry>())
    var reportType by mutableIntStateOf(0)
    var question by mutableIntStateOf(0)
    var answer by mutableStateOf("")
    var prior by mutableStateOf("")
    var capture by mutableStateOf<Capture?>(null)
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
    var progress by mutableIntStateOf(0)
    var running by mutableStateOf(false)
    val pro
        get() = store.premium

    val detail
        get() = modes.getJSONObject(mode)

    val title
        get() = t(detail.getString("name"))

    val exercise
        get() =
            get("role" + mode).let { role ->
                val taskText =
                    t(detail.getJSONArray("tasks").getString(task), Locale.forLanguageTag(speaking))
                if (role.isBlank()) taskText else if (mode == 9) role else role + " · " + taskText
            }

    val seconds
        get() = get("target").toIntOrNull() ?: detail.getInt("seconds")

    val prompt
        get() =
            when (question) {
                0 -> exercise
                1,
                2 ->
                    t(
                        detail.getJSONArray("questions").getString(question - 1),
                        Locale.forLanguageTag(speaking),
                    )
                else -> followUp(prior, speaking) { t(it, Locale.forLanguageTag(speaking)) }
            }

    fun file(e: Entry) = File(app.filesDir, e.id + ".wav")

    fun open(s: String) {
        if (screen == "Review") recognition?.cancel()
        previous = screen
        screen = s
        running = false
    }

    fun edit(e: Entry) {
        draft = e
        open(if (e.kind == "take") "Review" else "Edit")
    }

    fun work(block: suspend () -> Unit) {
        viewModelScope.launch {
            busy = true
            try {
                block()
            } catch (x: Exception) {
                message = errorText
            } finally {
                busy = false
            }
        }
    }

    fun save(e: Entry, next: String) {
        work {
            dao.save(e.copy(updated = System.currentTimeMillis()))
            open(next)
        }
    }

    fun delete(e: Entry) {
        work {
            if (e.kind == "simulation") {
                db.withTransaction {
                    dao.all()
                        .first()
                        .filter { it.session == e.session && it.id != e.id }
                        .forEach {
                            if (it.kind == "take") dao.save(it.copy(session = "", turn = 0))
                            else dao.remove(it)
                        }
                    dao.remove(e)
                }
                simulation = null
                open("Audience")
                return@work
            }
            if (file(e).exists()) check(file(e).delete())
            dao.remove(e)
            if (selected?.id == e.id) selected = null
            open(
                when (e.kind) {
                    "take" -> "Insights"
                    "goal" -> "Practice plans"
                    "answer" -> "Audience"
                    else -> "Scripts"
                }
            )
        }
    }

    var allowCapture = false

    fun start() {
        if (capture != null || busy || recognition != null) return
        if (!libraryReady) {
            // Do not lose a record tap or evaluate the free quota against a loading library.
            val route = screen
            work {
                withTimeout(15000) { snapshotFlow { libraryReady }.first { it } }
                busy = false
                if (screen == route && allowCapture) start()
            }
            return
        }
        if (mode > 2 && !pro) {
            open("Premium")
            return
        }
        if (!pro && entries.value.count { it.kind == "take" } >= 5) {
            open("Premium")
            return
        }
        val round = simulation.takeIf { screen == "Audience" }
        if (
            screen == "Audience" &&
                (round == null ||
                    round.finished() ||
                    entries.value.any {
                        it.session == round.session &&
                            it.turn == round.turn &&
                            it.kind in listOf("take", "answer")
                    })
        )
            return
        val e =
            Entry(
                kind = "take",
                session = round?.session.orEmpty(),
                turn = round?.turn ?: 0,
                mode = mode,
                title = round?.title ?: selected?.title ?: title,
                lang = round?.lang ?: speaking,
                goal = round?.goal ?: get("goal"),
                pace = get("pace").toIntOrNull() ?: 0,
                target = round?.target ?: seconds,
                script = round?.script ?: selected?.body.orEmpty(),
                prompt = round?.prompt ?: selected?.prompt?.takeIf { it.isNotBlank() } ?: exercise,
                dictionary = get("dict" + speaking),
                threshold = get("threshold").toIntOrNull() ?: 400,
                gap = get("gap").toIntOrNull() ?: 500,
            )
        val follow =
            screen == "Teleprompter" &&
                e.script.isNotBlank() &&
                get("follow") == "1" &&
                followReady()
        val frames = if (follow) kotlinx.coroutines.channels.Channel<ShortArray>(150) else null
        match = -1
        val aligner = if (follow) ScriptAlignment(e.script, e.lang) else null
        alignment = aligner
        val c =
            Capture(
                app,
                file(e),
                frames?.let { queue ->
                    { frame ->
                        if (queue.trySend(frame).isFailure) {
                            while (queue.tryReceive().isSuccess) {}
                            queue.trySend(shortArrayOf())
                        }
                    }
                },
            )
        val ready = CompletableDeferred<Boolean>()
        preparingReader = follow
        if (follow) running = false
        val listener =
            if (frames != null && aligner != null)
                viewModelScope.launch {
                    try {
                        speech.follow(speech.pack(e.lang)!!, frames, { ready.complete(true) }) {
                            hypothesis,
                            confidence ->
                            if (!c.paused && !c.stop && alignment === aligner)
                                aligner.advance(hypothesis, confidence)?.let { match = it }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message = "Automatic transcription is unavailable."
                    } catch (e: LinkageError) {
                        message = "Automatic transcription is unavailable."
                    } finally {
                        ready.complete(false)
                        if (alignment === aligner) alignment = null
                        packRevision++
                    }
                }
            else null
        capture = c
        viewModelScope.launch {
            try {
                if (follow) {
                    while (!ready.isCompleted && !c.stop) delay(50)
                    if (c.stop || !ready.await()) return@launch
                    preparingReader = false
                }
                var interrupted = false
                var lowSpace = false
                val result =
                    withContext(Dispatchers.IO) {
                        try {
                            writeSession(file(e), e)
                            c.run(e)
                        } catch (failure: Exception) {
                            interrupted = true
                            lowSpace = failure is RecordingSpaceException
                            if (c.discard || !file(e).exists()) null
                            else runCatching { recover(file(e), e) }.getOrNull()
                        }
                    }
                if (!c.discard) {
                    if (result == null) {
                        if (file(e).length() < 684) file(e).delete()
                        message =
                            if (lowSpace) "Limited by device storage."
                            else if (file(e).exists()) errorText
                            else "Microphone unavailable. Check permission and try again."
                    } else {
                        dao.save(result)
                        withContext(Dispatchers.IO) { sessionFile(file(e)).delete() }
                        edit(result)
                        if (interrupted || c.interrupted)
                            message = "Recording interrupted. Check the recovered audio."
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // A failed database insert must leave the WAV available for startup recovery.
                message = errorText
            } finally {
                preparingReader = false
                frames?.cancel()
                listener?.cancel()
                alignment = null
                match = -1
                withContext(NonCancellable + Dispatchers.IO) {
                    if (c.discard) file(e).delete()
                    if (!file(e).exists()) sessionFile(file(e)).delete()
                }
                capture = null
            }
        }
    }

    init {
        viewModelScope.launch {
            val candidates = async(Dispatchers.IO) {
                modes
                app.filesDir.listFiles().orEmpty().filter {
                    it.extension == "wav" || it.extension == "pending"
                }
            }
            val initial = withContext(Dispatchers.IO) {
                val data = app.settings.data.catch {
                    if (it !is java.io.IOException) throw it
                    emit(emptyPreferences())
                    withContext(Dispatchers.Main) { message = errorText }
                }.first()
                val language = data[stringPreferencesKey("ui")] ?: defaultLang
                t("Home", Locale.forLanguageTag(language))
                data
            }
            val files = candidates.await()
            prefs = initial
            mode = get("mode", "2").toIntOrNull()?.takeIf { it in 0..9 } ?: 2
            screen = if (get("ready") == "1") "Home" else "Welcome"
            settingsLoaded.complete(Unit)
            try {
                if (files.isEmpty()) return@launch
                withContext(Dispatchers.IO) {
                    val ids = dao.recordedIds().toSet()
                    files
                        .filter { it.extension == "pending" }
                        .forEach {
                            if (
                                it.nameWithoutExtension in ids ||
                                    !File(app.filesDir, it.nameWithoutExtension + ".wav").exists()
                            )
                                it.delete()
                        }
                    for (f in files) {
                        if (f.extension != "wav" || f.nameWithoutExtension in ids) continue
                        ensureActive()
                        try {
                            val fallback =
                                Entry(
                                    id = f.nameWithoutExtension,
                                    kind = "take",
                                    title = t("Recovered recording"),
                                    lang = speaking,
                                )
                            val take = recover(f, readSession(f, fallback))
                            dao.save(take)
                            sessionFile(f).delete()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // Preserve unreadable data for retry and keep the rest of the library
                            // usable.
                            withContext(Dispatchers.Main) { message = errorText }
                        }
                    }
                }
            } finally {
                recovered.complete(Unit)
            }
        }
    }

    override fun onCleared() {
        capture?.stop = true
    }
}
