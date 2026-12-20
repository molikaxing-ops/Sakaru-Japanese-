@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.sakura.japanese.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakura.japanese.AppServices
import com.sakura.japanese.BuildConfig
import com.sakura.japanese.audio.Speaker
import com.sakura.japanese.data.Exercise
import com.sakura.japanese.data.Rules

@Composable
fun PracticeScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    val due = Rules.dueItems(p, app.store.today()).size
    var deck by remember { mutableStateOf("hiragana") }
    val decks = listOf("hiragana" to "Hiragana", "katakana" to "Katakana", "words" to "Words", "kanji" to "Kanji")

    Page("Practice") {
        item { MenuCard("Daily review", "$due due for review, plus new items", "📅") { nav.go("session/daily/all") } }
        item {
            MenuCard("Mistake review", "${p.mistakes.size} to fix", "🩹", enabled = BuildConfig.ALL_UNLOCKED || p.mistakes.isNotEmpty()) {
                nav.go("session/mistakes/all")
            }
        }
        item {
            Column {
                Text("Choose what to practise", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    decks.forEach { (id, label) ->
                        FilterChip(selected = deck == id, onClick = { deck = id }, label = { Text(label) })
                    }
                }
            }
        }
        item { MenuCard("Multiple choice", "Read it, pick the answer", "✅") { nav.go("session/quiz/$deck") } }
        item { MenuCard("Character recognition", "Find the right Japanese writing", "🔍") { nav.go("session/recognition/$deck") } }
        item { MenuCard("Listening", "Hear it, pick the answer", "🎧") { nav.go("session/listening/$deck") } }
        item { MenuCard("Flashcards", "Flip and rate yourself", "🃏") { nav.go("flashcards/$deck") } }
        item { MenuCard("Typing", "Type the reading", "⌨️") { nav.go("session/typing/$deck") } }
        item { MenuCard("Sentence building", "Put the words in order", "🧩") { nav.go("session/build/all") } }
        phase2PracticeItems(app, nav)
    }
}

@Composable
fun SessionScreen(app: AppServices, nav: Nav, mode: String, scope: String) {
    var round by remember { mutableIntStateOf(0) }
    // Built once per round: answering must not reshuffle the questions.
    val exercises = remember(mode, scope, round) {
        app.quiz.session(mode, scope, app.store.progress, app.store.today())
    }
    var index by remember(exercises) { mutableIntStateOf(0) }
    var score by remember(exercises) { mutableIntStateOf(0) }
    var result by remember(exercises) { mutableStateOf<Boolean?>(null) }
    val title = mode.replaceFirstChar { it.uppercase() }

    if (exercises.isEmpty()) {
        Page(title, onBack = { nav.back() }) {
            item { SectionCard { Text("Nothing to review right now. おつかれさま！") } }
        }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { nav.back() }) { Text("✕ Close") }
            Spacer(Modifier.width(8.dp))
            ProgressBar((index + if (result != null) 1 else 0).toFloat() / exercises.size)
        }

        if (index >= exercises.size) {
            val percent = score * 100 / exercises.size
            SectionCard {
                Text(if (percent >= 80) "🌸 すごい！ Great work!" else "がんばって！ Keep going!", style = MaterialTheme.typography.headlineSmall)
                Text("$score of ${exercises.size} correct ($percent%)", style = MaterialTheme.typography.titleLarge)
                if (percent < 80) Text("Missed items are saved in Mistake review.")
                Button(onClick = { round++ }, modifier = Modifier.fillMaxWidth()) { Text("Practise again") }
                OutlinedButton(onClick = { nav.back() }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        } else {
            val exercise = exercises[index]
            fun submit(correct: Boolean) {
                if (result != null) return
                result = correct
                if (correct) score++
                val today = app.store.today()
                app.store.update { Rules.answer(it, exercise.itemId, correct, today) }
            }

            key(round, index) {
                when (exercise) {
                    is Exercise.Choice -> ChoiceView(app.speaker, exercise, result) { submit(it == exercise.answer) }
                    is Exercise.Typing -> TypingView(exercise, result) { submit(app.quiz.typingCorrect(it, exercise.accepted)) }
                    is Exercise.Ordering -> OrderingView(exercise, result) { submit(it == exercise.answer) }
                }
            }

            val answered = result
            if (answered != null) {
                Card(
                    Modifier.fillMaxWidth().animateContentSize(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (answered) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                    ),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (answered) "⭕ Correct! +2 XP" else "❌ Not quite", style = MaterialTheme.typography.titleMedium)
                        if (!answered) {
                            val right = when (exercise) {
                                is Exercise.Choice -> exercise.answer
                                is Exercise.Typing -> exercise.accepted.first()
                                is Exercise.Ordering -> exercise.answer.joinToString(" ")
                            }
                            Text("Answer: $right")
                        }
                        Text(exercise.explanation)
                        if (exercise.speak.isNotEmpty()) SpeakButtons(app.speaker, exercise.speak)
                    }
                }
                Button(
                    onClick = {
                        result = null
                        index++
                        if (index >= exercises.size) finish(app, mode, scope, score, exercises.size)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (index == exercises.lastIndex) "Finish" else "Next") }
            }
        }
    }
}

private fun finish(app: AppServices, mode: String, scope: String, score: Int, total: Int) {
    val today = app.store.today()
    app.store.update { old ->
        var p = Rules.addXp(old, 10, today)
        if (score == total) p = p.copy(perfectQuizzes = p.perfectQuizzes + 1)
        val percent = score * 100 / total
        // Deck quizzes need 80%. Grammar checks are short, so two out of three passes.
        if (mode == "quiz" && percent >= 80 && app.course.lesson(scope) != null) {
            p = Rules.completeLesson(p, scope, today)
        }
        if (mode == "grammar" && score * 3 >= total * 2) {
            p = Rules.completeLesson(p, "grammar/$scope", today)
        }
        p
    }
}

