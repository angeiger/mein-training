package de.meintraining.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.meintraining.app.catalog.Exercise
import de.meintraining.app.studio.Camera
import de.meintraining.app.studio.Station
import de.meintraining.app.studio.Studio
import de.meintraining.app.studio.StudioGuide
import de.meintraining.app.studio.walk
import de.meintraining.app.ui.components.BigButton
import de.meintraining.app.ui.components.BigOutlinedButton
import de.meintraining.app.ui.components.ExerciseThumbnail
import de.meintraining.app.ui.components.MarkerStyle
import de.meintraining.app.ui.components.SectionCard
import de.meintraining.app.ui.components.StudioMap
import de.meintraining.app.ui.components.StudioMapState
import de.meintraining.app.ui.components.StudioMarker
import de.meintraining.app.ui.components.rememberStudioMapState
import de.meintraining.app.ui.rememberRepository
import de.meintraining.app.ui.theme.Accent
import de.meintraining.app.ui.theme.Done
import de.meintraining.app.ui.theme.Line
import de.meintraining.app.ui.theme.Teal
import de.meintraining.app.ui.theme.TipYellow

/** One exercise of the running workout, in training order. */
data class StudioStop(val exercise: Exercise, val complete: Boolean)

/** What the map shows while a workout is running. */
data class StudioTraining(val stops: List<StudioStop>, val currentIndex: Int)

/** The gym from above: for looking around, and during a workout for finding the next machine. */
@Composable
fun StudioScreen(
    training: StudioTraining?,
    /** Changes when she asks for the map from the workout. */
    request: Int,
    onOpenExercise: (String) -> Unit,
    onResume: () -> Unit,
    onStartNext: (Int) -> Unit,
) {
    val context = LocalContext.current
    val studio = remember { Studio.load(context) }
    if (studio == null) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Studio", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(top = 8.dp))
            Text("Die Karte kann gerade nicht gezeigt werden.", style = MaterialTheme.typography.bodyLarge)
            if (training != null) BigButton("Zurück zur Übung", onResume, icon = Icons.Filled.PlayArrow)
        }
        return
    }

    val repo = rememberRepository()
    val exercises by repo.exercises.collectAsStateWithLifecycle()
    val state = rememberStudioMapState(studio)
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = selectedId?.let(studio::station)
    val route = remember(training, studio) { training?.let { Route(studio, it) } }

    // A machine she looked at earlier must not hide the way to the next one.
    val step = "$request ${training?.currentIndex} ${training?.stops?.map { it.complete }}"
    var seenStep by rememberSaveable { mutableStateOf(step) }
    LaunchedEffect(step) {
        if (seenStep != step) selectedId = null
        seenStep = step
    }

    Focus(state, selected, route)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cardLimit = maxHeight * 0.45f
        Column(Modifier.fillMaxSize()) {
            Header(draft = studio.draft, short = route != null)
            StudioMap(
                studio = studio,
                state = state,
                markers = markers(selected, route),
                finished = route?.finished.orEmpty(),
                way = if (selected == null) route?.way.orEmpty() else emptyList(),
                description = route?.description ?: "Karte vom Studio. Tippe auf ein Gerät.",
                onTap = { selectedId = it?.id },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            MapButtons(state, marked = route?.marked.orEmpty(), onBackToRoute = { selectedId = null })
            // Below the map, not on top of it, so a card never hides a machine.
            if (selected != null) {
                StationCard(
                    station = selected,
                    zone = studio.zoneOf(selected)?.name,
                    exercises = selected.exercises.mapNotNull { id -> exercises.firstOrNull { it.id == id } },
                    onClose = { selectedId = null },
                    onOpenExercise = onOpenExercise,
                    modifier = Modifier.heightIn(max = cardLimit),
                )
            } else if (route != null) {
                RouteCard(route, onResume, onStartNext, Modifier.heightIn(max = cardLimit))
            }
        }
    }
}

