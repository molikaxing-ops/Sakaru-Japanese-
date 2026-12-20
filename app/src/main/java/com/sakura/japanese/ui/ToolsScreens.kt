@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Rules
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// Mistake notebook
// ---------------------------------------------------------------------------------------------

@Composable
fun NotebookScreen(app: AppServices, nav: Nav) {
    val notes = app.p2.state.notebook
    val p = app.store.progress
    Page("Mistake notebook", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text(
                    "Questions you got wrong in Journey challenges, conversations, grammar practice and handwriting land here with the explanation. Practise them, and an entry is removed when you answer it correctly.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("${notes.size} saved", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { nav.go("notebook/practice") }, enabled = notes.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                    Text("Practise my mistakes")
                }
            }
        }
        if (p.mistakes.isNotEmpty()) {
            item {
                MenuCard("Lesson and quiz mistakes", "${p.mistakes.size} items in the original Mistake review", "🩹") { nav.go("session/mistakes/all") }
            }
        }
        if (notes.isEmpty()) {
            item { Text("Nothing here yet. Mistakes are a normal part of learning, and they are kept here for later.", style = MaterialTheme.typography.bodySmall) }
        }
        notes.forEach { n ->
            item {
                SectionCard {
                    Text(n.source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(n.prompt, style = MaterialTheme.typography.titleMedium)
                    Text("Answer: ${n.answer}", style = MaterialTheme.typography.bodyLarge)
                    Text(n.why, style = MaterialTheme.typography.bodySmall)
                    Text("Missed ${n.wrong}×", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (n.speak.isNotEmpty() && app.speaker.status == com.sakura.japanese.audio.Speaker.Status.READY) {
                            FilledTonalButton(onClick = { app.speaker.speak(n.speak) }) { Text("🔊") }
                        }
                        TextButton(onClick = { app.p2.removeNote(n.id); app.p2.bump("nb_fixed") }) { Text("✔ I know this now") }
                    }
                }
            }
        }
    }
}

@Composable
fun NotebookPractice(app: AppServices, nav: Nav) {
    var round by remember { mutableIntStateOf(0) }
    val exercises = remember(round) { app.p2.state.notebook.shuffled().take(10).map { exerciseFrom(it) } }
    ExerciseRunner(
        app = app,
        exercises = exercises,
        onClose = { nav.back() },
        toNotebook = false,
        onAnswered = { _, e, correct ->
            if (correct) {
                app.p2.removeNote(e.itemId)
                app.p2.bump("nb_fixed")
            }
        },
        onRetry = if (app.p2.state.notebook.size > 0) ({ round++ }) else null,
        summary = { _, _ -> Text("Entries you answered correctly were removed from the notebook.", style = MaterialTheme.typography.bodySmall) },
    )
}

// ---------------------------------------------------------------------------------------------
// Bookmarks
// ---------------------------------------------------------------------------------------------

@Composable
fun BookmarksScreen(app: AppServices, nav: Nav) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyMarked by rememberSaveable { mutableStateOf(false) }
    val marks = app.p2.state.bookmarks
    val romaji = app.store.progress.showRomaji
    val q = query.trim().lowercase()
    val words = app.content.words.filter { w ->
        (!onlyMarked || w.jp in marks) &&
            (q.isEmpty() || w.jp.contains(q) || w.kana.contains(q) || w.romaji.lowercase().contains(q) || w.english.lowercase().contains(q))
    }.sortedByDescending { it.jp in marks }.take(150)

    Page("Bookmarked words", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Tap ☆ to bookmark a word. Bookmarks can be studied in Smart flashcards.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search words") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !onlyMarked, onClick = { onlyMarked = false }, label = { Text("All words") })
                    FilterChip(selected = onlyMarked, onClick = { onlyMarked = true }, label = { Text("★ Bookmarked (${marks.size})") })
                }
                if (marks.isNotEmpty()) Button(onClick = { nav.go("smartcards") }, modifier = Modifier.fillMaxWidth()) { Text("Study with smart flashcards") }
            }
        }
        if (words.isEmpty()) item { Text("No words found.", style = MaterialTheme.typography.bodySmall) }
        words.forEach { w ->
            item(key = w.jp + w.category) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (w.jp == w.kana) w.jp else "${w.jp}（${w.kana}）", style = MaterialTheme.typography.titleMedium)
                            Text((if (romaji) w.romaji + " · " else "") + w.english, style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = { app.p2.toggleBookmark(w.jp) }) {
                            Text(if (w.jp in marks) "★" else "☆", style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                    SpeakButtons(app.speaker, w.kana)
                }
            }
        }
        if (words.size == 150) item { Text("Showing the first 150. Search to narrow the list.", style = MaterialTheme.typography.bodySmall) }
    }
}

