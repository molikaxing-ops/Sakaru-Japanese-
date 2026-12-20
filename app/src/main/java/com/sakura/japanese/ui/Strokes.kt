package com.sakura.japanese.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import android.graphics.PathMeasure
import kotlin.math.hypot

private const val VIEW = 109f // KanjiVG canvas size
private const val SAMPLES = 24
private const val TOLERANCE = 13f

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private fun PathMeasure.pointAt(distance: Float): Offset {
    val position = FloatArray(2)
    getPosTan(distance, position, null)
    return Offset(position[0], position[1])
}

private fun sample(path: Path): List<Offset> {
    val m = PathMeasure(path.asAndroidPath(), false)
    return List(SAMPLES) { m.pointAt(m.length * it / (SAMPLES - 1)) }
}

/** Evenly spaced points along a finger-drawn line. */
private fun resample(points: List<Offset>): List<Offset> {
    val path = Path()
    path.moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { path.lineTo(it.x, it.y) }
    return sample(path)
}

/**
 * A rough check of position, shape and direction. Points are compared in order, so a stroke
 * drawn backwards is rejected.
 */
private fun matches(drawn: List<Offset>, target: List<Offset>): Boolean {
    val distances = drawn.zip(target) { a, b -> hypot(a.x - b.x, a.y - b.y) }
    return distances.average() < TOLERANCE &&
        distances.first() < TOLERANCE * 1.8f &&
        distances.last() < TOLERANCE * 1.8f
}

private val pen = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.grid(color: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
    drawLine(color, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), pathEffect = dash)
    drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), pathEffect = dash)
}

/** Plays the strokes of one character in the correct order. */
@Composable
fun StrokeOrder(strokes: List<String>, modifier: Modifier = Modifier) {
    val paths = remember(strokes) { strokes.map(::parse) }
    val progress = remember(strokes) { Animatable(0f) }
    var replay by remember(strokes) { mutableIntStateOf(0) }
    LaunchedEffect(strokes, replay) {
        progress.snapTo(0f)
        progress.animateTo(paths.size.toFloat(), tween(paths.size * 800, easing = LinearEasing))
    }
    val ink = MaterialTheme.colorScheme.onSurface
    val faint = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(220.dp).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            grid(faint)
            val k = size.width / VIEW
            val value = progress.value
            scale(k, k, pivot = Offset.Zero) {
                paths.forEach { drawPath(it, faint, style = pen) }
                paths.forEachIndexed { i, path ->
                    val part = (value - i).coerceIn(0f, 1f)
                    if (part >= 1f) {
                        drawPath(path, ink, style = pen)
                    } else if (part > 0f) {
                        val m = PathMeasure(path.asAndroidPath(), false)
                        val segment = Path()
                        m.getSegment(0f, m.length * part, segment.asAndroidPath(), true)
                        drawPath(segment, accent, style = pen)
                        drawCircle(accent, radius = 3.5f, center = m.pointAt(0f))
                    }
                }
            }
        }
        val current = (progress.value.toInt() + 1).coerceAtMost(paths.size)
        Text("Stroke $current of ${paths.size}", style = MaterialTheme.typography.labelMedium)
        TextButton(onClick = { replay++ }) { Text("Replay stroke order") }
    }
}

/** Draw the character stroke by stroke; each stroke is checked as you lift your finger. */
@Composable
fun WritingPad(strokes: List<String>, onComplete: () -> Unit) {
    val paths = remember(strokes) { strokes.map(::parse) }
    var done by remember(strokes) { mutableIntStateOf(0) }
    var misses by remember(strokes) { mutableIntStateOf(0) }
    var guide by remember(strokes) { mutableStateOf(true) }
    val line = remember(strokes) { mutableStateListOf<Offset>() }
    val ink = MaterialTheme.colorScheme.onSurface
    val faint = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    val complete = done == paths.size

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(280.dp).clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .pointerInput(strokes) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val k = size.width / VIEW
                        line.clear()
                        line.add(down.position / k)
                        drag(down.id) { change ->
                            change.consume()
                            line.add(change.position / k)
                        }
                        if (done < paths.size && line.size > 1) {
                            if (matches(resample(line.toList()), sample(paths[done]))) {
                                done++
                                misses = 0
                                if (done == paths.size) onComplete()
                            } else {
                                misses++
                            }
                        }
                        line.clear()
                    }
                },
        ) {
            grid(faint)
            val k = size.width / VIEW
            scale(k, k, pivot = Offset.Zero) {
                if (guide) paths.forEach { drawPath(it, faint, style = pen) }
                for (i in 0 until done) drawPath(paths[i], ink, style = pen)
                if (done < paths.size && (guide || misses >= 2)) {
                    val start = sample(paths[done]).first()
                    drawCircle(accent, radius = 4f, center = start)
                    if (misses >= 2) drawPath(paths[done], accent.copy(alpha = 0.45f), style = pen)
                }
                if (line.size > 1) {
                    val p = Path()
                    p.moveTo(line.first().x, line.first().y)
                    line.drop(1).forEach { p.lineTo(it.x, it.y) }
                    drawPath(p, accent, style = pen)
                }
            }
        }
        Text(
            when {
                complete -> "よくできました！ Well done!"
                misses > 0 -> "Not quite. Start at the dot and follow the stroke direction."
                else -> "Draw stroke ${done + 1} of ${paths.size}"
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { done = 0; misses = 0 }) { Text("Clear") }
            TextButton(onClick = { guide = !guide }) { Text(if (guide) "Hide guide" else "Show guide") }
        }
    }
}
