@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Rules
import java.time.LocalTime
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

enum class Mood { HAPPY, CHEER, SLEEPY }

data class MascotLine(val jp: String, val en: String)

/** Everything Sakura-chan can say. Always an encouraging tone; missed days are never mentioned as failures. */
object MascotTalk {
    fun greeting(hour: Int): MascotLine = when (hour) {
        in 5..10 -> MascotLine("おはようございます！今日もいっしょに がんばりましょう。", "Good morning! Let's do our best together today.")
        in 11..17 -> MascotLine("こんにちは！ようこそ。", "Hello! Welcome.")
        in 18..21 -> MascotLine("こんばんは！今日もおつかれさま。", "Good evening! Thank you for your hard work today.")
        else -> MascotLine("こんばんは。夜ふかしですね。すこしだけ やりましょう。", "Good evening. Up late? Let's do just a little.")
    }

    private val general = listOf(
        MascotLine("がんばって！", "You can do it!"),
        MascotLine("ゆっくりで大丈夫。", "Slow and steady is fine."),
        MascotLine("一日ひとつ、おぼえよう！", "Let's learn one thing a day!"),
        MascotLine("まちがえても大丈夫！", "Mistakes are okay!"),
        MascotLine("すこしずつ、上手になるよ。", "You get better little by little."),
        MascotLine("きょうもいっしょに べんきょうしましょう！", "Let's study together today!"),
        MascotLine("休むのも大切だよ。", "Resting is important too."),
        MascotLine("いいね、その調子！", "Nice, keep it up!"),
    )

    fun encouragement(day: Long, streak: Int, todayXp: Int, goal: Int, hasProgress: Boolean): MascotLine = when {
        todayXp >= goal -> MascotLine("今日の目標、たっせい！すごい！", "Daily goal reached! Amazing!")
        streak >= 7 -> MascotLine("${streak}日 れんぞく！すばらしい！", "A $streak day streak! Wonderful!")
        streak == 0 && hasProgress -> MascotLine("おかえりなさい！また はじめましょう。", "Welcome back! Let's start again.")
        else -> general[(day % general.size).toInt()]
    }

    fun tapLine(day: Long, taps: Int): MascotLine = general[((day + taps) % general.size).toInt()]

    fun reaction(title: String) = MascotLine("やったね！「$title」をゲット！", "Well done! You earned “$title”!")

    fun celebration(text: String) = MascotLine("おめでとう！", text)
}

private val petalPink = Color(0xFFF7A8C4)
private val petalLight = Color(0xFFFAC9DA)
private val faceColor = Color(0xFFFFF1F5)
private val ink = Color(0xFF3A2A33)

/**
 * The Sakura companion: an original blossom character, drawn with shapes. It bobs, blinks and
 * jumps with a petal shower when [burst] changes. With [animate] off it is a still picture.
 */
