package com.sakura.japanese.data

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** A point of a pen stroke. */
class Pt(val x: Float, val y: Float)

/** A known character: its strokes, in order, already resampled and normalised. */
class Template(val char: String, val strokes: List<List<Pt>>)

class Candidate(val char: String, val cost: Float, val orderOk: Boolean)

/**
 * A small, offline handwriting recogniser. It compares what was drawn with the stroke data of
 * every character in the app (from KanjiVG), after scaling both to the same size.
 *
 * What it does: finds the characters whose strokes have the same count, shape, position and
 * direction as the drawing, and ranks them.
 * What it cannot do: read characters that are not in the app, or messy writing with the wrong
 * number of strokes. It is not a general handwriting engine.
 */
class Recognizer(private val templates: List<Template>) {

    val size: Int get() = templates.size

    fun knows(char: String) = templates.any { it.char == char }

    /** Returns every character with the same stroke count, best match first. */
    fun rank(drawn: List<List<Pt>>): List<Candidate> {
        val strokes = drawn.filter { it.isNotEmpty() }
        if (strokes.isEmpty()) return emptyList()
        val user = Ink.prepare(strokes)
        val result = ArrayList<Candidate>()
        for (t in templates) {
            if (t.strokes.size != user.size) continue
            val ordered = costOrdered(user, t.strokes)
            val free = costAnyOrder(user, t.strokes)
            if (free + ORDER_GAP < ordered) result.add(Candidate(t.char, free + ORDER_PENALTY, false))
            else result.add(Candidate(t.char, ordered, true))
        }
        result.sortBy { it.cost }
        return result
    }

    /** True when [target] is a close enough match and not clearly beaten by another character. */
    fun accepts(ranked: List<Candidate>, target: String): Boolean {
        val best = ranked.firstOrNull() ?: return false
        val mine = ranked.firstOrNull { it.char == target } ?: return false
        return mine.cost <= ACCEPT_COST && mine.cost <= best.cost + MARGIN
    }

    private fun costOrdered(a: List<List<Pt>>, b: List<List<Pt>>): Float {
        var sum = 0f
        for (i in a.indices) sum += Ink.distance(a[i], b[i])
        return sum / a.size
    }

    /** Greedy one-to-one matching of strokes, ignoring the order in which they were drawn. */
    private fun costAnyOrder(a: List<List<Pt>>, b: List<List<Pt>>): Float {
        val n = a.size
        val pairs = ArrayList<Triple<Float, Int, Int>>()
        for (i in 0 until n) for (j in 0 until n) pairs.add(Triple(Ink.distance(a[i], b[j]), i, j))
        pairs.sortBy { it.first }
        val usedA = BooleanArray(n)
        val usedB = BooleanArray(n)
        var sum = 0f
        for ((cost, i, j) in pairs) {
            if (usedA[i] || usedB[j]) continue
            usedA[i] = true
            usedB[j] = true
            sum += cost
        }
        return sum / n
    }

    companion object {
        const val ACCEPT_COST = 0.11f
        const val MARGIN = 0.03f
        private const val ORDER_GAP = 0.015f
        private const val ORDER_PENALTY = 0.01f
    }
}

/** Geometry helpers for pen strokes. */
object Ink {
    const val SAMPLES = 20

    /** Evenly spaced points along a stroke, by length. */
    fun resample(points: List<Pt>, n: Int = SAMPLES): List<Pt> {
        if (points.isEmpty()) return List(n) { Pt(0f, 0f) }
        if (points.size == 1) return List(n) { points[0] }
        val cum = FloatArray(points.size)
        for (i in 1 until points.size) {
            cum[i] = cum[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        val total = cum[points.size - 1]
        if (total < 1e-6f) return List(n) { points[0] }
        val result = ArrayList<Pt>(n)
        var seg = 1
        for (k in 0 until n) {
            val target = total * k / (n - 1)
            while (seg < points.size - 1 && cum[seg] < target) seg++
            val span = cum[seg] - cum[seg - 1]
            val t = if (span < 1e-9f) 0f else ((target - cum[seg - 1]) / span).coerceIn(0f, 1f)
            result.add(
                Pt(
                    points[seg - 1].x + (points[seg].x - points[seg - 1].x) * t,
                    points[seg - 1].y + (points[seg].y - points[seg - 1].y) * t,
                ),
            )
        }
        return result
    }

    /** Scales all strokes together into a unit box, keeping the shape's proportions. */
    fun normalize(strokes: List<List<Pt>>): List<List<Pt>> {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (s in strokes) for (p in s) {
            minX = min(minX, p.x); maxX = max(maxX, p.x)
            minY = min(minY, p.y); maxY = max(maxY, p.y)
        }
        val size = max(max(maxX - minX, maxY - minY), 1e-6f)
        val cx = (minX + maxX) / 2
        val cy = (minY + maxY) / 2
        return strokes.map { s -> s.map { Pt((it.x - cx) / size + 0.5f, (it.y - cy) / size + 0.5f) } }
    }

    fun prepare(strokes: List<List<Pt>>): List<List<Pt>> = normalize(strokes.map { resample(it) })

    /** Mean distance between corresponding points of two resampled strokes. */
    fun distance(a: List<Pt>, b: List<Pt>): Float {
        var sum = 0f
        for (i in a.indices) sum += hypot(a[i].x - b[i].x, a[i].y - b[i].y)
        return sum / a.size
    }
}
