package com.sakura.japanese.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** One entry of the mistake notebook. [kind] is c (choice), t (typing) or o (ordering). */
data class NoteEntry(
    val id: String,
    val kind: String,
    val prompt: String,
    val answer: String,
    val options: List<String>,
    val why: String,
    val speak: String,
    val source: String,
    val wrong: Int,
)

data class Phase2State(
    val visited: Set<String> = emptySet(),
    val challenges: Set<String> = emptySet(),
    val convos: Set<String> = emptySet(),
    val dailyDone: Map<Long, Set<String>> = emptyMap(),
    val bookmarks: Set<String> = emptySet(),
    val notebook: List<NoteEntry> = emptyList(),
    val counters: Map<String, Int> = emptyMap(),
    val seenAchievements: Set<String> = emptySet(),
    val achievementsInitialised: Boolean = false,
    val placement: String = "",
    val celebration: String = "",
    val greetedDay: Long = -1,
    val mascotOn: Boolean = true,
    val mascotBubbles: Boolean = true,
    val mascotMotion: Boolean = true,
    val mascotCelebrate: Boolean = true,
    /** JLPT levels the learner has earned. Kept so that adding lessons later can never lock a level again. */
    val latchedLevels: Set<String> = emptySet(),
    /** Best score in percent for each reading text or dialogue (keys "r:<id>" and "l:<id>"). Added in 2.5. */
    val studyBest: Map<String, Int> = emptyMap(),
    /** Results of mock exams, newest first. Added in 2.5. */
    val mockHistory: List<MockResult> = emptyList(),
    /** Best star rating (1 to 3) of each travel mission, by mission id. Added in 3.0. */
    val missions: Map<String, Int> = emptyMap(),
)

/**
 * Everything added in Phase 2 is saved here, in its own file, so the Phase 1 progress save is
 * never touched.
 */
class Phase2Store(context: Context) {
    private val prefs = context.getSharedPreferences("sakura_phase2", Context.MODE_PRIVATE)

    var state by mutableStateOf(load())
        private set

    fun update(change: (Phase2State) -> Phase2State) {
        state = change(state)
        prefs.edit().putString("state", encode(state)).apply()
    }

    fun counter(name: String): Int = state.counters[name] ?: 0

    fun bump(name: String, by: Int = 1) =
        update { it.copy(counters = it.counters + (name to ((it.counters[name] ?: 0) + by))) }

    fun toggleBookmark(word: String) = update {
        it.copy(bookmarks = if (word in it.bookmarks) it.bookmarks - word else it.bookmarks + word)
    }

    fun visit(destination: String) = update { it.copy(visited = it.visited + destination) }

    fun markDaily(day: Long, activity: String) = update {
        val old = it.dailyDone[day] ?: emptySet()
        it.copy(dailyDone = it.dailyDone + (day to (old + activity)))
    }

    /** Adds a mistake to the notebook, or counts it again if it is already there. */
    fun addNote(entry: NoteEntry) = update { s ->
        val old = s.notebook.firstOrNull { it.id == entry.id }
        val list = if (old == null) listOf(entry) + s.notebook
        else s.notebook.map { if (it.id == entry.id) it.copy(wrong = it.wrong + 1) else it }
        s.copy(notebook = list.take(MAX_NOTES))
    }

    fun removeNote(id: String) = update { s -> s.copy(notebook = s.notebook.filter { it.id != id }) }

    fun celebrate(message: String) = update { if (it.mascotCelebrate) it.copy(celebration = message) else it }

    /** Remembers levels that have been earned, so they stay open if new lessons are added. */
    fun latch(levels: Set<String>) {
        if (!state.latchedLevels.containsAll(levels)) update { it.copy(latchedLevels = it.latchedLevels + levels) }
    }

    /** Remembers the best score of a reading text or dialogue. */
    fun recordStudy(key: String, percent: Int) = update {
        it.copy(studyBest = it.studyBest + (key to maxOf(percent, it.studyBest[key] ?: 0)))
    }

    /** Remembers a finished travel mission. Only the best rating is kept. */
    fun recordMission(id: String, stars: Int) = update {
        it.copy(missions = it.missions + (id to maxOf(stars.coerceIn(1, 3), it.missions[id] ?: 0)))
    }

    fun addMockResult(r: MockResult) = update { it.copy(mockHistory = (listOf(r) + it.mockHistory).take(MAX_MOCKS)) }

    fun clearCelebration() = update { it.copy(celebration = "") }

    /** Resets learning progress. The mascot and its settings are kept. */
    fun reset() = update { old ->
        Phase2State(
            mascotOn = old.mascotOn,
            mascotBubbles = old.mascotBubbles,
            mascotMotion = old.mascotMotion,
            mascotCelebrate = old.mascotCelebrate,
            bookmarks = old.bookmarks,
        )
    }

    private fun load(): Phase2State {
        val text = prefs.getString("state", null) ?: return Phase2State()
        return runCatching { decode(JSONObject(text)) }.getOrElse { Phase2State() }
    }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else List(a.length()) { a.getString(it) }