@Composable
fun MascotFace(
    mood: Mood,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    burst: Int = 0,
    diameter: Dp = 96.dp,
) {
    var bob: State<Float>? = null
    var blink: State<Float>? = null
    if (animate) {
        val t = rememberInfiniteTransition(label = "mascot")
        bob = t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse), label = "bob")
        blink = t.animateFloat(
            1f, 1f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = 4200
                    1f at 0
                    1f at 3800
                    0.08f at 3950
                    1f at 4100
                },
            ),
            label = "blink",
        )
    }
    val bobState = bob
    val blinkState = blink
    val jump = remember { Animatable(0f) }
    val confetti = remember { Animatable(0f) }
    LaunchedEffect(burst, animate) {
        if (burst > 0 && animate) {
            launch {
                confetti.snapTo(0f)
                confetti.animateTo(1f, tween(1800, easing = LinearEasing))
            }
            repeat(3) {
                jump.animateTo(1f, tween(170))
                jump.animateTo(0f, tween(170))
            }
        }
    }

    Canvas(modifier.size(diameter)) {
        val w = size.width
        val r = w / 2f
        val cx = w / 2f
        val wave = bobState?.value ?: 0.5f
        val cy = w * 0.52f + (wave - 0.5f) * r * 0.10f - jump.value * r * 0.30f
        val blinkScale = blinkState?.value ?: 1f

        // shadow
        drawOval(Color(0x22000000), Offset(cx - r * 0.45f, w * 0.93f), Size(r * 0.9f, r * 0.12f))
        // leaf
        rotate(-35f, Offset(cx, cy - r * 0.60f)) {
            drawOval(Color(0xFF7DBB7A), Offset(cx - r * 0.05f, cy - r * 0.86f), Size(r * 0.22f, r * 0.34f))
        }
        rotate(25f, Offset(cx, cy - r * 0.60f)) {
            drawOval(Color(0xFF5FA463), Offset(cx - r * 0.17f, cy - r * 0.84f), Size(r * 0.2f, r * 0.3f))
        }
        // five petals
        for (i in 0 until 5) {
            val angle = Math.toRadians((i * 72 - 90).toDouble())
            val pc = Offset(cx + cos(angle).toFloat() * r * 0.46f, cy + sin(angle).toFloat() * r * 0.46f)
            rotate((i * 72).toFloat(), pc) {
                drawOval(petalPink, Offset(pc.x - r * 0.31f, pc.y - r * 0.37f), Size(r * 0.62f, r * 0.74f))
                drawOval(petalLight, Offset(pc.x - r * 0.2f, pc.y - r * 0.28f), Size(r * 0.4f, r * 0.5f))
            }
        }
        // face
        drawCircle(faceColor, r * 0.56f, Offset(cx, cy))
        drawCircle(Color(0xFFF3B2C8), r * 0.56f, Offset(cx, cy), style = Stroke(r * 0.025f))
        val stroke = Stroke(r * 0.045f, cap = StrokeCap.Round)
        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * r * 0.2f
            val ey = cy - r * 0.04f
            if (mood == Mood.SLEEPY) {
                drawArc(ink, 20f, 140f, false, Offset(ex - r * 0.08f, ey - r * 0.05f), Size(r * 0.16f, r * 0.1f), style = stroke)
            } else if (mood == Mood.CHEER) {
                drawArc(ink, 200f, 140f, false, Offset(ex - r * 0.08f, ey - r * 0.04f), Size(r * 0.16f, r * 0.16f), style = stroke)
            } else {
                val h = r * 0.19f * blinkScale
                drawOval(ink, Offset(ex - r * 0.065f, ey - h / 2f), Size(r * 0.13f, h))
                if (blinkScale > 0.5f) drawCircle(Color.White, r * 0.025f, Offset(ex - r * 0.02f, ey - h * 0.22f))
            }
            drawCircle(Color(0x66FF7FA3), r * 0.085f, Offset(cx + side * r * 0.36f, cy + r * 0.16f))
        }
        when (mood) {
            Mood.CHEER -> drawArc(Color(0xFFE85D86), 0f, 180f, true, Offset(cx - r * 0.11f, cy + r * 0.07f), Size(r * 0.22f, r * 0.2f))
            Mood.SLEEPY -> drawOval(Color(0xFFE85D86), Offset(cx - r * 0.035f, cy + r * 0.12f), Size(r * 0.07f, r * 0.06f))
            Mood.HAPPY -> drawArc(ink, 20f, 140f, false, Offset(cx - r * 0.09f, cy + r * 0.04f), Size(r * 0.18f, r * 0.13f), style = stroke)
        }
        // petal shower
        val t = confetti.value
        if (t > 0f && t < 1f) {
            for (k in 0 until 14) {
                val x = w * (((k * 37) % 100) / 100f)
                val y = w * (t * 1.15f - 0.15f + (k % 5) * 0.05f)
                drawCircle(if (k % 2 == 0) petalPink else Color(0xFFE66A97), r * 0.05f, Offset(x, y), alpha = 1f - t)
            }
        }
    }
}

