package de.meintraining.app.figure

import de.meintraining.app.figure.Palette.PAD
import de.meintraining.app.figure.Palette.WALL
import kotlin.math.sqrt

/**
 * The movement of every stretch, keyed by stretch id. Pose 0 is the starting position,
 * pose 1 the stretch itself, which is held much longer than the end of an exercise.
 */
object StretchMotions {

    private val TIMING = Timing.PingPong(forwardMs = 2500, backMs = 2000, holdStartMs = 700, holdEndMs = 4000)

    /** Pelvis height when sitting on the chair. */
    private const val SIT = 56f

    /** A little taller than for exercises: stretches are done on straight, not bent, legs. */
    private const val STAND = 96.5f

    private fun stretch(
        camera: Camera,
        side: Int? = null,
        floorX: Float? = 0f,
        props: (Float, Skeleton) -> List<Prim> = { _, _ -> emptyList() },
        pose: (Float) -> Pose,
    ) = Motion(
        camera = camera,
        timing = TIMING,
        captions = "Ausatmen und sanft in die Dehnung" to "Langsam lösen",
        holdCaption = "Halten und ruhig weiteratmen",
        highlightSide = side,
        floorX = floorX,
        pose = pose,
        props = props,
    )

    /** The same plain chair as in "aufstehen"; [x] is the middle of the seat. */
    private fun chair(x: Float): List<Prim> = buildList {
        add(Box(v(x, 43.5, 0), v(44, 5, 44), PAD, bias = -30f))
        add(Box(v(x - 21, 70, 0), v(4, 46, 44), PAD, bias = -30f))
        for (dx in listOf(-19, 19)) for (z in listOf(-19, 19)) {
            add(Props.tube(v(x + dx, 2, z), v(x + dx, 41, z), 4f, bias = -40f))
        }
    }

    /** Wall in front of the person. */
    private fun wall(x: Float) = Box(v(x + 2, 100, 0), v(4, 200, 110), WALL, bias = -50f)

