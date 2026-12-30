package de.blaintino.pipes.logik

import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Erzeugt Rätsel für den Modus "Zwei Farben": ein Wald aus zwei Bäumen mit Brücken und
 * Farbtanks, der so lange umgebaut wird, bis der [Loeser] ihn eindeutig bekommt.
 *
 * Danach wird weiter umgebaut, bis man die Tankfarben zum Lösen braucht: Dass sich die Farben
 * nicht berühren, ergibt sich nämlich schon aus "keine offenen Enden, keine Ringe, alles
 * versorgt" (Drehen ändert die Zahl der Anschlüsse nicht). Farbwissen steckt nur in den Tanks.
 */
object GeneratorZwei {
    /**
     * Die Bausteine eines Rätsels neben den Farbtanks, die immer dabei sind. Jedes neue Rätsel
     * bekommt zwei der drei.
     */
    enum class Bausteine(val bruecken: Boolean, val wechsler: Boolean, val mischer: Boolean) {
        BRUECKE_WECHSLER(true, true, false),
        BRUECKE_MISCHER(true, false, true),
        WECHSLER_MISCHER(false, true, true),
    }

    /** Ein Rätsel mit zufällig gewählten Bausteinen. */
    fun erzeugeGemischt(
        breite: Int,
        hoehe: Int,
        zufall: Random = Random.Default,
        abbrechen: () -> Unit = {},
        rund: Boolean = false,
    ): Spiel {
        // Unter 5×5 passt kein Mischer, dort bliebe von manchen Paaren nur ein Baustein oder keiner.
        val wahl = if (minOf(breite, hoehe) < 5) Bausteine.BRUECKE_WECHSLER else Bausteine.entries.random(zufall)
        return erzeuge(breite, hoehe, zufall, abbrechen, rund, wahl.wechsler, wahl.mischer, wahl.bruecken)
    }

    private const val MAX_RUNDEN = 300
    // Beim Umbauen gehen etwa die Hälfte wieder verloren, übrig bleiben rund 3 %.
    private const val ANTEIL_BRUECKEN = 0.06
    /** Mit Mischern bleiben Brücken oft unentscheidbar, deshalb dann halb so viele. */
    private const val ANTEIL_BRUECKEN_MISCHER = 0.03
    /** Kommt ein Versuch mit Mischern so viele Runden nicht voran, ist ein neuer schneller. */
    private const val GEDULD_MISCHER = 60
    private const val ANTEIL_TANKS = 0.08
    private const val ANTEIL_WECHSLER = 0.06
    private const val HOECHSTENS_MISCHER = 5
    /** Weniger Gold als dieser Anteil der Leitungen wäre kaum zu sehen. */
    private const val MINDESTGOLD = 0.15
    /** Nach so vielen misslungenen Versuchen wird es mit einem Mischer weniger probiert. */
    private const val VERSUCHE_JE_MISCHERZAHL = 300

    /** So viele Felder sollen ohne die Tanks offenbleiben; mehr ist den Zeitaufwand nicht wert. */
    private const val ZIEL_OHNE_TANKS = 0.4
    private const val VERSUCHE_JE_FELD = 12
    /** Mit Wechslern braucht es mehr Versuche, bis man sie zum Lösen braucht. */
    private const val VERSUCHE_JE_FELD_WECHSLER = 40

    /** Wie oft ein vierter Anschluss beim Wachsen verworfen wird: wenige Kreuze, wenig Vorgabe. */
    private const val KREUZE_MEIDEN = 0.9
    private const val MINDESTANTEIL = 0.3