/** Moves the map when something else becomes important, but not while she is looking around. */
@Composable
private fun Focus(state: StudioMapState, selected: Station?, route: Route?) {
    // The stations too: swapping an exercise changes them without changing the position.
    val subject = Triple(selected?.id, route?.guide, route?.marked?.map { it.id })
    var shown by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(subject, state.view) {
        val view = state.view ?: return@LaunchedEffect
        val camera = state.camera
        if (shown != subject) state.touched = false
        val target: Camera = when {
            camera != null && shown == subject && state.touched -> view.clamp(camera)
            // Keeps her zoom, only brings the machine to the middle.
            selected != null -> view.clamp(Camera(camera?.scale ?: view.minScale, selected.center))
            route != null -> state.fit(route.marked) ?: return@LaunchedEffect
            camera != null -> view.clamp(camera)
            else -> view.whole
        }
        shown = subject
        state.moveTo(target)
    }
}

/** The running workout, seen from the map. */
private class Route(private val studio: Studio, val training: StudioTraining) {
    val guide = StudioGuide.of(training.stops.map { it.complete }, training.currentIndex)

    fun exercise(index: Int): Exercise = training.stops[index].exercise
    fun station(index: Int): Station? = studio.stationFor(exercise(index).id)

    /** "Nr. 12 · Bereich Beine", with the name of the place where it differs from the exercise. */
    fun place(index: Int): String {
        val s = station(index) ?: return "Diese Übung steht noch nicht auf der Karte."
        return listOfNotNull(
            s.name.takeIf { it != exercise(index).name },
            s.number?.let { "Nr. $it" },
            studio.zoneOf(s)?.let { "Bereich ${it.name}" },
        ).joinToString(" · ")
    }

    val markers: List<StudioMarker> = when (guide) {
        is StudioGuide.Training -> {
            val here = station(guide.current)
            val next = guide.next?.let(::station)
            listOfNotNull(
                here?.let { StudioMarker(it, MarkerStyle.HERE, "Hier trainierst du gerade") },
                next?.takeIf { it.id != here?.id }
                    ?.let { StudioMarker(it, MarkerStyle.NEXT, "Danach: ${it.name}") },
            )
        }
        is StudioGuide.Walk -> {
            val from = station(guide.from)
            val to = station(guide.to)
            if (to != null && to.id == from?.id) {
                listOf(StudioMarker(to, MarkerStyle.HERE, "Bleib hier"))
            } else {
                listOfNotNull(
                    to?.let { StudioMarker(it, MarkerStyle.HERE, "Geh hierhin: ${it.name}") },
                    from?.let { StudioMarker(it, MarkerStyle.FINISHED, "Du bist hier") },
                )
            }
        }
        StudioGuide.AllDone -> emptyList()
    }

    val marked: List<Station> = markers.map { it.station }

    val way = (guide as? StudioGuide.Walk)?.let {
        val from = station(it.from)
        val to = station(it.to)
        if (from == null || to == null || from.id == to.id) null else studio.walk(from, to)
    }.orEmpty()

    /** Places where everything planned is done. A dumbbell rack may have two exercises. */
    val finished: Set<String> = training.stops
        .mapNotNull { stop -> studio.stationFor(stop.exercise.id)?.let { it.id to stop.complete } }
        .groupBy({ it.first }, { it.second })
        .filterValues { all -> all.all { it } }
        .keys - marked.map { it.id }.toSet()

    val description: String = "Karte vom Studio. " + when (guide) {
        is StudioGuide.Training -> "Hier trainierst du gerade: ${spoken(guide.current)}." +
            (guide.next?.let { " Danach: ${spoken(it)}." } ?: "")
        is StudioGuide.Walk -> "Geh jetzt zu: ${spoken(guide.to)}. Du kommst von: ${spoken(guide.from)}."
        StudioGuide.AllDone -> "Alle Übungen sind geschafft."
    }

    private fun spoken(index: Int) = "${exercise(index).name}, ${place(index).trimEnd('.')}"
}

private fun markers(selected: Station?, route: Route?): List<StudioMarker> {
    val own = route?.markers.orEmpty()
    // Looking at another machine: hers stay marked, so she does not lose her place.
    return if (selected == null || own.any { it.station.id == selected.id }) own
    else own + StudioMarker(selected, MarkerStyle.NEXT, selected.name)
}

