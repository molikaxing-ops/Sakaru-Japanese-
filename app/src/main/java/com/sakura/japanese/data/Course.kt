package com.sakura.japanese.data

/** A lesson is addressed by an id that is also its screen route. */
data class Lesson(val id: String, val title: String, val level: String)

class Course(
    private val content: Content,
    private val allUnlocked: Boolean = false,
    /** Levels that were earned before and stay open even if new lessons lower the completion percentage. */
    private val latched: () -> Set<String> = { emptySet() },
) {
    val levels = listOf("N5", "N4", "N3", "N2", "N1")

    val lessons: List<Lesson> by lazy {
        val kana = listOf(
            "H/basic" to "Hiragana: basics",
            "H/dakuten" to "Hiragana: dakuten",
            "H/combo" to "Hiragana: combinations",
            "K/basic" to "Katakana: basics",
            "K/dakuten" to "Katakana: dakuten",
            "K/combo" to "Katakana: combinations",
            "K/extended" to "Katakana: modified sounds",
        ).map { Lesson("kana/${it.first}", it.second, "N5") }
        val grammar = content.grammar.filter { it.level == "N5" }
            .map { Lesson("grammar/${it.id}", it.title, "N5") }
        val vocab = content.categories.filter { !it.id.startsWith(N4_PREFIX) }
            .map { Lesson("vocab/${it.id}", "Words: ${it.title}", "N5") }
        val n4Vocab = content.categories.filter { it.id.startsWith(N4_PREFIX) }
            .map { Lesson("vocab/${it.id}", "Words: ${it.title}", "N4") }
        val kanji = content.kanjiLevels.filter { it <= N5_KANJI_LEVELS }
            .map { Lesson("kanji/$it", "Kanji: set $it", "N5") }
        val mixed = mutableListOf<Lesson>()
        val queues = listOf(grammar, vocab, kanji)
        for (i in 0 until queues.maxOf { it.size }) {
            queues.forEach { q -> if (i < q.size) mixed.add(q[i]) }
        }
        val n4Kanji = content.kanjiLevels.filter { it > N5_KANJI_LEVELS }
            .map { Lesson("kanji/$it", "Kanji: set $it", "N4") }
        val advanced = content.grammar.filter { it.level != "N5" }
            .map { Lesson("grammar/${it.id}", it.title, it.level) }
        kana + mixed + n4Vocab + n4Kanji + advanced
    }

    fun lessonsFor(level: String) = lessons.filter { it.level == level }

    fun lesson(id: String) = lessons.firstOrNull { it.id == id }

    fun completion(level: String, p: Progress): Float {
        val list = lessonsFor(level)
        return if (list.isEmpty()) 0f else list.count { it.id in p.lessons }.toFloat() / list.size
    }

    /** Whether the learner may open a level. The Tester Edition opens all of them. */
    fun unlocked(level: String, p: Progress): Boolean = allUnlocked || earned(level, p) || level in latched()

    /** A level is earned once 70% of the level before it is complete. */
    private fun earned(level: String, p: Progress): Boolean {
        val i = levels.indexOf(level)
        return i <= 0 || (earned(levels[i - 1], p) && completion(levels[i - 1], p) >= UNLOCK_AT)
    }

    fun currentLevel(p: Progress) = levels.last { earned(it, p) || it in latched() }

    /**
     * Levels to remember as earned: those earned now, and those that were earned when only the
     * lessons of version 2.0.0 and earlier existed. Lessons added later never take a level away.
     */
    fun levelsToLatch(p: Progress): Set<String> {
        val old: (Lesson) -> Boolean = { it.id !in content.plusLessonIds }
        fun earnedBefore(level: String): Boolean {
            val i = levels.indexOf(level)
            if (i <= 0) return true
            val list = lessonsFor(levels[i - 1]).filter(old)
            val share = if (list.isEmpty()) 0f else list.count { it.id in p.lessons }.toFloat() / list.size
            return earnedBefore(levels[i - 1]) && share >= UNLOCK_AT
        }
        return levels.filter { earned(it, p) || earnedBefore(it) }.toSet()
    }

    fun next(p: Progress): Lesson? = lessons.firstOrNull { it.id !in p.lessons && unlocked(it.level, p) }

    companion object {
        const val N5_KANJI_LEVELS = 6
        const val N4_PREFIX = "n4-"
        const val UNLOCK_AT = 0.7f
    }
}
