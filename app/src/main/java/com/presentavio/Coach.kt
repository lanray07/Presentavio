package com.presentavio

import java.text.BreakIterator
import java.util.Locale

fun variance(milliseconds: Long, targetSeconds: Int) = milliseconds / 1000.0 - targetSeconds

/** Select a sentence from the speaker's own answer. No facts are generated. */
fun followUp(answer: String, lang: String, translate: (String) -> String): String {
    val text = answer.take(6000).trim()
    if (text.isBlank()) return translate("What is the main point?")
    val sentences = BreakIterator.getSentenceInstance(Locale.forLanguageTag(lang))
    sentences.setText(text)
    val candidates = buildList {
        var start = sentences.first()
        var end = sentences.next()
        while (end != BreakIterator.DONE) {
            val sentence = text.substring(start, end).trim()
            if (sentence.isNotEmpty()) add(sentence)
            start = end
            end = sentences.next()
        }
    }
    val frequencies = tokens(text, lang).groupingBy { it }.eachCount()
    val selected =
        candidates.maxByOrNull { sentence ->
            val unique = tokens(sentence, lang).toSet()
            val salience =
                unique.filter { it.length > 3 }.sumOf { frequencies[it] ?: 0 } /
                    kotlin.math.sqrt(unique.size.coerceAtLeast(1).toDouble())
            salience + if (sentence.any { it.isDigit() }) 10 else 0
        } ?: return translate("What is the main point?")
    val question =
        if (selected.any { it.isDigit() } || tokens(selected, lang).size < 12)
            "What detail would support your answer?"
        else "How would you explain that more simply?"
    return "“" +
        selected.take(180) +
        (if (selected.length > 180) "…" else "") +
        "”\n" +
        translate(question)
}
