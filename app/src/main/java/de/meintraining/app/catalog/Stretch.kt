package de.meintraining.app.catalog

import de.meintraining.app.figure.Motion
import de.meintraining.app.figure.Part
import de.meintraining.app.figure.StretchMotions

/** A stretch for one or more muscles, held still rather than repeated. */
data class Stretch(
    val id: String,
    val name: String,
    /** The muscles that are really lengthened, not merely touched. */
    val muscles: List<Muscle>,
    /** Where it is done, e.g. "Im Stehen an der Wand". */
    val position: String,
    val holdSeconds: Int = 30,
    val rounds: Int = 2,
    /** True when left and right are stretched one after the other. */
    val perSide: Boolean = true,
    val steps: List<String>,
    val breathing: String,
    /** Where she should notice the pull. */
    val feel: String,
    /** What to watch out for, or an easier variant. */
    val tip: String,
    /** Figure parts drawn in the accent colour. */
    val highlight: Set<Part> = muscles.flatMap { it.parts }.toSet(),
) {
    val motion: Motion get() = StretchMotions.all.getValue(id)

    /** "2 Mal je Seite" */
    val roundsText: String get() = "$rounds Mal" + if (perSide) " je Seite" else ""

    /** "30 Sekunden halten · 2 Mal je Seite" */
    val summary: String get() = "$holdSeconds Sekunden halten · $roundsText"
}

/**
 * The stretches shown in the muscle tab. Durations follow the usual advice for older
 * adults: warm muscles, about 30 seconds, a mild pull, no bouncing. Standing and seated
 * versions are preferred, because getting down to the floor is a hurdle in the gym.
 */
object Stretches {

    /** Applies to every stretch, so it is shown with each of them. */
    val rules = listOf(
        "Dehne nur, wenn du warm bist – am besten nach dem Training.",
        "Geh nur so weit, bis es leicht zieht. Es darf nie wehtun.",
        "Bleib ruhig in der Dehnung und wippe nicht.",
    )

