package com.sakura.japanese.data

import kotlin.math.min

/** A group of study items that belongs to one lesson: a vocabulary topic, a grammar point or a kanji set. */
data class Topic(
    val id: String,
    val title: String,
    /** vocab, grammar or kanji. */
    val kind: String,
    val level: String,
    /** The screen route of the lesson. */
    val route: String,
    /** Keys used in [Progress.items]. */
    val itemKeys: Set<String>,
)

/** How well the learner knows a [Topic]. */
data class TopicStat(
    val topic: Topic,
    /** Items answered at least once. */
    val seen: Int,
    val mastered: Int,
    /** Answers given in total, and how many were wrong. */
    val attempts: Int,
    val wrong: Int,
    /** Items whose review date has come. */
    val due: Int,
) {
    val total: Int get() = topic.itemKeys.size
    val errorRate: Double get() = if (attempts == 0) 0.0 else wrong.toDouble() / attempts
    val mastery: Float get() = if (total == 0) 0f else mastered.toFloat() / total
}

data class Recommendation(val emoji: String, val title: String, val detail: String, val route: String)

/** Pure rules for weak-topic detection, revision and the daily review suggestions. Free of Android classes. */
object SmartStudy {
    /** A topic needs this many answers before it can be called weak, so one slip proves nothing. */
    const val MIN_ATTEMPTS = 4
    const val WEAK_ERROR_RATE = 0.25

    /** One topic per lesson of the course. Lessons without trackable items (kana) are skipped. */
    fun topics(content: Content, course: Course): List<Topic> {
        fun level(id: String) = course.lesson(id)?.level ?: "N5"
        val vocab = content.categories.map { c ->
            val id = "vocab/${c.id}"
            Topic(id, c.title, "vocab", level(id), id, content.words.filter { it.category == c.id }.map { "v:${it.jp}" }.toSet())
        }
        val grammar = content.grammar.map { g ->
            val id = "grammar/${g.id}"
            val keys = g.questions.indices.map { "g:${g.id}:$it" } + g.examples.indices.map { "b:${g.id}:$it" }
            Topic(id, g.title, "grammar", g.level, id, keys.toSet())
        }
        val kanji = content.kanjiLevels.map { n ->
            val id = "kanji/$n"
            Topic(id, "Kanji set $n", "kanji", level(id), id, content.kanji.filter { it.level == n }.map { "j:${it.char}" }.toSet())
        }
        return vocab + grammar + kanji
    }

    fun stats(topics: List<Topic>, p: Progress, today: Long): List<TopicStat> = topics.map { t ->
        val known = t.itemKeys.mapNotNull { key -> p.items[key] }
        TopicStat(
            topic = t,
            seen = known.size,
            mastered = known.count { it.box >= Rules.MASTERED_BOX },
            attempts = known.sumOf { it.seen },
            wrong = known.sumOf { it.wrong },
            due = known.count { it.due <= today },
        )
    }

    /** Higher means weaker. Based on the share of wrong answers, trusted more as answers pile up, plus overdue items. */
    fun weakness(s: TopicStat): Double {
        val trust = 0.5 + 0.5 * min(s.attempts, 20) / 20.0
        val overdue = if (s.total == 0) 0.0 else s.due.toDouble() / s.total
        return s.errorRate * trust + 0.2 * overdue
    }

    fun weakTopics(stats: List<TopicStat>, limit: Int = 5): List<TopicStat> =
        stats.filter { it.attempts >= MIN_ATTEMPTS && it.errorRate >= WEAK_ERROR_RATE }
            .sortedByDescending(::weakness)
            .take(limit)

    /**
     * Item ids for a personalised revision session. Items are taken from the weakest topics in turn,
     * the most often missed first. If there are few weak items, other due items fill the session.
     */
    fun revisionIds(weak: List<TopicStat>, p: Progress, today: Long, limit: Int = 15): List<String> {
        val queues = weak.map { s ->
            s.topic.itemKeys
                .mapNotNull { key -> p.items[key]?.let { key to it } }
                .filter { (_, stat) -> stat.wrong > 0 && (stat.box < Rules.MASTERED_BOX || stat.due <= today) }
                .sortedWith(compareByDescending<Pair<String, ItemStat>> { it.second.wrong }.thenBy { it.second.due })
                .map { it.first }
                .toMutableList()
        }
        val result = LinkedHashSet<String>()
        while (result.size < limit && queues.any { it.isNotEmpty() }) {
            for (q in queues) if (q.isNotEmpty() && result.size < limit) result.add(q.removeAt(0))
        }
        if (result.size < limit) {
            for (id in Rules.dueItems(p, today)) {
                if (result.size >= limit) break
                result.add(id)
            }
        }
        return result.toList()
    }

    /**
     * Picks today's item from a list. It starts at the position for [day] and takes the first one
     * that is not [done], so a daily challenge does not repeat something already finished.
     */
    fun <T> rotate(list: List<T>, day: Long, done: (T) -> Boolean): T? {
        if (list.isEmpty()) return null
        val start = Math.floorMod(day, list.size.toLong()).toInt()
        for (i in list.indices) {
            val item = list[(start + i) % list.size]
            if (!done(item)) return item
        }
        return list[start]
    }

    fun levelMastery(stats: List<TopicStat>, level: String): Pair<Int, Int> {
        val mine = stats.filter { it.topic.level == level }
        return mine.sumOf { it.mastered } to mine.sumOf { it.total }
    }

    /** Short list of what to do today, most useful first. */
    fun recommendations(
        due: Int,
        weak: List<TopicStat>,
        notebookSize: Int,
        next: Lesson?,
        readingTodo: StudyText?,
        listeningTodo: StudyText?,
        mockTaken: Boolean,
    ): List<Recommendation> {
        val list = mutableListOf<Recommendation>()
        if (due > 0) {
            list.add(Recommendation("📅", "Review $due due item${if (due == 1) "" else "s"}", "Spaced repetition brings words back just before you forget them.", "session/daily/all"))
        }
        weak.firstOrNull()?.let {
            list.add(
                Recommendation(
                    "🎯", "Revisit ${it.topic.title}",
                    "${(it.errorRate * 100).toInt()}% of your answers here were wrong (${it.attempts} answers so far).", it.topic.route,
                ),
            )
        }
        if (notebookSize > 0) {
            list.add(Recommendation("📒", "Practise your mistake notebook", "$notebookSize saved mistake${if (notebookSize == 1) "" else "s"} with explanations.", "notebook/practice"))
        }
        if (next != null) list.add(Recommendation("➡️", "Next lesson: ${next.title}", "${next.level} course", next.id))
        if (readingTodo != null) list.add(Recommendation("📖", "Read: ${readingTodo.title}", "A short ${readingTodo.level} text with questions.", "reading/${readingTodo.id}"))
        if (listeningTodo != null) list.add(Recommendation("🎧", "Listen: ${listeningTodo.title}", "A short ${listeningTodo.level} dialogue with questions.", "dialogues/${listeningTodo.id}"))
        if (!mockTaken) list.add(Recommendation("📝", "Try a mock exam", "Find out where you stand. It is only practice and nothing is lost.", "mock"))
        return list.take(5)
    }
}
