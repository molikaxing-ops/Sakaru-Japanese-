@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import android.graphics.PathMeasure
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Candidate
import com.sakura.japanese.data.Ink
import com.sakura.japanese.data.Pt
import com.sakura.japanese.data.Recognizer
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.Template
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private var cachedRecognizer: Recognizer? = null

private fun samplePath(d: String): List<Pt> {
    val measure = PathMeasure(PathParser().parsePathString(d).toPath().asAndroidPath(), false)
    val length = measure.length
    val position = FloatArray(2)
    val count = 48
    return List(count) {
        measure.getPosTan(length * it / (count - 1), position, null)
        Pt(position[0], position[1])
    }
}

/** Builds the recogniser from the stroke data that is already bundled for the stroke-order demos. */
private fun buildRecognizer(app: AppServices): Recognizer {
    cachedRecognizer?.let { return it }
    val templates = app.content.strokes.mapNotNull { (char, paths) ->
        if (paths.isEmpty()) null else Template(char, Ink.prepare(paths.map(::samplePath)))
    }
    return Recognizer(templates).also { cachedRecognizer = it }
}

private class Verdict(val ranked: List<Candidate>, val accepted: Boolean, val strokeCount: Int)

private fun scriptName(s: String) = when (s) { "H" -> "Hiragana"; "K" -> "Katakana"; else -> "Kanji" }

@Composable
fun HandwritingScreen(app: AppServices, nav: Nav) {
    val recognizer by produceState<Recognizer?>(cachedRecognizer, app) {
        if (value == null) value = withContext(Dispatchers.Default) { buildRecognizer(app) }
    }
    var script by rememberSaveable { mutableStateOf("H") }
    var free by rememberSaveable { mutableStateOf(false) }
    val pool = remember(script) {
        when (script) {
            "H", "K" -> app.content.kana.filter { it.script == script && it.char.length == 1 && it.char in app.content.strokes }.map { it.char }
            else -> app.content.kanji.map { it.char }.filter { it in app.content.strokes }
        }
    }
    var target by rememberSaveable { mutableStateOf(pool.random()) }
    var peek by rememberSaveable { mutableStateOf(false) }

    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val line = remember { mutableStateListOf<Offset>() }
    var verdict by remember { mutableStateOf<Verdict?>(null) }

    fun clearAll() { strokes.clear(); line.clear(); verdict = null }
    fun nextTarget() { target = pool.random(); peek = false; clearAll() }

    Page("Handwriting practice", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text(
                    "Write with your finger. The app compares your strokes with the stroke data of the characters in this app. " +
                        "It checks stroke count, shape, position and direction. It is not a general handwriting reader: " +
                        "it only knows the characters in this app, and it expects the usual number of strokes.",
                    style = MaterialTheme.typography.bodySmall,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("H", "K", "J").forEach { s ->
                        FilterChip(selected = script == s, onClick = {
                            script = s
                            val newPool = when (s) {
                                "H", "K" -> app.content.kana.filter { it.script == s && it.char.length == 1 && it.char in app.content.strokes }.map { it.char }
                                else -> app.content.kanji.map { it.char }.filter { it in app.content.strokes }
                            }
                            target = newPool.random(); peek = false; clearAll()
                        }, label = { Text(scriptName(s)) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !free, onClick = { free = false; clearAll() }, label = { Text("Write the character") })
                    FilterChip(selected = free, onClick = { free = true; clearAll() }, label = { Text("Free write: guess my character") })
                }
            }
        }

        item {
            if (recognizer == null) {
                SectionCard { Text("Preparing the recogniser…") }
            } else if (!free) {
                TargetCard(app, target, script, peek) { peek = !peek }
            } else {
                SectionCard {
                    Text("Draw any ${scriptName(script).lowercase()} character from the app. Then tap Check to see the best guesses.")
                }
            }
        }

        item {
            val ink = MaterialTheme.colorScheme.onSurface
            val faint = MaterialTheme.colorScheme.outlineVariant
            val accent = MaterialTheme.colorScheme.primary
            Canvas(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            verdict = null
                            line.clear()
                            line.add(down.position)
                            drag(down.id) { change ->
                                change.consume()
                                line.add(change.position)
                            }
                            if (line.size == 1) line.add(Offset(line[0].x + 0.5f, line[0].y + 0.5f))
                            if (strokes.size < 30) strokes.add(line.toList())
                            line.clear()
                        }
                    },
            ) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                drawLine(faint, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), pathEffect = dash)
                drawLine(faint, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), pathEffect = dash)
                val pen = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                fun draw(points: List<Offset>, color: androidx.compose.ui.graphics.Color) {
                    val path = Path()
                    path.moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { path.lineTo(it.x, it.y) }
                    drawPath(path, color, style = pen)
                }
                strokes.forEach { draw(it, ink) }
                if (line.size > 1) draw(line.toList(), accent)
            }
        }

        item {
            Text(
                if (strokes.isEmpty()) "Draw here. Lift your finger between strokes." else "${strokes.size} stroke(s) drawn",
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { if (strokes.isNotEmpty()) { strokes.removeAt(strokes.lastIndex); verdict = null } }, enabled = strokes.isNotEmpty()) { Text("↶ Undo") }
                OutlinedButton(onClick = { clearAll() }, enabled = strokes.isNotEmpty() || verdict != null) { Text("Clear") }
                Button(
                    enabled = strokes.isNotEmpty() && recognizer != null,
                    onClick = {
                        val r = recognizer ?: return@Button
                        val drawn = strokes.map { s -> s.map { Pt(it.x, it.y) } }
                        val all = r.rank(drawn)
                        val ranked = all.filter { c -> candidateInScript(c.char, script) }
                        val ok = !free && r.accepts(all, target)
                        verdict = Verdict(ranked, ok, drawn.size)
                        if (ok) {
                            app.p2.bump("hw_ok")
                            val today = app.store.today()
                            app.store.update { Rules.addXp(if (target in it.written) it else it.copy(written = it.written + target), 2, today) }
                        }
                    },
                ) { Text("✔ Check") }
            }
        }

        val v = verdict
        if (v != null) {
            item { VerdictCard(app, v, target, free, onRetry = { clearAll() }, onNext = { nextTarget() }) }
        }
    }
}

