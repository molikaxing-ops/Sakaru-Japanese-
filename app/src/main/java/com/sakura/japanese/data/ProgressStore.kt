package com.sakura.japanese.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Saves progress on the device. No account or network is involved. */
class ProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("sakura_progress", Context.MODE_PRIVATE)

    var progress by mutableStateOf(load())
        private set

    fun today(): Long = LocalDate.now().toEpochDay()

    fun update(change: (Progress) -> Progress) {
        progress = change(progress)
        prefs.edit().putString("state", encode(progress)).apply()
    }

    fun reset() = update { old -> Progress(themeMode = old.themeMode, showRomaji = old.showRomaji) }

    private fun load(): Progress {
        val text = prefs.getString("state", null) ?: return Progress()
        return runCatching { decode(JSONObject(text)) }.getOrElse { Progress() }
    }

    private fun strings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else List(a.length()) { a.getString(it) }

    private fun decode(o: JSONObject): Progress {
        val days = mutableMapOf<Long, Int>()
        o.optJSONObject("days")?.let { d -> d.keys().forEach { days[it.toLong()] = d.getInt(it) } }
        val items = mutableMapOf<String, ItemStat>()
        o.optJSONObject("items")?.let { m ->
            m.keys().forEach {
                val a = m.getJSONArray(it)
                items[it] = ItemStat(a.getInt(0), a.getLong(1), a.getInt(2), a.getInt(3))
            }
        }
        return Progress(
            xp = o.optInt("xp"),
            streak = o.optInt("streak"),
            bestStreak = o.optInt("best"),
            lastActiveDay = o.optLong("last", -1),
            xpByDay = days,
            lessons = strings(o.optJSONArray("lessons")).toSet(),
            recent = strings(o.optJSONArray("recent")),
            items = items,
            mistakes = strings(o.optJSONArray("mistakes")).toSet(),
            answered = o.optInt("answered"),
            correct = o.optInt("correct"),
            perfectQuizzes = o.optInt("perfect"),
            written = strings(o.optJSONArray("written")).toSet(),
            dailyGoal = o.optInt("goal", 50),
            themeMode = o.optString("theme", "system"),
            showRomaji = o.optBoolean("romaji", true),
        )
    }

    private fun encode(p: Progress): String {
        val days = JSONObject()
        p.xpByDay.forEach { (day, xp) -> days.put(day.toString(), xp) }
        val items = JSONObject()
        p.items.forEach { (id, s) ->
            items.put(id, JSONArray().put(s.box).put(s.due).put(s.seen).put(s.wrong))
        }
        return JSONObject()
            .put("xp", p.xp)
            .put("streak", p.streak)
            .put("best", p.bestStreak)
            .put("last", p.lastActiveDay)
            .put("days", days)
            .put("lessons", JSONArray(p.lessons.toList()))
            .put("recent", JSONArray(p.recent))
            .put("items", items)
            .put("mistakes", JSONArray(p.mistakes.toList()))
            .put("answered", p.answered)
            .put("correct", p.correct)
            .put("perfect", p.perfectQuizzes)
            .put("written", JSONArray(p.written.toList()))
            .put("goal", p.dailyGoal)
            .put("theme", p.themeMode)
            .put("romaji", p.showRomaji)
            .toString()
    }
}
