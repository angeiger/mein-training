package de.meintraining.app.studio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import de.meintraining.app.catalog.Catalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards studio.json while the real layout is typed in, and the logic behind the map. */
class StudioTest {

    private val studio = Studio.parse(File("src/main/assets/studio.json").readText())

    // ---- studio.json ----------------------------------------------------------------------

    @Test
    fun everyExerciseHasAStation() {
        val added = listOf("beinheben_kabel", "beinheran_kabel", "wadenheben_stufe", "trizeps_kh")
        for (id in Catalog.exercises.map { it.id } + added) assertNotNull("$id has no station", studio.stationFor(id))
    }

    @Test
    fun idsAreUnique() {
        assertEquals(studio.stations.size, studio.stations.map { it.id }.toSet().size)
    }

    @Test
    fun everythingIsInsideTheFloor() {
        val floor = Rect(0f, 0f, studio.width, studio.depth)
        val rects = studio.stations.map { it.id to it.bounds } + studio.zones.map { it.id to it.rect } +
            studio.rooms.map { it.id to it.rect }
        for ((id, r) in rects) {
            assertTrue("$id sticks out", r.left >= floor.left && r.top >= floor.top && r.right <= floor.right && r.bottom <= floor.bottom)
        }
        for (s in studio.stations) assertNotNull("${s.id} is in no zone", studio.zoneOf(s))
    }

    @Test
    fun nothingOverlaps() {
        val all = studio.stations.map { it.id to it.bounds } + studio.rooms.map { it.id to it.rect }
        for (i in all.indices) for (j in i + 1 until all.size) {
            assertFalse("${all[i].first} overlaps ${all[j].first}", all[i].second.overlaps(all[j].second))
        }
    }

    // ---- Parsing --------------------------------------------------------------------------

    @Test
    fun parsingToleratesGapsAndUnknownValues() {
        val s = Studio.parse(
            """{"size": {"w": 5, "d": 6}, "stations": [
                {"id": "a", "x": 1, "y": 1},
                {"id": "b", "number": 12, "x": 3, "y": 3, "w": 1, "d": 2, "rotation": 90, "kind": "ufo", "exercises": ["gibtsnicht"]},
                {"id": "ohne_ort"}, "kaputt"]}""",
        )
        assertEquals(listOf("a", "b"), s.stations.map { it.id })
        assertNull(s.station("a")!!.number)
        assertEquals("12", s.station("b")!!.number)
        assertEquals(StationKind.SONSTIGES, s.station("b")!!.kind)
        assertEquals(2f, s.station("b")!!.bounds.width, 1e-3f)
        assertEquals(4, s.outline.size)
        assertNull(s.stationFor("eigene-1"))
    }

    // ---- Which machine is next ------------------------------------------------------------

    @Test
    fun guidePicksTheTarget() {
        assertEquals(StudioGuide.Training(0, 1), StudioGuide.of(listOf(false, false, false), 0))
        assertEquals(StudioGuide.Training(2, null), StudioGuide.of(listOf(true, true, false), 2))
        assertEquals(StudioGuide.Walk(0, 2), StudioGuide.of(listOf(true, true, false), 0))
        // Nothing left after the current one: back to what was skipped.
        assertEquals(StudioGuide.Walk(2, 1), StudioGuide.of(listOf(true, false, true), 2))
        assertEquals(StudioGuide.AllDone, StudioGuide.of(listOf(true, true), 1))
        assertEquals(StudioGuide.AllDone, StudioGuide.of(emptyList(), 0))
        assertEquals(StudioGuide.Training(1, 0), StudioGuide.of(listOf(false, false), 9))
    }

    // ---- Camera ---------------------------------------------------------------------------

    private val view = StudioView(studio.width, studio.depth, Size(1000f, 1300f), maxScale = 250f)

    @Test
    fun screenAndFloorAreInverse() {
        val c = Camera(80f, Offset(7f, 9f))
        val p = Offset(3.2f, 11.7f)
        val back = view.toFloor(c, view.toScreen(c, p))
        assertEquals(p.x, back.x, 1e-3f)
        assertEquals(p.y, back.y, 1e-3f)
    }

    @Test
    fun cameraStaysWithinLimits() {
        assertEquals(view.whole, view.clamp(Camera(1f, Offset(-50f, 90f))))
        val c = view.clamp(Camera(9999f, Offset(-50f, 90f)))
        assertEquals(250f, c.scale, 1e-3f)
        assertEquals(-StudioView.SLACK, view.toFloor(c, Offset.Zero).x, 1e-3f)
        assertEquals(studio.depth + StudioView.SLACK, view.toFloor(c, Offset(0f, 1300f)).y, 1e-3f)
    }

    @Test
    fun pinchKeepsTheSpotUnderTheFingers() {
        val c = Camera(100f, Offset(9f, 13f))
        val at = Offset(600f, 500f)
        val after = view.gesture(c, at, pan = Offset(10f, 5f), zoom = 1.2f)
        val a = view.toFloor(c, at)
        val b = view.toFloor(after, at + Offset(10f, 5f))
        assertEquals(a.x, b.x, 1e-3f)
        assertEquals(a.y, b.y, 1e-3f)
    }

    /** On a small screen with the card open: any two stations and their labels must be visible. */
    @Test
    fun anyTwoStationsFitWithTheirLabels() {
        val small = Size(720f, 560f)
        val v = StudioView(studio.width, studio.depth, small, maxScale = 180f)
        val screen = Rect(-0.5f, -0.5f, small.width + 0.5f, small.height + 0.5f)
        for (a in studio.stations) for (b in studio.stations) {
            if (a.id == b.id) continue
            val area = a.bounds.let { r -> b.bounds.let { q -> Rect(minOf(r.left, q.left), minOf(r.top, q.top), maxOf(r.right, q.right), maxOf(r.bottom, q.bottom)) } }
            val camera = v.fit(area, 60f, 110f, 110f)
            val rects = listOf(a, b).map { v.toScreen(camera, it.bounds) }
            val labels = placeLabels(rects, listOf(Size(320f, 88f), Size(320f, 88f)), small, 12f)
            for (r in rects + labels) {
                assertTrue("${a.id} + ${b.id}", r.left >= screen.left && r.top >= screen.top && r.right <= screen.right && r.bottom <= screen.bottom)
            }
            assertFalse("labels of ${a.id} + ${b.id} overlap", labels[0].overlaps(labels[1]))
            for (l in labels) for (r in rects) assertFalse("label covers ${a.id} or ${b.id}", l.overlaps(r))
        }
    }

    // ---- Tapping and walking --------------------------------------------------------------

    @Test
    fun tapIsGenerousButNotEndless() {
        val s = studio.station("beinpresse")!!
        assertEquals("beinpresse", studio.stationAt(s.center, 0.5f)?.id)
        assertEquals("beinpresse", studio.stationAt(Offset(s.bounds.left - 0.3f, s.y), 0.5f)?.id)
        assertNull(studio.stationAt(Offset(9f, 10f), 0.3f))
    }

    @Test
    fun theWayAvoidsOtherMachines() {
        for (a in studio.stations) for (b in studio.stations) {
            if (a.id == b.id) continue
            val way = studio.walk(a, b)
            assertTrue("${a.id} -> ${b.id}", way.size >= 2)
            val others = studio.stations.filter { it.id != a.id && it.id != b.id }.map { it.bounds } + studio.rooms.map { it.rect }
            for (p in way) assertTrue("${a.id} -> ${b.id} crosses a machine at $p", others.none { it.contains(p) })
        }
    }
}
