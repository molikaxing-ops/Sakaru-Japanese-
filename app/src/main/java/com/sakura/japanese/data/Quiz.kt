package com.sakura.japanese.data

import kotlin.random.Random

/** Something that can be studied: a kana, a word or a kanji. */
data class Item(
    val id: String,
    val jp: String,
    val reading: String,
    val romaji: String,
    val meaning: String,
    val speak: String,
    /** Set for kanji only: sound-based exercises use this word, not the bare character. */
    val example: KanjiExample? = null,
)

sealed class Exercise {
    abstract val itemId: String
    abstract val explanation: String
    abstract val speak: String

    data class Choice(
        override val itemId: String,
        val instruction: String,
        val prompt: String,
        val options: List<String>,
        val answer: String,
        override val explanation: String,
        override val speak: String,
        /** Listening questions hide the prompt and play [speak] instead. */
        val listening: Boolean = false,
        /** Optional audio played above a normal question, for example a dialogue. The prompt stays visible. */
        val audio: String = "",
    ) : Exercise()

    data class Typing(
        override val itemId: String,
        val instruction: String,
        val prompt: String,
        val accepted: List<String>,
        override val explanation: String,
        override val speak: String,
    ) : Exercise()

    data class Ordering(
        override val itemId: String,
        val english: String,
        val tiles: List<String>,
        val answer: List<String>,
        override val explanation: String,
        override val speak: String,
    ) : Exercise()
}

class QuizFactory(private val content: Content, private val random: Random = Random.Default) {
    private val aliases = mapOf(
        "し" to "si", "ち" to "ti", "つ" to "tu", "ふ" to "hu", "じ" to "zi", "を" to "o",
        "シ" to "si", "チ" to "ti", "ツ" to "tu", "フ" to "hu", "ジ" to "zi", "ヲ" to "o",
    )

    private val kanaItems: List<Item> by lazy { content.kana.map(::kanaItem) }
    private val wordItems: List<Item> by lazy { content.words.map(::wordItem) }
    private val kanjiItems: List<Item> by lazy { content.kanji.map(::kanjiItem) }
    private val byId: Map<String, Item> by lazy {
        (kanaItems + wordItems + kanjiItems).associateBy { it.id }
    }

    // A single kana is spoken as katakana so the voice does not read は as the particle "wa".
    private fun kanaItem(k: Kana) =
        Item("k:${k.char}", k.char, k.char, k.romaji, k.romaji, toKatakana(k.char))

    private fun wordItem(w: Word) =
        Item("v:${w.jp}", w.jp, w.kana, w.romaji, w.english, w.kana)

    private fun kanjiItem(k: Kanji): Item {
        val word = k.words.first()
        val reading = listOf(k.onyomi, k.kunyomi.replace("-", "")).filter { it.isNotEmpty() }.joinToString("、")
        return Item("j:${k.char}", k.char, reading, word.romaji, k.meaning, word.kana, word)
    }

    private fun toKatakana(s: String) =
        s.map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString("")

    /** Items of a deck: "all", "hiragana", "katakana", "words", "kanji" or a lesson id. */
    fun deck(scope: String): List<Item> {
        val part = scope.split('/')
        return when (part[0]) {
            "hiragana" -> content.kana.filter { it.script == "H" }.map(::kanaItem)
            "katakana" -> content.kana.filter { it.script == "K" }.map(::kanaItem)
            "words" -> wordItems
            "kanji" ->
                if (part.size == 1) kanjiItems
                else content.kanji.filter { it.level == part[1].toInt() }.map(::kanjiItem)
            "kana" -> content.kana.filter { it.script == part[1] && it.group == part[2] }.map(::kanaItem)
            "vocab" -> content.words.filter { it.category == part[1] }.map(::wordItem)
            else -> kanaItems + wordItems + kanjiItems
        }
    }

    private fun pool(item: Item): List<Item> = when {
        item.id.startsWith("k:") -> kanaItems.filter { isKatakana(it.jp) == isKatakana(item.jp) }
        item.id.startsWith("v:") -> wordItems
        else -> kanjiItems
    }

    private fun isKatakana(s: String) = s.first() in 'ァ'..'ヶ'

    private fun options(answer: String, others: List<String>): List<String> =
        (others.filter { it != answer }.distinct().shuffled(random).take(3) + answer).shuffled(random)

    private fun explain(item: Item) =
        if (item.id.startsWith("k:")) "${item.jp} is read \"${item.romaji}\"."
        else if (item.jp == item.reading) "${item.jp} means \"${item.meaning}\"."
        else "${item.jp}（${item.reading}） means \"${item.meaning}\"."

    fun meaningChoice(item: Item): Exercise {
        val kana = item.id.startsWith("k:")
        return Exercise.Choice(
            item.id,
            if (kana) "How is this read?" else "What does this mean?",
            item.jp,
            options(item.meaning, pool(item).map { it.meaning }),
            item.meaning,
            explain(item),
            item.speak,
        )
    }

    /** Given the sound or meaning, pick the right Japanese writing. */
    fun recognition(item: Item): Exercise {
        val prompt = if (item.id.startsWith("k:")) item.romaji else item.meaning
        val others = pool(item).filter { it.meaning != item.meaning }.map { it.jp }
        return Exercise.Choice(
            item.id, "Which one is this?", prompt, options(item.jp, others),
            item.jp, explain(item), item.speak,
        )
    }