@Composable
private fun Header(draft: Boolean, short: Boolean) {
    if (short) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Studio", style = MaterialTheme.typography.titleLarge)
            if (draft) {
                Text(
                    "Entwurf – Plätze noch nicht echt",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Studio", style = MaterialTheme.typography.headlineLarge)
        if (draft) {
            Surface(color = TipYellow, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Entwurf – die Geräte stehen noch nicht wie im echten Studio",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** Zooming without having to know the two-finger gesture. */
@Composable
private fun MapButtons(state: StudioMapState, marked: List<Station>, onBackToRoute: () -> Unit) {
    var whole by remember { mutableStateOf(false) }
    // A new target moves the map by itself, so the button starts over.
    LaunchedEffect(marked) { whole = false }
    val back = marked.isNotEmpty() && (whole || state.touched)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZoomButton(Icons.Filled.Remove, "Karte kleiner") { state.zoom(1 / 1.5f) }
        ZoomButton(Icons.Filled.Add, "Karte größer") { state.zoom(1.5f) }
        BigOutlinedButton(
            text = if (back) "Zu meiner Übung" else "Ganzes Studio",
            icon = if (back) Icons.Filled.MyLocation else Icons.Filled.ZoomOutMap,
            modifier = Modifier.weight(1f),
            onClick = {
                val target = if (back) state.fit(marked) else state.view?.whole
                if (target != null) state.moveTo(target)
                if (back) onBackToRoute()
                whole = !back
                // The whole gym counts as her own choice: it stays when the card changes size.
                state.touched = !back
            },
        )
    }
}

@Composable
private fun ZoomButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(56.dp), shape = CircleShape) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(30.dp))
    }
}

/** What to do now, with the one button that fits. */
@Composable
private fun RouteCard(route: Route, onResume: () -> Unit, onStartNext: (Int) -> Unit, modifier: Modifier) {
    BottomCard(modifier) {
        when (val guide = route.guide) {
            is StudioGuide.Training -> {
                Headline("Du machst gerade: ${route.exercise(guide.current).name}", Accent)
                Text(route.place(guide.current), style = MaterialTheme.typography.bodyMedium)
                guide.next?.let { next ->
                    val here = route.station(guide.current)
                    val same = here != null && here.id == route.station(next)?.id
                    Text(
                        "Danach: ${route.exercise(next).name}" + when {
                            same -> " (am selben Platz)"
                            route.station(next) == null -> " (steht noch nicht auf der Karte)"
                            else -> ""
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = Teal,
                    )
                }
                BigButton("Zurück zur Übung", onResume, icon = Icons.Filled.PlayArrow)
            }
            is StudioGuide.Walk -> {
                val to = route.station(guide.to)
                val same = to != null && to.id == route.station(guide.from)?.id
                Headline(
                    if (same) "Bleib hier. Als Nächstes: ${route.exercise(guide.to).name}"
                    else "Geh jetzt zu: ${route.exercise(guide.to).name}",
                    Accent,
                )
                Text(
                    if (same) "Die nächste Übung machst du am selben Platz." else route.place(guide.to),
                    style = MaterialTheme.typography.bodyMedium,
                )
                BigButton(
                    if (same) "Übung starten" else "Ich bin da – Übung starten",
                    onClick = { onStartNext(guide.to) },
                    icon = Icons.Filled.PlayArrow,
                )
            }
            StudioGuide.AllDone -> {
                Headline("Alle Übungen geschafft!", Done)
                BigButton("Zurück zum Training", onResume, icon = Icons.Filled.PlayArrow)
            }
        }
    }
}

/** Read out by TalkBack as soon as it changes, e.g. when the next machine is due. */
@Composable
private fun Headline(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = color,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun StationCard(
    station: Station,
    zone: String?,
    exercises: List<Exercise>,
    onClose: () -> Unit,
    onOpenExercise: (String) -> Unit,
    modifier: Modifier,
) {
    BottomCard(modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(station.name, style = MaterialTheme.typography.titleLarge)
                val place = listOfNotNull(station.number?.let { "Nr. $it" }, zone?.let { "Bereich $it" })
                if (place.isNotEmpty()) {
                    Text(
                        place.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Schließen")
            }
        }
        if (exercises.isEmpty()) {
            Text("Dazu gibt es noch keine Übung in der App.", style = MaterialTheme.typography.bodyLarge)
        }
        for (e in exercises) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Line),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { onOpenExercise(e.id) }
                        .padding(8.dp),
                ) {
                    ExerciseThumbnail(e, size = 60.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(e.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Teal,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
    }
}

/** A card at the foot of the screen that scrolls if large type makes it too tall. */
@Composable
private fun BottomCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        SectionCard(content = content)
    }
}
