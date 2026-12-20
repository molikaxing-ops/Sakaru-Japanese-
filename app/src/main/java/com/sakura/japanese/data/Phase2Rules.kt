package com.sakura.japanese.data

import java.time.LocalDate
import kotlin.math.ln
import kotlin.random.Random

data class Achievement(val id: String, val emoji: String, val title: String, val how: String, val earned: Boolean)

/** Pure Phase 2 rules, free of Android classes so they can be unit tested. */
object Phase2Rules {
    val CHALLENGES = listOf("vocab", "grammar", "talk")
    val DAILY_ACTIVITIES = listOf("word", "phrase", "kanji", "grammar", "culture", "quiz")

    private const val POINTS_VISIT = 5
    private const val POINTS_CHALLENGE = 10
    private const val POINTS_DESTINATION = 25

    fun challengeId(destination: String, kind: String) = "$destination:$kind"

    fun challengesDone(s: Phase2State, destination: String) =
        CHALLENGES.count { challengeId(destination, it) in s.challenges }

    fun completed(s: Phase2State, destination: String) = challengesDone(s, destination) == CHALLENGES.size

    /** A destination opens when the one before it is complete. The Tester Edition opens all of them. */
    fun unlocked(index: Int, all: List<Destination>, s: Phase2State, everythingOpen: Boolean) =
        everythingOpen || index <= 0 || completed(s, all[index - 1].id)

    fun explorationPoints(s: Phase2State, all: List<Destination>): Int {
        val ids = all.map { it.id }.toSet()
        val visits = s.visited.count { it in ids }
        val challenges = s.challenges.count { it.substringBefore(':') in ids }
        val finished = all.count { completed(s, it.id) }
        return visits * POINTS_VISIT + challenges * POINTS_CHALLENGE + finished * POINTS_DESTINATION
    }

    fun maxPoints(all: List<Destination>) =
        all.size * (POINTS_VISIT + CHALLENGES.size * POINTS_CHALLENGE + POINTS_DESTINATION)

    fun travellerRank(points: Int): String = when {
        points < 30 -> "Tourist 旅行者"
        points < 100 -> "Traveller 旅人"
        points < 200 -> "Explorer 探検家"
        points < 350 -> "Wayfarer 風来坊"
        else -> "Japan master 日本通"
    }

    /** Words are due, new or easy. Missed words weigh more; mastered words weigh very little. */
    fun weight(stat: ItemStat?, today: Long): Double {
        if (stat == null) return 1.0
        val missed = minOf(stat.wrong, 6)
        return if (stat.due <= today) {
            val late = minOf(today - stat.due, 5L).toDouble()
            if (stat.box >= Rules.MASTERED_BOX) 1.0 + 0.2 * late else 2.0 + 0.5 * missed + 0.2 * late
        } else {
            if (stat.box >= Rules.MASTERED_BOX) 0.05 else 0.25 + 0.2 * missed
        }
    }

    /**
     * Picks words for a review session by weighted random choice without replacement
     * (Efraimidis-Spirakis), keeping the number of brand new words small.
     */
    fun pickCards(
        words: List<Word>,
        p: Progress,
        today: Long,
        random: Random,
        count: Int,
        newLimit: Int,
    ): List<Word> {
        val keyed = words.map { w ->
            val stat = p.items["v:${w.jp}"]
            val key = ln(random.nextDouble().coerceAtLeast(1e-9)) / weight(stat, today)
            Triple(w, key, stat == null)
        }.sortedByDescending { it.second }
        val result = mutableListOf<Word>()
        var fresh = 0
        for ((word, _, isNew) in keyed) {
            if (result.size >= count) break
            if (isNew) {
                if (fresh >= newLimit) continue
                fresh++
            }
            result.add(word)
        }
        return result
    }

    private val boxDays = longArrayOf(0, 1, 2, 4, 8, 16)

    /** "Easy" rating: counts as correct, then moves the word one box further. */
    fun makeEasier(p: Progress, id: String, today: Long): Progress {
        val stat = p.items[id] ?: return p
        val box = minOf(stat.box + 1, boxDays.size - 1)
        return p.copy(items = p.items + (id to stat.copy(box = box, due = today + boxDays[box])))
    }

    /** Counts of items per Leitner box, for the statistics screen. */
    fun boxCounts(p: Progress): IntArray {
        val counts = IntArray(boxDays.size)
        p.items.values.forEach { counts[it.box.coerceIn(0, boxDays.size - 1)]++ }
        return counts
    }

    data class Placement(val level: String, val headline: String, val advice: String)

    /** [scores] maps tier names N5, N4, N3 and N2-N1 to (correct, total). */
    fun placement(scores: Map<String, Pair<Int, Int>>): Placement {
        fun ok(tier: String): Boolean {
            val (right, total) = scores[tier] ?: return false
            return total > 0 && right * 100 >= total * 60
        }
        val n5 = scores["N5"] ?: (0 to 1)
        return when {
            !ok("N5") && n5.first * 100 < n5.second * 30 -> Placement(
                "N5", "Start from the very beginning",
                "Begin with the hiragana lessons, then katakana and your first words.",
            )
            !ok("N5") -> Placement(
                "N5", "Solid start: N5 basics",
                "You know some basics. Revise kana and vocabulary, then work through the N5 grammar.",
            )
            !ok("N4") -> Placement(
                "N4", "You are around N5, ready for N4",
                "Finish the N5 grammar lessons, then open the N4 path.",
            )
            !ok("N3") -> Placement(
                "N3", "You are around N4",
                "Review N4 grammar, then try the N3 previews.",
            )
            !ok("N2-N1") -> Placement(
                "N2", "You are around N3",
                "Strong work. The N3 and N2 previews are a good next step.",
            )
            else -> Placement(
                "N1", "Advanced",
                "Impressive. Use the N2 and N1 previews and the dictionary to keep growing.",
            )
        }
    }

