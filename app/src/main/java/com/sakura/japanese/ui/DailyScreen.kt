@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.SmartStudy

/** Marks one daily activity done. Finishing all six gives a one-time bonus. */
fun markDailyDone(app: AppServices, day: Long, activity: String) {
    val before = Phase2Rules.dailyComplete(app.p2.state, day)
    val already = activity in (app.p2.state.dailyDone[day] ?: emptySet())
    app.p2.markDaily(day, activity)
    if (!already) app.store.update { Rules.addXp(it, 3, day) }
    if (!before && Phase2Rules.dailyComplete(app.p2.state, day)) {
        app.store.update { Rules.addXp(it, 20, day) }
        app.p2.celebrate("Daily Japanese complete! 🌸 All six activities done today.")
    }
}

private val dailyTitles = mapOf(
    "word" to "Word",
    "phrase" to "Phrase",
    "kanji" to "Kanji",
    "grammar" to "Grammar tip",
    "culture" to "Cultural fact",
    "quiz" to "Mini quiz",
)

@Composable
private fun DoneRow(app: AppServices, day: Long, activity: String) {
    val done = activity in (app.p2.state.dailyDone[day] ?: emptySet())
    if (done) {
        Text("✅ Done today", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
    } else {
        FilledTonalButton(onClick = { markDailyDone(app, day, activity) }) { Text("Mark as done (+3 XP)") }
    }
}

@Composable
fun DailyScreen(app: AppServices, nav: Nav) {
    val day = app.store.today()
    val p = app.store.progress
    val state = app.p2.state
    val doneToday = state.dailyDone[day] ?: emptySet()
    val word = app.content.words[(day % app.content.words.size).toInt()]
    val phrase = app.more.phrases[(day % app.more.phrases.size).toInt()]
    val kanji = app.content.kanji[(day % app.content.kanji.size).toInt()]
    val grammar = app.content.grammar[(day % app.content.grammar.size).toInt()]
    val fact = app.more.facts[(day % app.more.facts.size).toInt()]
    val strokes = app.content.strokes[kanji.char].orEmpty()

    Page("Daily Japanese", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Today: ${doneToday.size} of ${Phase2Rules.DAILY_ACTIVITIES.size} done", style = MaterialTheme.typography.titleMedium)
                ProgressBar(doneToday.size.toFloat() / Phase2Rules.DAILY_ACTIVITIES.size)
                Text("Six short things every day. Finish them all for a +20 XP bonus. Your progress is saved on this phone only.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Last 7 days", style = MaterialTheme.typography.labelMedium)
                    for (back in 6 downTo 0) {
                        val d = day - back
                        val n = state.dailyDone[d]?.size ?: 0
                        Text(if (n >= Phase2Rules.DAILY_ACTIVITIES.size) "🌸" else if (n > 0) "🌱" else "·")
                    }
                }
            }
        }
        item {
            SectionCard {
                Text("1 · ${dailyTitles.getValue("word")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(if (word.jp == word.kana) word.jp else "${word.jp}（${word.kana}）", style = MaterialTheme.typography.headlineMedium)
                Text((if (p.showRomaji) word.romaji + " · " else "") + word.english)
                Text(word.sentence)
                Text(word.sentenceEnglish, style = MaterialTheme.typography.bodySmall)
                SpeakButtons(app.speaker, word.kana)
                DoneRow(app, day, "word")
            }
        }
        item {
            SectionCard {
                Text("2 · ${dailyTitles.getValue("phrase")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(phrase.jp, style = MaterialTheme.typography.headlineSmall)
                if (p.showRomaji) Text(phrase.romaji)
                Text(phrase.english)
                SpeakButtons(app.speaker, phrase.kana.replace(" ", ""))
                DoneRow(app, day, "phrase")
            }
        }
        item {
            SectionCard {
                Text("3 · ${dailyTitles.getValue("kanji")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("${kanji.char}  ·  ${kanji.meaning}", style = MaterialTheme.typography.headlineMedium)
                Text("On: ${kanji.onyomi}   Kun: ${kanji.kunyomi}", style = MaterialTheme.typography.bodyMedium)
                kanji.words.take(2).forEach { Text("${it.jp}（${it.kana}）${it.english}", style = MaterialTheme.typography.bodySmall) }
                if (strokes.isNotEmpty()) StrokeOrder(strokes, Modifier.fillMaxWidth().height(200.dp))
                kanji.words.firstOrNull()?.let { SpeakButtons(app.speaker, it.kana) }
                DoneRow(app, day, "kanji")
            }
        }
        item {
            SectionCard {
                Text("4 · ${dailyTitles.getValue("grammar")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(grammar.title, style = MaterialTheme.typography.titleMedium)
                Text(grammar.pattern, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text(grammar.explanation, style = MaterialTheme.typography.bodyMedium)
                grammar.examples.firstOrNull()?.let { e ->
                    Text(e.jp, style = MaterialTheme.typography.bodyLarge)
                    Text((if (p.showRomaji) e.romaji + " · " else "") + e.english, style = MaterialTheme.typography.bodySmall)
                    SpeakButtons(app.speaker, e.kana.replace(" ", ""))
                }
                DoneRow(app, day, "grammar")
            }
        }
        item {
            SectionCard {
                Text("5 · ${dailyTitles.getValue("culture")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("🎎 $fact")
                DoneRow(app, day, "culture")
            }
        }
        item {
            SectionCard {
                Text("6 · ${dailyTitles.getValue("quiz")}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Three questions about today's word, kanji and phrase.")
                if ("quiz" in doneToday) Text("✅ Quiz completed today", color = MaterialTheme.colorScheme.tertiary)
                Button(onClick = { nav.go("daily/quiz") }, modifier = Modifier.fillMaxWidth()) {
                    Text(if ("quiz" in doneToday) "Play again" else "Start the mini quiz")
                }
            }
        }
        item { Text("Bonus challenges", style = MaterialTheme.typography.titleMedium) }
        item {
            val convo = SmartStudy.rotate(
                app.more.conversations.filter { it.level == "beginner" || it.level == "advanced" && app.course.unlocked("N4", p) },
                day,
            ) { it.id in state.convos }
            SectionCard {
                Text("💬 Daily conversation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (convo == null) {
                    Text("No conversation available.")
                } else {
                    Text("${convo.emoji} ${convo.title}", style = MaterialTheme.typography.titleMedium)
                    Text("Picks one you have not finished yet, so it changes as you progress.", style = MaterialTheme.typography.bodySmall)
                    if (convo.id in state.convos) Text("✅ Finished before", color = MaterialTheme.colorScheme.tertiary)
                    Button(onClick = { nav.go("convo/${convo.id}") }, modifier = Modifier.fillMaxWidth()) { Text("Start the conversation") }
                }
            }
        }
        item {
            val open = app.study.dialogues.filter { app.course.unlocked(it.level, p) }
            val talk = SmartStudy.rotate(open, day) { (state.studyBest["l:${it.id}"] ?: 0) >= 80 }
            SectionCard {
                Text("🎧 Daily listening challenge", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (talk == null) {
                    Text("No dialogue available.")
                } else {
                    Text("${talk.emoji} ${talk.title} (${talk.level})", style = MaterialTheme.typography.titleMedium)
                    Text("Listen without the transcript, then answer the questions.", style = MaterialTheme.typography.bodySmall)
                    val best = state.studyBest["l:${talk.id}"]
                    if (best != null) Text("Best score so far: $best%", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { nav.go("dialogues/${talk.id}") }, modifier = Modifier.fillMaxWidth()) { Text("Start listening") }
                }
            }
        }
    }
}

@Composable
fun DailyQuizScreen(app: AppServices, nav: Nav) {
    val day = app.store.today()
    val exercises = remember(day) { app.exercises.dailyQuiz(day) }
    ExerciseRunner(
        app = app,
        exercises = exercises,
        onClose = { nav.back() },
        onFinished = { _, _ -> markDailyDone(app, day, "quiz") },
        summary = { _, _ -> Text("Quiz saved as done for today.", style = MaterialTheme.typography.bodySmall) },
    )
}
