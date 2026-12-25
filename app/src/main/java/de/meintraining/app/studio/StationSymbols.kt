package de.meintraining.app.studio

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What a part of a machine is made of; decides its colour. */
enum class Tone { FRAME, PAD, WEIGHT, MAT, LIGHT }

/** One part of a machine seen from above, in metres around the centre of the station. */
sealed interface Mark {
    val tone: Tone

    data class Bar(val x: Float, val y: Float, val w: Float, val d: Float, val radius: Float, override val tone: Tone) : Mark
    data class Disc(val x: Float, val y: Float, val radius: Float, override val tone: Tone) : Mark
    data class Stick(
        val x1: Float, val y1: Float, val x2: Float, val y2: Float,
        val width: Float, override val tone: Tone,
    ) : Mark
}

/**
 * Simple drawings of machines from above. They are written in fractions of the station's
 * size (-0.5 to 0.5), so they fit whatever size the plan gives. The person looks up (-y).
 */
object StationSymbols {

    fun marks(station: Station): List<Mark> = Builder(station.w, station.d).apply { draw(station.kind) }.marks

    private class Builder(val w: Float, val d: Float) {
        val marks = mutableListOf<Mark>()
        private val unit = min(w, d)

        fun bar(x: Float, y: Float, bw: Float, bd: Float, tone: Tone, round: Float = 0.05f) {
            marks += Mark.Bar(x * w, y * d, bw * w, bd * d, min(round * unit, min(bw * w, bd * d) / 2), tone)
        }

        fun disc(x: Float, y: Float, r: Float, tone: Tone) {
            marks += Mark.Disc(x * w, y * d, r * unit, tone)
        }

        fun stick(x1: Float, y1: Float, x2: Float, y2: Float, tone: Tone = Tone.FRAME, width: Float = 0.05f) {
            marks += Mark.Stick(x1 * w, y1 * d, x2 * w, y2 * d, width * unit, tone)
        }

        /** The same stick on the left and on the right. */
        fun sticks(x1: Float, y1: Float, x2: Float, y2: Float, tone: Tone = Tone.FRAME, width: Float = 0.05f) {
            stick(x1, y1, x2, y2, tone, width)
            stick(-x1, y1, -x2, y2, tone, width)
        }

        fun seat(y: Float) {
            bar(0f, y, 0.36f, 0.26f, Tone.PAD, 0.08f)
            bar(0f, y + 0.19f, 0.4f, 0.09f, Tone.PAD, 0.05f)
        }