    /**
     * Levels that a placement result opens: the recommended level and every earlier one, so they stay open for
     * revision. Higher levels are not touched and still follow the normal 70% rule.
     */
    fun placementUnlocks(level: String, levels: List<String>): Set<String> {
        val i = levels.indexOf(level)
        return if (i < 0) emptySet() else levels.take(i + 1).toSet()
    }

    /** The cells of one month as epoch days, with nulls before the first day (weeks start on Sunday). */
    fun monthCells(year: Int, month: Int): List<Long?> {
        val first = LocalDate.of(year, month, 1)
        val lead = first.dayOfWeek.value % 7 // Sunday = 0
        val cells = mutableListOf<Long?>()
        repeat(lead) { cells.add(null) }
        for (d in 1..first.lengthOfMonth()) cells.add(first.withDayOfMonth(d).toEpochDay())
        return cells
    }

    fun dailyComplete(s: Phase2State, day: Long) = s.dailyDone[day]?.containsAll(DAILY_ACTIVITIES) == true

    fun achievements(p: Progress, s: Phase2State, destinations: List<Destination>): List<Achievement> {
        val finished = destinations.count { completed(s, it.id) }
        val points = explorationPoints(s, destinations)
        val dailyDays = s.dailyDone.keys.count { dailyComplete(s, it) }
        fun c(name: String) = s.counters[name] ?: 0
        val ids = destinations.map { it.id }
        val memories = TravelRules.totalMemoriesFound(s, ids)
        val allMemories = ids.size * TravelRules.TRIGGERS.size
        return listOf(
            Achievement("first_stamp", "🎫", "First stamp", "Complete one Japan Journey destination", finished >= 1),
            Achievement("three_stamps", "🧳", "Rail pass", "Complete 3 destinations", finished >= 3),
            Achievement("all_stamps", "🗾", "Japan master", "Complete all ${destinations.size} destinations", finished >= destinations.size),
            Achievement("points_100", "🧭", "Explorer", "Earn 100 exploration points", points >= 100),
            Achievement("points_300", "⛰️", "Pathfinder", "Earn 300 exploration points", points >= 300),
            Achievement("chat_1", "💬", "First chat", "Finish a conversation", s.convos.isNotEmpty()),
            Achievement("chat_8", "🗣️", "Chatterbox", "Finish 8 different conversations", s.convos.size >= 8),
            Achievement("chat_adv", "🎓", "Smooth talker", "Finish an advanced conversation with no wrong reply", c("convo_adv_perfect") > 0),
            Achievement("hand_10", "✍️", "Steady hand", "Write 10 characters the app recognises", c("hw_ok") >= 10),
            Achievement("hand_50", "🖌️", "Brush master", "Write 50 characters the app recognises", c("hw_ok") >= 50),
            Achievement("type_25", "⌨️", "Typist", "Give 25 correct answers in Japanese typing", c("kb_ok") >= 25),
            Achievement("daily_3", "📅", "Three days", "Finish every Daily Japanese activity on 3 days", dailyDays >= 3),
            Achievement("daily_7", "🌅", "Daily habit", "Finish every Daily Japanese activity on 7 days", dailyDays >= 7),
            Achievement("grammar_30", "📐", "Grammar gardener", "Give 30 correct grammar practice answers", c("gp_ok") >= 30),
            Achievement("notebook_5", "📓", "Fixer", "Fix 5 mistakes from your notebook", c("nb_fixed") >= 5),
            Achievement("marks_10", "⭐", "Collector", "Bookmark 10 words", s.bookmarks.size >= 10),
            Achievement("cards_50", "🃏", "Card shark", "Review 50 smart flashcards", c("cards") >= 50),
            Achievement("placed", "🧪", "Placed", "Take the placement test", s.placement.isNotEmpty()),
            Achievement("active_14", "🗓️", "Regular", "Study on 14 different days", p.xpByDay.size >= 14),
            // Added in 3.0 (travel missions, readings and memories). New entries go at the end.
            Achievement("mission_1", "🎒", "First mission", "Finish a travel mission", TravelRules.missionsDone(s, ids) >= 1),
            Achievement("mission_4", "🧭", "Mission runner", "Finish 4 travel missions", TravelRules.missionsDone(s, ids) >= 4),
            Achievement("mission_all", "🏅", "Mission master", "Finish all ${ids.size} travel missions", ids.isNotEmpty() && TravelRules.missionsDone(s, ids) >= ids.size),
            Achievement("stars_3", "🌟", "Three-star traveller", "Earn 3 stars on 3 different missions", TravelRules.threeStarMissions(s, ids) >= 3),
            Achievement("travel_read_4", "📖", "Travel reader", "Pass 4 destination readings with 80% or more", TravelRules.readingsDone(s, ids) >= 4),
            Achievement("album_12", "📸", "Memory keeper", "Collect 12 travel memories", memories >= 12),
            Achievement("album_all", "🖼️", "Full album", "Collect all $allMemories travel memories", allMemories > 0 && memories >= allMemories),
            Achievement("master_1", "🎖️", "Destination master", "Master one destination: challenges, mission, reading and all 6 memories", TravelRules.masteredCount(s, ids) >= 1),
            Achievement("master_all", "🏆", "Journey legend", "Master every destination", ids.isNotEmpty() && TravelRules.masteredCount(s, ids) >= ids.size),
        )
    }
}
