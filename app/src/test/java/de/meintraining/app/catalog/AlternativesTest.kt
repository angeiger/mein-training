package de.meintraining.app.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlternativesTest {

    private val all = Catalog.exercises

    @Test
    fun everyCuratedIdExists() {
        val ids = all.map { it.id }.toSet()
        for ((key, list) in Alternatives.curated) {
            assertTrue("unknown key $key", key in ids)
            for (id in list) assertTrue("$key lists unknown $id", id in ids)
        }
    }

    @Test
    fun everyBuiltInHasAlternatives() {
        for (e in all) assertTrue("${e.id} has none", Alternatives.of(e).isNotEmpty())
    }

    @Test
    fun noSelfNoDuplicates() {
        for (e in all) {
            val ids = Alternatives.of(e).map { it.id }
            assertTrue("${e.id} lists itself", e.id !in ids)
            assertEquals("${e.id} has duplicates", ids.size, ids.toSet().size)
        }
    }

    @Test
    fun firstAlternativeSharesAPrimaryMuscle() {
        for (e in all) {
            val first = Alternatives.of(e).first()
            assertTrue("${e.id} -> ${first.id}", e.primary.any { it in first.primary })
        }
    }

    @Test
    fun cardioAndStrengthAreNeverMixed() {
        for (e in all) for (a in Alternatives.of(e)) {
            assertEquals("${e.id} -> ${a.id}", e.kind == Kind.CARDIO, a.kind == Kind.CARDIO)
        }
    }

    @Test
    fun everyCatalogExerciseHasAMotion() {
        for (e in all) assertNotNull("${e.id} has no motion", e.motion)
    }

    @Test
    fun exampleLists() {
        fun ids(id: String) = Alternatives.of(Catalog.get(id)!!).map { it.id }
        assertEquals(listOf("beinbeuger_liegend", "kreuzheben_kh", "beckenheben"), ids("beinbeuger_sitzend"))
        assertEquals("beinheben_kabel", ids("abduktoren").first())
        assertEquals("trizeps_kh", ids("trizeps_kabel").first())
        assertTrue("bankdruecken" != ids("brustpresse").first())
    }

    private fun custom(id: String, kind: Kind, vararg m: Muscle) = Exercise(
        id = id, name = id, category = Category.EIGENE, kind = kind,
        primary = m.toList(), custom = true,
    )

    @Test
    fun customFallbackUsesMostSharedMuscles() {
        val mine = custom("eigene-1", Kind.REPS, Muscle.QUADRIZEPS, Muscle.GESAESS)
        val alts = Alternatives.of(mine, all + mine)
        assertTrue(alts.isNotEmpty() && alts.size <= 4)
        assertTrue(alts.none { it.id == mine.id || it.kind == Kind.CARDIO })
        val shared = alts.map { a -> a.primary.count { it in mine.primary } }
        assertEquals(shared.sortedDescending(), shared)
        assertEquals(2, shared.first())
    }

    @Test
    fun customCardioOnlyGetsCardio() {
        val mine = custom("eigene-2", Kind.CARDIO, Muscle.QUADRIZEPS)
        val alts = Alternatives.of(mine, all + mine)
        assertTrue(alts.isNotEmpty())
        assertTrue(alts.all { it.kind == Kind.CARDIO })
    }

    @Test
    fun customWithoutMusclesGetsNothing() {
        val mine = custom("eigene-3", Kind.REPS)
        assertTrue(Alternatives.of(mine, all + mine).isEmpty())
    }
}