// ---------------------------------------------------------------------------------------------
// Learning calendar
// ---------------------------------------------------------------------------------------------

@Composable
fun CalendarScreen(app: AppServices, nav: Nav) {
    val today = app.store.today()
    val now = LocalDate.ofEpochDay(today)
    var year by rememberSaveable { mutableIntStateOf(now.year) }
    var month by rememberSaveable { mutableIntStateOf(now.monthValue) }
    var selected by rememberSaveable { mutableLongStateOf(today) }
    val p = app.store.progress
    val s = app.p2.state
    val cells = Phase2Rules.monthCells(year, month)
    val padded = cells + List((7 - cells.size % 7) % 7) { null }
    val monthDays = cells.filterNotNull()
    val activeDays = monthDays.count { (p.xpByDay[it] ?: 0) > 0 }
    val monthXp = monthDays.sumOf { p.xpByDay[it] ?: 0 }
    val dailyDays = monthDays.count { Phase2Rules.dailyComplete(s, it) }

    Page("Learning calendar", onBack = { nav.back() }) {
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val d = LocalDate.of(year, month, 1).minusMonths(1); year = d.year; month = d.monthValue
                    }) { Text("‹") }
                    Text(
                        "${LocalDate.of(year, month, 1).month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $year",
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        val d = LocalDate.of(year, month, 1).plusMonths(1); year = d.year; month = d.monthValue
                    }) { Text("›") }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                    }
                }
                padded.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                if (day != null) DayCell(app, day, today, selected == day) { selected = day }
                            }
                        }
                    }
                }
                Text("Darker pink = more XP that day. 🌸 = all six Daily Japanese activities done.", style = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            SectionCard {
                Text("This month", style = MaterialTheme.typography.titleSmall)
                Text("$activeDays active day(s) · $monthXp XP · $dailyDays full Daily Japanese day(s)")
                Text("Missing a day is completely fine. The calendar only celebrates what you did.", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            val d = LocalDate.ofEpochDay(selected)
            val done = s.dailyDone[selected] ?: emptySet()
            SectionCard {
                Text("${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${d.year}", style = MaterialTheme.typography.titleSmall)
                Text("XP earned: ${p.xpByDay[selected] ?: 0}")
                Text("Daily Japanese: ${done.size} of ${Phase2Rules.DAILY_ACTIVITIES.size}" + if (done.isNotEmpty()) " (${done.sorted().joinToString(", ")})" else "")
            }
        }
    }
}

@Composable
private fun DayCell(app: AppServices, day: Long, today: Long, selected: Boolean, onClick: () -> Unit) {
    val xp = app.store.progress.xpByDay[day] ?: 0
    val goal = app.store.progress.dailyGoal.coerceAtLeast(1)
    val strength = (xp.toFloat() / goal).coerceIn(0f, 1f)
    val full = Phase2Rules.dailyComplete(app.p2.state, day)
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (xp > 0) primary.copy(alpha = 0.18f + 0.55f * strength) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(10.dp))
                else if (day == today) Modifier.border(1.5.dp, primary, RoundedCornerShape(10.dp)) else Modifier,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            LocalDate.ofEpochDay(day).dayOfMonth.toString() + if (full) "🌸" else "",
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Placement test
// ---------------------------------------------------------------------------------------------

