@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakura.japanese.AppServices
import com.sakura.japanese.BuildConfig
import com.sakura.japanese.data.Destination
import com.sakura.japanese.data.Mission
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.TravelMemory
import com.sakura.japanese.data.TravelRules
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// Small shared pieces of the Phase 3 screens
// ---------------------------------------------------------------------------------------------

/** "★★☆" for two stars. */
fun starText(stars: Int): String {
    val n = stars.coerceIn(0, 3)
    return "★".repeat(n) + "☆".repeat(3 - n)
}

/** The season of today's date: spring, summer, autumn or winter. */
fun currentSeason(): String = TravelRules.season(LocalDate.now().monthValue)

/**
 * Petals in spring, golden fireflies in summer, maple leaves in autumn and snow in winter, drifting over a picture.
 * It stands still when the learner turned off the mascot's movement.
 */
@Composable
fun SeasonalAmbient(app: AppServices, modifier: Modifier = Modifier) {
    val season = remember { currentSeason() }
    val animate = app.p2.state.mascotMotion
    val transition = rememberInfiniteTransition(label = "ambient")
    val fall = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(11000, easing = LinearEasing)), label = "fall")
    val colors = when (season) {
        "spring" -> listOf(Color(0xFFF7A8C4), Color(0xFFFAC9DA), Color(0xFFFFFFFF))
        "summer" -> listOf(Color(0xFFFFE08A), Color(0xFFFFF3C4), Color(0xFFFFFFFF))
        "autumn" -> listOf(Color(0xFFE2692B), Color(0xFFC0392B), Color(0xFFF0A030))
        else -> listOf(Color(0xFFFFFFFF), Color(0xFFE6F2FF), Color(0xFFFFFFFF))
    }
    Canvas(modifier) {
        val phase = if (animate) fall.value else 0.3f
        val count = 16
        for (k in 0 until count) {
            val seed = ((k * 37) % 100) / 100f
            // whole-number speeds keep the loop seamless when the animation restarts
            val speed = 1 + (k % 2)
            val p = (phase * speed + k / count.toFloat()) % 1f
            val fade = sin(PI * p).toFloat().coerceIn(0f, 1f)
            val sway = sin((p * 4f + seed * 2f) * PI).toFloat() * size.width * 0.03f
            val x = size.width * seed + sway
            val r = size.height * 0.018f * (0.7f + (k % 3) * 0.3f)
            val color = colors[k % colors.size].copy(alpha = 0.85f * fade)
            if (season == "summer") {
                // fireflies rise and glow
                val y = size.height * (1f - p)
                drawCircle(color.copy(alpha = 0.25f * fade), r * 2.4f, Offset(x, y))
                drawCircle(color, r * 0.8f, Offset(x, y))
            } else if (season == "winter") {
                drawCircle(color, r * 0.8f, Offset(x, size.height * p))
            } else {
                // petals and leaves are small tilted ovals
                drawOval(color, Offset(x - r, size.height * p - r * 0.6f), Size(r * 2f, r * 1.2f))
            }
        }
    }
}

/** A wide picture of a scene with the seasonal petals, leaves or snow drifting over it. */
@Composable
fun TravelBanner(app: AppServices, art: Int, focus: Float, height: Int) {
    Box {
        SceneImage(art, focus, height)
        SeasonalAmbient(app, Modifier.matchParentSize().clip(RoundedCornerShape(24.dp)))
    }
}

