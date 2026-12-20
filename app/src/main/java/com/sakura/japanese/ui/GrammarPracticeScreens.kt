package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices

private val categoryEmoji = mapOf(
    "particle" to "🔤", "build" to "🧩", "verb" to "🏃", "adjective" to "🎨",
    "question" to "❓", "negative" to "🚫", "tense" to "⏳", "polite" to "🎩", "mixed" to "🎲",
)

@Composable
fun GrammarPracticeMenu(app: AppServices, nav: Nav) {
    Page("Grammar practice", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text(
                    "Up to ten questions per round. After every answer you see why it is right or wrong, and mistakes are saved in your notebook. This extends the grammar lessons; it does not change them.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        app.exercises.categories.forEach { (id, title) ->
            item { MenuCard(title, "Up to 10 questions", categoryEmoji[id] ?: "📘") { nav.go("gpractice/$id") } }
        }
    }
}

@Composable
fun GrammarPracticeRound(app: AppServices, nav: Nav, category: String) {
    var round by remember { mutableIntStateOf(0) }
    val exercises = remember(category, round) { app.exercises.grammarSession(category, 10) }
    ExerciseRunner(
        app = app,
        exercises = exercises,
        onClose = { nav.back() },
        onAnswered = { _, _, correct -> if (correct) app.p2.bump("gp_ok") },
        onRetry = { round++ },
        summary = { _, _ -> Text(app.exercises.title(category), style = MaterialTheme.typography.bodySmall) },
    )
}
