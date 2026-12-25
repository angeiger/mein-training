package de.meintraining.app.catalog

/**
 * Other exercises that train essentially the same thing, for when a machine is occupied.
 * Pure Kotlin on purpose, so it is covered by plain unit tests.
 */
object Alternatives {

    /**
     * Curated lists, best match first: the same main muscle and as similar a movement as
     * possible; something that needs a different machine comes before a sibling that may
     * be next to the occupied one. Machines and safe variants come before the free barbell.
     */
    val curated: Map<String, List<String>> = mapOf(
        // Beine
        "beinpresse" to listOf("kniebeuge", "aufstehen", "ausfallschritt", "beinstrecker"),
        "beinstrecker" to listOf("beinpresse", "kniebeuge", "aufstehen"),
        "beinbeuger_sitzend" to listOf("beinbeuger_liegend", "kreuzheben_kh", "beckenheben"),
        "beinbeuger_liegend" to listOf("beinbeuger_sitzend", "kreuzheben_kh", "beckenheben"),
        "abduktoren" to listOf("beinheben_kabel"),
        "adduktoren" to listOf("beinheran_kabel"),
        "wadenheben" to listOf("wadenheben_stufe"),
        "kickback_maschine" to listOf("beckenheben", "vierfuessler", "kreuzheben_kh"),
        // Brust, Rücken, Schultern, Arme
        "brustpresse" to listOf("butterfly", "wand_liegestuetz"),
        "butterfly" to listOf("brustpresse", "wand_liegestuetz"),
        "butterfly_reverse" to listOf("rudern", "seitheben"),
        "latzug" to listOf("rudern", "kh_rudern"),
        "rudern" to listOf("latzug", "kh_rudern"),
        "schulterpresse" to listOf("schulterdruecken_kh", "seitheben"),
        "bizepsmaschine" to listOf("bizepscurl"),
        // Bauch & Rücken
        "rueckenstrecker" to listOf("hyperextension", "vierfuessler"),
        "bauchmaschine" to listOf("crunch", "plank"),
        "rumpfrotation" to listOf("kettlebell_march"),
        "hyperextension" to listOf("rueckenstrecker", "vierfuessler"),
        // Hanteln & Kabelzug
        "trizeps_kabel" to listOf("trizeps_kh"),
        "beinheben_kabel" to listOf("abduktoren"),
        "beinheran_kabel" to listOf("adduktoren"),
        "trizeps_kh" to listOf("trizeps_kabel"),
        "bizepscurl" to listOf("bizepsmaschine"),
        "seitheben" to listOf("schulterdruecken_kh", "schulterpresse", "butterfly_reverse"),
        "schulterdruecken_kh" to listOf("schulterpresse", "seitheben"),
        "kh_rudern" to listOf("rudern", "latzug"),
        "bankdruecken" to listOf("brustpresse", "butterfly", "wand_liegestuetz"),
        "kreuzheben_kh" to listOf("beinbeuger_liegend", "beinbeuger_sitzend", "beckenheben"),
        "kettlebell_march" to listOf("rumpfrotation", "crunch", "plank"),
        // Ohne Geräte
        "kniebeuge" to listOf("beinpresse", "aufstehen", "ausfallschritt"),
        "ausfallschritt" to listOf("kniebeuge", "aufstehen", "beinpresse"),
        "aufstehen" to listOf("kniebeuge", "beinpresse", "ausfallschritt"),
        "wand_liegestuetz" to listOf("brustpresse", "butterfly"),
        "wadenheben_stufe" to listOf("wadenheben"),
        "crunch" to listOf("bauchmaschine", "plank"),
        "plank" to listOf("crunch", "bauchmaschine"),
        "beckenheben" to listOf("kickback_maschine", "vierfuessler", "kreuzheben_kh"),
        "vierfuessler" to listOf("rueckenstrecker", "hyperextension", "beckenheben"),
        // Ausdauer: nur untereinander
        "fahrrad" to listOf("crosstrainer", "stairmaster", "laufband"),
        "laufband" to listOf("crosstrainer", "stairmaster", "fahrrad"),
        "stairmaster" to listOf("crosstrainer", "laufband", "fahrrad"),
        "crosstrainer" to listOf("stairmaster", "fahrrad", "laufband"),
        "rudergeraet" to listOf("crosstrainer", "fahrrad", "laufband"),
    )

    private const val MAX_FALLBACK = 4

    /** Other exercises that train essentially the same as [exercise], best match first. */
    fun of(exercise: Exercise, all: List<Exercise> = Catalog.exercises): List<Exercise> {
        val ids = if (exercise.custom) null else curated[exercise.id]
        if (ids != null) {
            val byId = all.associateBy { it.id }
            return ids.mapNotNull { byId[it] }
        }
        return guess(exercise, all)
    }

    /** For exercises without a curated list: the most primary muscles in common, same type. */
    private fun guess(exercise: Exercise, all: List<Exercise>): List<Exercise> {
        if (exercise.primary.isEmpty()) return emptyList()
        val cardio = exercise.kind == Kind.CARDIO
        return all
            .filter { it.id != exercise.id && (it.kind == Kind.CARDIO) == cardio }
            .map { it to it.primary.count { m -> m in exercise.primary } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(MAX_FALLBACK)
            .map { it.first }
    }
}
