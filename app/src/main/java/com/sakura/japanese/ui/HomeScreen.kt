package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Rules

fun rankTitle(xp: Int): String = when {
    xp < 100 -> "Seed 種"
    xp < 400 -> "Sprout 芽"
    xp < 1000 -> "Bud 蕾"
    xp < 2500 -> "Blossom 花"
    else -> "Full bloom 満開"
}

@Composable
fun HomeScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    val today = app.store.today()
    val streak = Rules.currentStreak(p, today)
    val todayXp = p.xpByDay[today] ?: 0
    val level = app.course.currentLevel(p)
    val next = app.course.next(p)
    val word = app.content.words[(today % app.content.words.size).toInt()]

    Page("こんにちは！ Hello!") {
        item { SceneryBanner(sceneryById(app.extras.scenery)) }
        phase2HomeItems(app, nav)
        item {
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("🔥 $streak day streak", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${p.xp} XP", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    when {
                        streak == 0 && p.xp > 0 -> "Welcome back! Everything you learned is still here. Start a new streak today."
                        streak == 0 -> "Answer one question to start your streak."
                        else -> "Rest days are fine: missing a single day keeps your streak."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("Daily goal: $todayXp / ${p.dailyGoal} XP" + if (todayXp >= p.dailyGoal) "  🎉" else "")
                ProgressBar(todayXp.toFloat() / p.dailyGoal)
            }
        }
        item {
            SectionCard {
                Text("JLPT $level path · ${rankTitle(p.xp)}", style = MaterialTheme.typography.titleMedium)
                val done = app.course.completion(level, p)
                ProgressBar(done)
                Text("${(done * 100).toInt()}% of $level lessons complete", style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = { nav.go(next?.id ?: "session/daily/all") },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (next != null) "Continue: ${next.title}" else "All lessons done: daily review")
                }
            }
        }
        item {
            SectionCard {
                Text("Word of the day", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(word.jp, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(8.dp))
                    Text(word.kana, style = MaterialTheme.typography.bodyMedium)
                }
                Text((if (p.showRomaji) word.romaji + " · " else "") + word.english)
                Text(word.sentence, style = MaterialTheme.typography.bodyLarge)
                Text(word.sentenceEnglish, style = MaterialTheme.typography.bodySmall)
                SpeakButtons(app.speaker, word.kana)
            }
        }
        item { Text("Recently studied", style = MaterialTheme.typography.titleMedium) }
        val recent = p.recent.mapNotNull { app.course.lesson(it) }
        if (recent.isEmpty()) {
            item { Text("Lessons you open will appear here.", style = MaterialTheme.typography.bodySmall) }
        }
        recent.forEach { lesson ->
            item {
                MenuCard(lesson.title, "JLPT ${lesson.level}", "📖", done = lesson.id in p.lessons) {
                    nav.go(lesson.id)
                }
            }
        }
    }
}
