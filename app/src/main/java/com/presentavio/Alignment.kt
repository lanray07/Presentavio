package com.presentavio

import java.text.BreakIterator
import java.util.Locale

/** A match is bounded to the neighbourhood of the current reading position. */
class ScriptAlignment(script: String, private val language: String) {
    private val starts = mutableListOf<Int>()
    private val words = mutableListOf<String>()
    @Volatile
    var cursor = 0
        private set

    init {
        val locale = Locale.forLanguageTag(language)
        val b = BreakIterator.getWordInstance(locale)
        b.setText(script)
        var i = b.first()
        var j = b.next()
        while (j != BreakIterator.DONE) {
            val s = script.substring(i, j)
            if (s.any { it.isLetterOrDigit() }) {
                starts.add(i)
                words.add(s.lowercase(locale))
            }
            i = j
            j = b.next()
        }
    }

    @Synchronized
    fun reposition(offset: Int) {
        cursor =
            starts.binarySearch(offset).let { if (it < 0) -it - 1 else it }.coerceIn(0, words.size)
    }

    @Synchronized
    fun advance(hypothesis: String, confidence: Float?): Int? {
        if (confidence != null && (!confidence.isFinite() || confidence < .65f)) return null
        val phrase = tokens(hypothesis, language).takeLast(8)
        val min = if (confidence == null) 4 else 3
        if (phrase.size < min) return null
        for (length in phrase.size downTo min) {
            val query = phrase.takeLast(length)
            val candidates = mutableListOf<Pair<Int, Int>>()
            for (end in maxOf(length, cursor - 2)..minOf(words.size, cursor + 18)) {
                if (words[end - 1] != query.last()) continue
                var mismatch = 0
                for (i in query.indices) if (words[end - length + i] != query[i]) mismatch++
                if (mismatch == 0 || (length >= 6 && mismatch == 1)) candidates.add(end to mismatch)
            }
            if (candidates.isEmpty()) continue
            val best = candidates.minOf { it.second }
            val winner = candidates.filter { it.second == best }.singleOrNull() ?: return null
            if (winner.first <= cursor) return null
            cursor = winner.first
            return starts[cursor - 1]
        }
        return null
    }
}
