package com.sakura.japanese

import com.sakura.japanese.data.Content
import com.sakura.japanese.data.Course
import com.sakura.japanese.data.Exercise
import com.sakura.japanese.data.ItemStat
import com.sakura.japanese.data.MockExams
import com.sakura.japanese.data.MockRules
import com.sakura.japanese.data.Phase2Content
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Progress
import com.sakura.japanese.data.QuizFactory
import com.sakura.japanese.data.ReminderTime
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.SmartStudy
import com.sakura.japanese.data.StudyContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

/** Tests for the content and rules added in version 2.5.0 (Stage 1). */
class Phase25Test {
    private val open: (String) -> List<String> = { File("src/main/assets/$it").readLines(Charsets.UTF_8) }
    private val content = Content(open)
    private val study = StudyContent(open)
    private val more = Phase2Content(open)
    private val quiz = QuizFactory(content, Random(5))
    private val course = Course(content)

    @Test
    fun n4ContentIsComplete() {
        val n4 = content.categories.filter { it.id.startsWith("n4-") }
        assertEquals(5, n4.size)
        n4.forEach { c -> assertTrue(c.id, content.words.count { it.category == c.id } >= 15) }
        assertEquals(content.words.size, content.words.map { it.jp }.distinct().size)
        val n4Kanji = content.kanji.filter { it.level > Course.N5_KANJI_LEVELS }
        assertTrue(n4Kanji.size >= 40)
        assertEquals(content.kanji.size, content.kanji.map { it.char }.distinct().size)
        n4Kanji.forEach { assertTrue(it.char, !content.strokes[it.char].isNullOrEmpty()) }
        assertTrue(content.grammar.count { it.level == "N4" } >= 30)
        assertTrue(content.grammar.count { it.level == "N5" } >= 29)
    }

    @Test
    fun n4LessonsBelongToN4() {
        val n4 = course.lessonsFor("N4").map { it.id }
        assertTrue("vocab/n4-verbs" in n4)
        assertTrue("kanji/8" in n4 && "kanji/10" in n4)
        assertTrue(course.lessonsFor("N5").none { it.id.startsWith("vocab/n4-") })
        assertEquals(course.lessons.size, course.lessons.map { it.id }.distinct().size)
    }

    @Test
    fun addingLessonsNeverLocksAnEarnedLevel() {
        val old = course.lessonsFor("N5").filter { it.id !in content.plusLessonIds }
        val needed = Math.ceil(old.size * Course.UNLOCK_AT.toDouble()).toInt()
        val p = Progress(lessons = old.take(needed).map { it.id }.toSet())
        assertFalse("not earned with the new lessons counted", course.unlocked("N4", p))
        assertTrue("N4" in course.levelsToLatch(p))
        val latched = Course(content, latched = { course.levelsToLatch(p) })
        assertTrue(latched.unlocked("N4", p))
        assertEquals("N4", latched.currentLevel(p))
        // a new learner has nothing latched
        assertEquals(setOf("N5"), course.levelsToLatch(Progress()))
    }

    @Test
    fun readingAndListeningTextsAreWellFormed() {
        assertEquals(5, study.readings.count { it.level == "N5" })
        assertEquals(5, study.readings.count { it.level == "N4" })
        assertEquals(6, study.dialogues.count { it.level == "N5" })
        assertEquals(6, study.dialogues.count { it.level == "N4" })
        for (t in study.readings + study.dialogues) {
            assertTrue(t.id, t.lines.size >= 4 && t.questions.size >= 3)
            t.lines.forEach { assertTrue(t.id, it.jp.isNotBlank() && it.kana.isNotBlank() && it.romaji.isNotBlank() && it.english.isNotBlank()) }
            t.questions.forEach { q ->
                assertEquals(t.id + ": " + q.prompt, 4, (listOf(q.answer) + q.wrong).distinct().size)
                assertTrue(t.id, q.why.isNotBlank())
            }
        }
        assertEquals((study.readings + study.dialogues).size, (study.readings + study.dialogues).map { it.id }.distinct().size)
        val ex = study.exercises(study.dialogues.first(), "l")
        assertTrue(ex.all { it is Exercise.Choice && it.audio.isNotEmpty() && it.answer in it.options && it.itemId.startsWith("p2") })
        // reading questions must not be recorded in the Phase 1 review schedule
        assertTrue(study.exercises(study.readings.first(), "r").all { it.itemId.startsWith("p2") })
    }

