package com.presentavio

import androidx.room.*
import java.text.BreakIterator
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Entity
data class Entry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val kind: String = "script",
    val title: String = "",
    val body: String = "",
    val note: String = "",
    val original: String = "",
    @ColumnInfo(defaultValue = "''") val timing: String = "",
    val source: String = "manual",
    val created: Long = System.currentTimeMillis(),
    val updated: Long = created,
    val mode: Int = 2,
    val lang: String = "en-GB",
    val goal: String = "",
    val target: Int = 0,
    val pace: Int = 0,
    val script: String = "",
    val marks: String = "",
    val version: Int = 1,
    val dictionary: String = "",
    val threshold: Int = 400,
    val gap: Int = 500,
    val duration: Long = 0,
    val levels: ByteArray = byteArrayOf(),
    val prompt: String = "",
    @ColumnInfo(defaultValue = "''") val meta: String = "",
    @ColumnInfo(defaultValue = "''") val session: String = "",
    @ColumnInfo(defaultValue = "0") val turn: Int = 0,
    @ColumnInfo(defaultValue = "0") val confirmed: Boolean = false,
)

@Dao
interface Records {
    @Query("SELECT id FROM Entry WHERE kind = 'take'") suspend fun recordedIds(): List<String>

    @Query("SELECT * FROM Entry ORDER BY created DESC") fun all(): Flow<List<Entry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(vararg e: Entry)

    @Delete suspend fun remove(e: Entry)
}

val migrate1to2 =
    object : androidx.room.migration.Migration(1, 2) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE Entry ADD COLUMN timing TEXT NOT NULL DEFAULT ''")
        }
    }

val migrate2to3 =
    object : androidx.room.migration.Migration(2, 3) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE Entry ADD COLUMN meta TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE Entry ADD COLUMN session TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE Entry ADD COLUMN turn INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE Entry ADD COLUMN confirmed INTEGER NOT NULL DEFAULT 0")
        }
    }

@Database(entities = [Entry::class], version = 3)
abstract class Studio : RoomDatabase() {
    abstract fun records(): Records
}

val dictionaries =
    mapOf(
        "en" to "um,uh,erm,er,you know,i mean,sort of,kind of",
        "fr" to "euh,heu",
        "es" to "eh,em",
        "it" to "ehm",
        "de" to "äh,ähm",
        "pt" to "hum,ahn",
        "nl" to "eh,uhm",
        "sv" to "öh,eh",
        "pl" to "yyy,eee",
        "hi" to "उम्म",
        "ar" to "أمم",
        "tr" to "ııı,eee",
        "id" to "eee,em",
        "ja" to "えーと,えっと",
    )

fun tokens(s: String, lang: String): List<String> {
    val l = Locale.forLanguageTag(lang)
    val text = s.lowercase(l)
    val b = BreakIterator.getWordInstance(l)
    b.setText(text)
    return buildList {
        var start = b.first()
        var end = b.next()
        while (end != BreakIterator.DONE) {
            val t = text.substring(start, end)
            if (t.any { it.isLetterOrDigit() }) add(t)
            start = end
            end = b.next()
        }
    }
}

fun rate(n: Int?, ms: Long) = if (ms > 0 && n != null) n * 60000.0 / ms else null

fun change(a: Double?, b: Double?) =
    if (a != null && a > 0 && b != null) 100 * (b - a) / a else null

fun comparable(a: Entry, b: Entry) =
    a.source == b.source &&
        a.lang == b.lang &&
        a.dictionary == b.dictionary &&
        a.version == b.version &&
        a.mode == b.mode

class Metrics(val e: Entry) {
    val words = tokens(e.body, e.lang)
    val count = words.size.takeIf { it > 0 }
    val phrases =
        (e.dictionary.ifBlank { dictionaries[e.lang.substringBefore('-')].orEmpty() })
            .split(',')
            .map { tokens(it, e.lang) }
            .filter { it.isNotEmpty() }
            .sortedByDescending { it.size }
    val hits =
        buildList<String> {
            var i = 0
            while (i < words.size) {
                val p =
                    phrases.firstOrNull {
                        i + it.size <= words.size && words.subList(i, i + it.size) == it
                    }
                if (p != null) add(p.joinToString(" "))
                i += p?.size ?: 1
            }
        }
    val fillers = hits.size.takeIf { count != null && phrases.isNotEmpty() }
    val repeats =
        words.windowed(2).groupingBy { it.joinToString(" ") }.eachCount().filterValues { it > 1 }
    val reference = tokens(e.script, e.lang).toSet()
    val coverage =
        if (reference.isEmpty() || count == null) null
        else 100 * reference.intersect(words.toSet()).size / reference.size
    val pauses = mutableListOf<IntRange>()
    var active = 0L

    init {
        var last = -1
        e.levels.forEachIndexed { i, v ->
            if ((v.toInt() and 255) * 128 >= e.threshold) {
                active += minOf(20L, e.duration - i * 20L).coerceAtLeast(0)
                if (last >= 0 && (i - last - 1) * 20 >= e.gap)
                    pauses.add((last + 1) * 20 until i * 20)
                last = i
            }
        }
    }

    val wpm = rate(count, e.duration)
    val activeWpm = rate(count, active)
    val fillerRate = rate(fillers, e.duration)
}

fun waveform(levels: ByteArray, n: Int): List<Int> {
    if (levels.isEmpty()) return emptyList()
    val size = minOf(n, levels.size)
    return List(size) { i ->
        (i * levels.size / size until (i + 1) * levels.size / size).maxOf {
            levels[it].toInt() and 255
        }
    }
}