        fun draw(kind: StationKind) = when (kind) {
            StationKind.LAUFBAND -> {
                bar(0f, 0.07f, 0.66f, 0.8f, Tone.PAD)
                for (i in 0..3) stick(-0.26f, -0.18f + i * 0.17f, 0.26f, -0.18f + i * 0.17f, Tone.WEIGHT, 0.03f)
                sticks(0.41f, -0.4f, 0.41f, 0.05f, width = 0.07f)
                bar(0f, -0.42f, 0.88f, 0.09f, Tone.FRAME)
            }
            StationKind.FAHRRAD -> {
                stick(0f, -0.4f, 0f, 0.35f, width = 0.12f)
                bar(0f, -0.24f, 0.3f, 0.34f, Tone.WEIGHT, 0.15f)
                sticks(0.12f, -0.02f, 0.34f, -0.02f, Tone.FRAME, 0.09f)
                sticks(0f, -0.3f, 0.38f, -0.2f, width = 0.08f)
                bar(0f, 0.24f, 0.36f, 0.22f, Tone.PAD, 0.18f)
            }
            StationKind.CROSSTRAINER -> {
                disc(0f, -0.3f, 0.26f, Tone.WEIGHT)
                sticks(0.2f, -0.3f, 0.2f, 0.42f, width = 0.05f)
                bar(-0.2f, 0.18f, 0.22f, 0.26f, Tone.PAD, 0.08f)
                bar(0.2f, 0.02f, 0.22f, 0.26f, Tone.PAD, 0.08f)
                sticks(0.4f, -0.36f, 0.4f, -0.1f, width = 0.08f)
                stick(-0.4f, -0.36f, 0.4f, -0.36f, width = 0.07f)
            }
            StationKind.STAIRMASTER -> {
                for (i in 0..3) bar(0f, 0.38f - i * 0.18f, 0.62f, 0.15f, if (i % 2 == 0) Tone.PAD else Tone.WEIGHT, 0.02f)
                sticks(0.41f, -0.4f, 0.41f, 0.42f, width = 0.07f)
                bar(0f, -0.38f, 0.88f, 0.12f, Tone.FRAME)
            }
            StationKind.RUDERGERAET -> {
                bar(0f, 0.12f, 0.14f, 0.7f, Tone.FRAME, 0.03f)
                disc(0f, -0.35f, 0.36f, Tone.WEIGHT)
                stick(-0.4f, -0.14f, 0.4f, -0.14f, width = 0.07f)
                sticks(0.24f, -0.06f, 0.24f, 0.02f, Tone.PAD, 0.18f)
                bar(0f, 0.22f, 0.55f, 0.11f, Tone.PAD, 0.12f)
            }
            StationKind.BEINPRESSE -> {
                sticks(0.32f, -0.4f, 0.32f, 0.38f)
                bar(0f, -0.38f, 0.8f, 0.12f, Tone.WEIGHT, 0.03f)
                sticks(0.12f, -0.26f, 0.12f, -0.18f, Tone.FRAME, 0.1f)
                bar(0f, 0.14f, 0.42f, 0.2f, Tone.PAD, 0.08f)
                bar(0f, 0.34f, 0.46f, 0.18f, Tone.PAD, 0.08f)
            }
            StationKind.BEINGERAET -> {
                bar(0.41f, 0.12f, 0.12f, 0.5f, Tone.WEIGHT, 0.02f)
                sticks(0.27f, 0.2f, 0.27f, -0.3f)
                bar(0f, -0.33f, 0.62f, 0.12f, Tone.PAD, 0.06f)
                seat(0.08f)
            }
            StationKind.SPREIZGERAET -> {
                bar(0f, 0.43f, 0.6f, 0.09f, Tone.WEIGHT, 0.02f)
                sticks(0.1f, 0f, 0.32f, -0.36f, width = 0.06f)
                sticks(0.2f, -0.1f, 0.3f, -0.28f, Tone.PAD, 0.12f)
                seat(0.1f)
            }
            StationKind.LIEGEGERAET -> {
                bar(0f, -0.43f, 0.6f, 0.08f, Tone.WEIGHT, 0.02f)
                sticks(0.36f, -0.28f, 0.2f, -0.28f, width = 0.08f)
                sticks(0.3f, 0f, 0.3f, 0.36f)
                bar(0f, -0.05f, 0.42f, 0.62f, Tone.PAD, 0.1f)
                bar(0f, 0.37f, 0.7f, 0.09f, Tone.PAD, 0.06f)
            }
            StationKind.STEHGERAET -> {
                bar(0f, -0.41f, 0.6f, 0.1f, Tone.WEIGHT, 0.02f)
                sticks(0.2f, -0.36f, 0.2f, 0f)
                sticks(0.2f, 0f, 0.2f, 0.12f, Tone.PAD, 0.18f)
                bar(0f, 0.33f, 0.76f, 0.2f, Tone.FRAME, 0.04f)
            }
            StationKind.KICKBACK -> {
                bar(0f, -0.43f, 0.6f, 0.08f, Tone.WEIGHT, 0.02f)
                sticks(0.36f, -0.3f, 0.2f, -0.2f, width = 0.08f)
                bar(0f, -0.12f, 0.46f, 0.32f, Tone.PAD, 0.1f)
                bar(-0.16f, 0.16f, 0.24f, 0.14f, Tone.PAD, 0.06f)
                stick(0.2f, 0f, 0.2f, 0.36f)
                bar(0.18f, 0.38f, 0.36f, 0.08f, Tone.WEIGHT, 0.02f)
            }
            StationKind.SITZGERAET -> {
                bar(0f, 0.42f, 0.6f, 0.1f, Tone.WEIGHT, 0.02f)
                sticks(0.36f, 0.36f, 0.36f, -0.24f, width = 0.06f)
                sticks(0.36f, -0.24f, 0.16f, -0.24f, width = 0.09f)
                seat(0.06f)
            }
            StationKind.ARMGERAET -> {
                bar(0f, 0.42f, 0.5f, 0.1f, Tone.WEIGHT, 0.02f)
                sticks(0.14f, 0.32f, 0.42f, 0.04f, width = 0.06f)
                sticks(0.42f, 0.04f, 0.3f, -0.3f, width = 0.06f)
                sticks(0.3f, -0.3f, 0.3f, -0.2f, Tone.PAD, 0.12f)
                seat(0.04f)
            }
            StationKind.ZUGGERAET -> {
                bar(0f, -0.42f, 0.5f, 0.11f, Tone.WEIGHT, 0.02f)
                stick(0f, -0.36f, 0f, 0.05f)
                bar(0f, 0.02f, 0.56f, 0.09f, Tone.PAD, 0.05f)
                sticks(0f, -0.2f, 0.32f, -0.2f, width = 0.07f)
                sticks(0.32f, -0.2f, 0.42f, -0.12f, width = 0.07f)
                bar(0f, 0.28f, 0.42f, 0.24f, Tone.PAD, 0.1f)
            }
            StationKind.DREHGERAET -> {
                bar(0f, 0.42f, 0.5f, 0.1f, Tone.WEIGHT, 0.02f)
                disc(0f, 0.02f, 0.34f, Tone.WEIGHT)
                disc(0f, 0.02f, 0.22f, Tone.PAD)
                stick(-0.36f, -0.34f, 0.36f, -0.34f, width = 0.08f)
                stick(0f, -0.34f, 0f, -0.2f)
            }
            StationKind.RUECKENBANK -> {
                sticks(0.22f, -0.2f, 0.22f, 0.4f, width = 0.07f)
                bar(-0.2f, -0.18f, 0.32f, 0.24f, Tone.PAD, 0.1f)
                bar(0.2f, -0.18f, 0.32f, 0.24f, Tone.PAD, 0.1f)
                bar(0f, 0.36f, 0.72f, 0.09f, Tone.PAD, 0.05f)
            }
            StationKind.KABELTURM -> {
                stick(-0.38f, -0.25f, 0.38f, -0.25f, width = 0.1f)
                bar(-0.4f, -0.2f, 0.14f, 0.44f, Tone.WEIGHT, 0.02f)
                bar(0.4f, -0.2f, 0.14f, 0.44f, Tone.WEIGHT, 0.02f)
                sticks(0.34f, -0.05f, 0.14f, 0.28f, width = 0.025f)
                disc(-0.14f, 0.3f, 0.07f, Tone.PAD)
                disc(0.14f, 0.3f, 0.07f, Tone.PAD)
            }
            StationKind.BANK -> {
                bar(0f, 0.12f, 0.28f, 0.66f, Tone.PAD, 0.06f)
                stick(-0.46f, -0.24f, 0.46f, -0.24f)
                sticks(0.38f, -0.33f, 0.38f, -0.15f, Tone.WEIGHT, 0.09f)
            }
            StationKind.SITZBANK -> {
                bar(0f, -0.08f, 0.5f, 0.34f, Tone.PAD, 0.08f)
                bar(0f, 0.27f, 0.5f, 0.28f, Tone.PAD, 0.08f)
                sticks(0.42f, -0.14f, 0.42f, 0.02f, Tone.WEIGHT, 0.12f)
            }
            StationKind.HANTELABLAGE -> {
                bar(0f, -0.14f, 0.96f, 0.6f, Tone.LIGHT, 0.04f)
                val n = max(2, (w / 0.4f).roundToInt())
                for (i in 0 until n) {
                    val x = -0.5f + (i + 0.5f) / n
                    stick(x, -0.32f, x, 0.04f, width = 0.05f)
                    bar(x, -0.34f, 0.6f / n, 0.14f, Tone.PAD, 0.04f)
                    bar(x, 0.06f, 0.6f / n, 0.14f, Tone.PAD, 0.04f)
                }
            }
            StationKind.SCHEIBEN -> {
                val n = max(2, (w / 0.6f).roundToInt())
                for (i in 0 until n) {
                    val x = -0.5f + (i + 0.5f) / n
                    disc(x, 0f, 0.3f, if (i % 2 == 0) Tone.PAD else Tone.WEIGHT)
                    disc(x, 0f, 0.07f, Tone.LIGHT)
                }
            }
            StationKind.STUFE -> {
                bar(0f, -0.18f, 0.84f, 0.4f, Tone.PAD, 0.04f)
                bar(0f, 0.22f, 0.84f, 0.3f, Tone.WEIGHT, 0.04f)
            }
            StationKind.MATTEN -> {
                val n = max(1, (w / 1.2f).roundToInt())
                for (i in 0 until n) bar(-0.5f + (i + 0.5f) / n, 0f, 0.72f / n, 0.88f, Tone.MAT, 0.04f)
            }
            StationKind.FREI -> {
                // Two footprints: there is room to stand here.
                bar(-0.03f, 0f, 0.035f, 0.3f, Tone.WEIGHT, 0.2f)
                bar(0.03f, 0f, 0.035f, 0.3f, Tone.WEIGHT, 0.2f)
            }
            StationKind.SONSTIGES -> {
                bar(0f, 0.42f, 0.6f, 0.1f, Tone.WEIGHT, 0.02f)
                seat(0f)
            }
        }
    }
}
