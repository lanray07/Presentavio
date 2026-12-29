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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.*
import java.io.*
import java.security.SecureRandom
import javax.crypto.*
import javax.crypto.spec.*
import kotlin.math.*
import kotlinx.coroutines.*
import org.json.JSONObject

fun readText(input: InputStream): String {
    val bytes = ByteArray(240001)
    var n = 0
    while (n < bytes.size) {
        val r = input.read(bytes, n, bytes.size - n)
        if (r < 0) break
        n += r
    }
    require(n in 1..240000)
    return bytes.decodeToString(0, n, true).removePrefix("\uFEFF").also {
        require(
            it.isNotBlank() &&
                it.length <= 60000 &&
                it.none { c -> c.isISOControl() && !c.isWhitespace() }
        )
    }
}

@Composable
fun Import(m: Model, transcript: Boolean) {
    val launcher =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null)
                m.work {
                    val source = TextImport { m.app.contentResolver.openInputStream(uri)!! }
                    val result =
                        source.process(m.file(m.draft), m.draft.lang) as Processing.Complete
                    val s = result.result.segments.single().text
                    if (transcript)
                        m.draft =
                            if (m.draft.timing.isEmpty())
                                m.draft.changedText(s).copy(original = s, source = "Imported text")
                            else m.draft.changedText(s)
                    else if (m.screen == "Edit")
                        m.draft =
                            m.draft.copy(
                                body = s,
                                meta = m.draft.info().apply { remove("parts") }.toString(),
                            )
                    else m.edit(Entry(body = s))
                }
        }
    Act(if (transcript) "Import transcript" else "Import text") {
        launcher.launch(arrayOf("text/plain", "text/markdown"))
    }
}

fun report(e: Entry, include: Boolean): List<Pair<String, String>> {
    val a = Metrics(e)
    return buildList {
        add("Duration" to ((e.duration / 1000.0).toString() + " s"))
        add("Words" to (a.count?.toString() ?: "—"))
        add("Words per minute" to (a.wpm?.let { "%.1f".format(it) } ?: "—"))
        add("Possible fillers" to (a.fillers?.toString() ?: "—"))
        add("Pauses" to a.pauses.size.toString())
        if (include) add("Transcript" to e.body)
    }
}

fun Model.pdf(e: Entry, include: Boolean, out: OutputStream) =
    writePdf(sheet(listOf(e), 0, if (include) setOf(0) else emptySet()), out)

@Composable
fun Export(m: Model, e: Entry, label: String) {
    val pdf = label == "Export report"
    val csv = label == "Export table"
    val audio = label == "Export audio"
    val ext =
        when {
            pdf -> "pdf"
            csv -> "csv"
            audio -> "wav"
            else -> "txt"
        }
    var show by remember { mutableStateOf(false) }
    var include by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(
            CreateDocument(
                when {
                    pdf -> "application/pdf"
                    csv -> "text/csv"
                    audio -> "audio/wav"
                    else -> "text/plain"
                }
            )
        ) { uri ->
            if (uri != null)
                m.work {
                    withContext(Dispatchers.IO) {
                        m.app.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
                            when {
                                pdf -> m.pdf(e, include, out)
                                csv ->
                                    out.write(
                                        report(e, false)
                                            .joinToString("\r\n") {
                                                "\"" +
                                                    m.t(it.first).replace("\"", "\"\"") +
                                                    "\",\"" +
                                                    it.second +
                                                    "\""
                                            }
                                            .toByteArray()
                                    )
                                audio -> m.file(e).inputStream().use { it.copyTo(out) }
                                else -> out.write(e.body.toByteArray())
                            }
                        }
                    }
                }
        }
    Act(label) {
        if ((pdf || csv) && !m.pro) m.open("Premium")
        else {
            include = false
            show = true
        }
    }
    if (show)
        AlertDialog(
            { show = false },
            title = { Title("Export private data?") },
            text = {
                Column {
                    Text(tr("Anyone with access to the exported file may be able to read it."))
                    if (pdf)
                        Row {
                            Checkbox(include, { include = it })
                            Text(tr("Include transcript"))
                        }
                }
            },
            confirmButton = {
                Act("Confirm") {
                    show = false
                    launcher.launch("Presentavio-" + e.id + ".$ext")
                }
            },
            dismissButton = { Act("Cancel") { show = false } },
        )
}

fun derive(password: String, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(password.toCharArray(), salt, 600000, 256)
    return SecretKeySpec(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,
        "AES",
    )
}

fun cipher(key: SecretKeySpec, iv: ByteArray, index: Int, mode: Int) =
    Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(
            mode,
            key,
            GCMParameterSpec(128, java.nio.ByteBuffer.allocate(12).put(iv).putInt(index).array()),
        )
    }

fun pack(e: Entry) =
    JSONObject()
        .apply {
            put("kind", e.kind)
            put("meta", e.meta)
            put("session", e.session)
            put("turn", e.turn)
            put("confirmed", e.confirmed)
            put("title", e.title)
            put("body", e.body)
            put("note", e.note)
            put("original", e.original)
            put("timing", e.timing)
            put("source", e.source)
            put("created", e.created)
            put("mode", e.mode)
            put("lang", e.lang)
            put("goal", e.goal)
            put("target", e.target)
            put("pace", e.pace)
            put("script", e.script)
            put("marks", e.marks)
            put("dictionary", e.dictionary)
            put("threshold", e.threshold)
            put("gap", e.gap)
            put("prompt", e.prompt)
        }
        .toString()
        .toByteArray()

