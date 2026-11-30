package com.chrada.guitar

internal data class Lesson(
    val title: String,
    val titlePl: String,
    val instruction: String,
    val instructionPl: String,
    val tempo: Int,
    val exercises: List<List<Cue>>,
    val technique: Int = 0
)

internal data class Cue(val eighth: Int, val notes: Set<TabNote>)
private fun cue(eighth: Int, vararg notes: Pair<Int, Int>) =
    Cue(eighth, notes.map { (string, fret) -> TabNote(string, fret) }.toSet())

internal val Lessons = listOf(
    Lesson("Read the open strings", "Czytanie pustych strun",
        "The six tab lines run from the highest string at the top to the lowest at the bottom. A zero means open. Play each indicated string once and let it ring until you move to the next.",
        "Sześć linii tabulatury odpowiada strunom od najwyższej u góry do najniższej u dołu. Zero oznacza pustą strunę. Zagraj każdą wskazaną strunę raz i pozwól jej wybrzmieć.",
        66, listOf(
            listOf(cue(0,0 to 0), cue(2,1 to 0), cue(4,2 to 0), cue(6,3 to 0), cue(8,4 to 0), cue(10,5 to 0)),
            listOf(cue(0,5 to 0), cue(2,3 to 0), cue(4,1 to 0), cue(6,4 to 0), cue(8,2 to 0), cue(10,0 to 0))
        )),
    Lesson("First-position fretting", "Gra w pierwszej pozycji",
        "On a physical guitar, put your fingertip just behind the fret wire and press only enough for a clear attack. Play frets 1, 2, 3 and 4 with the index, middle, ring and little fingers. Keep the thumb behind the neck for the descending pattern.",
        "Na gitarze połóż opuszek tuż za metalowym progiem. Dociskaj tylko na tyle, by dźwięk był czysty. Progi 1–4 graj kolejno palcem wskazującym, środkowym, serdecznym i małym. Przy schodzeniu zostaw kciuk za gryfem.",
        62, listOf(
            listOf(cue(0,5 to 0), cue(2,5 to 1), cue(4,5 to 2), cue(6,5 to 3), cue(8,5 to 4), cue(10,5 to 2)),
            listOf(cue(0,4 to 4), cue(2,4 to 3), cue(4,4 to 2), cue(6,4 to 1), cue(8,4 to 0), cue(10,4 to 2))
        )),
    Lesson("Skip a string cleanly", "Przeskoki między strunami",
        "The first phrase alternates low E and G. The second reverses the leap between D and high E. On a physical instrument, move the pick clear of the intervening strings. On the virtual fretboard, lift between notes to avoid strumming those strings.",
        "Pierwsza fraza przeplata niskie E i G. Druga odwraca skok między D i wysokim E. Na gitarze przenoś kostkę nad strunami pośrednimi. Na wirtualnym gryfie odrywaj palec między dźwiękami.",
        68, listOf(
            listOf(cue(0,0 to 0), cue(2,3 to 0), cue(4,0 to 3), cue(6,3 to 2), cue(8,0 to 0), cue(10,3 to 0)),
            listOf(cue(0,5 to 0), cue(2,2 to 2), cue(4,5 to 3), cue(6,2 to 0), cue(8,5 to 1), cue(10,2 to 2))
        )),
    Lesson("Steady eighth notes", "Równe ósemki",
        "Count ‘one and two and’ while the click marks the numbered beats. Keep the open-string notes equally spaced, then try the fretted phrase. On a physical guitar, use downstrokes on numbers and upstrokes on ‘and’.",
        "Licz „raz i dwa i”, podczas gdy metronom zaznacza pełne uderzenia. Graj puste struny w równych odstępach, a następnie zagraj frazę z progami. Na gitarze graj w dół na liczbach i w górę na „i”.",
        76, listOf(
            List(8) { cue(it, (if (it < 4) 2 else 3) to 0) },
            listOf(cue(0,3 to 0), cue(1,3 to 2), cue(2,4 to 0), cue(3,4 to 1),
                cue(4,4 to 3), cue(5,4 to 1), cue(6,4 to 0), cue(7,3 to 2))
        )),
    Lesson("E minor arpeggio", "Arpeggio e-moll",
        "Fret A and D at the second fret. The resulting chord contains E, G and B. Pick the chord one note at a time. In the second exercise, keep the fretted fingers in place as you return from the treble strings.",
        "Dociśnij struny A i D na drugim progu. Akord zawiera dźwięki E, G i H. Zagraj je po kolei. W drugim ćwiczeniu zostaw palce na progach podczas powrotu z wysokich strun.",
        74, listOf(
            listOf(cue(0,0 to 0), cue(1,1 to 2), cue(2,2 to 2), cue(3,3 to 0), cue(4,4 to 0), cue(5,5 to 0)),
            listOf(cue(0,0 to 0), cue(2,5 to 0), cue(3,4 to 0), cue(4,3 to 0), cue(5,2 to 2), cue(6,1 to 2))
        )),
    Lesson("Three-note chord changes", "Zmiany akordów trójdźwiękowych",
        "Play the G, B and high E strings together. C major uses 0–1–0 and G major uses 0–0–3 on those strings. The open G is common to both shapes. Keep that pitch in mind while the notes around it move.",
        "Zagraj jednocześnie struny G, H i wysokie E. C-dur ma układ 0–1–0, a G-dur 0–0–3 na tych strunach. Pusta struna G jest wspólna dla obu chwytów. Wsłuchaj się w nią podczas zmian.",
        58, listOf(
            listOf(cue(0,3 to 0,4 to 1,5 to 0), cue(4,3 to 0,4 to 0,5 to 3),
                cue(8,3 to 0,4 to 1,5 to 0), cue(12,3 to 0,4 to 0,5 to 3)),
            listOf(cue(0,3 to 0,4 to 0,5 to 3), cue(2,3 to 0), cue(4,3 to 0,4 to 1,5 to 0),
                cue(6,4 to 1), cue(8,3 to 0,4 to 0,5 to 3))
        )),
    Lesson("Move a power chord", "Przenoszenie power chordów",
        "A root and perfect fifth make a power chord. Play A at low E fret 5 with E at A fret 7. Move both fingers two frets toward the nut for G5. Use only the marked strings so the harmony stays open.",
        "Pryma i kwinta czysta tworzą power chord. Zagraj A na piątym progu niskiej struny E oraz E na siódmym progu struny A. Przesuń oba palce dwa progi w stronę siodełka, by uzyskać G5. Graj tylko oznaczone struny.",
        70, listOf(
            listOf(cue(0,0 to 5,1 to 7), cue(4,0 to 3,1 to 5), cue(8,0 to 1,1 to 3), cue(12,0 to 3,1 to 5)),
            listOf(cue(0,0 to 0,1 to 2), cue(2,0 to 0), cue(4,0 to 3,1 to 5), cue(6,0 to 5,1 to 7),
                cue(8,0 to 0,1 to 2))
        )),
    Lesson("E minor pentatonic", "Pentatonika e-moll",
        "E, G, A, B and D are the five notes of E minor pentatonic. The first phrase climbs from low E to the next E. The answer starts high and comes to rest on E at the second fret of the D string.",
        "E, G, A, H i D to pięć dźwięków pentatoniki e-moll. Pierwsza fraza biegnie od niskiego E do kolejnej oktawy. Odpowiedź zaczyna się wysoko i kończy na E na drugim progu struny D.",
        82, listOf(
            listOf(cue(0,0 to 0), cue(1,0 to 3), cue(2,1 to 0), cue(3,1 to 2), cue(4,2 to 0), cue(6,2 to 2)),
            listOf(cue(0,5 to 3), cue(1,5 to 0), cue(2,4 to 3), cue(3,4 to 0), cue(4,3 to 2),
                cue(5,3 to 0), cue(6,2 to 2))
        )),
    Lesson("Offbeat accents", "Akcenty na słabej części taktu",
        "Play after the click where the tab shows an offbeat. Count the silent subdivisions as carefully as the sounded ones. In the second phrase, the long gap after the second attack makes it easy to rush the last offbeat.",
        "Graj po kliknięciu metronomu tam, gdzie tabulatura pokazuje słabą część taktu. Licz również ciche podziały. W drugiej frazie długa przerwa po drugim dźwięku sprzyja pośpieszeniu ostatniego wejścia.",
        85, listOf(
            listOf(cue(1,1 to 0), cue(3,2 to 2), cue(5,3 to 2), cue(7,2 to 2), cue(8,1 to 0)),
            listOf(cue(0,3 to 0), cue(3,3 to 2), cue(7,4 to 0), cue(9,4 to 3), cue(10,4 to 0))
        )),
    Lesson("Pedal note and melody", "Dźwięk pedałowy i melodia",
        "Repeat open low E between changing treble notes. Give the bass its own pulse and hear the higher line as a separate voice. For the second phrase put the bass and melody together on the strong beats.",
        "Powtarzaj pustą niską strunę E między zmieniającymi się wysokimi dźwiękami. Zachowaj niezależny puls basu i słuchaj górnej linii jak osobnego głosu. W drugiej frazie łącz bas i melodię na mocnych uderzeniach.",
        78, listOf(
            listOf(cue(0,0 to 0), cue(1,4 to 0), cue(2,0 to 0), cue(3,4 to 3), cue(4,0 to 0),
                cue(5,5 to 0), cue(6,0 to 0), cue(7,5 to 3)),
            listOf(cue(0,0 to 0,5 to 3), cue(1,5 to 0), cue(2,0 to 0,4 to 3), cue(3,4 to 0),
                cue(4,0 to 0,3 to 2), cue(6,0 to 0,3 to 0))
        )),
    Lesson("Position shift", "Zmiana pozycji",
        "Start with the index finger at fret 2. After the gap, move the entire hand so that the index starts at fret 5. Listen for the same two-fret interval in each position. The second exercise combines the shift with a string change.",
        "Zacznij z palcem wskazującym na drugim progu. Po przerwie przesuń całą dłoń, tak by wskazujący zaczął na piątym. Posłuchaj tego samego interwału dwóch progów w obu pozycjach. Drugie ćwiczenie łączy przesunięcie ze zmianą struny.",
        67, listOf(
            listOf(cue(0,4 to 2), cue(2,4 to 4), cue(6,4 to 5), cue(8,4 to 7), cue(10,4 to 5)),
            listOf(cue(0,3 to 2), cue(1,3 to 4), cue(4,4 to 5), cue(5,4 to 7), cue(8,5 to 5), cue(10,5 to 7))
        )),
    Lesson("Resolve a blues phrase", "Zakończenie frazy bluesowej",
        "B-flat is the blue note between A and B in E blues. Pass through it briefly, then resolve the tension. In the first phrase the D string carries that move. In the second, the A string carries it and the final low E anchors the phrase.",
        "B jest blue note pomiędzy A a H w bluesie w E. Zagraj ten dźwięk krótko i przejdź do rozwiązania. W pierwszej frazie zagrasz go na strunie D, w drugiej na A, po czym zakończysz niskim E.",
        74, listOf(
            listOf(cue(0,2 to 7), cue(1,2 to 8), cue(2,2 to 9), cue(4,3 to 7), cue(6,2 to 2)),
            listOf(cue(0,1 to 0), cue(1,1 to 1), cue(2,1 to 2), cue(3,2 to 0), cue(4,2 to 2),
                cue(6,1 to 2), cue(8,0 to 0))
        )),
    Lesson("Palm-muted pulse", "Puls z tłumieniem dłonią",
        "On a physical guitar, rest the outer edge of the picking hand near the bridge so the pitch stays clear but decays quickly. Compare the shorter sound on the virtual fretboard. Keep the low notes even when the riff moves up a string.",
        "Na gitarze oprzyj zewnętrzną krawędź dłoni przy mostku. Dźwięk ma zachować wysokość, ale szybko wygasnąć. Porównaj krótkie brzmienie wirtualnego gryfu. Utrzymaj równe niskie dźwięki także po zmianie struny.",
        84, listOf(
            listOf(cue(0,0 to 0), cue(1,0 to 0), cue(2,0 to 3), cue(3,0 to 0), cue(4,0 to 5), cue(6,0 to 3)),
            listOf(cue(0,1 to 0), cue(1,1 to 0), cue(2,2 to 2), cue(3,1 to 0), cue(4,2 to 3), cue(5,2 to 2), cue(6,1 to 0))
        ), technique = 1),
    Lesson("Hammer into the next note", "Hammer-on na następny próg",
        "Pick the lower note then hammer onto the higher fret with the next finger. Listen for an even second note with less pick attack. On the virtual fretboard, keep the finger down and glide to the marked fret as the second note is due.",
        "Zagraj niższy dźwięk kostką, a następnie uderz palcem w wyższy próg. Drugi dźwięk ma być równy i bez ponownego ataku kostki. Na wirtualnym gryfie nie odrywaj palca i przejdź na wskazany próg w odpowiednim momencie.",
        73, listOf(
            listOf(cue(0,3 to 0), cue(1,3 to 2), cue(4,4 to 0), cue(5,4 to 3), cue(8,5 to 0), cue(9,5 to 2)),
            listOf(cue(0,4 to 1), cue(1,4 to 3), cue(4,4 to 3), cue(5,4 to 5), cue(8,4 to 5), cue(9,4 to 8))
        ), technique = 3),
    Lesson("Pull off to a held note", "Pull-off do przytrzymanego dźwięku",
        "Fret both notes before picking the higher one. Release the upper finger with a small sideways motion so the lower note sounds. Keep the lower finger still. On the virtual fretboard move from the higher fret to the lower fret without lifting.",
        "Dociśnij oba progi przed zagraniem wyższego dźwięku. Zsuń górny palec lekko w bok, by zabrzmiał niższy dźwięk. Dolny palec pozostaw nieruchomo. Na wirtualnym gryfie przejdź z wyższego progu na niższy bez odrywania palca.",
        71, listOf(
            listOf(cue(0,5 to 3), cue(1,5 to 0), cue(4,4 to 3), cue(5,4 to 0), cue(8,3 to 2), cue(9,3 to 0)),
            listOf(cue(0,5 to 7), cue(1,5 to 5), cue(4,5 to 5), cue(5,5 to 3),
                cue(8,4 to 5), cue(9,4 to 3), cue(12,4 to 0))
        ), technique = 3),
    Lesson("Slide between positions", "Ślizg między pozycjami",
        "Keep pressure on the string while shifting the fretting finger. The end of the slide should land in time. The virtual slide begins from the last sounding pitch as you move to an adjacent fret. Practice controlled ascents and descents before adding leaps.",
        "Nie zmniejszaj nacisku podczas przesuwania palca. Koniec ślizgu powinien wypaść w rytmie. Wirtualny ślizg zaczyna się od ostatniego dźwięku po przejściu na sąsiedni próg. Najpierw ćwicz kontrolowane ślizgi w górę i w dół.",
        62, listOf(
            listOf(cue(0,3 to 4), cue(2,3 to 5), cue(4,4 to 4), cue(6,4 to 5), cue(8,4 to 6), cue(10,4 to 7)),
            listOf(cue(0,5 to 9), cue(2,5 to 8), cue(4,5 to 7), cue(6,4 to 8), cue(8,4 to 7), cue(10,4 to 6))
        ), technique = 2),
    Lesson("Hear a whole-step bend", "Całotonowe podciągnięcie",
        "A whole-step bend raises the pitch by two frets. The virtual bend rises automatically after the attack. On a physical guitar, first sound the target two frets higher, then bend the lower note to match that pitch. Leave space to hear the arrival.",
        "Podciągnięcie o cały ton podnosi dźwięk o dwa progi. Wirtualny dźwięk wznosi się automatycznie po ataku. Na gitarze najpierw zagraj dźwięk docelowy dwa progi wyżej, a potem podciągnij niższy dźwięk do tej wysokości. Zostaw czas, by usłyszeć dojście.",
        61, listOf(
            listOf(cue(0,3 to 2), cue(4,3 to 4), cue(8,3 to 7), cue(12,3 to 4)),
            listOf(cue(0,4 to 3), cue(4,4 to 5), cue(8,5 to 3), cue(12,5 to 5))
        ), technique = 4),
    Lesson("Delay the vibrato", "Wibrato po ataku",
        "Attack the note clearly before introducing vibrato. Keep each note held through the gap and listen as the pitch oscillation grows. On a physical guitar, use a regular motion and return to the original pitch on each cycle.",
        "Zacznij dźwięk czystym atakiem przed wprowadzeniem wibrata. Trzymaj dźwięk przez przerwę i posłuchaj, jak narasta kołysanie wysokości. Na gitarze poruszaj palcem regularnie i w każdym cyklu wracaj do pierwotnej wysokości.",
        57, listOf(
            listOf(cue(0,5 to 0), cue(4,5 to 3), cue(8,5 to 7), cue(12,5 to 3)),
            listOf(cue(0,3 to 2), cue(4,4 to 3), cue(8,5 to 2), cue(12,4 to 0), cue(16,3 to 2))
        ), technique = 5),
    Lesson("Hear the Dorian sixth", "Seksta skali doryckiej",
        "D Dorian uses B natural over a D minor sound. Compare the B on open B with B-flat at G fret 3. In the second phrase, place B in the middle and settle on D at the end to hear the modal color without a chord change.",
        "W doryckiej od D dźwięk H brzmi na tle d-moll. Porównaj pustą strunę H z dźwiękiem B na trzecim progu struny G. W drugiej frazie umieść H w środku i zakończ na D, by usłyszeć tryb bez zmiany akordu.",
        77, listOf(
            listOf(cue(0,2 to 0), cue(2,2 to 3), cue(4,3 to 2), cue(6,3 to 3), cue(8,4 to 0), cue(10,4 to 3)),
            listOf(cue(0,4 to 3), cue(1,4 to 1), cue(2,4 to 0), cue(3,3 to 2), cue(4,2 to 3), cue(6,2 to 0))
        )),
    Lesson("Alternate the bass under an A chord", "Naprzemienny bas pod akordem A",
        "The thumb alternates open A and fretted E on the D string. Place the upper D-string E on the third beat when playing physically. In the second exercise use the stronger bass to mark each pair of notes and keep the upper voices lighter.",
        "Kciuk gra naprzemiennie pustą strunę A oraz E na strunie D. W pierwszym ćwiczeniu umieść to E na trzecim uderzeniu. W drugim zaznacz mocniejszym basem każdą parę nut, grając górne głosy lżej.",
        69, listOf(
            listOf(cue(0,1 to 0), cue(1,3 to 2), cue(2,4 to 2), cue(3,5 to 0), cue(4,2 to 2),
                cue(5,4 to 2), cue(6,3 to 2), cue(7,5 to 0)),
            listOf(cue(0,1 to 0,5 to 0), cue(1,4 to 2), cue(2,2 to 2,3 to 2), cue(3,4 to 2),
                cue(4,1 to 0,4 to 2), cue(5,5 to 0), cue(6,2 to 2,4 to 2))
        ))
)