@Composable
fun PlacementScreen(app: AppServices, nav: Nav) {
    var started by remember { mutableIntStateOf(0) }
    if (started == 0) {
        val last = app.p2.state.placement.split('|')
        Page("Placement test", onBack = { nav.back() }) {
            item {
                SectionCard {
                    Text("A short test of kana, words and grammar from N5 up to N2–N1. Answer what you can; choose “I don't know” when unsure, which is fine and gives a better result.", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "It recommends where to start. In the Normal Edition the recommended level opens, and the levels before it stay open for revision. " +
                            "Higher levels still open the usual way, and nothing you have done is ever removed or reset.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { started++ }, modifier = Modifier.fillMaxWidth()) { Text("Start the test (about 21 questions)") }
                }
            }
            if (last.size == 3) {
                item {
                    SectionCard {
                        Text("Your last result", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(last[1], style = MaterialTheme.typography.titleMedium)
                        Text("Suggested level: ${last[0]}")
                        Text(last[2], style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        return
    }
    key(started) {
        val items = remember { app.exercises.placementTest(app.quiz) }
        val scores = remember { mutableStateMapOf<String, Pair<Int, Int>>() }
        var result by remember { mutableStateOf<Phase2Rules.Placement?>(null) }
        ExerciseRunner(
            app = app,
            exercises = items.map { it.exercise },
            onClose = { nav.back() },
            toNotebook = false,
            awardXp = false,
            onAnswered = { i, _, correct ->
                val tier = items[i].tier
                val old = scores[tier] ?: (0 to 0)
                scores[tier] = (old.first + if (correct) 1 else 0) to (old.second + 1)
            },
            onFinished = { _, _ ->
                val r = Phase2Rules.placement(scores.toMap())
                result = r
                app.p2.update { it.copy(placement = "${r.level}|${r.headline}|${r.advice}") }
                // Saved on this phone. Unlocking only ever adds levels, so a weaker retake cannot lock anything again.
                app.p2.latch(Phase2Rules.placementUnlocks(r.level, app.course.levels))
            },
            onRetry = { started++ },
            summary = { _, _ ->
                val r = result ?: Phase2Rules.placement(scores.toMap())
                Text(r.headline, style = MaterialTheme.typography.titleMedium)
                Text("Suggested level: ${r.level}")
                Text(r.advice, style = MaterialTheme.typography.bodyMedium)
                scores.entries.sortedBy { it.key }.forEach { (tier, v) ->
                    Text("$tier: ${v.first} of ${v.second}", style = MaterialTheme.typography.bodySmall)
                }
                val opened = Phase2Rules.placementUnlocks(r.level, app.course.levels)
                Text(
                    if (opened.size > 1) "Unlocked: ${opened.joinToString(", ")}. Earlier levels stay open for revision; higher levels open as usual."
                    else "You start at N5. Nothing needed unlocking.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("This is a rough guide, not an official JLPT result. No progress was removed or changed.", style = MaterialTheme.typography.labelSmall)
            },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Daily goal
// ---------------------------------------------------------------------------------------------

@Composable
fun GoalsScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    val today = app.store.today()
    var value by remember { mutableFloatStateOf(p.dailyGoal.toFloat()) }
    val todayXp = p.xpByDay[today] ?: 0
    Page("Daily goal", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Your goal: ${value.toInt()} XP a day", style = MaterialTheme.typography.titleLarge)
                Slider(
                    value = value,
                    onValueChange = { value = (it / 10f).toInt() * 10f },
                    onValueChangeFinished = { app.store.update { it.copy(dailyGoal = value.toInt().coerceAtLeast(10)) } },
                    valueRange = 10f..300f,
                    steps = 28,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 50, 100, 150, 200).forEach { g ->
                        FilterChip(selected = value.toInt() == g, onClick = { value = g.toFloat(); app.store.update { it.copy(dailyGoal = g) } }, label = { Text("$g") })
                    }
                }
                Text(
                    when {
                        value < 30 -> "A gentle goal: about one short lesson."
                        value < 80 -> "A steady goal: a lesson and a review."
                        value < 150 -> "An ambitious goal: expect around 20 to 30 minutes."
                        else -> "A big goal. Remember that rest days are fine; your streak forgives one missed day."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item {
            SectionCard {
                Text("Today: $todayXp / ${p.dailyGoal} XP", style = MaterialTheme.typography.titleMedium)
                ProgressBar(todayXp.toFloat() / p.dailyGoal.coerceAtLeast(1))
                Text("Changing the goal never changes the XP you already earned.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Statistics
// ---------------------------------------------------------------------------------------------

@Composable
fun StatsScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    val s = app.p2.state
    val today = app.store.today()
    val dests = app.more.destinations
    val accuracy = if (p.answered == 0) 0 else p.correct * 100 / p.answered
    val mastered = Rules.mastered(p, "")
    val boxes = Phase2Rules.boxCounts(p)
    val days = (13L downTo 0L).map { today - it }
    val maxXp = maxOf(p.dailyGoal, days.maxOf { p.xpByDay[it] ?: 0 }, 1)
    val dailyFull = s.dailyDone.keys.count { Phase2Rules.dailyComplete(s, it) }

    Page("Progress statistics", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Overall", style = MaterialTheme.typography.titleMedium)
                StatLine("Total XP", p.xp.toString())
                StatLine("Current streak", "${Rules.currentStreak(p, today)} days")
                StatLine("Best streak", "${p.bestStreak} days")
                StatLine("Lessons completed", p.lessons.size.toString())
                StatLine("Questions answered", "${p.answered} ($accuracy% correct)")
                StatLine("Items started", p.items.size.toString())
                StatLine("Items mastered", mastered.toString())
                StatLine("Characters written", p.written.size.toString())
            }
        }
        item {
            SectionCard {
                Text("Last 14 days (XP)", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().height(100.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    days.forEach { d ->
                        val xp = p.xpByDay[d] ?: 0
                        Box(
                            Modifier.weight(1f).fillMaxHeight(maxOf(xp.toFloat() / maxXp, 0.03f))
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (xp >= p.dailyGoal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        )
                    }
                }
                Text("Solid bars reached the daily goal of ${p.dailyGoal} XP.", style = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            SectionCard {
                Text("Review boxes", style = MaterialTheme.typography.titleMedium)
                boxes.forEachIndexed { i, n -> StatLine(if (i == 0) "Box 0 (new or missed)" else "Box $i", n.toString()) }
            }
        }
        item {
            SectionCard {
                Text("Japan adventure", style = MaterialTheme.typography.titleMedium)
                StatLine("Destinations completed", "${dests.count { Phase2Rules.completed(s, it.id) }} of ${dests.size}")
                StatLine("Exploration points", "${Phase2Rules.explorationPoints(s, dests)} of ${Phase2Rules.maxPoints(dests)}")
                StatLine("Conversations completed", s.convos.count { id -> app.more.conversation(id) != null }.toString())
                StatLine("Handwriting recognised", app.p2.counter("hw_ok").toString())
                StatLine("Typing answers right", app.p2.counter("kb_ok").toString())
                StatLine("Grammar practice right", app.p2.counter("gp_ok").toString())
                StatLine("Flashcards reviewed", app.p2.counter("cards").toString())
                StatLine("Full Daily Japanese days", dailyFull.toString())
                StatLine("Notebook mistakes fixed", app.p2.counter("nb_fixed").toString())
                StatLine("Bookmarked words", s.bookmarks.size.toString())
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

// ---------------------------------------------------------------------------------------------
// Achievements
// ---------------------------------------------------------------------------------------------

@Composable
fun AchievementsScreen(app: AppServices, nav: Nav) {
    val list = Phase2Rules.achievements(app.store.progress, app.p2.state, app.more.destinations)
    Page("New achievements", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("${list.count { it.earned }} of ${list.size} earned", style = MaterialTheme.typography.titleMedium)
                ProgressBar(list.count { it.earned }.toFloat() / list.size)
                Text("These are in addition to the badges on your Profile.", style = MaterialTheme.typography.bodySmall)
            }
        }
        list.forEach { a ->
            item { MenuCard(a.title, a.how, if (a.earned) a.emoji else "🔒", done = a.earned, enabled = false) {} }
        }
    }
}
