package de.meintraining.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import de.meintraining.app.studio.Camera
import de.meintraining.app.studio.Mark
import de.meintraining.app.studio.Station
import de.meintraining.app.studio.StationKind
import de.meintraining.app.studio.StationSymbols
import de.meintraining.app.studio.Studio
import de.meintraining.app.studio.StudioView
import de.meintraining.app.studio.Tone
import de.meintraining.app.studio.placeLabels
import de.meintraining.app.studio.stationAt
import de.meintraining.app.ui.theme.Accent
import de.meintraining.app.ui.theme.Done
import de.meintraining.app.ui.theme.Ink
import de.meintraining.app.ui.theme.InkSoft
import de.meintraining.app.ui.theme.Line
import de.meintraining.app.ui.theme.Paper
import de.meintraining.app.ui.theme.Teal
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val Floor = Color.White
private val ZoneFill = Color(0xFFEFEAE2)
private val RoomFill = Color(0xFFE0DAD0)
private val Wall = Color(0xFF6B645C)
private val Plate = Color(0xFFFFFDF9)
private val PlateEdge = Color(0xFF9A9086)

private val Tone.color: Color
    get() = when (this) {
        Tone.FRAME -> Color(0xFF6F7B7A)
        Tone.PAD -> Color(0xFF34524E)
        Tone.WEIGHT -> Color(0xFFA9B5B2)
        Tone.MAT -> Color(0xFF8DB9B1)
        Tone.LIGHT -> Color(0xFFE3E8E6)
    }

/** From this many dp per metre on, every station shows its name. */
private const val NAMES_FROM = 40f

private const val MAX_ACTIONS = 31

/** How a marked station stands out. The label says the same as the colour. */
enum class MarkerStyle(val color: Color) {
    /** Where she is or should go: the strongest mark, gently pulsing. */
    HERE(Accent),
    NEXT(Teal),
    FINISHED(Done),
}

data class StudioMarker(val station: Station, val style: MarkerStyle, val label: String)

/** Position and zoom of the map, kept by the screen so that its buttons can move it. */
@Stable
class StudioMapState(private val studio: Studio, private val scope: CoroutineScope, private val density: Float) {
    var camera by mutableStateOf<Camera?>(null)
        private set
    var view by mutableStateOf<StudioView?>(null)
        private set

    /** She moved the map herself, so it must not jump back on its own. */
    var touched by mutableStateOf(false)

    private var move: Job? = null

    fun resize(size: Size) {
        view = if (size.width < 1f || size.height < 1f) null
        else StudioView(studio.width, studio.depth, size, maxScale = 90f * density)
    }

    /** Glides to [target]; the very first position is taken at once. */
    fun moveTo(target: Camera, millis: Int = 800) {
        move?.cancel()
        val start = camera
        if (start == null) {
            camera = target
        } else if (start != target) {
            move = scope.launch {
                animate(0f, 1f, animationSpec = tween(millis, easing = FastOutSlowInEasing)) { t, _ ->
                    camera = StudioView.between(start, target, t)
                }
            }
        }
    }

    fun gesture(at: Offset, pan: Offset, zoom: Float) {
        move?.cancel()
        touched = true
        camera = view?.gesture(camera ?: return, at, pan, zoom)
    }

    fun zoom(factor: Float) {
        val v = view ?: return
        val c = camera ?: return
        touched = true
        moveTo(v.clamp(c.copy(scale = c.scale * factor)), 300)
    }

    /** All of [stations] with room for their labels. */
    fun fit(stations: List<Station>): Camera? {
        val v = view ?: return null
        if (stations.isEmpty()) return v.whole
        val b = stations.map { it.bounds }
        val area = Rect(b.minOf { it.left }, b.minOf { it.top }, b.maxOf { it.right }, b.maxOf { it.bottom })
        return v.fit(area, padX = 30f * density, padY = 62f * density, limit = 55f * density)
    }
}

@Composable
fun rememberStudioMapState(studio: Studio): StudioMapState {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    return remember(studio, density) { StudioMapState(studio, scope, density) }
}

/** The symbols of one station, worked out once instead of on every frame. */
private class DrawnStation(val station: Station, val marks: List<Mark>)

/**
 * The gym from above. [markers] stand out with a label, stations in [finished] get a check
 * mark, and [way] (metres) is drawn as a dashed line that runs towards its end.
 */