    fun erzeuge(
        breite: Int,
        hoehe: Int,
        zufall: Random = Random.Default,
        abbrechen: () -> Unit = {},
        rund: Boolean = false,
        mitWechslern: Boolean = false,
        mitMischern: Boolean = false,
        mitBruecken: Boolean = true,
    ): Spiel {
        require(breite in MIN_SEITE..MAX_SEITE && hoehe in MIN_SEITE..MAX_SEITE)
        var zahlMischer = if (mitMischern) anzahlMischer(breite, hoehe) else 0
        var fehlschlaege = 0
        while (true) {
            abbrechen()
            if (++fehlschlaege > VERSUCHE_JE_MISCHERZAHL && zahlMischer > 1) {
                zahlMischer--
                fehlschlaege = 0
            }
            val quellen = zufallsQuellen(breite, hoehe, rund, zufall)
            val wald = Wald(breite, hoehe, quellen, zufall, rund)
            if (!wald.wachsen(zahlMischer, mitBruecken)) continue
            if (zahlMischer > 0 && wald.goldAnteil() < MINDESTGOLD) continue
            val zahlWechsler = if (mitWechslern) (breite * hoehe * ANTEIL_WECHSLER).toInt().coerceAtLeast(1) else 0
            wald.wechslerSetzen(zahlWechsler)
            val tanks = IntArray(breite * hoehe)
            var wenigsteUnklar = Int.MAX_VALUE
            var ohneFortschritt = 0
            for (runde in 0 until MAX_RUNDEN) {
                abbrechen()
                wald.goldWechslerEntfernen()
                wald.tanksSetzen(tanks, anzahlTanks(breite * hoehe))
                val loeser = Loeser(breite, hoehe, wald.zustaende, quellen, tanks, rund, wald.art)
                check(loeser.loesen()) { "Ein erzeugtes Rätsel muss lösbar sein" }
                if (loeser.loesung() != null) {
                    // Umbauen kann die Netze verschieben; zu schiefe Rätsel werden verworfen.
                    if (!wald.ausgewogen()) break
                    aufTanksStuetzen(wald, tanks, zahlWechsler, abbrechen)
                    return verdrehen(breite, hoehe, wald.zustaende, tanks, quellen, zufall, rund, wald.art)
                }
                // Manche Stellen an Brücken lassen sich durch Umbauen allein nicht entscheiden:
                // die betroffenen Brücken werden dann zu gewöhnlichen Kacheln.
                if (runde % 20 == 19) {
                    wald.brueckenAufloesen(loeser)
                    wald.wechslerAufloesen(loeser)
                }
                if (zahlMischer > 0) {
                    val unklar = (0 until breite * hoehe).count { !loeser.istEindeutig(it) }
                    if (unklar < wenigsteUnklar) {
                        wenigsteUnklar = unklar
                        ohneFortschritt = 0
                    } else if (++ohneFortschritt > GEDULD_MISCHER) {
                        break
                    }
                }
                wald.umbauen(loeser)
            }
        }
    }

    /**
     * Verschiebt einzelne Kanten und behält jede Änderung, nach der ohne Tanks mindestens so viel
     * offen ist wie vorher und das Rätsel mit Tanks eindeutig bleibt. Mit Wechslern wird gezählt,
     * was ohne das Wissen um ihren Farbtausch offen bleibt; auch sie werden dabei umgesetzt.
     */
    private fun aufTanksStuetzen(wald: Wald, tanks: IntArray, zahlWechsler: Int, abbrechen: () -> Unit) {
        val felder = tanks.size
        fun offenOhneTanks(): Int {
            val loeser = if (zahlWechsler > 0) {
                Loeser(
                    wald.breite, wald.hoehe, wald.zustaende, wald.quellen, tanks, wald.rund,
                    wald.art, wechslerUnbekannt = true,
                )
            } else {
                Loeser(wald.breite, wald.hoehe, wald.zustaende, wald.quellen, rund = wald.rund, art = wald.art)
            }
            loeser.loesen()
            return (0 until felder).count { !loeser.istEindeutig(it) }
        }
        var bestes = offenOhneTanks()
        var versuche = felder * if (zahlWechsler > 0) VERSUCHE_JE_FELD_WECHSLER else VERSUCHE_JE_FELD
        while (bestes < felder * ZIEL_OHNE_TANKS && versuche-- > 0) {
            abbrechen()
            val vorher = wald.zustaende.copyOf()
            val tanksVorher = tanks.copyOf()
            val artVorher = wald.art.copyOf()
            if (zahlWechsler > 0 && wald.zufall.nextInt(4) == 0) {
                if (!wald.wechslerUmsetzen(zahlWechsler)) continue
            } else if (!wald.verschieben()) {
                continue
            }
            wald.goldWechslerEntfernen()
            wald.tanksSetzen(tanks, anzahlTanks(felder))
            val offen = offenOhneTanks()
            val behalten = offen >= bestes && wald.ausgewogen() &&
                Loeser(wald.breite, wald.hoehe, wald.zustaende, wald.quellen, tanks, wald.rund, wald.art).let {
                    it.loesen() && it.loesung() != null
                }
            if (behalten) {
                bestes = offen
            } else {
                vorher.copyInto(wald.zustaende)
                tanksVorher.copyInto(tanks)
                artVorher.copyInto(wald.art)
            }
        }
    }

