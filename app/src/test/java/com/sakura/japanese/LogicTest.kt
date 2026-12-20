package com.sakura.japanese

import com.sakura.japanese.data.Content
import com.sakura.japanese.data.Course
import com.sakura.japanese.data.Exercise
import com.sakura.japanese.data.Progress
import com.sakura.japanese.data.QuizFactory
import com.sakura.japanese.data.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class LogicTest {
    private val content = Content { File("src/main/assets/$it").readLines(Charsets.UTF_8) }
    private val quiz = QuizFactory(content, Random(1))

    @Test
    fun contentLoads() {
        assertEquals(46, content.kana.count { it.script == "H" && it.group == "basic" })
        assertEquals(15, content.categories.size) // 10 original topics + 5 N4 topics added in 2.5.0
        assertTrue(content.words.size >= 200)
        assertTrue(content.kanji.size >= 100)
        assertTrue(content.grammar.all { it.examples.isNotEmpty() && it.questions.isNotEmpty() })
        assertTrue(content.foreignWords.isNotEmpty())
        assertTrue(content.dictionary.size > 10000)
    }

    @Test
    fun everyCharacterHasStrokes() {
        val needed = content.kana.flatMap { k -> k.char.map { it.toString() } } + content.kanji.map { it.char }
        assertTrue(needed.all { !content.strokes[it].isNullOrEmpty() })
    }

    @Test
    fun choicesAreUniqueAndContainTheAnswer() {
        val exercises = quiz.deck("all").flatMap {
            listOf(quiz.meaningChoice(it), quiz.recognition(it), quiz.listening(it))
        }
        exercises.filterIsInstance<Exercise.Choice>().forEach {
            assertEquals(it.options.size, it.options.distinct().size)
            assertTrue(it.answer in it.options)
        }
    }

    @Test
    fun everyLessonHasSomethingToPractise() {
        Course(content).lessons.forEach {
            val id = it.id
            val size = if (id.startsWith("grammar/")) quiz.grammarExercises(id.substringAfter('/')).size
            else quiz.deck(id).size
            assertTrue(id, size > 0)
        }
    }

    @Test
    fun onlyTheTesterEditionStartsWithEveryLevelOpen() {
        val normal = Course(content)
        val tester = Course(content, allUnlocked = true)
        assertEquals(listOf("N5"), normal.levels.filter { normal.unlocked(it, Progress()) })
        assertTrue(tester.levels.all { tester.unlocked(it, Progress()) })
        assertEquals("N5", tester.currentLevel(Progress()))
    }

    @Test
    fun oneMissedDayKeepsTheStreak() {
        var p = Rules.addXp(Progress(), 5, 100)
        p = Rules.addXp(p, 5, 101)
        p = Rules.addXp(p, 5, 103)
        assertEquals(3, p.streak)
        assertEquals(0, Rules.currentStreak(p, 106))
        assertEquals(1, Rules.addXp(p, 5, 106).streak)
    }

    @Test
    fun wrongAnswersGoToMistakeReviewUntilFixed() {
        var p = Rules.answer(Progress(), "k:あ", false, 10)
        assertTrue("k:あ" in p.mistakes)
        p = Rules.answer(p, "k:あ", true, 10)
        assertTrue(p.mistakes.isEmpty())
        assertEquals(11L, p.items.getValue("k:あ").due)
    }
}