@Composable
fun StudioMap(
    studio: Studio,
    state: StudioMapState,
    markers: List<StudioMarker>,
    finished: Set<String>,
    way: List<Offset>,
    description: String,
    onTap: (Station?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val drawn = remember(studio) { studio.stations.map { DrawnStation(it, StationSymbols.marks(it)) } }
    val text = rememberTextMeasurer(cacheSize = 96)
    val tap = rememberUpdatedState(onTap)

    Box(
        modifier
            .clipToBounds()
            .background(Paper)
            .onSizeChanged { state.resize(it.toSize()) }
            .semantics {
                contentDescription = description
                // The drawing has no parts TalkBack could focus, so every station is an action.
                // Android allows fewer than 32 and crashes otherwise; hers come first.
                val own = markers.map { it.station }
                customActions = (own + (studio.stations - own.toSet())).take(MAX_ACTIONS).map { s ->
                    CustomAccessibilityAction("${s.name} zeigen") { tap.value(s); true }
                }
            }
            .pointerInput(state) {
                detectTransformGestures { centroid, pan, zoom, _ -> state.gesture(centroid, pan, zoom) }
            }
            .pointerInput(state) {
                detectTapGestures { pos ->
                    val v = state.view ?: return@detectTapGestures
                    val c = state.camera ?: return@detectTapGestures
                    tap.value(studio.stationAt(v.toFloor(c, pos), reach = 20.dp.toPx() / c.scale))
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val v = state.view ?: return@Canvas
            val c = state.camera ?: return@Canvas
            drawFloor(studio, v, c, text)
            for (s in drawn) drawStation(s, v, c)
            drawCaptions(studio, v, c, text, markers.map { it.station.id }.toSet())
            for (s in studio.stations) if (s.id in finished) drawCheck(v.toScreen(c, s.bounds))
        }
        if (markers.any { it.style == MarkerStyle.HERE }) AnimatedMarks(state, markers, way)
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val v = state.view ?: return@Canvas
            val c = state.camera ?: return@Canvas
            drawMarkers(markers, way, v, c, text)
        }
    }
}

/** The moving parts in their own layer, so the floor is not redrawn on every frame. */
@Composable
private fun AnimatedMarks(state: StudioMapState, markers: List<StudioMarker>, way: List<Offset>) {
    val transition = rememberInfiniteTransition(label = "map")
    val pulse by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )
    val steps by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "steps",
    )
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val v = state.view ?: return@Canvas
        val c = state.camera ?: return@Canvas
        for (m in markers) if (m.style == MarkerStyle.HERE) {
            val r = v.toScreen(c, m.station.bounds).inflate((5 + 6 * pulse).dp.toPx())
            drawRoundRect(
                m.style.color.copy(alpha = 0.4f - 0.2f * pulse), r.topLeft, r.size, CornerRadius(14.dp.toPx()),
            )
        }
        drawWay(way.map { v.toScreen(c, it) }, steps)
    }
}

private fun DrawScope.drawWay(points: List<Offset>, steps: Float) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (p in points.drop(1)) lineTo(p.x, p.y)
    }
    val dash = 11.dp.toPx()
    val gap = 9.dp.toPx()
    drawPath(path, Color.White, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(
        path, Accent,
        style = Stroke(
            5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), -steps * (dash + gap)),
        ),
    )
    // The arrow points the way the last stretch runs, not just the last few pixels.
    val end = points.last()
    val before = points.lastOrNull { (it - end).getDistance() > 10.dp.toPx() } ?: points.first()
    val angle = atan2(end.y - before.y, end.x - before.x) * 180f / Math.PI.toFloat()
    withTransform({
        translate(end.x, end.y)
        rotate(angle, Offset.Zero)
    }) {
        val a = 13.dp.toPx()
        val head = Path().apply {
            moveTo(a * 0.5f, 0f)
            lineTo(-a, -a * 0.85f)
            lineTo(-a, a * 0.85f)
            close()
        }
        drawPath(head, Color.White, style = Stroke(5.dp.toPx(), join = StrokeJoin.Round))
        drawPath(head, Accent)
    }
}

