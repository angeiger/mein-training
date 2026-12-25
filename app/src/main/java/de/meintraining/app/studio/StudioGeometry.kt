package de.meintraining.app.studio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import java.util.PriorityQueue
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Which part of the floor is on screen: [scale] pixels per metre around the point [center]. */
data class Camera(val scale: Float, val center: Offset)

/** Turns metres into pixels and back, and keeps the camera within sensible limits. */
class StudioView(private val width: Float, private val depth: Float, val size: Size, private val maxScale: Float) {

    /** The scale at which the whole gym just fits. */
    val minScale = min(size.width / (width + 2 * MARGIN), size.height / (depth + 2 * MARGIN))

    val whole = Camera(minScale, Offset(width / 2, depth / 2))

    fun toScreen(camera: Camera, p: Offset) =
        Offset((p.x - camera.center.x) * camera.scale + size.width / 2, (p.y - camera.center.y) * camera.scale + size.height / 2)

    fun toScreen(camera: Camera, r: Rect) = Rect(toScreen(camera, r.topLeft), toScreen(camera, r.bottomRight))

    fun toFloor(camera: Camera, p: Offset) =
        Offset((p.x - size.width / 2) / camera.scale + camera.center.x, (p.y - size.height / 2) / camera.scale + camera.center.y)

    /** Never smaller than the whole gym, never scrolled away from it. */
    fun clamp(camera: Camera): Camera {
        val s = camera.scale.coerceIn(minScale, max(minScale, maxScale))
        return Camera(s, Offset(axis(camera.center.x, width, size.width / s), axis(camera.center.y, depth, size.height / s)))
    }

    private fun axis(c: Float, length: Float, visible: Float): Float =
        if (visible >= length + 2 * MARGIN) length / 2
        else c.coerceIn(visible / 2 - SLACK, length + SLACK - visible / 2)

    /** Shows all of [area] with [padX]/[padY] pixels to spare for labels, no closer than [limit]. */
    fun fit(area: Rect, padX: Float, padY: Float, limit: Float): Camera {
        val w = size.width - 2 * min(padX, size.width / 4)
        val h = size.height - 2 * min(padY, size.height / 4)
        return clamp(Camera(min(limit, min(w / area.width, h / area.height)), area.center))
    }

    /** Pinch or drag: the spot under the fingers stays under the fingers. */
    fun gesture(camera: Camera, at: Offset, pan: Offset, zoom: Float): Camera {
        val held = toFloor(camera, at)
        val s = (camera.scale * zoom).coerceIn(minScale, max(minScale, maxScale))
        val to = at + pan
        return clamp(Camera(s, Offset(held.x - (to.x - size.width / 2) / s, held.y - (to.y - size.height / 2) / s)))
    }

    companion object {
        /** Metres left free around the walls. */
        const val MARGIN = 0.3f

        /** Metres she can scroll past a wall when zoomed in, so labels there have room. */
        const val SLACK = 1.2f

        fun between(a: Camera, b: Camera, t: Float) = Camera(
            a.scale * (b.scale / a.scale).pow(t),
            Offset(a.center.x + (b.center.x - a.center.x) * t, a.center.y + (b.center.y - a.center.y) * t),
        )
    }
}

/** The station at [p] (metres), or the closest one within [reach] metres. */
fun Studio.stationAt(p: Offset, reach: Float): Station? =
    stations.map { it to it.bounds.distanceTo(p) }.filter { it.second <= reach }.minByOrNull { it.second }?.first

private fun Rect.distanceTo(p: Offset) =
    hypot(max(0f, max(left - p.x, p.x - right)), max(0f, max(top - p.y, p.y - bottom)))

/**
 * Finds a spot for each label next to its station: above, below, or beside it, inside the
 * screen and without covering a marked station, an earlier label or, if possible, anything in
 * [avoid]. All in pixels.
 */
fun placeLabels(
    stations: List<Rect>,
    labels: List<Size>,
    screen: Size,
    gap: Float,
    avoid: List<Rect> = emptyList(),
): List<Rect> {
    val placed = mutableListOf<Rect>()
    for ((i, r) in stations.withIndex()) {
        val (w, h) = labels[i]
        val candidates = listOf(
            Offset(r.center.x - w / 2, r.top - gap - h),
            Offset(r.center.x - w / 2, r.bottom + gap),
            Offset(r.right + gap, r.center.y - h / 2),
            Offset(r.left - gap - w, r.center.y - h / 2),
        ).map {
            val x = it.x.coerceIn(0f, max(0f, screen.width - w))
            val y = it.y.coerceIn(0f, max(0f, screen.height - h))
            Rect(x, y, x + w, y + h)
        }
        placed += candidates.minBy { c ->
            (stations + placed).sumOf { 10.0 * overlap(c, it) } + avoid.sumOf { overlap(c, it).toDouble() }
        }
    }
    return placed
}