internal fun lessonTab(phrase: List<Cue>): String {
    val labels = listOf("E", "A", "D", "G", "B", "e")
    val rows = Array(6) { CharArray((phrase.last().eighth + 1) * 3) { '-' } }
    for (cue in phrase) for (note in cue.notes) {
        note.fret.toString().forEachIndexed { index, character -> rows[note.string][cue.eighth * 3 + index] = character }
    }
    return rows.indices.reversed().joinToString("\n") { "${labels[it]}|${rows[it].concatToString()}|" }
}

internal data class ExerciseResult(val correct: Int, val total: Int, val extra: Int) {
    val score: Int get() = (100 * (correct - extra).coerceAtLeast(0)) / total
}

internal class ExerciseSession(private val phrase: List<Cue>, val millisPerEighth: Double) {
    private val hits = mutableSetOf<Pair<Int, TabNote>>()
    private var extra = 0

    fun attempt(note: TabNote, elapsed: Long) {
        val target = phrase.minBy { kotlin.math.abs(it.eighth * millisPerEighth - elapsed) }
        if (kotlin.math.abs(target.eighth * millisPerEighth - elapsed) <= millisPerEighth * 0.43 &&
            note in target.notes && hits.add(target.eighth to note)) return
        extra++
    }

    fun result() = ExerciseResult(hits.size, phrase.sumOf { it.notes.size }, extra)
}
