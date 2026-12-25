package de.meintraining.app.studio

/** What the map tells her during a workout. The numbers are positions in the workout. */
sealed interface StudioGuide {
    /** Still busy with [current]; [next] is the one after it, null if it is the last. */
    data class Training(val current: Int, val next: Int?) : StudioGuide

    /** [from] is finished: walk to [to]. */
    data class Walk(val from: Int, val to: Int) : StudioGuide

    data object AllDone : StudioGuide

    companion object {
        /** [complete] holds one entry per exercise of the workout, in training order. */
        fun of(complete: List<Boolean>, currentIndex: Int): StudioGuide {
            if (complete.all { it }) return AllDone
            val current = currentIndex.coerceIn(complete.indices)
            // Forward first, then back to exercises she skipped earlier.
            val next = (current + 1 until complete.size).firstOrNull { !complete[it] }
                ?: (0 until current).firstOrNull { !complete[it] }
            return if (complete[current]) Walk(current, next!!) else Training(current, next)
        }
    }
}