/** Sakura's hint bubble. The text is also shown when the learner turned the mascot off. */
@Composable
fun SakuraHint(app: AppServices, text: String) {
    val s = app.p2.state
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (s.mascotOn) MascotFace(Mood.HAPPY, animate = s.mascotMotion, diameter = 56.dp)
        Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Text("💡 $text", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** What Sakura suggests next in a destination. [next] comes from [TravelRules.nextStep]. */
fun sakuraGuide(next: String?, name: String): MascotLine = when (next) {
    "visit" -> MascotLine("${name}へ ようこそ！まず ばしょの はなしを よもう。", "Welcome to $name! Start by reading about the place.")
    "vocab" -> MascotLine("ことばを おぼえよう！", "Let's learn the words. Try the vocabulary challenge.")
    "grammar" -> MascotLine("ぶんぽうに チャレンジ！", "Try the grammar challenge next.")
    "talk" -> MascotLine("かいわを してみよう！", "Time to chat! Try the conversation challenge.")
    "mission" -> MascotLine("たびの ミッションが あるよ！", "A travel mission is waiting. Ask me for a hint if you get stuck!")
    "reading" -> MascotLine("よんでみよう！", "Read the short text about the place and answer the questions.")
    else -> MascotLine("かんぺき！ぜんぶ クリア！", "Perfect! You mastered this destination.")
}

private fun memoryTitle(app: AppServices, destination: String, trigger: String): String? =
    app.more.memories.firstOrNull { it.id == TravelRules.memoryId(destination, trigger) }?.title

/** Text for the celebration when a memory has just been found, or an empty string. */
fun newMemoryText(app: AppServices, destination: String, trigger: String): String =
    memoryTitle(app, destination, trigger)?.let { "📸 New travel memory: $it" } ?: ""

/** Pays the reward for a destination reading the first time it is passed. Call it before the score is saved. */
fun rewardTravelReading(app: AppServices, destination: String, percent: Int) {
    if (percent < TravelRules.READING_PASS_PERCENT || TravelRules.readingDone(app.p2.state, destination)) return
    app.store.update { Rules.addXp(it, 10, app.store.today()) }
    val memory = newMemoryText(app, destination, "reading")
    app.p2.celebrate("Reading passed! +10 XP $memory".trim())
}

// ---------------------------------------------------------------------------------------------
// Missions
// ---------------------------------------------------------------------------------------------

private data class MissionResult(val stars: Int, val xp: Int, val memory: TravelMemory?, val before: Int)

/** Records a finished mission: best stars, XP the first time, a memory, and a celebration from Sakura. */
private fun finishMission(app: AppServices, mission: Mission, d: Destination, mistakes: Int): MissionResult {
    val stars = TravelRules.stars(mistakes)
    val before = TravelRules.missionStars(app.p2.state, d.id)
    val xp = TravelRules.missionXp(stars, before)
    app.p2.recordMission(mission.id, stars)
    app.p2.bump("missions_played")
    if (xp > 0) app.store.update { Rules.addXp(it, xp, app.store.today()) }
    val memory = if (before <= 0) {
        app.more.memories.firstOrNull { it.id == TravelRules.memoryId(d.id, "mission") }
    } else {
        null
    }
    if (before <= 0 || stars > before) {
        val extra = if (memory != null) " 📸 New travel memory: ${memory.title}" else ""
        app.p2.celebrate("Mission complete in ${d.name}! ${starText(stars)}$extra")
    }
    return MissionResult(stars, xp, memory, before)
}

@Composable
fun MissionListScreen(app: AppServices, nav: Nav) {
    val dests = app.more.destinations
    val s = app.p2.state
    val ids = dests.map { it.id }
    val done = TravelRules.missionsDone(s, ids)
    val starTotal = ids.sumOf { TravelRules.missionStars(s, it) }
    Page("Travel missions", onBack = { nav.back() }) {
        item { TravelBanner(app, sceneDrawable(currentSeason()), 0.3f, 150) }
        item {
            SectionCard {
                Text(
                    "Real situations in Japan: buying a ticket, checking in, finding the way, ordering food and more. " +
                        "Choose your replies. Earn up to 3 stars for each mission: 3 for no wrong reply, 2 for one, 1 for more. " +
                        "Sakura can give a hint at every step, and hints never cost stars.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("$done of ${dests.size} missions finished · $starTotal of ${dests.size * 3} stars", style = MaterialTheme.typography.titleMedium)
                ProgressBar(starTotal.toFloat() / (dests.size * 3))
                if (BuildConfig.ALL_UNLOCKED) Text("Tester Edition: every mission is open.", style = MaterialTheme.typography.bodySmall)
            }
        }
        item { SakuraHint(app, "Each mission opens when its destination is open. Finish a destination's three challenges to reach the next one.") }
        dests.forEachIndexed { i, d ->
            val mission = app.more.missionFor(d.id) ?: return@forEachIndexed
            item {
                val open = isOpen(app, i)
                val stars = TravelRules.missionStars(s, d.id)
                MenuCard(
                    "${mission.type}: ${mission.convo.title}",
                    when {
                        !open -> "🔒 Open ${d.name} first"
                        stars > 0 -> "${d.name} · ${starText(stars)}"
                        else -> "${d.name} · ${mission.goal}"
                    },
                    mission.convo.emoji,
                    done = stars > 0,
                    enabled = open,
                ) { nav.go("mission/${mission.id}") }
            }
        }
        item { OutlinedButton(onClick = { nav.go("album") }, modifier = Modifier.fillMaxWidth()) { Text("📸 Open the travel album") } }
    }
}

@Composable
fun MissionScreen(app: AppServices, nav: Nav, id: String) {
    val mission = app.more.mission(id)
    val index = if (mission == null) -1 else app.more.destinations.indexOfFirst { it.id == mission.destination }
    if (mission == null || index < 0) {
        Page("Travel missions", onBack = { nav.back() }) { item { Text("This mission does not exist.") } }
        return
    }
    val d = app.more.destinations[index]
    if (!isOpen(app, index)) {
        Page(mission.convo.title, onBack = { nav.back() }) {
            item { SectionCard { Text("🔒 Complete ${app.more.destinations[index - 1].name} first to open ${d.name} and this mission.") } }
        }
        return
    }
    var started by remember(id) { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<MissionResult?>(null) }

    if (!started) {
        MissionBriefing(app, nav, mission, d) { started = true }
        return
    }
    key(round) {
        ConversationPlayer(
            app = app,
            convo = mission.convo,
            onClose = { nav.back() },
            passMistakes = Int.MAX_VALUE,
            onFinished = { mistakes -> result = finishMission(app, mission, d, mistakes) },
            onRestart = { result = null; round++ },
            npcName = "${d.emoji} ${d.name}",
            showHints = true,
            onHintUsed = { app.p2.bump("hints_used") },
            finishExtra = { _ ->
                val r = result
                if (r != null) {
                    Text(starText(r.stars), style = MaterialTheme.typography.headlineMedium, color = Color(0xFFE0A100))
                    Text(
                        when (r.stars) {
                            3 -> "Perfect! Not one wrong reply."
                            2 -> "Great job! One reply needed a second try."
                            else -> "Mission complete. Play again to earn more stars."
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        if (r.xp > 0) "+${r.xp} XP" else "You have done this mission before, so there is no new XP. Your best is ${starText(maxOf(r.before, r.stars))}.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    r.memory?.let { MemoryCard(app, it, d.name, found = true) }
                    MascotSays(
                        app,
                        if (r.stars == 3) MascotLine("さいこう！かんぺき！", "The best! Perfect!") else MascotLine("よくできました！", "Well done!"),
                        Mood.CHEER,
                        burst = 1,
                    )
                }
            },
        )
    }
}

@Composable
private fun MissionBriefing(app: AppServices, nav: Nav, mission: Mission, d: Destination, onStart: () -> Unit) {
    val s = app.p2.state
    val best = TravelRules.missionStars(s, d.id)
    Page(mission.convo.title, onBack = { nav.back() }) {
        item { TravelBanner(app, sceneDrawable(d.scene), 0.1f, 190) }
        item {
            SectionCard {
                Text("${mission.convo.emoji} ${mission.type} · ${d.name} ${d.jp}", style = MaterialTheme.typography.titleLarge)
                Text(mission.convo.setup)
                Text("Goal: ${mission.goal}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text("You will practise:", style = MaterialTheme.typography.labelLarge)
                mission.objectives.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                Text(
                    if (best > 0) "Your best: ${starText(best)}" else "Not finished yet. Up to 3 stars to earn.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Japanese text, romaji and English are shown. Voice buttons use the phone's synthetic text-to-speech unless you imported recordings.", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            MascotSays(
                app,
                MascotLine("だいじょうぶ、ヒントを だすよ！", "Don't worry, I can give you a hint whenever you need one."),
                Mood.HAPPY,
            )
        }
        item { Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text(if (best > 0) "Play again" else "Start the mission") } }
    }
}

// ---------------------------------------------------------------------------------------------
// Travel album
// ---------------------------------------------------------------------------------------------

/** One collectible memory: a picture emoji, a title and a short Japanese caption, or a locked card that says how to find it. */
@Composable
fun MemoryCard(app: AppServices, m: TravelMemory, destinationName: String, found: Boolean) {
    SectionCard {
        if (found) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(m.emoji, fontSize = 40.sp)
                Column {
                    Text(m.title, style = MaterialTheme.typography.titleMedium)
                    Text("📍 $destinationName", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(m.jp, style = MaterialTheme.typography.titleMedium)
            if (m.kana != m.jp) Text(m.kana, style = MaterialTheme.typography.bodyMedium)
            if (app.store.progress.showRomaji) Text(m.romaji, color = MaterialTheme.colorScheme.primary)
            Text(m.english, style = MaterialTheme.typography.bodySmall)
            SpeakButtons(app.speaker, m.jp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🔒", fontSize = 32.sp)
                Column {
                    Text("Hidden memory", style = MaterialTheme.typography.titleMedium)
                    Text(TravelRules.howToFind(m.trigger, destinationName), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun AlbumScreen(app: AppServices, nav: Nav) {
    val dests = app.more.destinations
    val s = app.p2.state
    val ids = dests.map { it.id }
    val found = TravelRules.totalMemoriesFound(s, ids)
    val total = dests.size * TravelRules.TRIGGERS.size
    var filter by rememberSaveable { mutableStateOf("all") }
    Page("Travel album", onBack = { nav.back() }) {
        item { TravelBanner(app, sceneDrawable(currentSeason()), 0.3f, 150) }
        item {
            SectionCard {
                Text("📸 $found of $total memories collected", style = MaterialTheme.typography.titleMedium)
                ProgressBar(found.toFloat() / total)
                Text(
                    "Each destination hides six memories: one for visiting, three for the challenges, one for the travel mission and one for the reading. " +
                        "Memories are found automatically; nothing is lost if you replay.",
                    style = MaterialTheme.typography.bodySmall,
                )
                val mastered = TravelRules.masteredCount(s, ids)
                if (mastered > 0) Text("🎖️ $mastered of ${dests.size} destinations mastered", style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text("All") })
                dests.forEach { d ->
                    FilterChip(selected = filter == d.id, onClick = { filter = d.id }, label = { Text(d.emoji) })
                }
            }
        }
        dests.filter { filter == "all" || filter == it.id }.forEach { d ->
            item {
                val n = TravelRules.memoriesFound(s, d.id)
                Text(
                    "${d.emoji} ${d.name} · $n/${TravelRules.TRIGGERS.size}" + if (TravelRules.mastered(s, d.id)) " · 🎖️ Mastered" else "",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            app.more.memoriesOf(d.id).forEach { m ->
                item { MemoryCard(app, m, d.name, TravelRules.memoryFound(s, d.id, m.trigger)) }
            }
        }
    }
}

/** The row of memory emojis on a destination screen, with a button to the album. */
@Composable
fun MemoryStrip(app: AppServices, nav: Nav, d: Destination) {
    val s = app.p2.state
    SectionCard {
        Text("📸 Travel memories · ${TravelRules.memoriesFound(s, d.id)}/${TravelRules.TRIGGERS.size}", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            app.more.memoriesOf(d.id).forEach { m ->
                Text(if (TravelRules.memoryFound(s, d.id, m.trigger)) m.emoji else "🔒", fontSize = 28.sp)
            }
        }
        TextButton(onClick = { nav.go("album") }) { Text("Open the travel album") }
    }
}
