package com.sakura.japanese

import com.sakura.japanese.data.ConvoStep
import com.sakura.japanese.data.Phase2Content
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Phase2State
import com.sakura.japanese.data.Progress
import com.sakura.japanese.data.StudyContent
import com.sakura.japanese.data.TravelRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Tests for the travel missions, destination readings, memories and badges added in version 3.0.0. */
class Phase3Test {
    private val open: (String) -> List<String> = { File("src/main/assets/$it").readLines(Charsets.UTF_8) }
    private val more = Phase2Content(open)
    private val study = StudyContent(open)
    private val ids = more.destinations.map { it.id }

    @Test
    fun everyDestinationHasOneMission() {
        assertEquals(8, ids.size)
        assertEquals(8, more.missions.size)
        ids.forEach { id ->
            val m = more.missionFor(id)
            assertNotNull(id, m)
            assertEquals(TravelRules.missionId(id), m!!.id)
        }
        assertEquals(ids.size, more.missions.map { it.id }.toSet().size)
    }

    @Test
    fun missionsAreWellFormed() {
        more.missions.forEach { m ->
            assertTrue(m.id, m.goal.isNotBlank() && m.type.isNotBlank() && m.convo.setup.isNotBlank())
            assertTrue(m.id, m.objectives.size >= 4)
            val replies = m.convo.steps.filterIsInstance<ConvoStep.Reply>()
            assertTrue(m.id, replies.size >= 5)
            assertTrue(m.id, m.convo.steps.any { it is ConvoStep.Npc })
            replies.forEachIndexed { i, r ->
                val where = "${m.id} reply $i"
                assertEquals(where, 4, r.options.size)
                assertEquals(where, 1, r.options.count { it.correct })
                assertEquals(where, 4, r.options.map { it.jp }.toSet().size)
                assertTrue(where, r.hint.isNotBlank())
                r.options.forEach { o ->
                    assertTrue(where, o.jp.isNotBlank() && o.kana.isNotBlank() && o.romaji.isNotBlank() && o.english.isNotBlank())
                    assertTrue(where, o.feedback.isNotBlank())
                }
            }
            m.convo.steps.filterIsInstance<ConvoStep.Npc>().forEach { n ->
                assertTrue(m.id, n.jp.isNotBlank() && n.romaji.isNotBlank() && n.english.isNotBlank())
            }
            // every reply follows a line of the other person
            m.convo.steps.forEachIndexed { i, step ->
                if (step is ConvoStep.Reply) assertTrue("${m.id} step $i", m.convo.steps.take(i).any { it is ConvoStep.Npc })
            }
        }
    }

    @Test
    fun existingConversationsAreUnchanged() {
        // missions live in their own file and the older conversations have no hints
        assertEquals(24, more.conversations.size)
        assertTrue(more.conversations.none { it.id.startsWith("m_") })
        more.conversations.flatMap { it.steps }.filterIsInstance<ConvoStep.Reply>().forEach { assertEquals("", it.hint) }
    }

    @Test
    fun destinationReadings() {
        assertEquals(8, study.travelReadings.size)
        // the general reading list keeps its ten texts
        assertEquals(10, study.readings.size)
        ids.forEach { id ->
            val t = study.travelReading(id)
            assertNotNull(id, t)
            assertEquals("t-$id", t!!.id)
            assertEquals(3, t.questions.size)
            assertTrue(t.lines.size >= 5)
            t.questions.forEach { q -> assertEquals(t.id, 4, (listOf(q.answer) + q.wrong).toSet().size) }
            assertNotNull(study.reading(t.id))
            assertEquals(3, study.exercises(t, "r").size)
        }
        assertTrue(study.readings.none { it.id.startsWith("t-") })
        assertNull(study.reading("t-nowhere"))
    }

    @Test
    fun memoriesAreComplete() {
        assertEquals(48, more.memories.size)
        assertEquals(48, more.memories.map { it.id }.toSet().size)
        assertEquals(48, more.memories.map { it.title }.toSet().size)
        ids.forEach { id ->
            val list = more.memoriesOf(id)
            assertEquals(id, TravelRules.TRIGGERS.toSet(), list.map { it.trigger }.toSet())
            assertEquals(id, 6, list.size)
            list.forEach { m ->
                assertEquals(TravelRules.memoryId(id, m.trigger), m.id)
                assertTrue(m.id, m.kana.isNotBlank() && m.romaji.isNotBlank() && m.english.isNotBlank() && m.emoji.isNotBlank())
            }
        }
    }

    @Test
    fun starsAndXp() {
        assertEquals(3, TravelRules.stars(0))
        assertEquals(2, TravelRules.stars(1))
        assertEquals(1, TravelRules.stars(2))
        assertEquals(1, TravelRules.stars(9))
        // first completion pays; a 3-star first run adds the bonus
        assertEquals(TravelRules.MISSION_XP, TravelRules.missionXp(1, 0))
        assertEquals(TravelRules.MISSION_XP + TravelRules.THREE_STAR_BONUS_XP, TravelRules.missionXp(3, 0))
        // later runs pay nothing, except the bonus once when the first 3 stars come
        assertEquals(0, TravelRules.missionXp(1, 2))
        assertEquals(0, TravelRules.missionXp(2, 2))
        assertEquals(TravelRules.THREE_STAR_BONUS_XP, TravelRules.missionXp(3, 2))
        assertEquals(0, TravelRules.missionXp(3, 3))
    }

