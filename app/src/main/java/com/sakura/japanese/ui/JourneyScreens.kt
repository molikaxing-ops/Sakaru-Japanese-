@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakura.japanese.AppServices
import com.sakura.japanese.BuildConfig
import com.sakura.japanese.data.Destination
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.TravelRules
import kotlin.math.hypot
import kotlin.math.roundToInt

internal fun isOpen(app: AppServices, index: Int) =
    Phase2Rules.unlocked(index, app.more.destinations, app.p2.state, BuildConfig.ALL_UNLOCKED)

/** Records a finished challenge once, gives XP, and celebrates when the destination is complete. */
fun completeChallenge(app: AppServices, d: Destination, kind: String) {
    val id = Phase2Rules.challengeId(d.id, kind)
    if (id in app.p2.state.challenges) return
    app.p2.update { it.copy(challenges = it.challenges + id) }
    val today = app.store.today()
    app.store.update { Rules.addXp(it, 10, today) }
    val memory = newMemoryText(app, d.id, kind)
    if (Phase2Rules.completed(app.p2.state, d.id)) {
        app.store.update { Rules.addXp(it, 30, today) }
        app.p2.celebrate("You finished ${d.name}! You earned the “${d.reward}” stamp ${d.emoji} $memory".trim())
    } else if (memory.isNotEmpty()) {
        app.p2.celebrate("Challenge passed! $memory")
    }
}

@Composable
fun JourneyScreen(app: AppServices, nav: Nav) {
    val dests = app.more.destinations
    val s = app.p2.state
    val points = Phase2Rules.explorationPoints(s, dests)
    val finished = dests.count { Phase2Rules.completed(s, it.id) }
    Page("Japan Journey", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Explore Japan one place at a time. In each destination read about the place, learn its words, and pass three challenges to earn a stamp and open the next stop.", style = MaterialTheme.typography.bodyMedium)
                Text("${Phase2Rules.travellerRank(points)} · $points / ${Phase2Rules.maxPoints(dests)} exploration points", style = MaterialTheme.typography.titleMedium)
                ProgressBar(points.toFloat() / Phase2Rules.maxPoints(dests))
                Text("$finished of ${dests.size} destinations completed", style = MaterialTheme.typography.bodySmall)
                if (BuildConfig.ALL_UNLOCKED) Text("Tester Edition: every destination is open.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { nav.go("map") }, modifier = Modifier.fillMaxWidth()) { Text("🗺️ Open the explorer map") }
                OutlinedButton(onClick = { nav.go("missions") }, modifier = Modifier.fillMaxWidth()) { Text("🎒 Travel missions") }
                OutlinedButton(onClick = { nav.go("album") }, modifier = Modifier.fillMaxWidth()) { Text("📸 Travel album") }
            }
        }
        dests.forEachIndexed { i, d ->
            item { DestinationCard(app, nav, d, i) }
        }
    }
}