@Composable
internal fun ChoiceView(speaker: Speaker, q: Exercise.Choice, result: Boolean?, onPick: (String) -> Unit) {
    var picked by remember { mutableStateOf("") }
    Text(q.instruction, style = MaterialTheme.typography.titleMedium)
    if (q.audio.isNotEmpty()) {
        SectionCard {
            Text("🎧 Listen as often as you like", style = MaterialTheme.typography.labelLarge)
            SpeakButtons(speaker, q.audio)
        }
    }
    SectionCard {
        if (q.listening) {
            LaunchedEffect(speaker.status) { speaker.speak(q.speak) }
            SpeakButtons(speaker, q.speak)
            if (speaker.status == Speaker.Status.UNAVAILABLE) Text("Without audio, read the romaji: ${q.prompt}")
        } else {
            Text(
                q.prompt,
                fontSize = if (q.prompt.length <= 4) 56.sp else 24.sp,
                lineHeight = if (q.prompt.length <= 4) 68.sp else 32.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    q.options.forEach { option ->
        val marker = when {
            result == null -> ""
            option == q.answer -> "⭕ "
            option == picked -> "❌ "
            else -> ""
        }
        OutlinedButton(
            onClick = { if (result == null) { picked = option; onPick(option) } },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(marker + option, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
    }
}

@Composable
internal fun TypingView(q: Exercise.Typing, result: Boolean?, onSubmit: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Text(q.instruction, style = MaterialTheme.typography.titleMedium)
    SectionCard {
        Text(q.prompt, fontSize = 48.sp, lineHeight = 60.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    OutlinedTextField(
        value = text,
        onValueChange = { if (result == null) text = it },
        label = { Text("Your answer") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onSubmit(text) }),
        modifier = Modifier.fillMaxWidth(),
    )
    if (result == null) {
        Button(onClick = { onSubmit(text) }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Check") }
    }
}

@Composable
internal fun OrderingView(q: Exercise.Ordering, result: Boolean?, onSubmit: (List<String>) -> Unit) {
    // Tiles are tracked by position so repeated words stay separate.
    val chosen = remember { mutableStateListOf<Int>() }
    Text("Build the Japanese sentence", style = MaterialTheme.typography.titleMedium)
    SectionCard { Text(q.english, style = MaterialTheme.typography.titleLarge) }
    SectionCard {
        if (chosen.isEmpty()) Text("Tap the words below in order.", style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chosen.forEach { i ->
                InputChip(selected = true, onClick = { if (result == null) chosen.remove(i) }, label = { Text(q.tiles[i], fontSize = 18.sp, lineHeight = 24.sp) })
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        q.tiles.forEachIndexed { i, tile ->
            if (i !in chosen) {
                SuggestionChip(onClick = { if (result == null) chosen.add(i) }, label = { Text(tile, fontSize = 18.sp, lineHeight = 24.sp) })
            }
        }
    }
    if (result == null) {
        Button(
            onClick = { onSubmit(chosen.map { q.tiles[it] }) },
            enabled = chosen.size == q.tiles.size,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Check") }
    }
}

@Composable
fun FlashcardScreen(app: AppServices, nav: Nav, scope: String) {
    var round by remember { mutableIntStateOf(0) }
    val cards = remember(scope, round) { app.quiz.deck(scope).shuffled().take(20) }
    var index by remember(cards) { mutableIntStateOf(0) }
    var flipped by remember(cards) { mutableStateOf(false) }
    val angle by animateFloatAsState(if (flipped) 180f else 0f, tween(350), label = "flip")

    Page("Flashcards", onBack = { nav.back() }) {
        if (index >= cards.size) {
            item {
                SectionCard {
                    Text("Deck finished! お疲れ様！", style = MaterialTheme.typography.headlineSmall)
                    Button(onClick = { round++ }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                }
            }
            return@Page
        }
        val card = cards[index]
        item { ProgressBar(index.toFloat() / cards.size) }
        item {
            Card(
                onClick = { flipped = !flipped },
                modifier = Modifier.fillMaxWidth().height(260.dp).graphicsLayer {
                    rotationY = angle
                    cameraDistance = 12f * density
                },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(
                    Modifier.fillMaxSize().padding(16.dp).graphicsLayer { rotationY = if (angle > 90f) 180f else 0f },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (angle <= 90f) {
                        Text(card.jp, fontSize = 48.sp, lineHeight = 60.sp, textAlign = TextAlign.Center)
                        Text("Tap to flip", style = MaterialTheme.typography.labelSmall)
                    } else {
                        Text(card.reading, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                        val example = card.example
                        Text(
                            if (example == null) card.romaji
                            else "${example.jp} (${example.romaji}) = ${example.english}",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                        Text(card.meaning, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        item { SpeakButtons(app.speaker, card.speak) }
        if (flipped) {
            item {
                fun rate(known: Boolean) {
                    val today = app.store.today()
                    app.store.update { Rules.answer(it, card.id, known, today) }
                    flipped = false
                    index++
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { rate(false) }, modifier = Modifier.weight(1f)) { Text("Still learning") }
                    Button(onClick = { rate(true) }, modifier = Modifier.weight(1f)) { Text("I knew it") }
                }
            }
        }
    }
}
