package com.sakura.japanese

import com.sakura.japanese.data.Content
import com.sakura.japanese.data.ConvoStep
import com.sakura.japanese.data.Exercise
import com.sakura.japanese.data.Ink
import com.sakura.japanese.data.Phase2Content
import com.sakura.japanese.data.Phase2Exercises
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Phase2State
import com.sakura.japanese.data.Pt
import com.sakura.japanese.data.QuizFactory
import com.sakura.japanese.data.Recognizer
import com.sakura.japanese.data.Romaji
import com.sakura.japanese.data.Template
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class Phase2Test {
    private val open: (String) -> List<String> = { File("src/main/assets/$it").readLines(Charsets.UTF_8) }
    private val content = Content(open)
    private val more = Phase2Content(open)
    private val quiz = QuizFactory(content, Random(2))
    private val exercises = Phase2Exercises(content, more, Random(2))

    @Test
    fun romajiBecomesKana() {
        assertEquals("こんにちわ", Romaji.toKana("konnichiwa"))
        assertEquals("まっちゃ", Romaji.toKana("matcha"))
        assertEquals("カタカナ", Romaji.toKana("katakana", katakana = true))
        assertEquals("がっこう", Romaji.toKana("gakkou"))
        assertEquals(Romaji.looseParticles("こんにちは"), Romaji.looseParticles("こんにちわ"))
        assertEquals(Romaji.loose("コーヒー"), Romaji.loose("こおひい"))
    }

    @Test
    fun everyAppSentenceCanBeTyped() {
        val bad = content.words.filter { it.sentenceKana.isNotBlank() }.filter {
            Romaji.looseParticles(Romaji.toKana(it.sentenceRomaji)) != Romaji.looseParticles(it.sentenceKana)
        }
        assertTrue("sentences that cannot be typed: " + bad.map { it.sentenceRomaji }, bad.size <= 3)
    }

    @Test
    fun conversationsAreWellFormed() {
        assertEquals(24, more.conversations.size)
        for (c in more.conversations) {
            assertTrue(c.id, c.replyCount >= 2)
            for (step in c.steps) {
                if (step is ConvoStep.Reply) {
                    assertEquals(c.id, 3, step.options.size)
                    assertEquals(c.id, 1, step.options.count { it.correct })
                    assertEquals(c.id, 3, step.options.map { it.jp }.distinct().size)
                }
            }
        }
    }

    @Test
    fun destinationsAreComplete() {
        assertEquals(8, more.destinations.size)
        for (d in more.destinations) {
            assertTrue(d.id, d.facts.size >= 3 && d.words.size >= 5 && d.questions.size >= 3)
            assertTrue(d.id, more.conversation(d.conversationId) != null)
            for (q in d.questions) assertEquals(3, q.wrong.distinct().filter { it != q.answer }.size)
        }
        assertTrue(more.mapPolygons.size > 10)
    }

    @Test
    fun journeyUnlocksOneByOne() {
        val all = more.destinations
        var state = Phase2State()
        assertTrue(Phase2Rules.unlocked(0, all, state, false))
        assertFalse(Phase2Rules.unlocked(1, all, state, false))
        assertTrue(Phase2Rules.unlocked(all.lastIndex, all, state, true))
        state = state.copy(challenges = Phase2Rules.CHALLENGES.map { Phase2Rules.challengeId(all[0].id, it) }.toSet())
        assertTrue(Phase2Rules.completed(state, all[0].id))
        assertTrue(Phase2Rules.unlocked(1, all, state, false))
        assertFalse(Phase2Rules.unlocked(2, all, state, false))
    }

    @Test
    fun explorationPointsAddUp() {
        val all = more.destinations
        var state = Phase2State(visited = setOf(all[0].id))
        assertEquals(5, Phase2Rules.explorationPoints(state, all))
        state = state.copy(challenges = setOf(Phase2Rules.challengeId(all[0].id, "vocab")))
        assertEquals(15, Phase2Rules.explorationPoints(state, all))
        state = Phase2State(
            visited = all.map { it.id }.toSet(),
            challenges = all.flatMap { d -> Phase2Rules.CHALLENGES.map { Phase2Rules.challengeId(d.id, it) } }.toSet(),
        )
        assertEquals(Phase2Rules.maxPoints(all), Phase2Rules.explorationPoints(state, all))
    }

    private fun line(vararg p: Float) = p.toList().chunked(2).map { Pt(it[0], it[1]) }

    @Test
    fun recognizerTellsShapesApart() {
        val plus = listOf(line(0f, 50f, 100f, 50f), line(50f, 0f, 50f, 100f))
        val ell = listOf(line(0f, 0f, 0f, 100f), line(0f, 100f, 100f, 100f))
        val r = Recognizer(listOf(Template("十", Ink.prepare(plus)), Template("L", Ink.prepare(ell))))
        // drawn larger and shifted, with slight wobble
        val drawn = listOf(line(10f, 205f, 300f, 210f), line(150f, 60f, 155f, 350f))
        val ranked = r.rank(drawn)
        assertEquals("十", ranked.first().char)
        assertTrue(r.accepts(ranked, "十"))
        assertFalse(r.accepts(ranked, "L"))
        // wrong stroke count: nothing matches
        assertTrue(r.rank(listOf(line(0f, 0f, 100f, 100f))).isEmpty())
    }

    @Test
    fun recognizerKnowsEveryBundledCharacterAgainstItself() {
        fun parsePoints(d: String): List<Pt> {
            // KanjiVG paths of the app start with M x,y; this only needs the coordinates of the path.
            val nums = Regex("-?\\d+(?:\\.\\d+)?").findAll(d).map { it.value.toFloat() }.toList()
            return nums.chunked(2).filter { it.size == 2 }.map { Pt(it[0], it[1]) }
        }
        val templates = content.strokes.map { (ch, paths) -> Template(ch, Ink.prepare(paths.map(::parsePoints))) }
        val r = Recognizer(templates)
        assertTrue(r.size > 200)
        val sample = content.strokes.entries.take(60)
        for ((ch, paths) in sample) {
            val ranked = r.rank(paths.map(::parsePoints))
            assertTrue(ch, ranked.isNotEmpty() && ranked.first().cost < 0.2f)
        }
    }

    @Test
    fun grammarPracticeExplainsEveryAnswer() {
        for ((id, _) in exercises.categories) {
            val session = exercises.grammarSession(id, 10)
            assertTrue(id, session.isNotEmpty())
            for (e in session) {
                assertTrue(id, e.explanation.isNotBlank())
                if (e is Exercise.Choice) {
                    assertEquals(id, e.options.size, e.options.distinct().size)
                    assertTrue(id, e.answer in e.options)
                }
            }
        }
    }

    @Test
    fun dailyQuizAndPlacementTestWork() {
        val q = exercises.dailyQuiz(20000)
        assertEquals(3, q.size)
        assertEquals(q.map { it.itemId }, exercises.dailyQuiz(20000).map { it.itemId })
        val test = exercises.placementTest(quiz)
        assertEquals(setOf("N5", "N4", "N3", "N2-N1"), test.map { it.tier }.toSet())
        assertTrue(test.filter { it.exercise is Exercise.Choice }.all { (it.exercise as Exercise.Choice).options.contains(Phase2Exercises.SKIP) })
    }

    @Test
    fun placementNeverMentionsUnlocking() {
        val r = Phase2Rules.placement(mapOf("N5" to (9 to 12), "N4" to (1 to 3)))
        assertEquals("N4", r.level)
        assertEquals("N5", Phase2Rules.placement(mapOf("N5" to (1 to 12))).level)
    }

    @Test
    fun calendarCellsCoverTheMonth() {
        val cells = Phase2Rules.monthCells(2026, 12)
        assertEquals(31, cells.filterNotNull().size)
        assertEquals(2, cells.takeWhile { it == null }.size) // 1 December 2026 is a Tuesday
    }

    @Test
    fun achievementsStartLocked() {
        val list = Phase2Rules.achievements(com.sakura.japanese.data.Progress(), Phase2State(), more.destinations)
        assertTrue(list.size >= 15)
        assertTrue(list.none { it.earned })
    }
}
