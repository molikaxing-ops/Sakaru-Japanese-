package com.sakura.japanese.data

data class Kana(
    val script: String, // "H" hiragana, "K" katakana
    val group: String, // basic, dakuten, combo, extended
    val row: Int,
    val col: Int,
    val char: String,
    val romaji: String,
    val word: String,
    val wordRomaji: String,
    val wordMeaning: String,
)

data class Category(val id: String, val title: String, val emoji: String)

data class Word(
    val category: String,
    val jp: String,
    val kana: String,
    val romaji: String,
    val english: String,
    val sentence: String,
    val sentenceKana: String,
    val sentenceRomaji: String,
    val sentenceEnglish: String,
)

data class KanjiExample(val jp: String, val kana: String, val romaji: String, val english: String)

data class Kanji(
    val level: Int,
    val char: String,
    val meaning: String,
    val onyomi: String,
    val kunyomi: String,
    val words: List<KanjiExample>,
    val sentence: String,
    val sentenceKana: String,
    val sentenceRomaji: String,
    val sentenceEnglish: String,
)

data class Example(val jp: String, val kana: String, val romaji: String, val english: String)

data class GrammarQuestion(
    val prompt: String,
    val answer: String,
    val wrong: List<String>,
    val why: String,
)

data class Grammar(
    val level: String,
    val id: String,
    val title: String,
    val pattern: String,
    val explanation: String,
    val examples: List<Example>,
    val questions: List<GrammarQuestion>,
)

data class ForeignWord(val jp: String, val romaji: String, val english: String, val origin: String)

data class DictEntry(val jp: String, val kana: String, val romaji: String, val english: String)

/** All bundled learning content. Everything is read from the APK, so it works offline. */
class Content(private val open: (String) -> List<String>) {
    private fun rows(name: String): List<List<String>> =
        open(name).filter { it.isNotBlank() }.map { it.split('\t') }

    val kana: List<Kana> by lazy {
        rows("kana.tsv").map {
            Kana(it[0], it[1], it[2].toInt(), it[3].toInt(), it[4], it[5], it[6], it[7], it[8])
        }
    }

    val categories: List<Category> by lazy {
        (rows("vocab.tsv") + rows("vocab_plus.tsv")).filter { it[0] == "C" }.map { Category(it[1], it[2], it[3]) }
    }

    val words: List<Word> by lazy {
        var category = ""
        val result = mutableListOf<Word>()
        for (r in rows("vocab.tsv") + rows("vocab_plus.tsv")) {
            if (r[0] == "C") category = r[1]
            else result.add(Word(category, r[1], r[2], r[3], r[4], r[5], r[6], r[7], r[8]))
        }
        result
    }

    val kanji: List<Kanji> by lazy {
        (rows("kanji.tsv") + rows("kanji_plus.tsv")).map { r ->
            val examples = r[5].split(';').map { e ->
                val p = e.split('=')
                KanjiExample(p[0], p[1], p[2], p[3])
            }
            Kanji(r[0].toInt(), r[1], r[2], r[3], r[4], examples, r[6], r[7], r[8], r[9])
        }
    }

    val grammar: List<Grammar> by lazy {
        val result = mutableListOf<Grammar>()
        val examples = mutableListOf<Example>()
        val questions = mutableListOf<GrammarQuestion>()
        var head: List<String>? = null
        var explanation = ""
        fun flush() {
            val h = head ?: return
            result.add(Grammar(h[1], h[2], h[3], h[4], explanation, examples.toList(), questions.toList()))
            examples.clear()
            questions.clear()
        }
        for (r in rows("grammar.tsv") + rows("grammar_plus.tsv")) {
            when (r[0]) {
                "L" -> { flush(); head = r }
                "E" -> explanation = r[1]
                "X" -> examples.add(Example(r[1], r[2], r[3], r[4]))
                "Q" -> questions.add(GrammarQuestion(r[1], r[2], listOf(r[3], r[4], r[5]), r[6]))
            }
        }
        flush()
        result
    }

    /** Ids of lessons added after version 2.0.0. They are ignored when working out which levels were already earned. */
    val plusLessonIds: Set<String> by lazy {
        rows("grammar_plus.tsv").filter { it[0] == "L" }.map { "grammar/${it[2]}" }.toSet() +
            rows("vocab_plus.tsv").filter { it[0] == "C" }.map { "vocab/${it[1]}" }.toSet() +
            rows("kanji_plus.tsv").map { "kanji/${it[0]}" }.toSet()
    }

    val foreignWords: List<ForeignWord> by lazy {
        rows("foreign.tsv").map { ForeignWord(it[0], it[1], it[2], it[3]) }
    }

    /** SVG path data for each stroke, in KanjiVG's 109 x 109 coordinate space. */
    val strokes: Map<String, List<String>> by lazy {
        (rows("strokes.tsv") + rows("strokes_plus.tsv")).associate { it[0] to it[1].split('|') }
    }

    /** Common words from JMdict. Large, so load it off the main thread. */
    val dictionary: List<DictEntry> by lazy {
        rows("dictionary.tsv").map { DictEntry(it[0], it[1], it[2], it[3]) }
    }

    val kanjiLevels: List<Int> by lazy { kanji.map { it.level }.distinct().sorted() }
}
