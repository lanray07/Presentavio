package com.presentavio

import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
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
                                m.draft.copy(body = s, original = s, source = "Imported text")
                            else m.draft.copy(body = s)
                    else if (m.screen == "Edit") m.draft = m.draft.copy(body = s)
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

fun Model.pdf(e: Entry, include: Boolean, out: OutputStream) {
    val doc = PdfDocument()
    val paint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG)
    var n = 0
    fun page(): PdfDocument.Page {
        val p = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create())
        paint.color = AColor.rgb(21, 44, 62)
        p.canvas.drawRect(0f, 0f, 595f, 110f, paint)
        paint.color = AColor.WHITE
        paint.textSize = 28f
        p.canvas.drawText("Presentavio", 38f, 52f, paint)
        paint.textSize = 14f
        p.canvas.drawText(t("Detailed review") + "    " + date(e), 38f, 86f, paint)
        paint.color = AColor.rgb(20, 89, 80)
        p.canvas.drawText("$n", 530f, 810f, paint)
        return p
    }
    var p = page()
    var y = 138
    for ((k, v) in
        report(e, include) +
            ("Estimated values" to
                t(
                    "Estimates use sound level and the text you provide. Background noise can affect results."
                ))) {
        paint.textSize = 16f
        val layout =
            android.text.StaticLayout.Builder.obtain(
                    t(k) + "\n" + v,
                    0,
                    t(k).length + 1 + v.length,
                    paint,
                    518,
                )
                .build()
        for (i in 0 until layout.lineCount) {
            if (y > 760) {
                doc.finishPage(p)
                p = page()
                y = 138
            }
            p.canvas.save()
            p.canvas.translate(38f, y.toFloat())
            p.canvas.clipRect(0, 0, 518, layout.getLineBottom(i) - layout.getLineTop(i))
            p.canvas.translate(0f, -layout.getLineTop(i).toFloat())
            layout.draw(p.canvas)
            p.canvas.restore()
            y += 23
        }
        y += 17
    }
    doc.finishPage(p)
    doc.writeTo(out)
    doc.close()
}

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
                    Text(Tr("Anyone with access to the exported file may be able to read it."))
                    if (pdf)
                        Row {
                            Checkbox(include, { include = it })
                            Text(Tr("Include transcript"))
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
            .also { require(it.mode in 0..9 && it.kind in listOf("take", "answer", "script")) }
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
    val records = mutableListOf<Entry>()
    val files = mutableListOf<File>()
    try {
        while (true) {
            val b = read()
            if (b.isEmpty()) break
            var e = unpack(b)
            if (e.kind == "take") {
                val f = File(app.filesDir, e.id + ".pending")
                files.add(f)
                f.outputStream().use { out ->
                    var size = 0
                    while (true) {
                        val data = read()
                        if (data.isEmpty()) break
                        size += data.size
                        require(size <= 230400044 && f.usableSpace > 8000000)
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
    Text(Tr("This backup includes all recordings and scripts."))
    Text(Tr("Use at least 12 characters. Keep this password safe."))
    OutlinedTextField(
        pass,
        { pass = it },
        label = { Text(Tr("Password")) },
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
