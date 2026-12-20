package com.sakura.japanese.data

import kotlin.random.Random

/** Builds the exercises used by grammar practice, Japan Journey challenges, the daily quiz and the placement test. */
class Phase2Exercises(
    private val content: Content,
    private val p2: Phase2Content,
    private val random: Random = Random.Default,
) {
    val categories = listOf(
        "particle" to "Particle selection",
        "build" to "Sentence construction",
        "verb" to "Verb conjugation",
        "adjective" to "Adjective practice",
        "question" to "Question formation",
        "negative" to "Negative sentences",
        "tense" to "Past and present tense",
        "polite" to "Polite and casual speech",
        "mixed" to "Mixed review",
    )

    fun title(category: String) = categories.firstOrNull { it.first == category }?.second ?: "Grammar practice"

    fun grammarSession(category: String, count: Int = 10): List<Exercise> {
        val all = if (category == "mixed") {
            categories.filter { it.first != "mixed" }.flatMap { pool(it.first, 4) }
        } else {
            pool(category, count)
        }
        return all.shuffled(random).take(count)
    }

    private fun pool(category: String, count: Int): List<Exercise> = when (category) {
        "build" -> p2.sentences.indices.shuffled(random).take(count).mapNotNull { building(it) }
        "verb" -> List(count) { verbExercise() }
        "adjective" -> List(count) { adjectiveExercise() }
        else -> p2.practiceQuestions.filter { it.category == category }.shuffled(random).take(count).map(::choice)
    }

    private fun choice(q: PracticeQuestion): Exercise = Exercise.Choice(
        "p2:q:${(q.prompt + q.answer).hashCode()}",
        "Choose the best answer",
        q.prompt,
        (q.wrong + q.answer).shuffled(random),
        q.answer,
        q.why,
        "",
    )

    private fun tiles(kana: String) =
        kana.split(' ').map { it.trim('。', '、', '？', '！') }.filter { it.isNotEmpty() }

    private fun building(index: Int): Exercise? {
        val s = p2.sentences[index]
        val answer = tiles(s.kana)
        if (answer.size < 3) return null
        var shuffled = answer.shuffled(random)
        if (shuffled == answer) shuffled = answer.reversed()
        return Exercise.Ordering("p2:b:$index", s.english, shuffled, answer, "${s.jp}\n${s.romaji}", s.jp)
    }

    private val verbForms = listOf(
        "masu" to "polite present (〜ます)",
        "masen" to "polite negative (〜ません)",
        "mashita" to "polite past (〜ました)",
        "masendeshita" to "polite past negative (〜ませんでした)",
        "nai" to "casual negative (〜ない)",
        "nakatta" to "casual past negative (〜なかった)",
        "ta" to "casual past (〜た)",
        "te" to "te-form (〜て)",
    )

    private fun form(v: VerbForms, key: String) = when (key) {
        "masu" -> v.masu
        "masen" -> v.masen
        "mashita" -> v.mashita
        "masendeshita" -> v.masendeshita
        "nai" -> v.nai
        "nakatta" -> v.nakatta
        "ta" -> v.ta
        else -> v.te
    }

    private val iRow = mapOf('う' to 'い', 'く' to 'き', 'ぐ' to 'ぎ', 'す' to 'し', 'つ' to 'ち', 'ぬ' to 'に', 'ぶ' to 'び', 'む' to 'み', 'る' to 'り')
    private val aRow = mapOf('う' to 'わ', 'く' to 'か', 'ぐ' to 'が', 'す' to 'さ', 'つ' to 'た', 'ぬ' to 'な', 'ぶ' to 'ば', 'む' to 'ま', 'る' to 'ら')

    private fun verbRule(v: VerbForms, key: String): String {
        if (v.group.startsWith("Irregular")) return "する and くる are irregular verbs, so their forms are learned by heart."
        val ending = when (key) {
            "masu" -> "ます"; "masen" -> "ません"; "mashita" -> "ました"; "masendeshita" -> "ませんでした"
            "nai" -> "ない"; "nakatta" -> "なかった"; "ta" -> "た"; else -> "て"
        }
        if (v.group.startsWith("Group 2")) {
            return "${v.kana} is a group 2 (ru-verb): drop る and add $ending."
        }
        val last = v.kana.last()
        return when (key) {
            "masu", "masen", "mashita", "masendeshita" ->
                "${v.kana} is a group 1 (u-verb): change the last sound $last to ${iRow[last]}, then add $ending."
            "nai", "nakatta" ->
                "${v.kana} is a group 1 (u-verb): change the last sound $last to ${aRow[last]}, then add $ending."
            else -> {
                val rule = when {
                    v.kana == "いく" -> "行く is the exception: いって / いった."
                    last in "うつる" -> "う, つ and る change to って / った."
                    last in "むぶぬ" -> "む, ぶ and ぬ change to んで / んだ."
                    last == 'く' -> "く changes to いて / いた."
                    last == 'ぐ' -> "ぐ changes to いで / いだ."
                    last == 'す' -> "す changes to して / した."
                    else -> ""
                }
                "${v.kana} is a group 1 (u-verb). $rule"
            }
        }
    }

    private fun verbExercise(): Exercise {
        val v = p2.verbs.random(random)
        val (key, label) = verbForms.random(random)
        val answer = form(v, key)
        val others = verbForms.map { form(v, it.first) }.filter { it != answer }.distinct().shuffled(random).take(3)
        return Exercise.Choice(
            "p2:v:${v.kana}:$key",
            "Conjugate into the $label",
            "${v.kanji}（${v.kana}） to ${v.english}",
            (others + answer).shuffled(random),
            answer,
            "${v.kana} → $answer. ${verbRule(v, key)}",
            "",
        )
    }

    private fun adjectiveExercise(): Exercise {
        val a = p2.adjectives.random(random)
        val which = random.nextInt(3)
        val label = listOf("negative", "past", "past negative")[which]
        val forms = listOf(a.negative, a.past, a.pastNegative)
        val answer = forms[which]
        val wrongType = if (a.type == "i") {
            listOf(a.kana + "じゃありません", a.kana + "でした", a.kana + "じゃありませんでした")[which]
        } else {
            listOf(a.kana + "くないです", a.kana + "かったです", a.kana + "くなかったです")[which]
        }
        val rule = if (a.type == "i") {
            "い-adjectives change their ending: 〜くないです, 〜かったです, 〜くなかったです" +
                (if (a.kana == "いい") " (いい is irregular and uses よ-: よくない, よかった)." else ".")
        } else {
            "な-adjectives work like nouns: 〜じゃありません, 〜でした, 〜じゃありませんでした."
        }
        val options = (forms.filter { it != answer } + wrongType + answer).distinct().shuffled(random)
        return Exercise.Choice(
            "p2:a:${a.kana}:$which",
            "Choose the polite $label form",
            "${a.kanji}（${a.kana}） ${a.english} (${if (a.type == "i") "い" else "な"}-adjective)",
            options,
            answer,
            "$answer. $rule",
            "",
        )
    }

    // ---- Japan Journey ----

    fun vocabChallenge(d: Destination, count: Int = 5): List<Exercise> {
        val others = p2.destinations.filter { it.id != d.id }.flatMap { it.words }.map { it.english }
        return d.words.shuffled(random).take(count).map { w ->
            val wrong = (d.words.filter { it.jp != w.jp }.map { it.english } + others)
                .filter { it != w.english }.distinct().shuffled(random).take(3)
            Exercise.Choice(
                "p2:jv:${d.id}:${w.jp}",
                "What does this mean?",
                if (w.jp == w.kana) w.jp else "${w.jp}（${w.kana}）",
                (wrong + w.english).shuffled(random),
                w.english,
                "${w.jp}（${w.kana}） means \"${w.english}\". Romaji: ${w.romaji}",
                w.kana,
            )
        }
    }

    fun grammarChallenge(d: Destination): List<Exercise> = d.questions.mapIndexed { i, q ->
        Exercise.Choice(
            "p2:jg:${d.id}:$i",
            "Grammar challenge: ${d.name}",
            q.prompt,
            (q.wrong + q.answer).shuffled(random),
            q.answer,
            q.why,
            "",
        )
    }

    // ---- Daily Japanese ----

    fun dailyQuiz(day: Long): List<Exercise> {
        val r = Random(day)
        val word = content.words[(day % content.words.size).toInt()]
        val kanji = content.kanji[(day % content.kanji.size).toInt()]
        val phrase = p2.phrases[(day % p2.phrases.size).toInt()]
        fun options(answer: String, pool: List<String>) =
            (pool.filter { it != answer }.distinct().shuffled(r).take(3) + answer).shuffled(r)
        return listOf(
            Exercise.Choice(
                "p2:dq:word:$day", "Word of the day: what does it mean?", word.jp,
                options(word.english, content.words.map { it.english }), word.english,
                "${word.jp}（${word.kana}） means \"${word.english}\".", word.kana,
            ),
            Exercise.Choice(
                "p2:dq:kanji:$day", "Kanji of the day: what does it mean?", kanji.char,
                options(kanji.meaning, content.kanji.map { it.meaning }), kanji.meaning,
                "${kanji.char} means \"${kanji.meaning}\". On: ${kanji.onyomi}  Kun: ${kanji.kunyomi}", kanji.words.first().kana,
            ),
            Exercise.Choice(
                "p2:dq:phrase:$day", "Phrase of the day: what does it mean?", phrase.jp,
                options(phrase.english, p2.phrases.map { it.english }), phrase.english,
                "${phrase.jp} (${phrase.romaji}): ${phrase.english}", phrase.kana.replace(" ", ""),
            ),
        )
    }

    // ---- Placement test ----

    class PlacementItem(val tier: String, val exercise: Exercise)

    private fun withSkip(e: Exercise): Exercise =
        if (e is Exercise.Choice) e.copy(options = e.options + SKIP, itemId = "p2:pt:" + e.itemId) else e

    fun placementTest(quiz: QuizFactory): List<PlacementItem> {
        val items = mutableListOf<PlacementItem>()
        fun add(tier: String, e: Exercise) = items.add(PlacementItem(tier, withSkip(e)))
        quiz.deck("hiragana").shuffled(random).take(3).forEach { add("N5", quiz.recognition(it)) }
        quiz.deck("katakana").shuffled(random).take(1).forEach { add("N5", quiz.recognition(it)) }
        quiz.deck("words").shuffled(random).take(4).forEach { add("N5", quiz.meaningChoice(it)) }
        fun grammar(levels: List<String>, n: Int, tier: String) {
            content.grammar.filter { it.level in levels }
                .flatMap { quiz.grammarExercises(it.id) }
                .shuffled(random).take(n).forEach { add(tier, it) }
        }
        grammar(listOf("N5"), 4, "N5")
        grammar(listOf("N4"), 3, "N4")
        grammar(listOf("N3"), 3, "N3")
        grammar(listOf("N2", "N1"), 3, "N2-N1")
        return items
    }

    companion object {
        const val SKIP = "I don't know"
    }
}
