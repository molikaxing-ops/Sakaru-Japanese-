package com.sakura.japanese.data

/** Spaced-repetition state of one item. */
data class ItemStat(val box: Int = 0, val due: Long = 0, val seen: Int = 0, val wrong: Int = 0)

data class Progress(
    val xp: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastActiveDay: Long = -1,
    val xpByDay: Map<Long, Int> = emptyMap(),
    val lessons: Set<String> = emptySet(),
    val recent: List<String> = emptyList(),
    val items: Map<String, ItemStat> = emptyMap(),
    val mistakes: Set<String> = emptySet(),
    val answered: Int = 0,
    val correct: Int = 0,
    val perfectQuizzes: Int = 0,
    val written: Set<String> = emptySet(),
    val dailyGoal: Int = 50,
    val themeMode: String = "system",
    val showRomaji: Boolean = true,
)

/** Pure progress rules, kept free of Android classes so they can be unit tested. */
object Rules {
    private val intervals = longArrayOf(0, 1, 2, 4, 8, 16)
    const val MASTERED_BOX = 4
    private const val MAX_BOX = 5

    /** One missed day is forgiven, so a streak survives a rest day. */
    private const val GRACE_DAYS = 2

    fun currentStreak(p: Progress, today: Long): Int =
        if (p.lastActiveDay >= 0 && today - p.lastActiveDay <= GRACE_DAYS) p.streak else 0

    fun addXp(p: Progress, amount: Int, today: Long): Progress {
        val streak = when {
            p.lastActiveDay == today -> p.streak
            currentStreak(p, today) > 0 -> p.streak + 1
            else -> 1
        }
        return p.copy(
            xp = p.xp + amount,
            streak = streak,
            bestStreak = maxOf(streak, p.bestStreak),
            lastActiveDay = today,
            xpByDay = p.xpByDay + (today to ((p.xpByDay[today] ?: 0) + amount)),
        )
    }

    fun answer(p: Progress, id: String, correct: Boolean, today: Long): Progress {
        val old = p.items[id] ?: ItemStat()
        val box = if (correct) minOf(old.box + 1, MAX_BOX) else 0
        val stat = ItemStat(box, today + intervals[box], old.seen + 1, old.wrong + if (correct) 0 else 1)
        val next = p.copy(
            items = p.items + (id to stat),
            mistakes = if (correct) p.mistakes - id else p.mistakes + id,
            answered = p.answered + 1,
            correct = p.correct + if (correct) 1 else 0,
        )
        return if (correct) addXp(next, 2, today) else next
    }

    fun completeLesson(p: Progress, lesson: String, today: Long): Progress =
        if (lesson in p.lessons) p
        else addXp(p.copy(lessons = p.lessons + lesson), 20, today)

    fun visit(p: Progress, lesson: String): Progress =
        p.copy(recent = (listOf(lesson) + p.recent.filter { it != lesson }).take(5))

    fun dueItems(p: Progress, today: Long): List<String> =
        p.items.filter { it.value.due <= today }.entries.sortedBy { it.value.due }.map { it.key }

    fun mastered(p: Progress, prefix: String): Int =
        p.items.count { it.key.startsWith(prefix) && it.value.box >= MASTERED_BOX }
}
