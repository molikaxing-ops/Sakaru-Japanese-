@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.R
import com.sakura.japanese.data.Exercise
import com.sakura.japanese.data.NoteEntry
import com.sakura.japanese.data.Rules

/** The artwork of a destination or season, by the name used in the data files. */
@DrawableRes
fun sceneDrawable(name: String): Int = when (name) {
    "tokyo" -> R.drawable.scene_tokyo
    "fuji" -> R.drawable.scene_fuji
    "kyoto" -> R.drawable.scene_kyoto
    "nara" -> R.drawable.scene_nara
    "osaka" -> R.drawable.scene_osaka
    "torii" -> R.drawable.scene_torii
    "okinawa" -> R.drawable.scene_okinawa
    "hokkaido" -> R.drawable.scene_hokkaido
    "spring" -> R.drawable.scene_spring
    "summer" -> R.drawable.scene_summer
    "autumn" -> R.drawable.scene_autumn
    "winter" -> R.drawable.scene_winter
    else -> R.drawable.scene_sakura
}

/** A wide crop of a scene. [focus] works like the one of [Scenery]: -1 is the top, 1 the bottom. */
@Composable
fun SceneImage(@DrawableRes art: Int, focus: Float, height: Int, modifier: Modifier = Modifier) {
    Image(
        painterResource(art),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = androidx.compose.ui.BiasAlignment(0f, focus),
        modifier = modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(24.dp)),
    )
}

/** Turns an exercise the learner got wrong into a notebook entry. */
fun noteFrom(e: Exercise): NoteEntry = when (e) {
    is Exercise.Choice -> NoteEntry(e.itemId, "c", e.prompt, e.answer, e.options, e.explanation, e.speak, e.instruction, 1)
    is Exercise.Typing -> NoteEntry(e.itemId, "t", e.prompt, e.accepted.first(), e.accepted, e.explanation, e.speak, e.instruction, 1)
    is Exercise.Ordering -> NoteEntry(
        e.itemId, "o", e.english, e.answer.joinToString(" "), e.tiles, e.explanation, e.speak, "Build the Japanese sentence", 1,
    )
}

/** Rebuilds a practice exercise from a notebook entry. */
fun exerciseFrom(n: NoteEntry): Exercise = when (n.kind) {
    "t" -> Exercise.Typing(n.id, n.source, n.prompt, n.options, n.why, n.speak)
    "o" -> Exercise.Ordering(n.id, n.prompt, n.options.shuffled(), n.answer.split(' '), n.why, n.speak)
    else -> Exercise.Choice(
        n.id, n.source, n.prompt, n.options.shuffled(), n.answer, n.why, n.speak,
        // a missed listening question keeps its dialogue player
        audio = if (n.id.startsWith("p2l:")) n.speak else "",
    )
}

/**
 * Runs a list of exercises one by one with feedback, like the Phase 1 practice sessions.
 * [exercises] must be remembered by the caller so answering does not reshuffle the questions.
 * With [recordProgress], items that Phase 1 already knows feed its spaced repetition.
 * Wrong answers go to the mistake notebook when [toNotebook] is set.
 */
@Composable
fun ExerciseRunner(
    app: AppServices,
    exercises: List<Exercise>,
    onClose: () -> Unit,
    recordProgress: Boolean = false,
    toNotebook: Boolean = true,
    awardXp: Boolean = true,
    onAnswered: (Int, Exercise, Boolean) -> Unit = { _, _, _ -> },
    onFinished: (Int, Int) -> Unit = { _, _ -> },
    onRetry: (() -> Unit)? = null,
    summary: @Composable ColumnScope.(Int, Int) -> Unit = { _, _ -> },
) {
    var index by remember(exercises) { mutableIntStateOf(0) }
    var score by remember(exercises) { mutableIntStateOf(0) }
    var result by remember(exercises) { mutableStateOf<Boolean?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("✕ Close") }
            Spacer(Modifier.width(8.dp))
            if (exercises.isNotEmpty()) {
                ProgressBar((index + if (result != null) 1 else 0).toFloat() / exercises.size)
            }
        }
        if (exercises.isEmpty()) {
            SectionCard { Text("Nothing to practise here yet.") }
        } else if (index >= exercises.size) {
            SectionCard {
                val percent = score * 100 / exercises.size
                Text(if (percent >= 80) "🌸 すごい！ Great work!" else "がんばって！ Keep going!", style = MaterialTheme.typography.headlineSmall)
                Text("$score of ${exercises.size} correct ($percent%)", style = MaterialTheme.typography.titleLarge)
                summary(score, exercises.size)
                if (onRetry != null) Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        } else {
            val exercise = exercises[index]
            fun submit(correct: Boolean) {
                if (result != null) return
                result = correct
                if (correct) score++
                val today = app.store.today()
                if (recordProgress && !exercise.itemId.startsWith("p2")) {
                    app.store.update { Rules.answer(it, exercise.itemId, correct, today) }
                } else if (correct && awardXp) {
                    app.store.update { Rules.addXp(it, 2, today) }
                }
                // Reading questions need their passage, which a notebook entry does not keep, so they are not saved.
                if (!correct && toNotebook && !exercise.itemId.startsWith("p2r:")) app.p2.addNote(noteFrom(exercise))
                onAnswered(index, exercise, correct)
            }
            key(index) {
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
                        Text(if (answered) (if (awardXp) "⭕ Correct! +2 XP" else "⭕ Correct!") else "❌ Not quite", style = MaterialTheme.typography.titleMedium)
                        if (!answered) {
                            val right = when (exercise) {
                                is Exercise.Choice -> exercise.answer
                                is Exercise.Typing -> exercise.accepted.first()
                                is Exercise.Ordering -> exercise.answer.joinToString(" ")
                            }
                            Text("Answer: $right")
                            if (toNotebook) Text("Saved to your mistake notebook.", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(exercise.explanation)
                        if (exercise.speak.isNotEmpty()) SpeakButtons(app.speaker, exercise.speak)
                    }
                }
                Button(
                    onClick = {
                        result = null
                        index++
                        if (index >= exercises.size) onFinished(score, exercises.size)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (index == exercises.lastIndex) "Finish" else "Next") }
            }
        }
    }
}
