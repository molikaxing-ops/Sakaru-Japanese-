package com.sakura.japanese.data

import kotlin.random.Random

/** One part of a mock exam, with its own time limit. */
data class MockSection(val id: String, val title: String, val minutes: Int, val questions: List<Exercise.Choice>)

/** The saved result of one mock exam. Section scores are percentages. */
data class MockResult(val level: String, val day: Long, val percent: Int, val sections: Map<String, Int>, val passed: Boolean)

/** Pure rules for scoring mock exams. */
object MockRules {
    /** Practice pass mark. It is NOT the official JLPT scoring, which uses scaled scores. */
    const val PASS_OVERALL = 60
    const val PASS_SECTION = 40

    fun percent(correct: Int, total: Int) = if (total == 0) 0 else correct * 100 / total

    fun passed(overall: Int, sections: Collection<Int>) = overall >= PASS_OVERALL && sections.all { it >= PASS_SECTION }

    /** Section ids ordered from the weakest to the strongest. */
    fun weakest(sections: Map<String, Int>): List<String> = sections.entries.sortedBy { it.value }.map { it.key }
}

/** Builds practice mock exams for N5 and N4 from the bundled content. */
class MockExams(
    private val content: Content,
    private val study: StudyContent,
    private val quiz: QuizFactory,
    private val random: Random = Random.Default,
) {
    val levels = listOf("N5", "N4")

    private fun levelOf(category: String) = if (category.startsWith(Course.N4_PREFIX)) "N4" else "N5"

    private fun choices(list: List<Exercise>) = list.filterIsInstance<Exercise.Choice>()

    fun build(level: String): List<MockSection> {
        val wordItems = content.categories.filter { levelOf(it.id) == level }
            .flatMap { quiz.deck("vocab/${it.id}") }.shuffled(random).take(10)
        val kanjiSets = content.kanjiLevels.filter { (it > Course.N5_KANJI_LEVELS) == (level == "N4") }
        val kanjiItems = kanjiSets.flatMap { quiz.deck("kanji/$it") }.shuffled(random).take(6)
        val vocab = choices(wordItems.map(quiz::meaningChoice) + kanjiItems.map(quiz::meaningChoice)).shuffled(random)

        val grammar = choices(
            content.grammar.filter { it.level == level }.flatMap { quiz.grammarExercises(it.id) },
        ).shuffled(random).take(12)

        val reading = study.readings.filter { it.level == level }.shuffled(random).take(2)
            .flatMap { study.exercises(it, "r") }
        val listening = study.dialogues.filter { it.level == level }.shuffled(random).take(2)
            .flatMap { study.exercises(it, "l") }

        return listOf(
            MockSection("vocab", "Vocabulary and kanji", 8, vocab),
            MockSection("grammar", "Grammar", 10, grammar),
            MockSection("reading", "Reading", 10, choices(reading)),
            MockSection("listening", "Listening", 8, choices(listening)),
        ).filter { it.questions.isNotEmpty() }
    }
}