    private fun anzahlTanks(felder: Int): Int = (felder * ANTEIL_TANKS).toInt().coerceAtLeast(2)

    /** Wenige Mischer, damit jedes goldene Netz groß werden kann. */
    fun anzahlMischer(breite: Int, hoehe: Int): Int =
        if (minOf(breite, hoehe) < 5) 0 else (sqrt((breite * hoehe).toDouble()) / 10).roundToInt().coerceIn(1, HOECHSTENS_MISCHER)

    private fun verdrehen(
        breite: Int,
        hoehe: Int,
        loesung: IntArray,
        tanks: IntArray,
        quellen: IntArray,
        zufall: Random,
        rund: Boolean,
        art: IntArray,
    ): Spiel {
        while (true) {
            val zustaende = IntArray(loesung.size) { i ->
                var z = loesung[i]
                repeat(zufall.nextInt(4)) { z = drehen(z) }
                z
            }
            if (!istGeloest(zustaende, breite, hoehe, quellen, tanks, rund, art)) {
                return Spiel(breite, hoehe, loesung.copyOf(), zustaende, zweiFarben = true, tanks = tanks.copyOf(), rundum = rund, startfelder = quellen, art = art.copyOf())
            }
        }
    }

    /** Die Lösung im Entstehen. */
    private class Wald(
        val breite: Int,
        val hoehe: Int,
        val quellen: IntArray,
        val zufall: Random,
        val rund: Boolean,
    ) {
        private val anzahl = breite * hoehe
        val zustaende = IntArray(anzahl)
        val art = IntArray(anzahl)

        private fun farben() = netz(zustaende, breite, hoehe, quellen, rund, art)

        /** Wechsler, Mischer oder Brücke: wird beim Umbauen nicht angetastet. */
        private fun besonders(i: Int) = istBruecke(zustaende[i]) || art[i] != NORMAL

        /** Jeder Mischer bekommt noch Türkis und Violett, und jede Leitung genau eine Farbe. */
        private fun gueltig(): Boolean =
            art.none { istMischer(it) } || istGeloest(zustaende, breite, hoehe, quellen, null, rund, art)

        /**
         * Ein Wechsler in einem goldenen Netz hat nichts zu tauschen und wird zum gewöhnlichen Rohr.
         * Die Farben bleiben dabei, wie sie sind.
         */
        fun goldWechslerEntfernen() {
            if (art.none { istMischer(it) }) return
            val farben = farben()
            for (i in 0 until anzahl) if (art[i] == WECHSLER && farben[i * KANAELE] == GOLD) art[i] = NORMAL
        }

        /** Führt [aenderung] aus und nimmt sie zurück, wenn dabei ein Mischer leer ausgeht. */
        private inline fun versuchen(aenderung: () -> Unit): Boolean {
            val vorher = zustaende.copyOf()
            val artVorher = art.copyOf()
            aenderung()
            if (gueltig()) return true
            vorher.copyInto(zustaende)
            artVorher.copyInto(art)
            return false
        }

        /** Setzt Wechsler auf Kacheln mit zwei Anschlüssen, bis es [ziel] sind. */
        fun wechslerSetzen(ziel: Int) {
            var da = art.count { it == WECHSLER }
            val farben = farben()
            for (i in (0 until anzahl).shuffled(zufall)) {
                if (da >= ziel) break
                if (besonders(i) || i in quellen || Integer.bitCount(zustaende[i]) != 2) continue
                if (farben[i * KANAELE] == GOLD) continue
                if (versuchen { art[i] = WECHSLER }) da++
            }
        }

        /** Versetzt einen Wechsler an eine andere Stelle; fehlende werden dabei ersetzt. */
        fun wechslerUmsetzen(ziel: Int): Boolean {
            val alt = (0 until anzahl).filter { art[it] == WECHSLER }.randomOrNull(zufall)
            if (alt != null && !versuchen { art[alt] = NORMAL }) return false
            wechslerSetzen(ziel)
            return art.any { it == WECHSLER }
        }

        /** Notausgang wie bei den Brücken: ein unklarer Wechsler wird zur gewöhnlichen Kachel. */
        fun wechslerAufloesen(loeser: Loeser) {
            val unklar = (0 until anzahl).filter { art[it] == WECHSLER && !loeser.istEindeutig(it) }
            unklar.randomOrNull(zufall)?.let { versuchen { art[it] = NORMAL } }
        }

        /**
         * Setzt Mischer und führt zu ihren Eingängen je einen Weg von Türkis und Violett, legt
         * Brücken und lässt dann die Bäume wachsen. False, wenn dabei etwas nicht aufgeht.
         */
        fun wachsen(zahlMischer: Int, mitBruecken: Boolean): Boolean {
            val eltern = IntArray(anzahl * KANAELE) { it }
            val quelle = BooleanArray(anzahl * KANAELE)
            for (q in quellen) quelle[q * KANAELE] = true
            fun wurzel(i: Int): Int {
                var k = i
                while (eltern[k] != k) {
                    eltern[k] = eltern[eltern[k]]
                    k = eltern[k]
                }
                return k
            }
            fun passt(a: Int, b: Int) = wurzel(a) != wurzel(b) && !(quelle[wurzel(a)] && quelle[wurzel(b)])
            fun verbinde(a: Int, b: Int) {
                val x = wurzel(a)
                val y = wurzel(b)
                eltern[x] = y
                quelle[y] = quelle[y] || quelle[x]
            }
            fun kante(i: Int, r: Int, kanal: Int) {
                val j = nachbar(i, r, breite, hoehe, rund)
                zustaende[i] = zustaende[i] or r
                zustaende[j] = zustaende[j] or gegenueber(r)
                verbinde(i * KANAELE + kanal, j * KANAELE)
            }

            /** Zufälliger Weg über freie Felder vom Netz der Quelle [farbe] zum Feld [ziel]. */
            fun wegZu(ziel: Int, farbe: Int): Boolean {
                val netz = wurzel(quellen[farbe] * KANAELE)
                val zurueck = IntArray(anzahl) { -1 }
                val rand = ArrayList<Int>()
                for (i in 0 until anzahl) {
                    if (zustaende[i] != 0 && art[i] == NORMAL && wurzel(i * KANAELE) == netz) rand.add(i)
                    if (zustaende[i] == 0 && i == quellen[farbe]) rand.add(i)
                }
                for (i in rand) zurueck[i] = i
                while (rand.isNotEmpty()) {
                    val k = zufall.nextInt(rand.size)
                    val i = rand[k]
                    rand[k] = rand[rand.lastIndex]
                    rand.removeAt(rand.lastIndex)
                    if (Integer.bitCount(zustaende[i]) >= 3) continue
                    for (r in RICHTUNGEN) {
                        val j = nachbar(i, r, breite, hoehe, rund)
                        if (j < 0 || zurueck[j] >= 0) continue
                        if (j == ziel) {
                            var feld = ziel
                            var davor = i
                            while (true) {
                                kante(davor, RICHTUNGEN.first { nachbar(davor, it, breite, hoehe, rund) == feld }, 0)
                                if (zurueck[davor] == davor) return true
                                feld = davor
                                davor = zurueck[davor]
                            }
                        }
                        // Das Ziel hängt schon am Mischer; alle anderen Felder müssen frei sein.
                        if (zustaende[j] != 0 || j in quellen) continue
                        zurueck[j] = i
                        rand.add(j)
                    }
                }
                return false
            }

            // Die Quellen samt Nachbarschaft, die Mischer samt Nachbarschaft und die Brücken.
            val gesperrt = BooleanArray(anzahl)
            for (q in quellen) sperren(gesperrt, q)
            val mischer = ArrayList<Int>()
            var rest = zahlMischer
            for (i in (0 until anzahl).shuffled(zufall)) {
                if (rest == 0) break
                if (gesperrt[i] || zustaende[i] != 0) continue
                val luecke = RICHTUNGEN[zufall.nextInt(4)]
                val arme = RICHTUNGEN.filter { it != luecke }
                val nachbarn = arme.map { nachbar(i, it, breite, hoehe, rund) }
                if (nachbarn.any { it < 0 || it in quellen || zustaende[it] != 0 }) continue
                art[i] = MISCHER
                zustaende[i] = 15 - luecke
                quelle[i * KANAELE] = true
                for (r in arme) kante(i, r, kanalVon(15 - luecke, r, art[i]))
                sperren(gesperrt, i)
                val eingaenge = (1..2).map { nachbar(i, kanalArme(zustaende[i], it, art[i]), breite, hoehe, rund) }
                val erste = zufall.nextInt(2)
                if (!wegZu(eingaenge[0], erste) || !wegZu(eingaenge[1], 1 - erste)) return false
                mischer.add(i)
                rest--
            }
            if (rest > 0) return false

            var uebrig = if (!mitBruecken || breite < 5 || hoehe < 5) 0 else (anzahl * (if (zahlMischer > 0) ANTEIL_BRUECKEN_MISCHER else ANTEIL_BRUECKEN)).toInt().coerceAtLeast(1)
            // Brücken liegen im Inneren, nicht auf oder direkt neben einer Quelle oder Brücke.
            val innen = (0 until anzahl).filter { i -> RICHTUNGEN.all { nachbar(i, it, breite, hoehe, rund) >= 0 } }
            for (i in innen.shuffled(zufall)) {
                if (uebrig == 0) break
                if (gesperrt[i] || zustaende[i] != 0) continue
                val bruecke = if (zufall.nextBoolean()) {
                    BRUECKE_GERADE
                } else if (zufall.nextBoolean()) {
                    BRUECKE_NO
                } else {
                    BRUECKE_OS
                }
                // Die vier Anschlüsse einer Brücke stehen fest; sie dürfen weder Ring noch Farbkontakt bilden.
                val vorher = eltern.copyOf()
                val vorherQuelle = quelle.copyOf()
                var gut = true
                for (r in RICHTUNGEN) {
                    val j = nachbar(i, r, breite, hoehe, rund)
                    val a = i * KANAELE + kanalVon(bruecke, r)
                    val b = j * KANAELE
                    if (art[j] != NORMAL || !passt(a, b)) {
                        gut = false
                        break
                    }
                    verbinde(a, b)
                }
                if (!gut) {
                    vorher.copyInto(eltern)
                    vorherQuelle.copyInto(quelle)
                    continue
                }
                zustaende[i] = bruecke
                sperren(gesperrt, i)
                uebrig--
            }
            for (i in 0 until anzahl) {
                if (!istBruecke(zustaende[i])) continue
                for (r in RICHTUNGEN) {
                    val j = nachbar(i, r, breite, hoehe, rund)
                    zustaende[j] = zustaende[j] or gegenueber(r)
                }
            }

            // Was schon zusammenhängt, wird gemeinsam eingesammelt.
            val gruppen = (0 until anzahl * KANAELE)
                .filter { it % KANAELE < kanalzahl(zustaende[it / KANAELE], art[it / KANAELE]) }
                .groupBy { wurzel(it) }
            val netze = 2 + mischer.size
            val baum = IntArray(anzahl * KANAELE) { -1 }
            val rand = List(netze) { ArrayList<Pair<Int, Int>>() }
            val groesse = IntArray(netze)
            fun aufnehmen(gruppe: Int, netz: Int) {
                for (knoten in gruppen.getValue(gruppe)) {
                    baum[knoten] = netz
                    groesse[netz]++
                    val i = knoten / KANAELE
                    if (besonders(i)) continue
                    for (r in RICHTUNGEN) {
                        val j = nachbar(i, r, breite, hoehe, rund)
                        if (j >= 0 && !besonders(j)) rand[netz].add(i to r)
                    }
                }
            }
            quellen.forEachIndexed { netz, q -> aufnehmen(wurzel(q * KANAELE), netz) }
            mischer.forEachIndexed { nummer, m -> aufnehmen(wurzel(m * KANAELE), 2 + nummer) }

            // Immer das kleinste Netz wächst. Die goldenen Netze teilen sich einen Anteil, damit
            // Türkis, Violett und Gold ungefähr gleich viel Platz bekommen.
            fun gewicht(netz: Int) = if (netz < 2) groesse[netz] else groesse[netz] * mischer.size
            while (true) {
                var netz = -1
                for (n in 0 until netze) {
                    if (rand[n].isNotEmpty() && (netz < 0 || gewicht(n) < gewicht(netz))) netz = n
                }
                if (netz < 0) break
                val liste = rand[netz]
                val k = zufall.nextInt(liste.size)
                val (i, r) = liste[k]
                liste[k] = liste[liste.lastIndex]
                liste.removeAt(liste.lastIndex)
                val j = nachbar(i, r, breite, hoehe, rund)
                if (baum[j * KANAELE] >= 0) continue
                if (Integer.bitCount(zustaende[i]) == 3 && zufall.nextDouble() < KREUZE_MEIDEN) continue
                zustaende[i] = zustaende[i] or r
                zustaende[j] = zustaende[j] or gegenueber(r)
                aufnehmen(wurzel(j * KANAELE), netz)
            }
            return quellen.all { zustaende[it] != 0 } && (0 until anzahl).all { i ->
                (0 until kanalzahl(zustaende[i], art[i])).all { baum[i * KANAELE + it] >= 0 }
            } && gueltig()
        }

        /** Türkis und Violett ungefähr gleich groß und genug Gold, falls es Mischer gibt. */
        fun ausgewogen(): Boolean {
            val farben = farben()
            val eins = farben.count { it == TUERKIS }
            val zwei = farben.count { it == VIOLETT }
            return minOf(eins, zwei) >= (eins + zwei) * MINDESTANTEIL &&
                (art.none { istMischer(it) } || goldAnteil(farben) >= MINDESTGOLD)
        }

        fun goldAnteil(farben: IntArray = farben()): Double =
            farben.count { it == GOLD }.toDouble() / farben.count { it != 0 }

        private fun sperren(gesperrt: BooleanArray, i: Int) {
            gesperrt[i] = true
            for (r in RICHTUNGEN) nachbar(i, r, breite, hoehe, rund).let { if (it >= 0) gesperrt[it] = true }
        }

        /** Hält [ziel] Farbtanks auf Endstücken; ihre Farbe folgt dem aktuellen Wald. */
        fun tanksSetzen(tanks: IntArray, ziel: Int) {
            val farben = farben()
            fun istEnde(i: Int) = !istBruecke(zustaende[i]) && Integer.bitCount(zustaende[i]) == 1 && i !in quellen
            var gesetzt = 0
            for (i in 0 until anzahl) {
                if (tanks[i] == 0) continue
                tanks[i] = if (istEnde(i)) farben[i * KANAELE] else 0
                if (tanks[i] != 0) gesetzt++
            }
            val frei = (0 until anzahl).filter { tanks[it] == 0 && istEnde(it) }.shuffled(zufall).toMutableList()
            fun setzen(i: Int) {
                tanks[i] = farben[i * KANAELE]
                frei.remove(i)
                gesetzt++
            }
            // Jede Farbe bekommt mindestens einen Tank, sofern sie ein freies Endstück hat.
            for (farbe in intArrayOf(TUERKIS, VIOLETT, GOLD)) {
                if (farbe !in tanks) frei.firstOrNull { farben[it * KANAELE] == farbe }?.let(::setzen)
            }
            while (gesetzt < ziel && frei.isNotEmpty()) setzen(frei.first())
        }

        /**
         * An mehrdeutigen Stellen eine neue Kante einfügen und auf dem Weg zwischen ihren Enden eine
         * andere entfernen. Liegen die Enden in verschiedenen Bäumen, führt der Weg über die Quellen.
         */
        fun umbauen(loeser: Loeser) {
            val unklar = (0 until anzahl).filter { !loeser.istEindeutig(it) && !besonders(it) }
                .shuffled(zufall)
                .toMutableList()
            // Unklare Brücken und Wechsler lassen sich nur über ihre Nachbarn beeinflussen.
            for (i in 0 until anzahl) {
                if (loeser.istEindeutig(i) || !besonders(i)) continue
                // Ein Wechsler kann anders als eine Brücke am Rand liegen.
                unklar.add(RICHTUNGEN.map { nachbar(i, it, breite, hoehe, rund) }.filter { it >= 0 }.random(zufall))
            }
            val benutzt = BooleanArray(anzahl)
            for (i in unklar) {
                if (benutzt[i] || besonders(i)) continue
                val richtungen = RICHTUNGEN.filter { r ->
                    val j = nachbar(i, r, breite, hoehe, rund)
                    j >= 0 && zustaende[i] and r == 0 && !besonders(j)
                }
                if (richtungen.isEmpty()) continue
                val bevorzugt = richtungen.filter { !loeser.istEindeutig(nachbar(i, it, breite, hoehe, rund)) }
                val r = bevorzugt.ifEmpty { richtungen }.random(zufall)
                val j = nachbar(i, r, breite, hoehe, rund)

                // Kanten an besonderen Kacheln bleiben, die gehören fest dazu.
                val weg = weg(i * KANAELE, j * KANAELE).filter { (knoten, richtung) ->
                    darfWeg(knoten / KANAELE, richtung)
                }
                if (weg.isEmpty()) continue
                val unklareKanten = weg.filter { (knoten, _) -> !loeser.istEindeutig(knoten / KANAELE) }
                val (knoten, weiter) = unklareKanten.ifEmpty { weg }.random(zufall)
                val a = knoten / KANAELE
                val b = nachbar(a, weiter, breite, hoehe, rund)

                val gelungen = versuchen {
                    zustaende[i] = zustaende[i] or r
                    zustaende[j] = zustaende[j] or gegenueber(r)
                    zustaende[a] = zustaende[a] and weiter.inv()
                    zustaende[b] = zustaende[b] and gegenueber(weiter).inv()
                }
                if (gelungen) for (f in intArrayOf(i, j, a, b)) benutzt[f] = true
            }
        }

        /**
         * Eine zufällige Kante hinzufügen und eine auf dem Weg zwischen ihren Enden entfernen,
         * ohne ein neues Kreuz zu erzeugen. False, wenn die gewählte Stelle das nicht zulässt.
         */
        fun verschieben(): Boolean {
            val i = zufall.nextInt(anzahl)
            val r = RICHTUNGEN[zufall.nextInt(4)]
            val j = nachbar(i, r, breite, hoehe, rund)
            if (j < 0 || zustaende[i] and r != 0) return false
            if (besonders(i) || besonders(j)) return false
            if (Integer.bitCount(zustaende[i]) == 3 || Integer.bitCount(zustaende[j]) == 3) return false
            val kanten = weg(i * KANAELE, j * KANAELE).filter { (knoten, richtung) -> darfWeg(knoten / KANAELE, richtung) }
            if (kanten.isEmpty()) return false
            val (knoten, weiter) = kanten.random(zufall)
            val a = knoten / KANAELE
            val b = nachbar(a, weiter, breite, hoehe, rund)
            return versuchen {
                zustaende[i] = zustaende[i] or r
                zustaende[j] = zustaende[j] or gegenueber(r)
                zustaende[a] = zustaende[a] and weiter.inv()
                zustaende[b] = zustaende[b] and gegenueber(weiter).inv()
            }
        }

        /** Kanten an Brücken gehören fest dazu; eine Quelle behält mindestens einen Anschluss. */
        private fun darfWeg(a: Int, r: Int): Boolean {
            val b = nachbar(a, r, breite, hoehe, rund)
            return intArrayOf(a, b).none { besonders(it) || (it in quellen && Integer.bitCount(zustaende[it]) == 1) }
        }

        /** Die Kanten (Leitung, Richtung) zwischen zwei Leitungen; alle Netzanfänge gelten als verbunden. */
        private fun weg(von: Int, nach: Int): List<Pair<Int, Int>> {
            // Breitensuche ab dem Ziel: zurueck[k] ist der nächste Knoten Richtung Ziel.
            val zurueck = IntArray(anzahl * KANAELE) { -1 }
            val richtung = IntArray(anzahl * KANAELE)
            val schlange = IntArray(anzahl * KANAELE)
            var kopf = 0
            var ende = 0
            fun weiter(g: Int, k: Int, r: Int) {
                if (zurueck[g] >= 0) return
                zurueck[g] = k
                richtung[g] = r
                schlange[ende++] = g
            }
            val anfaenge = quellen.map { it * KANAELE } +
                (0 until anzahl).filter { istMischer(art[it]) }.map { it * KANAELE }
            zurueck[nach] = nach
            schlange[ende++] = nach
            while (kopf < ende && zurueck[von] < 0) {
                val k = schlange[kopf++]
                val i = k / KANAELE
                val arme = kanalArme(zustaende[i], k % KANAELE, art[i])
                if (art[i] == WECHSLER) weiter(i * KANAELE + 1 - k % KANAELE, k, 0)
                for (r in RICHTUNGEN) {
                    if (arme and r == 0) continue
                    val j = nachbar(i, r, breite, hoehe, rund)
                    weiter(j * KANAELE + kanalVon(zustaende[j], gegenueber(r), art[j]), k, gegenueber(r))
                }
                if (k in anfaenge) for (andere in anfaenge) weiter(andere, k, 0)
            }
            val kanten = ArrayList<Pair<Int, Int>>()
            var k = von
            while (k != nach && zurueck[k] >= 0) {
                if (richtung[k] != 0) kanten.add(k to richtung[k])
                k = zurueck[k]
            }
            return kanten
        }

        /**
         * Notausgang: eine unklare Brücke wird zur gewöhnlichen Kachel. Ihre zwei Leitungen
         * verschmelzen dabei; der entstehende Ring bzw. die Quellenverbindung wird anderswo getrennt.
         */
        fun brueckenAufloesen(loeser: Loeser) {
            val kandidaten = (0 until anzahl).filter { i ->
                istBruecke(zustaende[i]) &&
                    (!loeser.istEindeutig(i) || RICHTUNGEN.any { !loeser.istEindeutig(nachbar(i, it, breite, hoehe, rund)) })
            }
            for (i in kandidaten) {
                // Erst den Weg zwischen den Leitungen suchen, dann die Brücke schließen.
                val weg = weg(i * KANAELE, i * KANAELE + 1)
                val kanten = weg.filter { (knoten, r) ->
                    val a = knoten / KANAELE
                    a != i && nachbar(a, r, breite, hoehe, rund) != i && darfWeg(a, r)
                }
                // Der Reihe nach probieren: Manche Kante ließe einen Mischer leer ausgehen.
                for ((knoten, r) in kanten.shuffled(zufall)) {
                    val a = knoten / KANAELE
                    val b = nachbar(a, r, breite, hoehe, rund)
                    val gelungen = versuchen {
                        zustaende[i] = 15
                        zustaende[a] = zustaende[a] and r.inv()
                        zustaende[b] = zustaende[b] and gegenueber(r).inv()
                    }
                    if (gelungen) break
                }
            }
        }
    }
}