    @Test
    fun dailyContentWasExpanded() {
        assertTrue(more.phrases.size >= 70)
        assertEquals(more.phrases.size, more.phrases.map { it.jp }.distinct().size)
        assertTrue(more.facts.size >= 60)
        assertEquals(more.facts.size, more.facts.distinct().size)
    }

    private fun topicOf(id: String) = SmartStudy.topics(content, course).first { it.id == id }

    @Test
    fun weakTopicsNeedEnoughEvidence() {
        val topics = SmartStudy.topics(content, course)
        val weak = topicOf("vocab/food")
        val fine = topicOf("vocab/family")
        val few = topicOf("vocab/travel")
        val items = mutableMapOf<String, ItemStat>()
        weak.itemKeys.forEach { items[it] = ItemStat(box = 0, due = 0, seen = 6, wrong = 4) }
        fine.itemKeys.forEach { items[it] = ItemStat(box = 4, due = 99, seen = 6, wrong = 0) }
        few.itemKeys.take(1).forEach { items[it] = ItemStat(box = 0, due = 0, seen = 2, wrong = 2) }
        val p = Progress(items = items)
        val stats = SmartStudy.stats(topics, p, today = 10)
        val found = SmartStudy.weakTopics(stats).map { it.topic.id }
        assertEquals(listOf("vocab/food"), found)
        val food = stats.first { it.topic.id == "vocab/food" }
        assertEquals(4.0 / 6.0, food.errorRate, 1e-9)
        assertEquals(0f, food.mastery, 0f)
        assertEquals(1f, stats.first { it.topic.id == "vocab/family" }.mastery, 0f)
    }

    @Test
    fun revisionUsesWeakItemsOnlyOnceAndRespectsTheLimit() {
        val topics = SmartStudy.topics(content, course)
        val a = topicOf("vocab/food")
        val b = topicOf("grammar/${content.grammar.first { it.level == "N5" }.id}")
        val items = mutableMapOf<String, ItemStat>()
        a.itemKeys.forEach { items[it] = ItemStat(box = 0, due = 0, seen = 5, wrong = 3) }
        b.itemKeys.forEach { items[it] = ItemStat(box = 1, due = 0, seen = 5, wrong = 2) }
        val mastered = a.itemKeys.first()
        items[mastered] = ItemStat(box = 5, due = 99, seen = 9, wrong = 3)
        val p = Progress(items = items)
        val weak = SmartStudy.weakTopics(SmartStudy.stats(topics, p, 10))
        val ids = SmartStudy.revisionIds(weak, p, 10, limit = 12)
        assertTrue(ids.size <= 12 && ids.size > 4)
        assertEquals(ids.size, ids.distinct().size)
        assertFalse(mastered in ids)
        assertTrue(ids.any { it in a.itemKeys } && ids.any { it in b.itemKeys })
        // the ids can be turned back into exercises (a few sentence-building items may be too short to rebuild)
        assertTrue(ids.mapNotNull { quiz.fromId(it) }.size >= ids.size - 3)
    }

    @Test
    fun recommendationsPutDueReviewFirstAndStayShort() {
        val list = SmartStudy.recommendations(
            due = 7, weak = emptyList(), notebookSize = 3, next = course.lessons.first(),
            readingTodo = study.readings.first(), listeningTodo = study.dialogues.first(), mockTaken = false,
        )
        assertTrue(list.size <= 5)
        assertEquals("session/daily/all", list.first().route)
        val none = SmartStudy.recommendations(0, emptyList(), 0, null, null, null, true)
        assertTrue(none.isEmpty())
    }

