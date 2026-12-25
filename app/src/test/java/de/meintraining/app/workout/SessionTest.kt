package de.meintraining.app.workout

import de.meintraining.app.catalog.Catalog
import de.meintraining.app.catalog.Exercise
import de.meintraining.app.data.Plan
import de.meintraining.app.data.PlanItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTest {
    private val catalog = Catalog.exercises.associateBy { it.id }
    private fun ex(id: String): Exercise = catalog.getValue(id)

    // Item ids 1, 2, 3, 4
    private val plan = Plan(
        7, "Test",
        listOf("beinpresse", "latzug", "brustpresse", "bauchmaschine")
            .mapIndexed { i, id -> PlanItem(i + 1L, ex(id), sets = 2, amount = 12, restSeconds = 60) },
    )

    private fun workout(s: Session, p: Plan = plan) = Workout(s, p.name, s.itemsOf(p, catalog), catalog)
    private fun start() = Session(planId = 7, startedAt = 0)
    private fun Workout.ids() = items.map { it.id }

    private fun Session.complete(id: Long): Session {
        val item = workout(this).items.first { it.id == id }
        return (0 until item.setCount).fold(this) { s, set -> s.withSet(item, set, true) }
    }

    @Test fun occupiedMachineComesRightAfterTheNextOne() {
        val w = workout(workout(start()).bringForward())
        assertEquals(listOf(2L, 1L, 3L, 4L), w.ids())
        assertEquals(2L, w.current!!.id)
    }

    @Test fun severalOccupiedMachinesDoNotPingPong() {
        var w = workout(workout(start()).bringForward())   // 1 occupied -> 2
        w = workout(w.bringForward())                      // 2 occupied -> 3, not back to 1
        assertEquals(listOf(3L, 1L, 2L, 4L), w.ids())
        w = workout(w.bringForward())
        assertEquals(listOf(4L, 1L, 2L, 3L), w.ids())
        w = workout(w.bringForward())                      // all were occupied: the longest waiting
        assertEquals(listOf(1L, 2L, 3L, 4L), w.ids())
        assertEquals(1L, w.current!!.id)
    }

    @Test fun finishedExercisesStayInFront() {
        val s = start().complete(1).copy(currentId = 2)
        val w = workout(workout(s).bringForward())
        assertEquals(listOf(1L, 3L, 2L, 4L), w.ids())
        assertEquals(1, w.index)
    }

    @Test fun skippedExerciseIsUsedWhenNothingElseIsLeft() {
        val s = start().complete(2).complete(3).copy(currentId = 4)
        val w = workout(workout(s).bringForward())
        assertEquals(1L, w.current!!.id)
        assertEquals(listOf(2L, 3L, 1L, 4L), w.ids().let { ids -> ids.filter { it in listOf(2L, 3L) } + ids.filter { it in listOf(1L, 4L) } })
        assertEquals(4L, w.next!!.id)
    }

    @Test fun waitingExerciseLeftBehindIsBroughtBack() {
        // 1 was occupied, then she pressed "Weiter" past it.
        val s = workout(start()).bringForward().complete(2).copy(currentId = 3)
        val w = workout(workout(s).bringForward())
        assertEquals(listOf(2L, 4L, 1L, 3L), w.ids())
    }

    @Test fun lastOpenExerciseHasNothingToBringForward() {
        val s = start().complete(1).complete(2).complete(3).copy(currentId = 4)
        assertNull(workout(s).toBringForward)
        assertEquals(s, workout(s).bringForward())
    }

    @Test fun occupiedMachineIsNotReplacedByItself() {
        // 1 and 2 are done at the same machine, and 4 is the same exercise as 1.
        val p = plan.copy(items = plan.items.dropLast(1) + PlanItem(4, ex("beinpresse"), 2, 12, 60))
        val places = mapOf("beinpresse" to "a", "latzug" to "a", "brustpresse" to "b")
        fun w(s: Session) = workout(s, p).copy(places = places)
        assertEquals(3L, w(start()).toBringForward!!.id)
        assertEquals(2L, w(start().complete(3).copy(currentId = 1)).toBringForward!!.id)
        assertNull(w(start().complete(2).complete(3).copy(currentId = 1)).toBringForward)
    }

    @Test fun substituteKeepsPlanAndSets() {
        val first = workout(start()).current!!
        val s = start().withSet(first, 0, true).swap(first, ex("kniebeuge"))
        val now = workout(s).current!!
        assertEquals("kniebeuge", now.exercise.id)
        assertEquals(12, now.item.amount)
        val half = s.withSet(now, 1, true)
        assertEquals(mapOf("1:0" to "beinpresse", "1:1" to "kniebeuge"), half.done)
        assertTrue(workout(half).let { it.isComplete(it.current!!) })
        assertTrue(s.swap(now, ex("beinpresse")).swaps.isEmpty())
    }

    @Test fun holdingSubstituteUsesItsOwnSeconds() {
        val item = workout(start()).items.last()
        val now = workout(start().swap(item, ex("plank"))).items.last()
        assertEquals(ex("plank").amount, now.item.amount)
    }

    @Test fun proposalsSkipWhatIsInTheWorkoutAndContinueAfterASubstitute() {
        val alternatives = { _: Exercise -> listOf("latzug", "kniebeuge", "beinstrecker", "ausfallschritt").map(::ex) }
        val w = workout(start())
        assertEquals(listOf("kniebeuge", "beinstrecker", "ausfallschritt"), w.proposals(alternatives).map { it.id })
        val swapped = workout(start().swap(w.current!!, ex("beinstrecker")))
        assertEquals(listOf("ausfallschritt", "beinpresse", "kniebeuge"), swapped.proposals(alternatives).map { it.id })
    }

    @Test fun planEditedWhileMinimised() {
        val s = workout(start()).bringForward()
        val edited = plan.copy(items = plan.items.filter { it.id != 2L } + PlanItem(9, ex("fahrrad"), 1, 10, 0))
        val w = workout(s, edited)
        assertEquals(listOf(1L, 3L, 4L, 9L), w.ids())
        assertEquals(1L, w.current!!.id)
    }
}
