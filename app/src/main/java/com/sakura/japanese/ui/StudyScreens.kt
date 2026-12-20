@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakura.japanese.AppServices
import com.sakura.japanese.audio.Speaker
import com.sakura.japanese.data.StudyText

/** Lists reading texts ([kind] "r") or listening dialogues ([kind] "l"), grouped by JLPT level. */
@Composable
fun StudyListScreen(app: AppServices, nav: Nav, kind: String) {
    val reading = kind == "r"
    val texts = if (reading) app.study.readings else app.study.dialogues
    Page(if (reading) "Reading practice" else "Listening practice", onBack = { nav.back() }) {
        item {
            Text(
                if (reading) "Short texts with kana, romaji and English help, then comprehension questions."
                else "Listen first, then answer. The transcript stays hidden until you want it. All dialogues are read by the synthetic voice of your phone, not by recorded speakers.",
            )
        }
        listOf("N5", "N4").forEach { level ->
            val open = app.course.unlocked(level, app.store.progress)
            item { Text("$level · ${if (reading) "reading" else "listening"}", style = MaterialTheme.typography.titleMedium) }
            texts.filter { it.level == level }.forEach { t ->
                val best = app.p2.state.studyBest["$kind:${t.id}"]
                item {
                    MenuCard(
                        t.title,
                        when {
                            !open -> "🔒 Opens when you complete 70% of the level before, or pass the placement test"
                            best != null -> "${t.questions.size} questions · best $best%"
                            else -> "${t.questions.size} questions"
                        },
                        t.emoji,
                        done = (best ?: 0) >= 80,
                        enabled = open,
                    ) { nav.go((if (reading) "reading/" else "dialogues/") + t.id) }
                }
            }
        }
    }
}

/** A reading text, followed by its questions. */
@Composable
fun ReadingScreen(app: AppServices, nav: Nav, id: String) {
    val text = app.study.reading(id)
    if (text == null) { MissingText(nav); return }
    StudyTextScreen(app, nav, text, "r")
}

@Composable
private fun MissingText(nav: Nav) {
    Page("Not found", onBack = { nav.back() }) { item { Text("This text is not available.") } }
}

/** A dialogue to listen to, followed by its questions. */
@Composable
fun DialogueScreen(app: AppServices, nav: Nav, id: String) {
    val text = app.study.dialogue(id)
    if (text == null) { MissingText(nav); return }
    StudyTextScreen(app, nav, text, "l")
}

@Composable
private fun StudyTextScreen(app: AppServices, nav: Nav, text: StudyText, kind: String) {
    val listening = kind == "l"
    var quiz by remember(text.id) { mutableStateOf(false) }
    var kana by remember { mutableStateOf(!listening) }
    var romaji by remember { mutableStateOf(false) }
    var english by remember { mutableStateOf(false) }
    var transcript by remember(text.id) { mutableStateOf(!listening) }
    var round by remember(text.id) { mutableIntStateOf(0) }
    val exercises = remember(text.id, round) { app.study.exercises(text, kind) }

    if (quiz) {
        ExerciseRunner(
            app,
            exercises,
            onClose = { quiz = false },
            onFinished = { score, total ->
                // destination readings (ids "t-<destination>") also give XP and a travel memory the first time
                if (!listening && text.id.startsWith("t-")) rewardTravelReading(app, text.id.removePrefix("t-"), score * 100 / total)
                app.p2.recordStudy("$kind:${text.id}", score * 100 / total)
                app.p2.bump(if (listening) "listening_done" else "reading_done")
            },
            onRetry = { round++ },
            summary = { score, total ->
                if (score * 100 / total < 80) Text("Read or listen once more, then try again. 80% or more counts as done.")
            },
        )
        return
    }
    Page(text.title, onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("${text.emoji} ${text.level} · ${if (listening) "Listening" else "Reading"}", style = MaterialTheme.typography.titleMedium)
                Text(text.setup)
                if (listening) {
                    when (app.speaker.status) {
                        Speaker.Status.READY -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { app.speaker.speakLines(text.lines.map { it.jp }) }) { Text("🔊 Play dialogue") }
                                OutlinedButton(onClick = { app.speaker.speakLines(text.lines.map { it.jp }, slow = true) }) { Text("🐢 Slow") }
                            }
                            VoiceLabel(false)
                            Text("Play dialogue uses the synthetic voice. Lines you have recordings for can be played one by one in the transcript.", style = MaterialTheme.typography.bodySmall)
                        }
                        Speaker.Status.LOADING -> Text("Preparing voice…", style = MaterialTheme.typography.bodySmall)
                        Speaker.Status.UNAVAILABLE -> {
                            VoiceMissing(app.speaker)
                            Text("You can still open the transcript below and read the dialogue.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    SpeakButtons(app.speaker, text.spoken)
                }
            }
        }
        if (listening) {
            item {
                OutlinedButton(onClick = { transcript = !transcript }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (transcript) "Hide transcript" else "Show transcript")
                }
            }
        }
        if (transcript) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(kana, { kana = !kana }, label = { Text("Kana") })
                    FilterChip(romaji, { romaji = !romaji }, label = { Text("Romaji") })
                    FilterChip(english, { english = !english }, label = { Text("English") })
                }
            }
            text.lines.forEach { line ->
                item {
                    SectionCard {
                        if (line.speaker.isNotEmpty()) Text(line.speaker, style = MaterialTheme.typography.labelLarge)
                        Text(line.jp, fontSize = 22.sp, lineHeight = 32.sp)
                        if (kana) Text(line.kana, style = MaterialTheme.typography.bodyMedium)
                        if (romaji) Text(line.romaji, style = MaterialTheme.typography.bodySmall)
                        if (english) Text(line.english)
                        // A recording is found by the kana of the line, like in the audio library.
                        val spoken = line.kana.replace(" ", "")
                        val recorded = app.speaker.isRecorded(spoken)
                        if (app.speaker.status == Speaker.Status.READY || recorded) {
                            TextButton(onClick = { app.speaker.speak(spoken) }) { Text(if (recorded) "🎙 Play (recorded)" else "🤖 Play (synthetic)") }
                        }
                    }
                }
            }
        }
        item {
            Button(onClick = { quiz = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Start ${text.questions.size} questions")
            }
        }
        if (listening) item {
            Text(
                "The dialogue can be replayed above every question.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
