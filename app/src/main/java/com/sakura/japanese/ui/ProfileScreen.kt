@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.sakura.japanese.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Progress
import com.sakura.japanese.data.Rules
import java.time.LocalDate

private data class Badge(val emoji: String, val title: String, val how: String, val earned: Boolean)

private fun badges(p: Progress): List<Badge> {
    fun all(script: String) = listOf("basic", "dakuten", "combo").all { "kana/$script/$it" in p.lessons }
    val mastered = Rules.mastered(p, "")
    return listOf(
        Badge("🌱", "First step", "Complete 1 lesson", p.lessons.isNotEmpty()),
        Badge("📚", "Studious", "Complete 10 lessons", p.lessons.size >= 10),
        Badge("あ", "Hiragana hero", "Complete the hiragana lessons", all("H")),
        Badge("ア", "Katakana hero", "Complete the katakana lessons", all("K")),
        Badge("🔥", "One week", "Reach a 7 day streak", p.bestStreak >= 7),
        Badge("⛩️", "One month", "Reach a 30 day streak", p.bestStreak >= 30),
        Badge("⭐", "100 XP", "Earn 100 XP", p.xp >= 100),
        Badge("🏔️", "1000 XP", "Earn 1000 XP", p.xp >= 1000),
        Badge("💯", "Perfect", "Finish a session with no mistakes", p.perfectQuizzes > 0),
        Badge("🖌️", "Calligrapher", "Write 20 different characters", p.written.size >= 20),
        Badge("🧠", "Memory", "Master 50 items", mastered >= 50),
    )
}

@Composable
fun ProfileScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    val today = app.store.today()
    var confirmReset by remember { mutableStateOf(false) }
    val week = (6L downTo 0L).map { today - it }
    val max = maxOf(p.dailyGoal, week.maxOf { p.xpByDay[it] ?: 0 })
    val accuracy = if (p.answered == 0) 0 else p.correct * 100 / p.answered

    Page("Profile") {
        item {
            SectionCard {
                Text(rankTitle(p.xp), style = MaterialTheme.typography.headlineSmall)
                Text("${p.xp} XP · streak ${Rules.currentStreak(p, today)} · best ${p.bestStreak}")
                Text("${p.lessons.size} lessons completed")
                Text("${p.answered} answers · $accuracy% correct")
                Text("Mastered: ${Rules.mastered(p, "k:")} kana, ${Rules.mastered(p, "v:")} words, ${Rules.mastered(p, "j:")} kanji")
                Text("Characters written: ${p.written.size}")
            }
        }
        item {
            SectionCard {
                Text("Last 7 days (XP)", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    week.forEach { day ->
                        val xp = p.xpByDay[day] ?: 0
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text("$xp", style = MaterialTheme.typography.labelSmall)
                            Box(
                                Modifier.fillMaxWidth().height((80f * xp / max).dp.coerceAtLeast(3.dp))
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)),
                            )
                            Text(LocalDate.ofEpochDay(day).dayOfWeek.name.take(2), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        item { Text("Achievements", style = MaterialTheme.typography.titleMedium) }
        badges(p).forEach { b ->
            item { MenuCard(b.title, b.how, if (b.earned) b.emoji else "🔒", done = b.earned, enabled = b.earned) {} }
        }
        phase2ProfileItems(app, nav)
        item {
            SectionCard {
                Text("Settings", style = MaterialTheme.typography.titleMedium)
                Text("Daily goal")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 50, 100).forEach { goal ->
                        FilterChip(selected = p.dailyGoal == goal, onClick = { app.store.update { it.copy(dailyGoal = goal) } }, label = { Text("$goal XP") })
                    }
                }
                Text("Theme")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (id, label) ->
                        FilterChip(selected = p.themeMode == id, onClick = { app.store.update { it.copy(themeMode = id) } }, label = { Text(label) })
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Show romaji", Modifier.weight(1f))
                    Switch(checked = p.showRomaji, onCheckedChange = { on -> app.store.update { it.copy(showRomaji = on) } })
                }
                Text("Scenery theme")
                OutlinedButton(onClick = { nav.go("themes") }, modifier = Modifier.fillMaxWidth()) {
                    Text(sceneryById(app.extras.scenery).title + "  ›")
                }
                TextButton(onClick = { confirmReset = true }) { Text("Reset all progress") }
            }
        }
        item {
            SectionCard {
                Text("Credits", style = MaterialTheme.typography.titleMedium)
                Text("Stroke order: KanjiVG © Ulrich Apel, CC BY-SA 3.0.", style = MaterialTheme.typography.bodySmall)
                Text("Dictionary: JMdict © Electronic Dictionary Research and Development Group, CC BY-SA 4.0.", style = MaterialTheme.typography.bodySmall)
                Text("Map outline: Natural Earth, public domain. Conversations, journey and grammar practice texts were written for this app.", style = MaterialTheme.typography.bodySmall)
                Text("Font: Noto Sans CJK JP (subset), SIL Open Font License 1.1.", style = MaterialTheme.typography.bodySmall)
                Text("No account, no ads, no network access. Progress stays on this phone.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset progress?") },
            text = { Text("This deletes XP, streaks, lessons and review history. It cannot be undone.") },
            confirmButton = { TextButton(onClick = { app.store.reset(); app.extras.clearPositions(); app.p2.reset(); confirmReset = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}