private fun DrawScope.drawFloor(studio: Studio, v: StudioView, c: Camera, text: TextMeasurer) {
    val outline = Path().apply {
        studio.outline.forEachIndexed { i, p ->
            val q = v.toScreen(c, p)
            if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y)
        }
        close()
    }
    val wall = max(3.dp.toPx(), 0.14f * c.scale)
    drawPath(outline, Floor)
    for (z in studio.zones) {
        val r = v.toScreen(c, z.rect)
        drawRoundRect(ZoneFill, r.topLeft, r.size, CornerRadius(0.3f * c.scale))
    }
    for (room in studio.rooms) {
        val r = v.toScreen(c, room.rect)
        drawRect(RoomFill, r.topLeft, r.size)
        drawRect(Wall, r.topLeft, r.size, style = Stroke(if (room.solid) 1.dp.toPx() else wall * 0.7f))
    }
    drawPath(outline, Wall, style = Stroke(wall, join = StrokeJoin.Round))
    for (door in studio.doors) {
        val a = v.toScreen(c, door.from)
        val b = v.toScreen(c, door.to)
        drawLine(Floor, a, b, wall * 1.3f)
        if (door.name != null) {
            val t = caption(text, door.name, 13f, Ink, (3.4f * c.scale).toInt(), lines = 1)
            if (t.hasVisualOverflow) continue
            // Written on the inner side of the wall.
            val inward = if (door.from.y > studio.depth / 2) -t.size.height - wall else wall
            drawText(t, topLeft = Offset((a.x + b.x) / 2 - t.size.width / 2, (a.y + b.y) / 2 + inward))
        }
    }
}

/** Zone and room names, and station names once there is room for them. */
private fun DrawScope.drawCaptions(studio: Studio, v: StudioView, c: Camera, text: TextMeasurer, marked: Set<String>) {
    val metre = c.scale / density
    for (z in studio.zones) {
        // The strip above the first row of machines belongs to the name.
        val sp = (0.8f * metre).coerceIn(12f, 20f)
        val r = v.toScreen(c, z.rect)
        val t = caption(text, z.name, sp, InkSoft, r.width.toInt(), lines = 1, weight = FontWeight.Bold)
        if (t.size.height > 1.6f * c.scale || t.hasVisualOverflow) continue
        drawText(t, topLeft = Offset(r.center.x - t.size.width / 2, r.top + max(0f, 0.55f * c.scale - t.size.height / 2)))
    }
    for (room in studio.rooms) {
        val r = v.toScreen(c, room.rect)
        val tall = r.height > 2 * r.width
        val length = if (tall) r.height else r.width * 0.92f
        val t = caption(text, room.name, (0.6f * metre).coerceIn(12f, 18f), Ink, length.toInt(), lines = 2)
        if (t.hasVisualOverflow || t.size.height > (if (tall) r.width * 1.3f else r.height)) continue
        withTransform({ if (tall) rotate(-90f, r.center) }) {
            drawText(t, topLeft = r.center - Offset(t.size.width / 2f, t.size.height / 2f))
        }
    }
    for (s in studio.stations) {
        if (s.id in marked) continue
        val r = v.toScreen(c, s.bounds)
        if (metre >= NAMES_FROM) {
            val name = if (s.number == null) s.name else "${s.number} · ${s.name}"
            val width = max(r.width + 0.6f * c.scale, 1.9f * c.scale).toInt()
            val t = caption(text, name, (0.3f * metre).coerceIn(12f, 20f), Ink, width, lines = 2, weight = FontWeight.SemiBold)
            drawText(t, topLeft = Offset(r.center.x - t.size.width / 2, r.bottom + 2.dp.toPx()))
        } else if (s.number != null) {
            val t = caption(text, s.number, 12f, Color.White, (3 * c.scale).toInt(), lines = 1, weight = FontWeight.Bold)
            val w = max(t.size.width + 8.dp.toPx(), t.size.height.toFloat())
            drawRoundRect(
                Ink, r.center - Offset(w / 2, t.size.height / 2f), Size(w, t.size.height.toFloat()),
                CornerRadius(t.size.height / 2f),
            )
            drawText(t, topLeft = r.center - Offset(t.size.width / 2f, t.size.height / 2f))
        }
    }
}

