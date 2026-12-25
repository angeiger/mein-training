package de.meintraining.app.workout

import de.meintraining.app.catalog.Exercise
import de.meintraining.app.catalog.Kind
import de.meintraining.app.data.Plan
import de.meintraining.app.data.PlanItem

/**
 * A running workout: where she is, what is ticked, and how today differs from the plan.
 * The plan itself is never changed by an occupied machine. Everything refers to plan
 * items by id, so the plan can even be edited while the workout is minimised.
 */
data class Session(
    val planId: Long,
    val startedAt: Long,
    /** Last change, to recognise a workout that was forgotten rather than minimised. */
    val touchedAt: Long = startedAt,
    val currentId: Long? = null,
    /** Today's order; null follows the plan until an exercise is moved. */
    val order: List<Long>? = null,
    /** Items put off because the machine was occupied, longest waiting first. */
    val busy: List<Long> = emptyList(),
    /** Item id to the id of the exercise done instead today. */
    val swaps: Map<Long, String> = emptyMap(),
    /** Ticked sets ("itemId:set") and the exercise each one was done with. */
    val done: Map<String, String> = emptyMap(),
    val endedAt: Long? = null,
)

fun setKey(itemId: Long, set: Int) = "$itemId:$set"

/** One entry of today's workout: the planned item, or its substitute. */
data class WorkoutItem(val planned: PlanItem, val substitute: Exercise? = null) {
    val id: Long get() = planned.id
    val exercise: Exercise get() = substitute ?: planned.exercise

    /** What to do now. A substitute keeps the planned sets and rest. */
    val item: PlanItem get() = planned.copy(exercise = exercise, amount = amountFor(exercise))

    /** 15 repetitions stay 15, but do not turn into 15 seconds of holding. */
    fun amountFor(e: Exercise) = if (e.kind == planned.exercise.kind) planned.amount else e.amount

    val setCount: Int get() = if (exercise.kind == Kind.CARDIO) 1 else planned.sets

    fun isComplete(done: Map<String, String>) = (0 until setCount).all { setKey(id, it) in done }
}

/** Everything the screens need to know about the running workout. */
data class Workout(
    val session: Session,
    val planName: String,
    val items: List<WorkoutItem>,
    val exercises: Map<String, Exercise>,
    /** Exercise id to the machine it is done at, as far as the map knows it. */
    val places: Map<String, String> = emptyMap(),
) {
    val done get() = session.done
    val finished get() = session.endedAt != null

    /** Falls back to the first open exercise if the current one was removed from the plan. */
    val index: Int = items.indexOfFirst { it.id == session.currentId }.takeIf { it >= 0 }
        ?: items.indexOfFirst { !it.isComplete(session.done) }.coerceAtLeast(0)

    val current: WorkoutItem? get() = items.getOrNull(index)
    val next: WorkoutItem? get() = items.getOrNull(index + 1)

    fun isComplete(item: WorkoutItem) = item.isComplete(done)
    val allComplete: Boolean get() = items.isNotEmpty() && items.all(::isComplete)

    /**
     * The exercise to do first when the current machine is occupied: the next open one,
     * preferring other machines, and those that were not occupied themselves a moment ago.
     */
    val toBringForward: WorkoutItem?
        get() {
            val occupied = current?.exercise?.id ?: return null
            val place = places[occupied]
            return (items.drop(index + 1) + items.take(index))
                .filterNot { isComplete(it) || it.exercise.id == occupied }
                .minWithOrNull(
                    compareBy({ place != null && places[it.exercise.id] == place }, { session.busy.indexOf(it.id) }),
                )
        }
}

/** Today's items: the plan in today's order, with today's substitutes. */
fun Session.itemsOf(plan: Plan, exercises: Map<String, Exercise>): List<WorkoutItem> {
    val byId = plan.items.associateBy { it.id }
    val ordered = order?.mapNotNull { byId[it] } ?: plan.items
    // Exercises added to the plan in the meantime come last.
    val added = if (order == null) emptyList() else plan.items.filter { it.id !in order }
    return (ordered + added).map { WorkoutItem(it, swaps[it.id]?.let(exercises::get)) }
}

/**
 * Does another exercise first. The occupied one comes straight after it, behind any that
 * have been waiting longer, so none of them is forgotten.
 */
fun Workout.bringForward(): Session {
    val chosen = toBringForward ?: return session
    val occupied = current ?: return session
    val busy = session.busy - setOf(chosen.id, occupied.id) + occupied.id
    val waiting = busy.filter { id -> items.any { it.id == id && !isComplete(it) } }
    fun List<WorkoutItem>.others() = map { it.id }.filter { it != chosen.id && it !in waiting }
    return session.copy(
        order = items.take(index).others() + chosen.id + waiting + items.drop(index).others(),
        busy = busy,
        currentId = chosen.id,
    )
}

/**
 * Exercises to propose instead of the occupied one, best first. When a substitute is
 * occupied as well, the list continues after it. Leaves out what is in the workout anyway.
 */
fun Workout.proposals(alternatives: (Exercise) -> List<Exercise>): List<Exercise> {
    val occupied = current ?: return emptyList()
    val planned = occupied.planned.exercise
    val list = alternatives(planned)
    val at = occupied.substitute?.let { s -> list.indexOfFirst { it.id == s.id } } ?: -1
    val rotated = if (occupied.substitute == null) list else list.drop(at + 1) + planned + list.take(at.coerceAtLeast(0))
    val elsewhere = items.filter { it.id != occupied.id }.map { it.exercise.id }.toSet()
    return rotated.filter { it.id != occupied.exercise.id && it.id !in elsewhere }
}

// Both name the item as current: until then it may only have been the fallback of
// [Workout.index], which would move on as soon as the exercise is complete.

fun Session.swap(item: WorkoutItem, exercise: Exercise): Session = copy(
    currentId = item.id,
    swaps = if (exercise.id == item.planned.exercise.id) swaps - item.id else swaps + (item.id to exercise.id),
    busy = busy - item.id,
)

fun Session.withSet(item: WorkoutItem, set: Int, value: Boolean): Session {
    val key = setKey(item.id, set)
    return copy(
        currentId = item.id,
        done = if (value) done + (key to item.exercise.id) else done - key,
        busy = busy - item.id,
    )
}
