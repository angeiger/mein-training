package de.meintraining.app.studio

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** What a station looks like from above. [key] is the `kind` in studio.json. */
enum class StationKind(val key: String) {
    LAUFBAND("laufband"),
    FAHRRAD("fahrrad"),
    CROSSTRAINER("crosstrainer"),
    STAIRMASTER("stairmaster"),
    RUDERGERAET("rudergeraet"),
    BEINPRESSE("beinpresse"),
    BEINGERAET("beingeraet"),
    SPREIZGERAET("spreizgeraet"),
    LIEGEGERAET("liegegeraet"),
    STEHGERAET("stehgeraet"),
    KICKBACK("kickback"),
    SITZGERAET("sitzgeraet"),
    ARMGERAET("armgeraet"),
    ZUGGERAET("zuggeraet"),
    DREHGERAET("drehgeraet"),
    RUECKENBANK("rueckenbank"),
    KABELTURM("kabelturm"),
    BANK("bank"),
    SITZBANK("sitzbank"),
    HANTELABLAGE("hantelablage"),
    SCHEIBEN("scheiben"),
    STUFE("stufe"),
    MATTEN("matten"),
    FREI("frei"),

    /** Anything the app has no drawing for yet. */
    SONSTIGES("sonstiges");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: SONSTIGES
    }
}

/** A machine or a place to train. [x]/[y] is its centre, [w] x [d] its size before turning. */
data class Station(
    val id: String,
    /** The number on the machine, once known. */
    val number: String?,
    val name: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val d: Float,
    /** Degrees clockwise; at 0 the person training looks towards the top of the plan. */
    val rotation: Float,
    val kind: StationKind,
    val exercises: List<String>,
) {
    val center get() = Offset(x, y)

    /** The upright rectangle around the turned machine. */
    val bounds: Rect
        get() {
            val a = Math.toRadians(rotation.toDouble())
            val c = abs(cos(a)).toFloat()
            val s = abs(sin(a)).toFloat()
            val halfW = (w * c + d * s) / 2
            val halfD = (w * s + d * c) / 2
            return Rect(x - halfW, y - halfD, x + halfW, y + halfD)
        }
}

/** A named part of the floor, e.g. "Beine". */
data class Zone(val id: String, val name: String, val rect: Rect)

/** A changing room or, with [solid], a piece of furniture such as the counter. */
data class Room(val id: String, val name: String, val solid: Boolean, val rect: Rect)

/** An opening in a wall. */
data class Door(val name: String?, val from: Offset, val to: Offset)

/** The floor plan of the gym in metres, origin top-left. Read from assets/studio.json. */
class Studio(
    /** The machines do not stand like in the real gym yet. */
    val draft: Boolean,
    val width: Float,
    val depth: Float,
    val outline: List<Offset>,
    val rooms: List<Room>,
    val doors: List<Door>,
    val zones: List<Zone>,
    val stations: List<Station>,
) {
    private val byExercise: Map<String, Station> = buildMap {
        // The first station listed wins if an exercise is possible at several.
        for (s in stations) for (e in s.exercises) if (e !in this) put(e, s)
    }

    /** Where [exerciseId] is done; null for her own exercises and anything not on the plan. */
    fun stationFor(exerciseId: String): Station? = byExercise[exerciseId]

    fun station(id: String): Station? = stations.firstOrNull { it.id == id }

    fun zoneOf(station: Station): Zone? = zones.firstOrNull { it.rect.contains(station.center) }

    companion object {
        /** Null if the file is missing or broken: the map then says so instead of crashing. */
        fun load(context: Context): Studio? = runCatching {
            parse(context.assets.open("studio.json").bufferedReader().use { it.readText() })
        }.getOrNull()

        /**
         * Entries without an id or a position are left out, everything else has a default,
         * so a half-filled plan still shows.
         */
        fun parse(json: String): Studio {
            val root = JSONObject(json)
            val size = root.getJSONObject("size")
            val width = size.getDouble("w").toFloat()
            val depth = size.getDouble("d").toFloat()
            require(width > 0 && depth > 0) { "size must be positive" }
            return Studio(
                draft = root.optBoolean("draft", false),
                width = width,
                depth = depth,
                outline = root.optJSONArray("outline").points().takeIf { it.size >= 3 }
                    ?: listOf(Offset(0f, 0f), Offset(width, 0f), Offset(width, depth), Offset(0f, depth)),
                rooms = root.objects("rooms").mapNotNull { o ->
                    val rect = o.rect() ?: return@mapNotNull null
                    Room(o.optString("id"), o.text("name") ?: "", o.optString("kind") == "theke", rect)
                },
                doors = root.objects("doors").mapNotNull { o ->
                    val from = o.optJSONArray("from").point() ?: return@mapNotNull null
                    val to = o.optJSONArray("to").point() ?: return@mapNotNull null
                    Door(o.text("name"), from, to)
                },
                zones = root.objects("zones").mapNotNull { o ->
                    val rect = o.rect() ?: return@mapNotNull null
                    Zone(o.optString("id"), o.text("name") ?: "", rect)
                },
                stations = root.objects("stations").mapNotNull { it.station() },
            )
        }

        private fun JSONObject.station(): Station? {
            val id = text("id") ?: return null
            return Station(
                id = id,
                number = text("number"),
                name = text("name") ?: id,
                x = number("x") ?: return null,
                y = number("y") ?: return null,
                w = max(0.2f, number("w") ?: 1.4f),
                d = max(0.2f, number("d") ?: 1.4f),
                rotation = number("rotation") ?: 0f,
                kind = StationKind.of(optString("kind")),
                exercises = optJSONArray("exercises")?.let { a -> List(a.length()) { a.optString(it) } }
                    .orEmpty().filter { it.isNotBlank() },
            )
        }

        /** Also accepts a plain number, so `"number": 12` and `"number": "12a"` both work. */
        private fun JSONObject.text(key: String): String? =
            if (isNull(key)) null else get(key).toString().trim().ifEmpty { null }

        private fun JSONObject.number(key: String): Float? =
            optDouble(key, Double.NaN).takeIf { it.isFinite() }?.toFloat()

        private fun JSONObject.rect(): Rect? {
            val x = number("x") ?: return null
            val y = number("y") ?: return null
            return Rect(x, y, x + (number("w") ?: return null), y + (number("d") ?: return null))
        }

        private fun JSONObject.objects(key: String): List<JSONObject> {
            val a = optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        }

        private fun JSONArray?.point(): Offset? {
            val x = this?.optDouble(0, Double.NaN) ?: return null
            val y = optDouble(1, Double.NaN)
            return if (x.isFinite() && y.isFinite()) Offset(x.toFloat(), y.toFloat()) else null
        }

        private fun JSONArray?.points(): List<Offset> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONArray(it).point() }
    }
}