    @Test
    fun dailyChallengeSkipsFinishedItems() {
        val list = listOf("a", "b", "c")
        assertEquals("b", SmartStudy.rotate(list, 1) { false })
        assertEquals("c", SmartStudy.rotate(list, 1) { it == "b" })
        assertEquals("b", SmartStudy.rotate(list, 1) { true })
        assertNull(SmartStudy.rotate(emptyList<String>(), 1) { false })
    }

    @Test
    fun mockExamsAreCompleteAndFair() {
        val exams = MockExams(content, study, quiz, Random(3))
        for (level in exams.levels) {
            val sections = exams.build(level)
            assertEquals(level, listOf("vocab", "grammar", "reading", "listening"), sections.map { it.id })
            for (s in sections) {
                assertTrue(level + s.id, s.questions.size >= 6)
                s.questions.forEach {
                    assertTrue(it.answer in it.options)
                    assertEquals(it.options.size, it.options.distinct().size)
                }
            }
            assertTrue(sections.last().questions.all { it.audio.isNotEmpty() })
        }
        // N4 mock exams draw on N4 material, N5 ones do not
        val n4Words = content.words.filter { it.category.startsWith("n4-") }.map { "v:${it.jp}" }.toSet()
        val n5Vocab = exams.build("N5").first().questions.filter { it.itemId.startsWith("v:") }
        assertTrue(n5Vocab.none { it.itemId in n4Words })
    }

    @Test
    fun mockScoringUsesPracticePassMarks() {
        assertEquals(75, MockRules.percent(30, 40))
        assertEquals(0, MockRules.percent(0, 0))
        assertTrue(MockRules.passed(65, listOf(80, 50, 45, 85)))
        assertFalse(MockRules.passed(59, listOf(80, 80, 80, 40)))
        assertFalse(MockRules.passed(70, listOf(100, 100, 100, 39)))
        assertEquals(listOf("listening", "reading", "vocab"), MockRules.weakest(mapOf("vocab" to 90, "reading" to 50, "listening" to 20)))
    }

    @Test
    fun reminderIsAlwaysInTheFuture() {
        val zone = ZoneId.of("Asia/Phnom_Penh")
        val now = ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val today19 = ReminderTime.nextTrigger(now, 19, 0, zone)
        assertEquals(ZonedDateTime.of(2026, 12, 18, 19, 0, 0, 0, zone).toInstant().toEpochMilli(), today19)
        val tomorrow9 = ReminderTime.nextTrigger(now, 9, 30, zone)
        assertEquals(ZonedDateTime.of(2026, 12, 19, 9, 30, 0, 0, zone).toInstant().toEpochMilli(), tomorrow9)
        // exactly now means tomorrow, so the alarm never fires twice
        assertEquals(ZonedDateTime.of(2026, 12, 19, 10, 0, 0, 0, zone).toInstant().toEpochMilli(), ReminderTime.nextTrigger(now, 10, 0, zone))
    }

    @Test
    fun existingProgressIsUntouchedByNewItemIds() {
        // Reading and listening answers use ids starting with "p2", which the Phase 1 review schedule ignores.
        val p = Rules.answer(Progress(), "v:水", true, 5)
        assertEquals(1, p.items.size)
        assertTrue(p.items.keys.none { it.startsWith("p2") })
    }

    @Test
    fun placementOpensTheRecommendedLevelAndEarlierOnes() {
        val levels = course.levels
        assertEquals(setOf("N5"), Phase2Rules.placementUnlocks("N5", levels))
        assertEquals(setOf("N5", "N4"), Phase2Rules.placementUnlocks("N4", levels))
        assertEquals(setOf("N5", "N4", "N3"), Phase2Rules.placementUnlocks("N3", levels))
        assertTrue(Phase2Rules.placementUnlocks("unknown", levels).isEmpty())
        // a learner placed at N4 can open N4, but N3 still needs 70% of N4
        val p = Progress()
        val placed = Course(content, latched = { Phase2Rules.placementUnlocks("N4", levels) })
        assertTrue(placed.unlocked("N4", p))
        assertFalse(placed.unlocked("N3", p))
        assertEquals("N4", placed.currentLevel(p))
        // the tester edition is open either way
        assertTrue(Course(content, allUnlocked = true).unlocked("N1", p))
    }
}