@Composable
private fun DestinationCard(app: AppServices, nav: Nav, d: Destination, index: Int) {
    val s = app.p2.state
    val open = isOpen(app, index)
    val done = Phase2Rules.completed(s, d.id)
    val count = Phase2Rules.challengesDone(s, d.id)
    val previous = app.more.destinations.getOrNull(index - 1)
    Card(
        onClick = { nav.go("destination/${d.id}") },
        enabled = open,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
    ) {
        Box {
            SceneImage(sceneDrawable(d.scene), 0.1f, 120, Modifier.alpha(if (open) 1f else 0.35f))
            if (!open) Text("🔒", fontSize = 32.sp, modifier = Modifier.align(Alignment.Center))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${d.emoji} ${d.name}  ${d.jp}", style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    !open -> "Locked. Complete ${previous?.name ?: "the previous stop"} to open it."
                    done && TravelRules.mastered(s, d.id) -> "🎖️ Mastered: stamp, mission, reading and all memories"
                    done -> "✅ Completed: “${d.reward}” stamp earned"
                    else -> "$count of ${Phase2Rules.CHALLENGES.size} challenges done"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun DestinationScreen(app: AppServices, nav: Nav, id: String) {
    val dests = app.more.destinations
    val index = dests.indexOfFirst { it.id == id }
    if (index < 0) {
        Page("Japan Journey", onBack = { nav.back() }) { item { Text("This destination does not exist.") } }
        return
    }
    val d = dests[index]
    if (!isOpen(app, index)) {
        Page(d.name, onBack = { nav.back() }) {
            item { SectionCard { Text("🔒 Complete ${dests[index - 1].name} first to open ${d.name}.") } }
        }
        return
    }
    LaunchedEffect(id) {
        if (id !in app.p2.state.visited) {
            app.p2.visit(id)
            val memory = newMemoryText(app, id, "visit")
            if (memory.isNotEmpty()) app.p2.celebrate(memory)
        }
    }
    val s = app.p2.state
    val done = Phase2Rules.completed(s, d.id)
    val next = dests.getOrNull(index + 1)
    val titles = mapOf(
        "vocab" to Triple("📖", "Vocabulary challenge", "Match ${minOf(5, d.words.size)} words with their meanings"),
        "grammar" to Triple("✏️", "Grammar challenge", "${d.questions.size} short questions"),
        "talk" to Triple("💬", "Conversation challenge", "Hold a short conversation in Japanese"),
    )

    Page(d.name, onBack = { nav.back() }) {
        item { TravelBanner(app, sceneDrawable(d.scene), 0.1f, 190) }
        item {
            SectionCard {
                Text("${d.emoji} ${d.name} · ${d.jp}（${d.reading}）", style = MaterialTheme.typography.titleLarge)
                Text("Region: ${d.region}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(d.intro)
                SpeakButtons(app.speaker, d.reading)
            }
        }
        item { Text("Cultural facts", style = MaterialTheme.typography.titleMedium) }
        d.facts.forEach { fact -> item { SectionCard { Text("🌸 $fact") } } }
        item { Text("Words for ${d.name}", style = MaterialTheme.typography.titleMedium) }
        d.words.forEach { w ->
            item {
                SectionCard {
                    Text(if (w.jp == w.kana) w.jp else "${w.jp}（${w.kana}）", style = MaterialTheme.typography.titleMedium)
                    if (app.store.progress.showRomaji) Text(w.romaji, color = MaterialTheme.colorScheme.primary)
                    Text(w.english)
                    SpeakButtons(app.speaker, w.kana)
                }
            }
        }
        item { Text("Challenges", style = MaterialTheme.typography.titleMedium) }
        Phase2Rules.CHALLENGES.forEach { kind ->
            val (emoji, title, subtitle) = titles.getValue(kind)
            item {
                MenuCard(title, subtitle, emoji, done = Phase2Rules.challengeId(d.id, kind) in s.challenges) {
                    nav.go("challenge/${d.id}/$kind")
                }
            }
        }
        item { Text("Travel extras", style = MaterialTheme.typography.titleMedium) }
        app.more.missionFor(d.id)?.let { mission ->
            item {
                val stars = TravelRules.missionStars(s, d.id)
                MenuCard(
                    "Travel mission: ${mission.type}",
                    if (stars > 0) "${mission.goal} · ${starText(stars)}" else mission.goal,
                    "🎒",
                    done = stars > 0,
                ) { nav.go("mission/${mission.id}") }
            }
        }
        app.study.travelReading(d.id)?.let { reading ->
            item {
                MenuCard(
                    "Destination reading",
                    "${reading.title} · ${reading.questions.size} questions",
                    "📖",
                    done = TravelRules.readingDone(s, d.id),
                ) { nav.go("reading/${reading.id}") }
            }
        }
        item { MemoryStrip(app, nav, d) }
        item { MascotSays(app, sakuraGuide(TravelRules.nextStep(s, d.id), d.name), if (TravelRules.nextStep(s, d.id) == null) Mood.CHEER else Mood.HAPPY) }
        item {
            SectionCard {
                if (done) {
                    Text("🏅 Stamp earned: ${d.reward}", style = MaterialTheme.typography.titleMedium)
                    Text("All three challenges are complete.")
                    MascotSays(app, MascotLine("おめでとう！${d.name}を クリア！", "Congratulations! ${d.name} complete!"), Mood.CHEER)
                    if (next != null) {
                        Button(onClick = { nav.go("destination/${next.id}") }, modifier = Modifier.fillMaxWidth()) {
                            Text("Next stop: ${next.name} ${next.emoji}")
                        }
                    } else {
                        Text("You have visited every destination. すばらしい！")
                    }
                } else {
                    Text("Reward: the “${d.reward}” stamp, 25 exploration points" + (next?.let { " and the way to ${it.name}" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                    Text("${Phase2Rules.challengesDone(s, d.id)} of ${Phase2Rules.CHALLENGES.size} challenges complete", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun ChallengeScreen(app: AppServices, nav: Nav, id: String, kind: String) {
    val d = app.more.destination(id)
    if (d == null) {
        Page("Japan Journey", onBack = { nav.back() }) { item { Text("This destination does not exist.") } }
        return
    }
    var round by remember { mutableIntStateOf(0) }
    if (kind == "talk") {
        val convo = app.more.conversation(d.conversationId)
        if (convo == null) {
            Page(d.name, onBack = { nav.back() }) { item { Text("Conversation not found.") } }
            return
        }
        key(round) {
            ConversationPlayer(
                app = app,
                convo = convo,
                onClose = { nav.back() },
                passMistakes = 1,
                onFinished = { mistakes -> if (mistakes <= 1) completeChallenge(app, d, "talk") },
                onRestart = { round++ },
            )
        }
        return
    }
    val exercises = remember(id, kind, round) {
        if (kind == "vocab") app.exercises.vocabChallenge(d) else app.exercises.grammarChallenge(d)
    }
    ExerciseRunner(
        app = app,
        exercises = exercises,
        onClose = { nav.back() },
        onFinished = { score, total ->
            if (score * 100 >= total * 65) completeChallenge(app, d, kind)
            if (kind == "grammar") app.p2.bump("gp_ok", score)
        },
        onRetry = { round++ },
        summary = { score, total ->
            if (score * 100 >= total * 65) Text("✅ Challenge complete! You can continue your journey.")
            else Text("You need about two thirds right to pass. Your mistakes are saved in the notebook; try again!")
        },
    )
}

// ---------------------------------------------------------------------------------------------
// Explorer map
// ---------------------------------------------------------------------------------------------

private const val LON0 = 122.5f
private const val LON1 = 146.2f
private const val LAT0 = 24.0f
private const val LAT1 = 45.8f
private const val ASPECT = (LON1 - LON0) * 0.809f / (LAT1 - LAT0)

private fun mapX(lon: Float) = (lon - LON0) / (LON1 - LON0)
private fun mapY(lat: Float) = (LAT1 - lat) / (LAT1 - LAT0)

/** Illustrated map: nearby places are nudged apart so they can be tapped, with a line to the true spot. */
private val nudges = mapOf(
    "tokyo" to Offset(0.055f, -0.035f),
    "fuji" to Offset(-0.05f, 0.045f),
    "kyoto" to Offset(0f, -0.075f),
    "nara" to Offset(0.085f, 0.05f),
    "osaka" to Offset(-0.075f, 0.045f),
)

@Composable
fun MapScreen(app: AppServices, nav: Nav) {
    val dests = app.more.destinations
    val s = app.p2.state
    var selected by rememberSaveable { mutableStateOf(dests.first().id) }
    val points = Phase2Rules.explorationPoints(s, dests)
    Page("Explorer map", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("${Phase2Rules.travellerRank(points)} · $points / ${Phase2Rules.maxPoints(dests)} exploration points", style = MaterialTheme.typography.titleMedium)
                ProgressBar(points.toFloat() / Phase2Rules.maxPoints(dests))
                Text("Tap a place on the map. Points: +5 for a first visit, +10 for each challenge, +25 for finishing a destination. A gold ring shows your next stop.", style = MaterialTheme.typography.bodySmall)
            }
        }
        item { JapanMap(app, selected) { selected = it } }
        item { MapLegend() }
        item {
            val index = dests.indexOfFirst { it.id == selected }.coerceAtLeast(0)
            DestinationPeek(app, nav, dests[index], index)
        }
        item { OutlinedButton(onClick = { nav.go("journey") }, modifier = Modifier.fillMaxWidth()) { Text("All destinations as a list") } }
    }
}

@Composable
private fun MapLegend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("🔒 locked", style = MaterialTheme.typography.labelMedium)
        Text("● open", style = MaterialTheme.typography.labelMedium)
        Text("★ completed", style = MaterialTheme.typography.labelMedium)
        Text("┄ travel route", style = MaterialTheme.typography.labelMedium)
        Text("◎ gold ring: next stop", style = MaterialTheme.typography.labelMedium)
        Text("📸 memories · 🎒 mission done", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun DestinationPeek(app: AppServices, nav: Nav, d: Destination, index: Int) {
    val s = app.p2.state
    val open = isOpen(app, index)
    SectionCard {
        Text("${d.emoji} ${d.name} · ${d.jp}", style = MaterialTheme.typography.titleLarge)
        Text(d.intro, style = MaterialTheme.typography.bodyMedium)
        Phase2Rules.CHALLENGES.forEach { kind ->
            val ok = Phase2Rules.challengeId(d.id, kind) in s.challenges
            val label = when (kind) { "vocab" -> "Vocabulary challenge"; "grammar" -> "Grammar challenge"; else -> "Conversation challenge" }
            Text((if (ok) "✅ " else "⬜ ") + label, style = MaterialTheme.typography.bodySmall)
        }
        val missionStars = TravelRules.missionStars(s, d.id)
        Text((if (missionStars > 0) "✅ " else "⬜ ") + "Travel mission" + if (missionStars > 0) " ${starText(missionStars)}" else "", style = MaterialTheme.typography.bodySmall)
        Text((if (TravelRules.readingDone(s, d.id)) "✅ " else "⬜ ") + "Destination reading", style = MaterialTheme.typography.bodySmall)
        Text("📸 ${TravelRules.memoriesFound(s, d.id)} of ${TravelRules.TRIGGERS.size} memories found", style = MaterialTheme.typography.bodySmall)
        if (open) {
            Button(onClick = { nav.go("destination/${d.id}") }, modifier = Modifier.fillMaxWidth()) { Text("Travel here ✈️") }
        } else {
            val previous = app.more.destinations[index - 1]
            Text("🔒 Locked. Complete ${previous.name} to open this place.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun JapanMap(app: AppServices, selected: String, onSelect: (String) -> Unit) {
    val dests = app.more.destinations
    val s = app.p2.state
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // the sea takes a light tint of the season: pink in spring, blue in summer, amber in autumn, icy in winter
    val seasonTint = when (currentSeason()) {
        "spring" -> Color(0xFFFFC2D6)
        "summer" -> Color(0xFF4FC3F7)
        "autumn" -> Color(0xFFFFB74D)
        else -> Color(0xFFE3F2FD)
    }
    val seaTop = lerp(if (dark) Color(0xFF1B3A4B) else Color(0xFFBFE3F2), seasonTint, if (dark) 0.08f else 0.2f)
    val seaBottom = lerp(if (dark) Color(0xFF14283A) else Color(0xFFE3F3FA), seasonTint, if (dark) 0.05f else 0.12f)
    val land = if (dark) Color(0xFF45523F) else Color(0xFFF2E8C9)
    val coast = if (dark) Color(0xFF8DA486) else Color(0xFFB7A57A)
    val routeDone = MaterialTheme.colorScheme.primary
    val routeTodo = if (dark) Color(0xFFD9E6EE) else Color(0xFF5C7384)
    val density = LocalDensity.current

    val transition = rememberInfiniteTransition(label = "map")
    val phase = transition.animateFloat(0f, 26f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "dash")
    val pulse = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "pulse")
    val drift = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(70000, easing = LinearEasing)), label = "drift")
    val sail = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse), label = "sail")
    val motion = s.mascotMotion
    // the next place worth visiting: the first open destination that is not complete
    val nextIndex = dests.indices.firstOrNull { isOpen(app, it) && !Phase2Rules.completed(s, dests[it].id) }

    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(ASPECT).clip(RoundedCornerShape(24.dp))) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = wPx / ASPECT
        val polygons = app.more.mapPolygons
        val landPath = remember(wPx, polygons) {
            val path = Path()
            for (poly in polygons) {
                var i = 0
                while (i + 1 < poly.size) {
                    val x = mapX(poly[i]) * wPx
                    val y = mapY(poly[i + 1]) * hPx
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    i += 2
                }
                path.close()
            }
            path
        }
        // true and drawn positions of each destination
        val truePos = dests.map { Offset(mapX(it.lon) * wPx, mapY(it.lat) * hPx) }
        val shownPos = dests.mapIndexed { i, d ->
            val n = nudges[d.id] ?: Offset.Zero
            Offset(truePos[i].x + n.x * wPx, truePos[i].y + n.y * wPx)
        }
        val routes = remember(wPx, dests) {
            shownPos.zipWithNext().map { (a, b) ->
                val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
                val len = hypot(b.x - a.x, b.y - a.y)
                // bend the line a little, always to the same side, so it reads as a flight path
                val control = Offset(mid.x - (b.y - a.y) * 0.18f, mid.y + (b.x - a.x) * 0.18f)
                Path().apply {
                    moveTo(a.x, a.y)
                    quadraticTo(control.x, control.y, b.x, b.y)
                } to len
            }
        }
        val selectedIndex = dests.indexOfFirst { it.id == selected }.coerceAtLeast(0)

        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(seaTop, seaBottom)))
            // a few quiet waves
            for (k in 0 until 7) {
                val wy = hPx * (0.12f + k * 0.13f)
                val wx = wPx * (if (k % 2 == 0) 0.62f else 0.05f)
                drawLine(Color.White.copy(alpha = if (dark) 0.10f else 0.45f), Offset(wx, wy), Offset(wx + wPx * 0.12f, wy), strokeWidth = 2f, cap = StrokeCap.Round)
            }
            drawPath(landPath, land)
            drawPath(landPath, coast, style = Stroke(width = 2.5f))
            // slow clouds drift over the islands
            val driftV = if (motion) drift.value else 0.3f
            val cloud = Color.White.copy(alpha = if (dark) 0.10f else 0.55f)
            for (k in 0 until 4) {
                // whole-number speeds keep the loop seamless
                val cx = (((k * 0.27f) + driftV * (1 + k % 2)) % 1f) * (wPx * 1.4f) - wPx * 0.2f
                val cy = hPx * (0.1f + 0.21f * k)
                val cw = wPx * 0.17f
                val ch = cw * 0.3f
                drawOval(cloud, Offset(cx, cy), Size(cw, ch))
                drawOval(cloud, Offset(cx + cw * 0.18f, cy - ch * 0.45f), Size(cw * 0.5f, ch * 0.95f))
                drawOval(cloud, Offset(cx + cw * 0.48f, cy - ch * 0.2f), Size(cw * 0.45f, ch * 0.8f))
            }
            // a small boat sails in the Pacific
            val sailV = if (motion) sail.value else 0.5f
            val bx = wPx * (0.78f + 0.15f * sailV)
            val boatY = hPx * 0.68f
            val u = wPx * 0.012f
            val hull = Path().apply {
                moveTo(bx - 3f * u, boatY)
                lineTo(bx + 3f * u, boatY)
                lineTo(bx + 2f * u, boatY + 1.5f * u)
                lineTo(bx - 2f * u, boatY + 1.5f * u)
                close()
            }
            val sailShape = Path().apply {
                moveTo(bx, boatY - 4f * u)
                lineTo(bx + 2.5f * u, boatY - 0.3f * u)
                lineTo(bx, boatY - 0.3f * u)
                close()
            }
            drawPath(hull, Color(0xFF8A5A3C))
            drawPath(sailShape, Color.White)
            routes.forEachIndexed { i, (path, _) ->
                val travelled = Phase2Rules.completed(s, dests[i].id)
                val reachable = isOpen(app, i + 1)
                if (travelled) {
                    drawPath(path, routeDone, style = Stroke(width = 6f, cap = StrokeCap.Round))
                } else {
                    drawPath(
                        path,
                        routeTodo.copy(alpha = if (reachable) 0.95f else 0.45f),
                        style = Stroke(width = 4f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), phase.value)),
                    )
                }
            }
            dests.forEachIndexed { i, d ->
                val n = nudges[d.id]
                if (n != null) {
                    drawLine(coast, truePos[i], shownPos[i], strokeWidth = 2f)
                    drawCircle(coast, 4f, truePos[i])
                }
            }
            val ring = 40f * density.density
            drawCircle(routeDone.copy(alpha = 1f - pulse.value), ring * (0.55f + 0.45f * pulse.value), shownPos[selectedIndex], style = Stroke(width = 3f))
            // a golden ring marks the next stop
            if (nextIndex != null) {
                drawCircle(Color(0xFFFFB300).copy(alpha = 0.9f * (1f - pulse.value)), ring * (0.4f + 0.35f * pulse.value), shownPos[nextIndex], style = Stroke(width = 4f))
            }
        }

        dests.forEachIndexed { i, d ->
            val open = isOpen(app, i)
            val done = Phase2Rules.completed(s, d.id)
            val p = shownPos[i]
            val markerPx = with(density) { 36.dp.toPx() }
            val labelWidth = 76.dp
            val labelPx = with(density) { labelWidth.toPx() }
            val status = when { done -> "completed"; open -> "open"; else -> "locked" }
            val memories = TravelRules.memoriesFound(s, d.id)
            val missionStars = TravelRules.missionStars(s, d.id)
            Column(
                Modifier
                    .offset { IntOffset((p.x - labelPx / 2f).roundToInt(), (p.y - markerPx / 2f).roundToInt()) }
                    .width(labelWidth)
                    .semantics {
                        contentDescription = "${d.name}, $status, $memories of ${TravelRules.TRIGGERS.size} memories" +
                            (if (i == nextIndex) ", next stop" else "")
                    }
                    .clickable { onSelect(d.id) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        done -> Color(0xFFFFD66B)
                        open -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(if (d.id == selected) 3.dp else 1.5.dp, if (d.id == selected) MaterialTheme.colorScheme.primary else coast),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (!open) "🔒" else if (done) "★" else d.emoji, fontSize = 17.sp, color = if (done) Color(0xFF7A5300) else Color.Unspecified)
                    }
                }
                Text(
                    d.name,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    textAlign = TextAlign.Center,
                    color = if (dark) Color.White else Color(0xFF2D2A33),
                    modifier = Modifier.background(
                        (if (dark) Color.Black else Color.White).copy(alpha = 0.45f),
                        RoundedCornerShape(6.dp),
                    ).padding(horizontal = 4.dp),
                )
                if (open) {
                    Text(
                        "📸$memories" + if (missionStars > 0) " 🎒" else "",
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = if (dark) Color.White else Color(0xFF2D2A33),
                    )
                }
            }
        }
        // compass
        Text("N ↑", fontSize = 12.sp, color = coast, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
    }
}