    val all: List<Stretch> = listOf(
        Stretch(
            id = "dehnen_brust",
            name = "Brust dehnen an der Wand",
            muscles = listOf(Muscle.BRUST, Muscle.BIZEPS),
            position = "Im Stehen an der Wand",
            steps = listOf(
                "Stell dich seitlich neben eine Wand, etwa eine Armlänge entfernt.",
                "Leg die Hand etwas unter Schulterhöhe an die Wand, ein Stück hinter dir. Der Arm ist fast gestreckt.",
                "Dreh den Oberkörper langsam von der Wand weg, bis es vorne in der Brust leicht zieht.",
                "Halte die Position. Dreh dich langsam zurück und wechsle die Seite.",
            ),
            breathing = "Atme beim Wegdrehen aus. Atme dann ruhig weiter und lass bei jedem Ausatmen die Schulter etwas lockerer werden.",
            feel = "Vorne in der Brust und an der Schulter, oft auch innen am Oberarm.",
            tip = "Zieht es unangenehm in der Schulter, leg die Hand tiefer an die Wand oder dreh dich weniger weit weg.",
        ),
        Stretch(
            id = "dehnen_schulter",
            name = "Arm vor die Brust ziehen",
            muscles = listOf(Muscle.SCHULTERN),
            position = "Im Sitzen oder Stehen",
            steps = listOf(
                "Stell oder setz dich aufrecht hin und lass beide Schultern locker hängen.",
                "Führe einen Arm quer vor der Brust zur anderen Seite.",
                "Fass ihn mit der anderen Hand am Oberarm, knapp über dem Ellenbogen, und zieh ihn sanft zu dir heran.",
                "Halte die Position. Lass langsam los und wechsle den Arm.",
            ),
            breathing = "Atme beim Heranziehen aus. Atme dann ruhig weiter, ohne die Luft anzuhalten.",
            feel = "Außen und hinten an der Schulter.",
            tip = "Zieh nicht am Ellenbogen selbst. Lass die Schulter unten und zieh sie nicht zum Ohr hoch.",
        ),
        Stretch(
            id = "dehnen_trizeps",
            name = "Ellenbogen nach oben ziehen",
            muscles = listOf(Muscle.TRIZEPS),
            position = "Im Sitzen oder Stehen",
            steps = listOf(
                "Heb einen Arm nach oben und beug ihn, sodass die Hand hinter dem Kopf zum Rücken zeigt.",
                "Fass mit der anderen Hand an den Ellenbogen.",
                "Zieh den Ellenbogen sanft nach hinten und zur Mitte.",
                "Halte die Position. Lass langsam los und wechsle den Arm.",
            ),
            breathing = "Atme beim Ziehen aus. Atme dann ruhig in den Bauch weiter.",
            feel = "Hinten am Oberarm.",
            tip = "Kommst du mit der Hand nicht so weit? Dann heb den Arm nur so hoch, wie es geht, und stütz ihn mit der anderen Hand. Bleib dabei aufrecht und mach kein Hohlkreuz.",
        ),
        Stretch(
            id = "dehnen_unterarm",
            name = "Finger zu dir ziehen",
            muscles = listOf(Muscle.UNTERARME),
            position = "Im Sitzen oder Stehen",
            steps = listOf(
                "Streck einen Arm nach vorne.",
                "Zeig mit der Hand ein Stoppzeichen: Die Finger zeigen nach oben, die Handfläche nach vorne.",
                "Zieh die Finger mit der anderen Hand sanft zu dir heran.",
                "Halte die Position. Lass langsam los und wechsle die Hand.",
            ),
            breathing = "Atme beim Heranziehen aus. Atme dann gleichmäßig weiter.",
            feel = "An der Unterseite des Unterarms, bis zum Handgelenk.",
            tip = "Zieh nur ganz leicht. Ist es zu stark, beug den Ellenbogen etwas.",
        ),
        Stretch(
            id = "dehnen_nacken",
            name = "Kopf zur Seite neigen",
            muscles = listOf(Muscle.NACKEN),
            position = "Im Sitzen auf einem Stuhl",
            holdSeconds = 20,
            steps = listOf(
                "Setz dich aufrecht hin. Halte dich mit einer Hand seitlich am Stuhl fest, damit die Schulter unten bleibt.",
                "Neig den Kopf langsam zur anderen Seite, als wolltest du das Ohr zur Schulter bringen.",
                "Schau dabei geradeaus.",
                "Halte die Position. Heb den Kopf langsam wieder und wechsle die Seite.",
            ),
            breathing = "Atme beim Neigen aus. Atme dann ruhig weiter und lass bei jedem Ausatmen die Schulter sinken.",
            feel = "Seitlich am Hals bis zur Schulter.",
            tip = "Zieh nicht mit der Hand am Kopf und lass ihn nicht kreisen. Hör auf, wenn dir schwindelig wird oder es im Arm kribbelt.",
            highlight = setOf(Part.NECK),
        ),
        Stretch(
            id = "dehnen_seite",
            name = "Zur Seite neigen",
            muscles = listOf(Muscle.LAT, Muscle.SEITL_BAUCH),
            position = "Im Sitzen auf einem Stuhl",
            steps = listOf(
                "Setz dich aufrecht hin, beide Füße stehen fest auf dem Boden.",
                "Halte dich mit einer Hand seitlich am Stuhl fest.",
                "Streck den anderen Arm nach oben und neig dich langsam zur Seite, zur haltenden Hand hin.",
                "Halte die Position. Komm langsam wieder hoch und wechsle die Seite.",
            ),
            breathing = "Atme beim Aufrichten ein und beim Neigen aus. Atme dann ruhig weiter. Die gedehnte Seite darf sich dabei weiten.",
            feel = "An der langen Seite, von der Hüfte bis unter die Achsel.",
            tip = "Bleib mit beiden Pobacken auf dem Stuhl und kipp nicht nach vorne. Tut der Arm oben weh, leg die Hand an den Kopf oder auf die Schulter.",
        ),
        Stretch(
            id = "dehnen_ruecken",
            name = "Knie zur Brust ziehen",
            muscles = listOf(Muscle.UNTERER_RUECKEN),
            position = "Im Liegen auf der Matte",
            perSide = false,
            steps = listOf(
                "Leg dich auf den Rücken und stell die Füße auf.",
                "Heb erst das eine, dann das andere Knie an und fass mit den Händen an die Schienbeine.",
                "Zieh beide Knie sanft zur Brust. Kopf und Schultern bleiben liegen.",
                "Halte die Position. Stell die Füße dann einzeln wieder ab.",
            ),
            breathing = "Atme beim Heranziehen aus. Atme dann tief in den Bauch weiter und zieh die Knie nur beim Ausatmen etwas näher.",
            feel = "Im unteren Rücken, manchmal auch im Gesäß.",
            tip = "Leichter geht es mit nur einem Knie. Drücken die Knie, fass hinten an die Oberschenkel. Zu Hause klappt es auch auf dem Bett. Mit einem künstlichen Hüftgelenk, Osteoporose oder nach einem Wirbelbruch frag vorher deine Ärztin oder deinen Arzt.",
        ),
        Stretch(
            id = "dehnen_bauch",
            name = "Sphinx",
            muscles = listOf(Muscle.BAUCH),
            position = "Im Liegen auf der Matte",
            holdSeconds = 20,
            perSide = false,
            steps = listOf(
                "Leg dich auf den Bauch und stütz dich auf die Unterarme.",
                "Schieb den Oberkörper langsam hoch, bis die Ellenbogen unter den Schultern sind.",
                "Das Becken bleibt auf der Matte. Schau nach vorne unten, der Nacken bleibt lang.",
                "Halte die Position und leg dich dann langsam wieder ab.",
            ),
            breathing = "Atme beim Hochkommen aus. Atme dann ruhig in den Bauch, sodass er sich gegen die Matte wölbt.",
            feel = "Vorne am Bauch.",
            tip = "Drückt es im unteren Rücken, schieb die Ellenbogen weiter nach vorne. Ohne Matte: Streck im Stehen beide Arme nach oben und mach dich ganz lang.",
        ),
        Stretch(
            id = "dehnen_gesaess",
            name = "Fuß aufs Knie legen",
            muscles = listOf(Muscle.GESAESS, Muscle.ABDUKTOREN),
            position = "Im Sitzen auf einem Stuhl",
            steps = listOf(
                "Setz dich aufrecht auf einen festen Stuhl.",
                "Leg einen Fuß knapp über dem Knie auf das andere Bein. Das obere Knie sinkt locker zur Seite.",
                "Beug dich mit geradem Rücken langsam nach vorne, bis es im Gesäß zieht.",
                "Halte die Position. Richte dich langsam auf und wechsle das Bein.",
            ),
            breathing = "Atme beim Vorbeugen aus. Atme dann ruhig weiter und lass das Knie bei jedem Ausatmen etwas sinken.",
            feel = "Im Gesäß und außen an der Hüfte des oberen Beins.",
            tip = "Drück das Knie nicht mit Kraft nach unten. Zieht es schon im Sitzen, bleib einfach aufrecht. Mit einem künstlichen Hüftgelenk frag vorher deine Ärztin oder deinen Arzt.",
        ),
        Stretch(
            id = "dehnen_innen",
            name = "Breiter Stand zur Seite",
            muscles = listOf(Muscle.ADDUKTOREN),
            position = "Im Stehen",
            steps = listOf(
                "Stell die Füße weit auseinander. Die Zehen zeigen nach vorne.",
                "Beug ein Knie und verlagere dein Gewicht langsam auf diese Seite. Das andere Bein bleibt gestreckt.",
                "Beide Füße bleiben ganz auf dem Boden, der Oberkörper bleibt aufrecht.",
                "Halte die Position. Komm langsam zur Mitte und wechsle die Seite.",
            ),
            breathing = "Atme beim Verlagern aus. Atme dann ruhig und gleichmäßig weiter.",
            feel = "Innen am Oberschenkel des gestreckten Beins.",
            tip = "Halte dich an einer Stuhllehne oder Stange fest, wenn du unsicher stehst. Das gebeugte Knie zeigt in dieselbe Richtung wie die Zehen.",
        ),
        Stretch(
            id = "dehnen_vorne",
            name = "Ferse zum Po ziehen",
            muscles = listOf(Muscle.QUADRIZEPS),
            position = "Im Stehen an der Wand",
            steps = listOf(
                "Stell dich vor eine Wand und halte dich mit einer Hand gut fest.",
                "Beug ein Knie nach hinten und fass mit der freien Hand den Knöchel.",
                "Zieh die Ferse sanft zum Po. Die Knie bleiben nebeneinander, der Oberkörper bleibt aufrecht.",
                "Halte die Position. Stell den Fuß langsam ab und wechsle das Bein.",
            ),
            breathing = "Atme beim Heranziehen aus. Atme dann ruhig weiter und halte die Luft nicht an.",
            feel = "Vorne am Oberschenkel.",
            tip = "Du stehst auf einem Bein: Halte dich immer fest. Kommst du nicht an den Knöchel, leg ein Handtuch um den Fuß und zieh daran.",
        ),
        Stretch(
            id = "dehnen_hinten",
            name = "Bein ausstrecken im Sitzen",
            muscles = listOf(Muscle.BEINBEUGER),
            position = "Im Sitzen auf einem Stuhl",
            steps = listOf(
                "Setz dich vorne auf die Kante eines festen Stuhls. Ein Fuß steht flach auf dem Boden.",
                "Streck das andere Bein nach vorne. Die Ferse steht auf dem Boden, die Zehen zeigen nach oben.",
                "Leg die Hände auf die Oberschenkel und beug dich aus der Hüfte nach vorne. Der Rücken bleibt gerade.",
                "Halte die Position. Richte dich langsam auf und wechsle das Bein.",
            ),
            breathing = "Atme beim Vorbeugen aus. Atme dann ruhig weiter und lass dich bei jedem Ausatmen etwas tiefer sinken.",
            feel = "Hinten am Oberschenkel des gestreckten Beins, manchmal bis in die Kniekehle.",
            tip = "Drück nicht auf das gestreckte Knie. Zieht es zu stark, beug das Knie ein wenig. Der Stuhl darf nicht wegrutschen.",
        ),
        Stretch(
            id = "dehnen_wade",
            name = "Wade dehnen an der Wand",
            muscles = listOf(Muscle.WADEN),
            position = "Im Stehen an der Wand",
            steps = listOf(
                "Stell dich vor eine Wand und stütz dich mit beiden Händen ab.",
                "Stell einen Fuß weit nach hinten. Beide Füße zeigen zur Wand.",
                "Beug das vordere Knie und schieb die Hüfte zur Wand. Das hintere Bein bleibt gestreckt, die Ferse bleibt am Boden.",
                "Halte die Position. Komm langsam zurück und wechsle das Bein.",
            ),
            breathing = "Atme aus, während du dich zur Wand schiebst. Atme dann ruhig weiter.",
            feel = "In der Wade des hinteren Beins.",
            tip = "Hebt sich die hintere Ferse, stell den Fuß etwas näher zur Wand. Trag feste Schuhe, damit du nicht wegrutschst.",
        ),
    )

    fun get(id: String): Stretch? = all.firstOrNull { it.id == id }

    /** Stretches where the muscle is the main target come first. */
    fun forMuscle(m: Muscle): List<Stretch> = all.filter { m in it.muscles }.sortedBy { it.muscles.indexOf(m) }
}