    @Test
    fun memoriesAreFoundFromExistingProgress() {
        val empty = Phase2State()
        assertEquals(0, TravelRules.totalMemoriesFound(empty, ids))
        var s = empty.copy(visited = setOf("tokyo"))
        assertTrue(TravelRules.memoryFound(s, "tokyo", "visit"))
        assertFalse(TravelRules.memoryFound(s, "kyoto", "visit"))
        // someone who finished Tokyo before version 3.0 already has its visit and challenge memories
        s = s.copy(challenges = Phase2Rules.CHALLENGES.map { Phase2Rules.challengeId("tokyo", it) }.toSet())
        assertEquals(4, TravelRules.memoriesFound(s, "tokyo"))
        assertEquals("mission", TravelRules.nextStep(s, "tokyo"))
        s = s.copy(missions = mapOf(TravelRules.missionId("tokyo") to 2))
        assertTrue(TravelRules.memoryFound(s, "tokyo", "mission"))
        assertEquals("reading", TravelRules.nextStep(s, "tokyo"))
        assertFalse(TravelRules.mastered(s, "tokyo"))
        // a reading needs 80%
        s = s.copy(studyBest = mapOf(TravelRules.readingKey("tokyo") to 67))
        assertFalse(TravelRules.memoryFound(s, "tokyo", "reading"))
        s = s.copy(studyBest = mapOf(TravelRules.readingKey("tokyo") to 80))
        assertTrue(TravelRules.memoryFound(s, "tokyo", "reading"))
        assertEquals(6, TravelRules.memoriesFound(s, "tokyo"))
        assertTrue(TravelRules.mastered(s, "tokyo"))
        assertNull(TravelRules.nextStep(s, "tokyo"))
        assertEquals(1, TravelRules.masteredCount(s, ids))
    }

    @Test
    fun missionsDoNotChangeUnlocking() {
        // a destination still opens only when the one before it has its three challenges, whatever missions are done
        var s = Phase2State(missions = ids.associate { TravelRules.missionId(it) to 3 })
        assertTrue(Phase2Rules.unlocked(0, more.destinations, s, false))
        assertFalse(Phase2Rules.unlocked(1, more.destinations, s, false))
        s = s.copy(challenges = Phase2Rules.CHALLENGES.map { Phase2Rules.challengeId(ids[0], it) }.toSet())
        assertTrue(Phase2Rules.unlocked(1, more.destinations, s, false))
        assertFalse(Phase2Rules.unlocked(2, more.destinations, s, false))
        // the Tester Edition opens everything
        assertTrue(Phase2Rules.unlocked(7, more.destinations, Phase2State(), true))
    }

    @Test
    fun badgesKeepOldIdsAndAddNewOnes() {
        val old = listOf(
            "first_stamp", "three_stamps", "all_stamps", "points_100", "points_300", "chat_1", "chat_8", "chat_adv",
            "hand_10", "hand_50", "type_25", "daily_3", "daily_7", "grammar_30", "notebook_5", "marks_10", "cards_50",
            "placed", "active_14",
        )
        val list = Phase2Rules.achievements(Progress(), Phase2State(), more.destinations)
        assertEquals(list.map { it.id }.toSet().size, list.size)
        assertEquals(old, list.take(old.size).map { it.id })
        val added = list.drop(old.size).map { it.id }
        assertEquals(
            listOf("mission_1", "mission_4", "mission_all", "stars_3", "travel_read_4", "album_12", "album_all", "master_1", "master_all"),
            added,
        )
        assertTrue(list.none { it.earned })
    }

    @Test
    fun badgesAreEarnedFromMissionsAndMemories() {
        fun earned(s: Phase2State) = Phase2Rules.achievements(Progress(), s, more.destinations).filter { it.earned }.map { it.id }.toSet()
        val few = Phase2State(missions = mapOf("m_tokyo" to 3))
        assertTrue("mission_1" in earned(few))
        assertFalse("mission_4" in earned(few))
        val all = Phase2State(
            visited = ids.toSet(),
            challenges = ids.flatMap { d -> Phase2Rules.CHALLENGES.map { Phase2Rules.challengeId(d, it) } }.toSet(),
            missions = ids.associate { TravelRules.missionId(it) to 3 },
            studyBest = ids.associate { TravelRules.readingKey(it) to 100 },
        )
        val got = earned(all)
        listOf("mission_1", "mission_4", "mission_all", "stars_3", "travel_read_4", "album_12", "album_all", "master_1", "master_all")
            .forEach { assertTrue(it, it in got) }
    }

    @Test
    fun seasons() {
        assertEquals("spring", TravelRules.season(4))
        assertEquals("summer", TravelRules.season(7))
        assertEquals("autumn", TravelRules.season(10))
        assertEquals("winter", TravelRules.season(12))
        assertEquals("winter", TravelRules.season(1))
        (1..12).forEach { assertTrue(TravelRules.season(it) in setOf("spring", "summer", "autumn", "winter")) }
    }

    @Test
    fun newAssetFilesAreInPlace() {
        listOf("missions.tsv", "travel_reading.tsv", "memories.tsv").forEach {
            assertTrue(it, File("src/main/assets/$it").length() > 1000)
        }
    }
}