/** A speech bubble row with the mascot. Shows nothing if the learner turned the mascot off. */
@Composable
fun MascotSays(app: AppServices, line: MascotLine, mood: Mood = Mood.HAPPY, burst: Int = 0) {
    val s = app.p2.state
    if (!s.mascotOn) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MascotFace(mood, animate = s.mascotMotion, burst = burst, diameter = 72.dp)
        if (s.mascotBubbles) {
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text(line.jp, style = MaterialTheme.typography.titleSmall)
                    Text(line.en, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** The mascot card on the Home screen: greeting, encouragement and reactions to achievements. */
@Composable
fun MascotCard(app: AppServices) {
    val s = app.p2.state
    if (!s.mascotOn) return
    val p = app.store.progress
    val today = app.store.today()
    val hour = remember { LocalTime.now().hour }
    val greetFirst = remember { app.p2.state.greetedDay != today }
    var taps by remember { mutableIntStateOf(0) }
    var burst by remember { mutableIntStateOf(0) }

    val achievements = Phase2Rules.achievements(p, s, app.more.destinations)
    val fresh = if (s.achievementsInitialised) achievements.firstOrNull { it.earned && it.id !in s.seenAchievements } else null

    LaunchedEffect(s.achievementsInitialised) {
        // The first time Phase 2 runs, things earned earlier are not celebrated again.
        if (!s.achievementsInitialised) {
            app.p2.update { old ->
                old.copy(
                    achievementsInitialised = true,
                    seenAchievements = old.seenAchievements + achievements.filter { it.earned }.map { it.id },
                )
            }
        }
    }
    LaunchedEffect(Unit) { if (greetFirst) app.p2.update { it.copy(greetedDay = today) } }

    val line = when {
        s.celebration.isNotEmpty() -> MascotTalk.celebration(s.celebration)
        fresh != null -> MascotTalk.reaction(fresh.title)
        greetFirst -> MascotTalk.greeting(hour)
        taps > 0 -> MascotTalk.tapLine(today, taps)
        else -> MascotTalk.encouragement(
            today, Rules.currentStreak(p, today), p.xpByDay[today] ?: 0, p.dailyGoal, p.xp > 0,
        )
    }
    val celebrating = s.celebration.isNotEmpty() || fresh != null
    val mood = when {
        celebrating -> Mood.CHEER
        hour >= 23 || hour < 5 -> Mood.SLEEPY
        else -> Mood.HAPPY
    }
    LaunchedEffect(line.en) { if (celebrating) burst++ }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MascotFace(
                mood, animate = s.mascotMotion, burst = burst, diameter = 92.dp,
                modifier = Modifier.clickable { taps++; burst++ },
            )
            if (s.mascotBubbles) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (celebrating) "Sakura-chan is celebrating!" else if (greetFirst) "Daily greeting" else "Sakura-chan says",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(line.jp, style = MaterialTheme.typography.titleSmall)
                    Text(line.en, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { app.speaker.speak(line.jp) }) { Text("🔊") }
                        if (celebrating) {
                            TextButton(onClick = {
                                if (s.celebration.isNotEmpty()) app.p2.clearCelebration()
                                else if (fresh != null) app.p2.update { it.copy(seenAchievements = it.seenAchievements + fresh.id) }
                            }) { Text("Thanks! 🌸") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MascotSettingsScreen(app: AppServices, nav: Nav) {
    val s = app.p2.state
    var preview by remember { mutableIntStateOf(0) }
    Page("Sakura-chan", onBack = { nav.back() }) {
        item {
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    MascotFace(Mood.HAPPY, animate = s.mascotMotion, burst = preview, diameter = 140.dp)
                }
                Text(
                    "Sakura-chan is your study companion. She greets you each day, cheers you on and celebrates your achievements. She never scolds you for missing a day.",
                )
                Button(onClick = { preview++ }, modifier = Modifier.fillMaxWidth()) { Text("Say hello!") }
            }
        }
        item {
            SectionCard {
                SettingSwitch("Show Sakura-chan on the Home screen", s.mascotOn) { v -> app.p2.update { it.copy(mascotOn = v) } }
                SettingSwitch("Speech bubbles", s.mascotBubbles) { v -> app.p2.update { it.copy(mascotBubbles = v) } }
                SettingSwitch("Animations (bobbing, blinking)", s.mascotMotion) { v -> app.p2.update { it.copy(mascotMotion = v) } }
                SettingSwitch("Celebrations for achievements and journeys", s.mascotCelebrate) { v -> app.p2.update { it.copy(mascotCelebrate = v) } }
            }
        }
    }
}

@Composable
fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