    val all: Map<String, Motion> = buildMap {

        // ---- Oberkörper -----------------------------------------------------------------

        put("dehnen_brust", stretch(
            camera = Camera(80f, 8f), side = L,
            props = { _, _ -> listOf(Box(v(-20, 100, -72), v(110, 200, 4), WALL, bias = -80f)) },
        ) { p ->
            Pose(
                pelvis = v(0, STAND), twist = lerp(0f, -48f, p),
                hands = Limb(v(4, 86, 27), v(-1, -0.2, 0.4)) to Limb(v(-30, 134, -64), v(-0.4, -1, 0)),
                feet = Limb(v(6, Body.ANKLE_H, 12)) to Limb(v(-4, Body.ANKLE_H, -12)),
                footAngle = 0f to 0f,
            )
        })

        put("dehnen_schulter", stretch(camera = Camera(62f, 8f), side = R) { p ->
            val elbow = lerp(v(24, 134, 10), v(20, 138, -2), p)
            val hand = lerp(v(32, 130, -18), v(19, 139, -33), p)
            Pose(
                pelvis = v(0, STAND),
                hands = Limb(hand, via = elbow) to Limb(elbow + v(8, 0, -2), v(0.2, -1, -0.7)),
                feet = pair(v(2, Body.ANKLE_H, 12)),
                footAngle = 0f to 0f,
            )
        })

        // Seated, although it works standing too: the hands are what matters and would be tiny.
        put("dehnen_unterarm", stretch(
            camera = Camera(24f, 8f), side = R,
            props = { p, sk ->
                val hand = sk.hand.first
                chair(-32f) + Cap(hand, hand + fingers(p) * 13f, 7.5f, Palette.BODY, bias = 0.4f)
            },
        ) { p ->
            val palm = v(26, 94, 2)
            Pose(
                pelvis = v(-28, SIT),
                hands = Limb(palm) to Limb(palm + fingers(p) * 13f + v(5, 1, -2), v(0, -1, -0.6)),
                feet = pair(v(16, Body.ANKLE_H, 13)),
                footAngle = 0f to 0f,
            )
        })

        put("dehnen_trizeps", stretch(camera = Camera(72f, 8f), side = R, props = { _, _ -> chair(-32f) }) { p ->
            // Behind the head, so the helping forearm does not pass through it.
            val elbow = v(-28, SIT) + lerp(v(8, 73, 26), v(-9, 75, 14), p)
            Pose(
                pelvis = v(-28, SIT),
                hands = Limb(v(-43, 103, 7), via = elbow) to Limb(elbow + v(-5, 2, -4), v(-0.4, 0.8, -1)),
                feet = pair(v(16, Body.ANKLE_H, 13)),
                footAngle = 0f to 0f,
            )
        })

        put("dehnen_nacken", stretch(camera = Camera(66f, 8f), props = { _, _ -> chair(-32f) }) { p ->
            Pose(
                pelvis = v(-28, SIT), headRoll = lerp(0f, -34f, p),
                hands = Limb(v(-26, 47, 25), v(-0.4, 0, 1)) to Limb(v(4, 62, -13), v(-0.4, -0.3, -1)),
                feet = pair(v(16, Body.ANKLE_H, 13)),
                footAngle = 0f to 0f,
            )
        })

        put("dehnen_seite", stretch(camera = Camera(66f, 8f), props = { _, _ -> chair(-32f) }) { p ->
            val pelvis = v(-28, SIT)
            val roll = lerp(0f, -26f, p)
            val f = torsoFrame(0f, roll = roll)
            val shoulder = pelvis + f.up * (Body.TORSO - Body.SHOULDER_DROP) + f.right * Body.SHOULDER_HALF
            // Past the ear rather than straight up, so the arm continues the curve.
            val reach = rotate(f.up, V3.FWD, lerp(0f, -22f, p))
            Pose(
                pelvis = pelvis, roll = roll, headRoll = lerp(0f, -8f, p),
                hands = Limb(shoulder + reach * 57f, v(0, 0.3, 1)) to Limb(v(-26, 47, -25), v(-0.4, 0, -1)),
                feet = pair(v(16, Body.ANKLE_H, 13)),
                footAngle = 0f to 0f,
            )
        })

        // ---- Auf der Matte --------------------------------------------------------------

        put("dehnen_ruecken", stretch(
            camera = Camera(24f, 16f), props = { _, _ -> listOf(Props.mat(-14f)) },
        ) { p ->
            val hip = v(0, 13)
            val knee = hip + dirXY(lerp(88f, 130f, p)) * Body.THIGH
            val ankle = knee + dirXY(lerp(-20f, -8f, p)) * Body.SHIN
            val shin = lerp(knee, ankle, 0.3f) + v(1, 8)
            Pose(
                pelvis = hip, pitch = -90f,
                hands = pair(shin.copy(z = 11f), v(0, -0.6, 1)),
                feet = pair(ankle.copy(z = 9f), via = knee.copy(z = 10f)),
                footFlex = -25f,
            )
        })

        put("dehnen_bauch", stretch(
            camera = Camera(24f, 14f), props = { _, _ -> listOf(Props.mat(-14f)) },
        ) { p ->
            val pelvis = v(-10, 13)
            val pitch = lerp(80f, 61f, p)
            // The elbows stay on the mat and slide in under the shoulders as she comes up.
            val shoulder = Body.shoulder(pelvis, pitch, R)
            val drop = shoulder.y - 7f
            val out = sqrt((Body.UPPER_ARM * Body.UPPER_ARM - drop * drop).coerceAtLeast(0f))
            val elbow = v(shoulder.x + out * 0.88f, 7, shoulder.z + out * 0.47f)
            Pose(
                pelvis = pelvis, pitch = pitch, headPitch = lerp(0f, -22f, p),
                hands = pair(elbow + v(30, 0, -7), via = elbow),
                feet = pair(v(-98, 8, 11), v(0, -1, 0)),
                footAngle = 180f to 180f,
            )
        })

        // ---- Beine ----------------------------------------------------------------------

        put("dehnen_gesaess", stretch(camera = Camera(32f, 20f), side = R, props = { _, _ -> chair(-32f) }) { p ->
            val pelvis = v(-28, SIT)
            Pose(
                pelvis = pelvis, pitch = lerp(0f, 28f, p),
                hands = Limb(v(8, 70, 26), v(-0.3, 0, 1)) to Limb(v(8, 72, -9), v(-0.2, -0.2, -1)),
                feet = Limb(v(9, 66, -13), via = v(10, 62, 31)) to Limb(v(16, Body.ANKLE_H, -12)),
                footAngle = 20f to 0f,
            )
        })

        put("dehnen_innen", stretch(camera = Camera(72f, 8f), side = R) { p ->
            val pelvis = lerp(v(0, 90, 0), v(-4, 76, -22), p)
            Pose(
                pelvis = pelvis, pitch = lerp(0f, 8f, p),
                hands = Limb(pelvis + v(6, 12, 15), v(-0.5, 0, 1)) to Limb(pelvis + v(6, 12, -15), v(-0.5, 0, -1)),
                feet = Limb(v(0, Body.ANKLE_H, 42)) to Limb(v(0, Body.ANKLE_H, -42), v(1, 0, -0.5)),
                footAngle = 0f to 0f,
            )
        })

        put("dehnen_vorne", stretch(
            camera = Camera(20f, 8f), side = R, props = { _, _ -> listOf(wall(48f)) },
        ) { p ->
            val pelvis = v(0, STAND)
            val knee = pelvis + dirXY(-93f) * Body.THIGH
            val ankle = (knee + dirXY(lerp(262f, 118f, p)) * Body.SHIN).copy(z = 11f)
            // The foot comes up first, then the hand takes hold of it.
            val grab = ease(p / 0.75f)
            Pose(
                pelvis = pelvis,
                hands = Limb(lerp(v(2, 84, 25), ankle + v(0, 2, 3), grab), v(-1, 0, 0.5)) to
                    Limb(v(44, 130, -20), v(-0.2, -1, -0.3)),
                feet = Limb(ankle, via = knee.copy(z = 10f)) to Limb(v(0, Body.ANKLE_H, -9)),
                footAngle = lerp(0f, 150f, p) to 0f,
            )
        })

        put("dehnen_hinten", stretch(camera = Camera(24f, 10f), side = R, props = { _, _ -> chair(-32f) }) { p ->
            val pelvis = v(-20, SIT)
            Pose(
                pelvis = pelvis, pitch = lerp(2f, 34f, p), headPitch = lerp(0f, -8f, p),
                hands = Limb(lerp(v(4, 58, 13), v(16, 52, 13), p), v(-0.6, -0.3, 0.8)) to
                    Limb(lerp(v(6, 65, -13), v(18, 65, -13), p), v(-0.6, -0.3, -0.8)),
                feet = Limb(v(54, 9, 13), v(0, 1, 0)) to Limb(v(20, Body.ANKLE_H, -13)),
                footAngle = 72f to 0f,
            )
        })

        put("dehnen_wade", stretch(
            camera = Camera(20f, 8f), side = R, floorX = -10f, props = { _, _ -> listOf(wall(44f)) },
        ) { p ->
            Pose(
                pelvis = lerp(v(-20, 88), v(-11.8, 83.5f), p), pitch = lerp(10f, 16f, p),
                hands = pair(v(40, 130, 19), v(-0.2, -1, 0.4)),
                feet = Limb(v(-58, Body.ANKLE_H, 11)) to Limb(v(6, Body.ANKLE_H, -11)),
                footAngle = 0f to 0f,
            )
        })
    }

    /** Fingers of the stretched hand: from pointing up to being pulled back a little. */
    private fun fingers(p: Float) = dirXY(lerp(60f, 112f, p))
}