    fun listening(item: Item): Exercise {
        item.example?.let { word ->
            return Exercise.Choice(
                item.id, "What does this word mean?", word.romaji,
                options(word.english, pool(item).mapNotNull { it.example?.english }), word.english,
                "${word.jp}（${word.kana}） means \"${word.english}\".", word.kana, listening = true,
            )
        }
        val kana = item.id.startsWith("k:")
        val answer = if (kana) item.jp else item.meaning
        // お and を sound the same, so they are never offered together.
        fun sound(i: Item) = if (i.romaji == "wo") "o" else i.romaji
        val others = pool(item).filter { sound(it) != sound(item) }.map { if (kana) it.jp else it.meaning }
        return Exercise.Choice(
            item.id, if (kana) "Which character do you hear?" else "What does this word mean?",
            item.romaji, options(answer, others), answer, explain(item), item.speak, listening = true,
        )
    }

    fun typing(item: Item): Exercise {
        item.example?.let { word ->
            return Exercise.Typing(
                item.id, "Type the reading of this word (romaji or kana)", word.jp,
                listOf(word.romaji, word.kana, word.jp),
                "${word.jp}（${word.kana}） means \"${word.english}\". Romaji: ${word.romaji}", word.kana,
            )
        }
        val accepted = mutableListOf(item.romaji, item.jp, item.reading)
        aliases[item.jp]?.let { accepted.add(it) }
        return Exercise.Typing(
            item.id,
            if (item.id.startsWith("k:")) "Type the reading in romaji" else "Type the reading (romaji or kana)",
            item.jp, accepted, "${explain(item)} Romaji: ${item.romaji}", item.speak,
        )
    }

    private fun tiles(kana: String) =
        kana.split(' ').map { it.trim('。', '、', '？', '！') }.filter { it.isNotEmpty() }

    private fun ordering(id: String, e: Example): Exercise? {
        val answer = tiles(e.kana)
        if (answer.size < 3) return null
        var shuffled = answer.shuffled(random)
        if (shuffled == answer) shuffled = answer.reversed()
        return Exercise.Ordering(id, e.english, shuffled, answer, "${e.jp}\n${e.romaji}", e.jp)
    }

    fun orderingExercises(): List<Exercise> = content.grammar
        .filter { it.level == "N5" }
        .flatMap { g -> g.examples.mapIndexedNotNull { i, e -> ordering("b:${g.id}:$i", e) } }

    fun sentenceListening(): List<Exercise> {
        val all = content.words.map { it.sentenceEnglish }
        return content.words.map { w ->
            Exercise.Choice(
                "s:${w.jp}", "Listen. What does the sentence mean?", w.sentenceRomaji,
                options(w.sentenceEnglish, all), w.sentenceEnglish,
                "${w.sentence}\n${w.sentenceRomaji}", w.sentence, listening = true,
            )
        }
    }

    fun grammarExercises(id: String): List<Exercise> {
        val g = content.grammar.firstOrNull { it.id == id } ?: return emptyList()
        return g.questions.indices.map { grammarExercise(g, it) }
    }

    private fun grammarExercise(g: Grammar, i: Int): Exercise {
        val q = g.questions[i]
        return Exercise.Choice(
            "g:${g.id}:$i", g.title, q.prompt, (q.wrong + q.answer).shuffled(random),
            q.answer, q.why, "",
        )
    }

    /** Rebuilds an exercise from a saved item id, for review sessions. */
    fun fromId(id: String): Exercise? {
        val part = id.split(':')
        return when (part[0]) {
            "g" -> content.grammar.firstOrNull { it.id == part[1] }
                ?.let { g -> part[2].toInt().takeIf { it in g.questions.indices }?.let { grammarExercise(g, it) } }
            "b" -> content.grammar.firstOrNull { it.id == part[1] }
                ?.let { g -> g.examples.getOrNull(part[2].toInt())?.let { ordering(id, it) } }
            "s" -> sentenceListening().firstOrNull { it.itemId == id }
            else -> byId[id]?.let(::meaningChoice)
        }
    }

    /**
     * Builds a practice session. [mode] is one of quiz, recognition, listening, sentences,
     * typing, build, grammar, daily or mistakes.
     */
    fun session(mode: String, scope: String, progress: Progress, today: Long): List<Exercise> {
        fun pick(n: Int) = deck(scope).shuffled(random).take(n)
        return when (mode) {
            "quiz" -> pick(15).map(::meaningChoice)
            "recognition" -> pick(12).map(::recognition)
            "listening" -> pick(10).map(::listening)
            "sentences" -> sentenceListening().shuffled(random).take(8)
            "typing" -> pick(10).map(::typing)
            "build" -> orderingExercises().shuffled(random).take(8)
            "grammar" -> grammarExercises(scope)
            "mistakes" -> progress.mistakes.toList().shuffled(random).take(15).mapNotNull(::fromId)
            "daily" -> {
                val due = Rules.dueItems(progress, today).take(15).mapNotNull(::fromId)
                val fresh = (deck("hiragana") + deck("words"))
                    .filter { it.id !in progress.items }
                    .take(maxOf(0, 10 - due.size))
                    .map(::meaningChoice)
                (due + fresh).shuffled(random)
            }
            else -> emptyList()
        }
    }

    fun typingCorrect(input: String, accepted: List<String>): Boolean {
        fun clean(s: String) = s.lowercase().filter { it.isLetter() }
        val typed = clean(input)
        return typed.isNotEmpty() && accepted.any { clean(it) == typed }
    }
}
