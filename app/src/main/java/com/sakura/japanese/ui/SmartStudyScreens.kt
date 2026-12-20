@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Exercise
import com.sakura.japanese.data.MockExams
import com.sakura.japanese.data.MockResult
import com.sakura.japanese.data.MockRules
import com.sakura.japanese.data.MockSection
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.SmartStudy
import kotlinx.coroutines.delay

/** The smart study hub: today's plan, weak topics, mastery and the progress dashboard. */
@Composable
fun SmartStudyScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    val s2 = app.p2.state
    val today = app.store.today()
    val topics = remember { SmartStudy.topics(app.content, app.course) }
    val stats = SmartStudy.stats(topics, p, today)
    val weak = SmartStudy.weakTopics(stats)
    val level = app.course.currentLevel(p)
    val due = Rules.dueItems(p, today).size
    val readingTodo = app.study.readings.firstOrNull { it.level == level && (s2.studyBest["r:${it.id}"] ?: 0) < 80 }
    val listeningTodo = app.study.dialogues.firstOrNull { it.level == level && (s2.studyBest["l:${it.id}"] ?: 0) < 80 }
    val plan = SmartStudy.recommendations(
        due, weak, s2.notebook.size, app.course.next(p), readingTodo, listeningTodo, s2.mockHistory.isNotEmpty(),
    )
    var showAll by remember { mutableStateOf(false) }

    Page("Smart study", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Where you are", style = MaterialTheme.typography.titleMedium)
                Text("Current level: $level · $due item${if (due == 1) "" else "s"} due for review · ${p.lessons.size} lessons completed")
                listOf("N5", "N4").forEach { lv ->
                    val (m, t) = SmartStudy.levelMastery(stats, lv)
                    Text("$lv mastery: $m of $t items", style = MaterialTheme.typography.bodyMedium)
                    ProgressBar(if (t == 0) 0f else m.toFloat() / t)
                }
                Text(
                    "An item counts as mastered after you answered it correctly several times in a row.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        item { Text("Today's plan", style = MaterialTheme.typography.titleMedium) }
        if (plan.isEmpty()) item { SectionCard { Text("You are all caught up. Choose anything you like.") } }
        plan.forEach { r -> item { MenuCard(r.title, r.detail, r.emoji) { nav.go(r.route) } } }

        item { Text("Weak topics", style = MaterialTheme.typography.titleMedium) }
        if (weak.isEmpty()) {
            item {
                SectionCard {
                    Text(
                        "No weak topic found yet. A topic shows up here after at least ${SmartStudy.MIN_ATTEMPTS} answers " +
                            "if ${(SmartStudy.WEAK_ERROR_RATE * 100).toInt()}% or more of them were wrong.",
                    )
                }
            }
        } else {
            weak.forEach { w ->
                item {
                    MenuCard(
                        w.topic.title,
                        "${w.topic.level} · ${(w.errorRate * 100).toInt()}% wrong of ${w.attempts} answers · mastery ${(w.mastery * 100).toInt()}%",
                        "🎯",
                    ) { nav.go(w.topic.route) }
                }
            }
            item {
                Button(onClick = { nav.go("smart/revision") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Start personalised revision")
                }
            }
        }

        item { Text("Reading and listening", style = MaterialTheme.typography.titleMedium) }
        item {
            val reads = app.study.readings
            val listens = app.study.dialogues
            SectionCard {
                Text("Reading texts completed (80% or more): ${reads.count { (s2.studyBest["r:${it.id}"] ?: 0) >= 80 }} of ${reads.size}")
                Text("Dialogues completed (80% or more): ${listens.count { (s2.studyBest["l:${it.id}"] ?: 0) >= 80 }} of ${listens.size}")
                Text("Mock exams taken: ${s2.mockHistory.size}")
            }
        }

        item { Text("Mastery by topic", style = MaterialTheme.typography.titleMedium) }
        val shown = stats.filter { showAll || it.seen > 0 }.sortedBy { it.mastery }
        if (shown.isEmpty()) item { SectionCard { Text("Complete a quiz and your topics appear here.") } }
        shown.forEach { t ->
            item {
                SectionCard {
                    Text("${t.topic.level} · ${t.topic.title}", style = MaterialTheme.typography.titleSmall)
                    ProgressBar(t.mastery)
                    Text(
                        "${t.mastered} of ${t.total} mastered · ${t.seen} started" +
                            if (t.attempts > 0) " · ${100 - (t.errorRate * 100).toInt()}% correct" else "",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        item {
            OutlinedButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showAll) "Show only topics I have started" else "Show all topics")
            }
        }
    }
}

/** A short session made of the items the learner misses most. */
@Composable
fun RevisionScreen(app: AppServices, nav: Nav) {
    var round by remember { mutableIntStateOf(0) }
    val exercises = remember(round) {
        val today = app.store.today()
        val topics = SmartStudy.topics(app.content, app.course)
        val weak = SmartStudy.weakTopics(SmartStudy.stats(topics, app.store.progress, today))
        SmartStudy.revisionIds(weak, app.store.progress, today).mapNotNull { app.quiz.fromId(it) }
    }
    if (exercises.isEmpty()) {
        Page("Personalised revision", onBack = { nav.back() }) {
            item { SectionCard { Text("Nothing needs revising right now. Complete a few quizzes first, and this list will fit your mistakes.") } }
        }
        return
    }
    ExerciseRunner(app, exercises, onClose = { nav.back() }, recordProgress = true, onRetry = { round++ })
}

/** Mock exam menu: choose a level and see earlier results. */
@Composable
fun MockMenuScreen(app: AppServices, nav: Nav) {
    val history = app.p2.state.mockHistory
    Page("Mock exams", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Timed practice in four parts: vocabulary and kanji, grammar, reading and listening.")
                Text(
                    "This is practice only. The pass mark here is ${MockRules.PASS_OVERALL}% overall and at least ${MockRules.PASS_SECTION}% in each part. " +
                        "It is not the official JLPT scoring, so it shows where you stand, not how you would score on the real test.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        listOf("N5", "N4").forEach { level ->
            val open = app.course.unlocked(level, app.store.progress)
            item {
                val best = history.filter { it.level == level }.maxOfOrNull { it.percent }
                MenuCard(
                    "$level mock exam",
                    if (!open) "🔒 Opens when you complete 70% of the level before, or pass the placement test"
                    else "About 40 questions, ${if (best != null) "best $best%" else "not taken yet"}",
                    "📝",
                    done = history.any { it.level == level && it.passed },
                    enabled = open,
                ) { nav.go("mock/$level") }
            }
        }
        if (history.isNotEmpty()) {
            item { Text("Earlier results", style = MaterialTheme.typography.titleMedium) }
            history.take(10).forEach { r ->
                item {
                    SectionCard {
                        Text("${r.level} · ${r.percent}% · ${if (r.passed) "passed" else "not passed"}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            r.sections.entries.joinToString(" · ") { "${sectionName(it.key)} ${it.value}%" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

private fun sectionName(id: String) = when (id) {
    "vocab" -> "Vocabulary"
    "grammar" -> "Grammar"
    "reading" -> "Reading"
    "listening" -> "Listening"
    else -> id
}

private fun clock(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)

/** Runs a mock exam: an introduction, each timed part, and the results. */
@Composable
fun MockRunnerScreen(app: AppServices, nav: Nav, level: String) {
    var round by remember { mutableIntStateOf(0) }
    val sections = remember(level, round) { MockExams(app.content, app.study, app.quiz).build(level) }
    var step by remember(level, round) { mutableIntStateOf(0) } // 0 intro, 1..n a part, n+1 results
    var running by remember(level, round) { mutableStateOf(false) }
    val answers = remember(level, round) { mutableStateListOf<List<String?>>() }

    if (sections.isEmpty()) {
        Page("Mock exam", onBack = { nav.back() }) { item { SectionCard { Text("This mock exam has no questions yet.") } } }
        return
    }
    val last = sections.size
    when {
        step == 0 -> Page("$level mock exam", onBack = { nav.back() }) {
            item {
                SectionCard {
                    Text("Four parts, each with its own timer. Answers are checked at the end, as in a real exam.")
                    sections.forEach { Text("• ${it.title}: ${it.questions.size} questions, ${it.minutes} minutes") }
                    Text("Find a quiet place. Dialogues are read by your phone's synthetic voice and can be replayed.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { step = 1; running = false }, modifier = Modifier.fillMaxWidth()) { Text("Begin") }
                }
            }
        }
        step in 1..last -> {
            val section = sections[step - 1]
            if (!running) {
                Page("Part $step of $last", onBack = { nav.back() }) {
                    item {
                        SectionCard {
                            Text(section.title, style = MaterialTheme.typography.titleLarge)
                            Text("${section.questions.size} questions · ${section.minutes} minutes")
                            Text("The timer starts when you tap Start.")
                            Button(onClick = { running = true }, modifier = Modifier.fillMaxWidth()) { Text("Start") }
                        }
                    }
                }
            } else {
                key(step) {
                    MockSectionRun(app, section, step, last, onQuit = { nav.back() }) { picked ->
                        answers.add(picked)
                        running = false
                        step++
                    }
                }
            }
        }
        else -> MockResults(app, nav, level, sections, answers.toList(), onAgain = { round++ })
    }
}

@Composable
private fun MockSectionRun(
    app: AppServices,
    section: MockSection,
    number: Int,
    total: Int,
    onQuit: () -> Unit,
    onDone: (List<String?>) -> Unit,
) {
    val picked = remember(section) { mutableStateListOf<String?>().apply { repeat(section.questions.size) { add(null) } } }
    var index by remember(section) { mutableIntStateOf(0) }
    var remaining by remember(section) { mutableIntStateOf(section.minutes * 60) }
    var finished by remember(section) { mutableStateOf(false) }
    fun finish() {
        if (finished) return
        finished = true
        onDone(picked.toList())
    }
    LaunchedEffect(section) {
        while (remaining > 0 && !finished) {
            delay(1000)
            remaining--
        }
        finish()
    }
    val q = section.questions[index]
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onQuit) { Text("✕ Quit") }
            Spacer(Modifier.weight(1f))
            Text("⏱ ${clock(remaining)}", style = MaterialTheme.typography.titleMedium)
        }
        Text("Part $number of $total · ${section.title}", style = MaterialTheme.typography.labelLarge)
        ProgressBar((index + 1f) / section.questions.size)
        Text("Question ${index + 1} of ${section.questions.size}", style = MaterialTheme.typography.bodySmall)
        key(index) {
            ChoiceView(app.speaker, q, null) { choice ->
                picked[index] = choice
                if (index < section.questions.lastIndex) index++ else finish()
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (index > 0) OutlinedButton(onClick = { index-- }) { Text("← Back") }
            if (index < section.questions.lastIndex) OutlinedButton(onClick = { index++ }) { Text("Skip →") }
            TextButton(onClick = { finish() }) { Text("Finish part") }
        }
    }
}

@Composable
private fun MockResults(
    app: AppServices,
    nav: Nav,
    level: String,
    sections: List<MockSection>,
    answers: List<List<String?>>,
    onAgain: () -> Unit,
) {
    val scores = sections.mapIndexed { i, s ->
        val given = answers.getOrElse(i) { emptyList() }
        s.id to s.questions.indices.count { given.getOrNull(it) == s.questions[it].answer }
    }
    val correct = scores.sumOf { it.second }
    val questions = sections.sumOf { it.questions.size }
    val overall = MockRules.percent(correct, questions)
    val sectionPercent = sections.mapIndexed { i, s -> s.id to MockRules.percent(scores[i].second, s.questions.size) }.toMap()
    val passed = MockRules.passed(overall, sectionPercent.values)
    val wrong = sections.flatMapIndexed { i, s ->
        val given = answers.getOrElse(i) { emptyList() }
        s.questions.indices.filter { given.getOrNull(it) != s.questions[it].answer }.map { s.questions[it] }
    }
    // Save once, when the results appear.
    LaunchedEffect(Unit) {
        val today = app.store.today()
        app.p2.addMockResult(MockResult(level, today, overall, sectionPercent, passed))
        app.store.update { Rules.addXp(it, if (passed) 30 else 10, today) }
        wrong.filter { !it.itemId.startsWith("p2r:") }.forEach { app.p2.addNote(noteFrom(it)) }
        app.p2.bump("mock_done")
    }
    Page("Mock exam results", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text(if (passed) "🌸 Passed (practice)" else "Not passed yet", style = MaterialTheme.typography.headlineSmall)
                Text("$level · $correct of $questions correct · $overall%", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Practice pass mark: ${MockRules.PASS_OVERALL}% overall and ${MockRules.PASS_SECTION}% in every part. This is not an official JLPT score.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        sections.forEach { s ->
            item {
                SectionCard {
                    val percent = sectionPercent[s.id] ?: 0
                    Text("${s.title}: $percent%", style = MaterialTheme.typography.titleSmall)
                    ProgressBar(percent / 100f)
                }
            }
        }
        MockRules.weakest(sectionPercent).firstOrNull()?.let { id ->
            item {
                val (title, route) = when (id) {
                    "vocab" -> "Vocabulary" to "vocabulary"
                    "grammar" -> "Grammar" to "grammarList"
                    "reading" -> "Reading practice" to "reading"
                    else -> "Listening practice" to "dialogues"
                }
                MenuCard("Weakest part: ${sectionName(id)}", "Open $title to work on it", "🎯") { nav.go(route) }
            }
        }
        if (wrong.isNotEmpty()) {
            item { Text("Questions to review (vocabulary, grammar and listening mistakes are saved to your notebook)", style = MaterialTheme.typography.titleMedium) }
            wrong.forEach { q ->
                item {
                    SectionCard {
                        Text(q.prompt, style = MaterialTheme.typography.titleSmall)
                        Text("Answer: ${q.answer}")
                        Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Take another mock exam") }
            OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        }
    }
}