private fun DrawScope.drawStation(drawn: DrawnStation, v: StudioView, c: Camera) {
    val s = drawn.station
    val at = v.toScreen(c, s.center)
    if (!Rect(Offset.Zero, size).inflate(4 * c.scale).contains(at)) return
    withTransform({
        translate(at.x, at.y)
        rotate(s.rotation, Offset.Zero)
        scale(c.scale, c.scale, Offset.Zero)
    }) {
        val corner = Offset(-s.w / 2, -s.d / 2)
        val whole = Size(s.w, s.d)
        val hairline = 1.dp.toPx() / c.scale
        val free = s.kind == StationKind.FREI
        if (!free) drawRoundRect(Plate, corner, whole, CornerRadius(0.12f))
        drawRoundRect(
            PlateEdge, corner, whole, CornerRadius(0.12f),
            style = Stroke(hairline, pathEffect = if (free) PathEffect.dashPathEffect(floatArrayOf(0.25f, 0.18f)) else null),
        )
        for (m in drawn.marks) when (m) {
            is Mark.Bar -> drawRoundRect(
                m.tone.color, Offset(m.x - m.w / 2, m.y - m.d / 2), Size(m.w, m.d), CornerRadius(m.radius),
            )
            is Mark.Disc -> drawCircle(m.tone.color, m.radius, Offset(m.x, m.y))
            is Mark.Stick -> drawLine(m.tone.color, Offset(m.x1, m.y1), Offset(m.x2, m.y2), m.width, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawCheck(r: Rect) {
    val radius = 9.dp.toPx()
    val at = Offset(r.right - radius * 0.3f, r.top + radius * 0.3f)
    drawCircle(Color.White, radius + 2.dp.toPx(), at)
    drawCircle(Done, radius, at)
    val tick = Path().apply {
        moveTo(at.x - radius * 0.45f, at.y + radius * 0.02f)
        lineTo(at.x - radius * 0.1f, at.y + radius * 0.38f)
        lineTo(at.x + radius * 0.5f, at.y - radius * 0.35f)
    }
    drawPath(tick, Color.White, style = Stroke(2.6f.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Thick outline and a white label with a coloured edge, dark text for contrast. */
private fun DrawScope.drawMarkers(
    markers: List<StudioMarker>,
    way: List<Offset>,
    v: StudioView,
    c: Camera,
    text: TextMeasurer,
) {
    if (markers.isEmpty()) return
    val rects = markers.map { v.toScreen(c, it.station.bounds) }
    for ((m, r) in markers.zip(rects)) {
        val o = r.inflate(3.dp.toPx())
        drawRoundRect(
            m.style.color, o.topLeft, o.size, CornerRadius(8.dp.toPx()),
            style = Stroke((if (m.style == MarkerStyle.HERE) 5 else 4).dp.toPx()),
        )
        if (m.style == MarkerStyle.FINISHED) drawCheck(o)
    }
    val padX = 9.dp.toPx()
    val padY = 4.dp.toPx()
    val texts = markers.map {
        caption(text, it.label, 15f, Ink, min(170.dp.toPx(), size.width * 0.46f).toInt(), lines = 2, weight = FontWeight.Bold)
    }
    val labels = placeLabels(
        rects, texts.map { Size(it.size.width + 2 * padX, it.size.height + 2 * padY) }, size, gap = 9.dp.toPx(),
        // Above all the arrow at the end of the way has to stay visible.
        avoid = way.map { Rect(v.toScreen(c, it), 8.dp.toPx()) },
    )
    for ((i, r) in labels.withIndex()) {
        // Scrolled out of view: a label at the edge would point at the wrong machine.
        if (!rects[i].overlaps(Rect(Offset.Zero, size))) continue
        val corner = CornerRadius(10.dp.toPx())
        drawRoundRect(Color.White, r.topLeft, r.size, corner)
        drawRoundRect(markers[i].style.color, r.topLeft, r.size, corner, style = Stroke(2.5f.dp.toPx()))
        drawText(texts[i], topLeft = r.topLeft + Offset(padX, padY))
    }
}

/**
 * Text on the map. It follows her font size only up to a point, because the machines do not
 * grow with it, and shrinks if the longest word would otherwise be torn apart.
 */
private fun DrawScope.caption(
    text: TextMeasurer,
    label: String,
    size: Float,
    color: Color,
    maxWidth: Int,
    lines: Int,
    weight: FontWeight = FontWeight.Medium,
): TextLayoutResult {
    fun style(s: Float) = TextStyle(
        fontSize = (s * min(fontScale, 1.2f)).dp.toSp(),
        lineHeight = (s * min(fontScale, 1.2f) * 1.15f).dp.toSp(),
        fontWeight = weight,
        color = color,
        textAlign = TextAlign.Center,
    )
    val width = max(1, maxWidth)
    val longest = if (lines == 1) label else label.split(' ', '-').maxBy { it.length } + "-"
    val needed = text.measure(longest, style(size), softWrap = false, maxLines = 1).size.width
    val fitting = if (needed <= width) size else max(10f, size * width / needed)
    return text.measure(
        label, style(fitting), overflow = TextOverflow.Ellipsis, maxLines = lines,
        constraints = Constraints(maxWidth = width),
    )
}