private fun overlap(a: Rect, b: Rect): Float =
    max(0f, min(a.right, b.right) - max(a.left, b.left)) * max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))

/**
 * The way from one station to another along the aisles, as points in metres from the edge of
 * [from] to the edge of [to]. Falls back to a straight line if everything is blocked.
 */
fun Studio.walk(from: Station, to: Station): List<Offset> =
    WalkGrid(this, from, to).way().outside(from.bounds.inflate(0.1f), to.bounds.inflate(0.2f))

/** Cuts off the parts of the line that lie on the two machines themselves. */
private fun List<Offset>.outside(start: Rect, end: Rect): List<Offset> {
    val dense = zipWithNext().flatMap { (a, b) ->
        val n = max(1, ceil((b - a).getDistance() / 0.05f).toInt())
        (0 until n).map { a + (b - a) * (it / n.toFloat()) }
    } + last()
    return dense.drop(dense.indexOfLast { start.contains(it) } + 1).takeWhile { !end.contains(it) }
}

/** The floor as a grid, for finding the way with A*. */
private class WalkGrid(studio: Studio, private val from: Station, private val to: Station) {
    private val cols = ceil(studio.width / CELL).toInt()
    private val rows = ceil(studio.depth / CELL).toInt()

    /** Effort per step: squeezing past machines counts more than an open aisle, 0 is blocked. */
    private val effort: FloatArray

    init {
        val obstacles = studio.stations.filter { it.id != from.id && it.id != to.id }.map { it.bounds } +
            studio.rooms.map { it.rect }
        val blocked = obstacles.map { it.inflate(CLEARANCE) }
        val narrow = obstacles.map { it.inflate(COMFORT) }
        effort = FloatArray(cols * rows) { c ->
            val p = point(c)
            if (blocked.any { it.contains(p) }) 0f else if (narrow.any { it.contains(p) }) 3f else 1f
        }
    }

    fun way(): List<Offset> {
        val cells = search(cell(from.center), cell(to.center)) ?: return listOf(from.center, to.center)
        val points = listOf(from.center) + cells.drop(1).dropLast(1).map(::point) + to.center
        val soFar = points.zipWithNext { a, b -> effortBetween(a, b) }.runningFold(0f) { sum, e -> sum + e }
        // Pull the string tight wherever the straight line is no harder to walk.
        val path = mutableListOf(points.first())
        var i = 0
        while (i < points.lastIndex) {
            i = (points.lastIndex downTo i + 1).firstOrNull {
                effortBetween(points[i], points[it]) <= (soFar[it] - soFar[i]) * 1.02f
            } ?: (i + 1)
            path += points[i]
        }
        return path
    }

    private fun effortBetween(a: Offset, b: Offset): Float {
        val length = (b - a).getDistance()
        val n = max(1, ceil(length / 0.1f).toInt())
        var sum = 0f
        for (k in 0..n) {
            val e = effort[cell(a + (b - a) * (k / n.toFloat()))]
            if (e == 0f) return Float.POSITIVE_INFINITY
            sum += e
        }
        return sum / (n + 1) * length
    }

    private fun search(start: Int, goal: Int): List<Int>? {
        val cost = FloatArray(cols * rows) { Float.MAX_VALUE }
        val previous = IntArray(cols * rows) { -1 }
        val queue = PriorityQueue<Pair<Int, Float>>(compareBy { it.second })
        cost[start] = 0f
        queue += start to 0f
        while (queue.isNotEmpty()) {
            val c = queue.poll()!!.first
            if (c == goal) return generateSequence(goal) { previous[it].takeIf { p -> p >= 0 } }.toList().reversed()
            val x = c % cols
            val y = c / cols
            for (dy in -1..1) for (dx in -1..1) {
                val nx = x + dx
                val ny = y + dy
                if ((dx == 0 && dy == 0) || nx !in 0 until cols || ny !in 0 until rows) continue
                val n = ny * cols + nx
                // Diagonal steps must not cut the corner of a machine.
                if (effort[n] == 0f || effort[y * cols + nx] == 0f || effort[ny * cols + x] == 0f) continue
                val total = cost[c] + hypot(dx.toFloat(), dy.toFloat()) * effort[n]
                if (total < cost[n]) {
                    cost[n] = total
                    previous[n] = c
                    queue += n to total + (point(n) - point(goal)).getDistance() / CELL
                }
            }
        }
        return null
    }

    private fun cell(p: Offset) =
        (p.y / CELL).toInt().coerceIn(0, rows - 1) * cols + (p.x / CELL).toInt().coerceIn(0, cols - 1)

    private fun point(c: Int) = Offset((c % cols + 0.5f) * CELL, (c / cols + 0.5f) * CELL)

    companion object {
        const val CELL = 0.25f

        /** Distance always kept from machines, about half a person. */
        const val CLEARANCE = 0.3f

        /** Closer than this is possible but not comfortable. */
        const val COMFORT = 0.6f
    }
}