private fun candidateInScript(char: String, script: String): Boolean {
    val c = char.firstOrNull()?.code ?: return false
    return when (script) {
        "H" -> c in 0x3040..0x309F
        "K" -> c in 0x30A0..0x30FF
        else -> c !in 0x3040..0x30FF
    }
}

@Composable
private fun TargetCard(app: AppServices, target: String, script: String, peek: Boolean, onToggle: () -> Unit) {
    val kana = app.content.kana.firstOrNull { it.char == target && it.script == script }
    val kanji = app.content.kanji.firstOrNull { it.char == target }
    SectionCard {
        Text("Write this character", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (kana != null) {
            Text("Sound: ${kana.romaji}", style = MaterialTheme.typography.headlineSmall)
            Text("Example word: ${kana.word} (${kana.wordRomaji}) · ${kana.wordMeaning}", style = MaterialTheme.typography.bodySmall)
        } else if (kanji != null) {
            Text("Meaning: ${kanji.meaning}", style = MaterialTheme.typography.headlineSmall)
            Text("On: ${kanji.onyomi}   Kun: ${kanji.kunyomi}", style = MaterialTheme.typography.bodySmall)
        }
        if (peek) Text(target, style = MaterialTheme.typography.displayLarge)
        TextButton(onClick = onToggle) { Text(if (peek) "Hide the character" else "👁 Show the character") }
        SpeakButtons(app.speaker, kana?.char ?: kanji?.words?.firstOrNull()?.kana ?: target)
    }
}

@Composable
private fun VerdictCard(app: AppServices, v: Verdict, target: String, free: Boolean, onRetry: () -> Unit, onNext: () -> Unit) {
    val targetStrokes = app.content.strokes[target].orEmpty()
    val best = v.ranked.firstOrNull()
    if (free) {
        SectionCard {
            if (best == null) {
                Text("No character with ${v.strokeCount} stroke(s) was found in the app.", style = MaterialTheme.typography.titleMedium)
                Text("Check the stroke count and write each stroke in one movement.", style = MaterialTheme.typography.bodySmall)
            } else if (best.cost > 0.16f) {
                Text("No confident match.", style = MaterialTheme.typography.titleMedium)
                Text("The closest shapes were: " + v.ranked.take(3).joinToString("  ") { it.char }, style = MaterialTheme.typography.bodyMedium)
                Text("Try writing larger and more carefully.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("Best guess: ${best.char}", style = MaterialTheme.typography.headlineMedium)
                Text("Other possibilities: " + v.ranked.drop(1).take(3).joinToString("  ") { it.char }, style = MaterialTheme.typography.bodyMedium)
                Text("These are guesses based on shape. Similar characters can look alike.", style = MaterialTheme.typography.bodySmall)
                app.content.strokes[best.char]?.let { StrokeOrder(it, Modifier.fillMaxWidth().height(220.dp)) }
            }
            OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
        }
        return
    }
    SectionCard {
        if (v.accepted) {
            Text("✅ Recognised as $target", style = MaterialTheme.typography.titleLarge)
            val mine = v.ranked.firstOrNull { it.char == target }
            if (mine != null && !mine.orderOk) {
                Text("The shape is right, but the strokes were drawn in a different order from the standard one. Watch the demo below.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Shape, position, direction and stroke order all look right. +2 XP", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Text("Not recognised as $target", style = MaterialTheme.typography.titleLarge)
            when {
                v.strokeCount != targetStrokes.size ->
                    Text("You drew ${v.strokeCount} stroke(s). $target is written with ${targetStrokes.size}.", style = MaterialTheme.typography.bodyMedium)
                best != null && best.char != target ->
                    Text("Your drawing looked more like ${best.char}. Check the shape and where each stroke starts and ends.", style = MaterialTheme.typography.bodyMedium)
                else ->
                    Text("It was close but not clear enough. Check stroke direction and proportions.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text("The correct character", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(target, style = MaterialTheme.typography.displayMedium)
        if (targetStrokes.isNotEmpty()) StrokeOrder(targetStrokes, Modifier.fillMaxWidth().height(220.dp))
        Text("Recognition is a shape comparison against stored stroke data, so very rough writing may be rejected and very similar characters may be confused.", style = MaterialTheme.typography.labelSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRetry) { Text("Retry") }
            Button(onClick = onNext) { Text("Next character") }
        }
    }
}