    private fun decode(o: JSONObject): Phase2State {
        val daily = mutableMapOf<Long, Set<String>>()
        o.optJSONObject("daily")?.let { d ->
            d.keys().forEach { daily[it.toLong()] = strings(d.getJSONArray(it)).toSet() }
        }
        val counters = mutableMapOf<String, Int>()
        o.optJSONObject("counters")?.let { c -> c.keys().forEach { counters[it] = c.getInt(it) } }
        val notes = mutableListOf<NoteEntry>()
        o.optJSONArray("notes")?.let { a ->
            for (i in 0 until a.length()) {
                val n = a.getJSONObject(i)
                notes.add(
                    NoteEntry(
                        n.getString("id"), n.getString("kind"), n.getString("prompt"), n.getString("answer"),
                        strings(n.optJSONArray("options")), n.optString("why"), n.optString("speak"),
                        n.optString("source"), n.optInt("wrong", 1),
                    ),
                )
            }
        }
        val study = mutableMapOf<String, Int>()
        o.optJSONObject("study")?.let { c -> c.keys().forEach { study[it] = c.getInt(it) } }
        val mocks = mutableListOf<MockResult>()
        o.optJSONArray("mocks")?.let { a ->
            for (i in 0 until a.length()) {
                val m = a.getJSONObject(i)
                val sec = mutableMapOf<String, Int>()
                m.optJSONObject("sections")?.let { j -> j.keys().forEach { sec[it] = j.getInt(it) } }
                mocks.add(MockResult(m.getString("level"), m.getLong("day"), m.getInt("percent"), sec, m.optBoolean("passed")))
            }
        }
        val missions = mutableMapOf<String, Int>()
        o.optJSONObject("missions")?.let { c -> c.keys().forEach { missions[it] = c.getInt(it) } }
        return Phase2State(
            visited = strings(o.optJSONArray("visited")).toSet(),
            challenges = strings(o.optJSONArray("challenges")).toSet(),
            convos = strings(o.optJSONArray("convos")).toSet(),
            dailyDone = daily,
            bookmarks = strings(o.optJSONArray("bookmarks")).toSet(),
            notebook = notes,
            counters = counters,
            seenAchievements = strings(o.optJSONArray("seen")).toSet(),
            achievementsInitialised = o.optBoolean("seenInit", false),
            placement = o.optString("placement", ""),
            celebration = o.optString("celebration", ""),
            greetedDay = o.optLong("greeted", -1),
            mascotOn = o.optBoolean("mascotOn", true),
            mascotBubbles = o.optBoolean("mascotBubbles", true),
            mascotMotion = o.optBoolean("mascotMotion", true),
            mascotCelebrate = o.optBoolean("mascotCelebrate", true),
            latchedLevels = strings(o.optJSONArray("latched")).toSet(),
            studyBest = study,
            mockHistory = mocks,
            missions = missions,
        )
    }

    private fun encode(s: Phase2State): String {
        val daily = JSONObject()
        s.dailyDone.forEach { (day, set) -> daily.put(day.toString(), JSONArray(set.toList())) }
        val counters = JSONObject()
        s.counters.forEach { (k, v) -> counters.put(k, v) }
        val notes = JSONArray()
        s.notebook.forEach { n ->
            notes.put(
                JSONObject()
                    .put("id", n.id).put("kind", n.kind).put("prompt", n.prompt).put("answer", n.answer)
                    .put("options", JSONArray(n.options)).put("why", n.why).put("speak", n.speak)
                    .put("source", n.source).put("wrong", n.wrong),
            )
        }
        return JSONObject()
            .put("visited", JSONArray(s.visited.toList()))
            .put("challenges", JSONArray(s.challenges.toList()))
            .put("convos", JSONArray(s.convos.toList()))
            .put("daily", daily)
            .put("bookmarks", JSONArray(s.bookmarks.toList()))
            .put("notes", notes)
            .put("counters", counters)
            .put("seen", JSONArray(s.seenAchievements.toList()))
            .put("seenInit", s.achievementsInitialised)
            .put("placement", s.placement)
            .put("celebration", s.celebration)
            .put("greeted", s.greetedDay)
            .put("mascotOn", s.mascotOn)
            .put("mascotBubbles", s.mascotBubbles)
            .put("mascotMotion", s.mascotMotion)
            .put("mascotCelebrate", s.mascotCelebrate)
            .put("latched", JSONArray(s.latchedLevels.toList()))
            .put(
                "mocks",
                JSONArray().also { a ->
                    s.mockHistory.forEach { m ->
                        a.put(
                            JSONObject().put("level", m.level).put("day", m.day).put("percent", m.percent)
                                .put("passed", m.passed)
                                .put("sections", JSONObject().also { j -> m.sections.forEach { (k, v) -> j.put(k, v) } }),
                        )
                    }
                },
            )
            .put("missions", JSONObject().also { j -> s.missions.forEach { (k, v) -> j.put(k, v) } })
            .put("study", JSONObject().also { j -> s.studyBest.forEach { (k, v) -> j.put(k, v) } })
            .toString()
    }

    private companion object {
        const val MAX_NOTES = 150
        const val MAX_MOCKS = 20
    }
}