fun unpack(b: ByteArray) =
    with(JSONObject(b.decodeToString())) {
        Entry(
                kind = getString("kind"),
                meta = optString("meta", ""),
                session = optString("session", ""),
                turn = optInt("turn", 0),
                confirmed = optBoolean("confirmed", false),
                title = getString("title"),
                body = getString("body"),
                note = getString("note"),
                original = getString("original"),
                timing = optString("timing", ""),
                source = getString("source"),
                created = getLong("created"),
                mode = getInt("mode"),
                lang = getString("lang"),
                goal = getString("goal"),
                target = getInt("target"),
                pace = getInt("pace"),
                script = getString("script"),
                marks = getString("marks"),
                dictionary = getString("dictionary"),
                threshold = getInt("threshold"),
                gap = getInt("gap"),
                prompt = getString("prompt"),
            )
            .also {
                require(
                    it.mode in 0..9 &&
                        it.kind in
                            listOf("take", "answer", "script", "simulation", "goal", "template")
                )
            }
    }

fun Model.backup(list: List<Entry>, pass: String, stream: OutputStream) {
    val random = SecureRandom()
    val salt = ByteArray(16).also(random::nextBytes)
    val iv = ByteArray(8).also(random::nextBytes)
    val key = derive(pass, salt)
    val out = DataOutputStream(stream)
    out.writeUTF("PV1")
    out.write(salt)
    out.write(iv)
    var index = 0
    fun send(bytes: ByteArray) {
        val enc = cipher(key, iv, index++, Cipher.ENCRYPT_MODE).doFinal(bytes)
        out.writeInt(enc.size)
        out.write(enc)
    }
    list.forEach { e ->
        send(pack(e))
        if (e.kind == "take")
            file(e).inputStream().use { src ->
                val buf = ByteArray(131072)
                while (true) {
                    val n = src.read(buf)
                    if (n < 0) break
                    send(buf.copyOf(n))
                }
                send(byteArrayOf())
            }
    }
    send(byteArrayOf())
    out.flush()
}

suspend fun Model.restore(pass: String, stream: InputStream) {
    val input = DataInputStream(stream)
    require(input.readUTF() == "PV1")
    val key = derive(pass, ByteArray(16).also(input::readFully))
    val iv = ByteArray(8).also(input::readFully)
    var index = 0
    fun read(): ByteArray {
        val size = input.readInt()
        require(size in 16..3000000)
        return cipher(key, iv, index++, Cipher.DECRYPT_MODE)
            .doFinal(ByteArray(size).also(input::readFully))
    }
    val groups = mutableMapOf<String, String>()
    val records = mutableListOf<Entry>()
    val files = mutableListOf<File>()
    try {
        while (true) {
            val b = read()
            if (b.isEmpty()) break
            var e = unpack(b)
            if (e.session.isNotBlank())
                e =
                    e.copy(
                        session =
                            groups.getOrPut(e.session) { java.util.UUID.randomUUID().toString() }
                    )
            require(e.turn in 0..10 && e.meta.length <= 150000 && e.target in 0..7200)
            if (e.meta.isNotEmpty()) JSONObject(e.meta)
            if (e.kind == "take") {
                val f = File(app.filesDir, e.id + ".pending")
                files.add(f)
                f.outputStream().use { out ->
                    var size = 0
                    while (true) {
                        val data = read()
                        if (data.isEmpty()) break
                        size += data.size
                        require(size <= 230400044 && app.filesDir.availableBytesNow() > 8000000)
                        out.write(data)
                    }
                }
                e = recover(f, e)
            }
            records.add(e)
        }
        require(input.read() == -1)
        files.toList().forEach { f ->
            val dest = File(app.filesDir, f.nameWithoutExtension + ".wav")
            check(f.renameTo(dest))
            files.add(dest)
        }
        dao.save(*records.toTypedArray())
    } catch (x: Exception) {
        files.forEach { it.delete() }
        throw x
    }
}

@Composable
fun Backup(m: Model) {
    var pass by remember { mutableStateOf("") }
    val list by m.entries.collectAsState()
    val write =
        rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri != null)
                m.work {
                    val password = pass
                    require(password.length >= 12)
                    withContext(Dispatchers.IO) {
                        m.app.contentResolver.openOutputStream(uri, "wt")!!.use {
                            m.backup(list, password, it)
                        }
                    }
                    pass = ""
                }
        }
    val read =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null)
                m.work {
                    val password = pass
                    require(password.length >= 12)
                    withContext(Dispatchers.IO) {
                        m.app.contentResolver.openInputStream(uri)!!.use { m.restore(password, it) }
                    }
                    pass = ""
                    m.message = "Backup restored"
                }
        }
    Text(tr("This backup includes all recordings and scripts."))
    Text(tr("Use at least 12 characters. Keep this password safe."))
    OutlinedTextField(
        pass,
        { pass = it },
        label = { Text(tr("Password")) },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
    )
    Actions {
        Act("Encrypted backup", enabled = pass.length >= 12 && !m.busy) {
            write.launch("Presentavio.pv")
        }
        Act("Restore as new copies", enabled = pass.length >= 12 && !m.busy) {
            read.launch(arrayOf("*/*"))
        }
    }
}
