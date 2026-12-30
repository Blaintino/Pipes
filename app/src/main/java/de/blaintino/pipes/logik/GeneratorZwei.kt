package de.blaintino.pipes.logik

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

    private const val MAX_RUNDEN = 300
    // Beim Umbauen gehen etwa die Hälfte wieder verloren, übrig bleiben rund 3 %.
    private const val ANTEIL_BRUECKEN = 0.06
    private const val ANTEIL_TANKS = 0.08
    private const val ANTEIL_WECHSLER = 0.06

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
    ): Spiel {
        require(breite in MIN_SEITE..MAX_SEITE && hoehe in MIN_SEITE..MAX_SEITE)
        while (true) {
            abbrechen()
            val quellen = zufallsQuellen(breite, hoehe, rund, zufall)
            val wald = Wald(breite, hoehe, quellen, zufall, rund)
            if (!wald.wachsen()) continue
            val zahlWechsler = if (mitWechslern) (breite * hoehe * ANTEIL_WECHSLER).toInt().coerceAtLeast(1) else 0
            wald.wechslerSetzen(zahlWechsler)
            val tanks = IntArray(breite * hoehe)
            for (runde in 0 until MAX_RUNDEN) {
                abbrechen()
                wald.tanksSetzen(tanks, anzahlTanks(breite * hoehe))
                val loeser = Loeser(breite, hoehe, wald.zustaende, quellen, tanks, rund, wald.wechsler)
                check(loeser.loesen()) { "Ein erzeugtes Rätsel muss lösbar sein" }
                if (loeser.loesung() != null) {
                    // Umbauen kann die Netze verschieben; zu schiefe Rätsel werden verworfen.
                    if (wald.kleinererAnteil() < MINDESTANTEIL) break
                    aufTanksStuetzen(wald, tanks, zahlWechsler, abbrechen)
                    return verdrehen(breite, hoehe, wald.zustaende, tanks, quellen, zufall, rund, wald.wechsler)
                }
                // Manche Stellen an Brücken lassen sich durch Umbauen allein nicht entscheiden:
                // die betroffenen Brücken werden dann zu gewöhnlichen Kacheln.
                if (runde % 20 == 19) {
                    wald.brueckenAufloesen(loeser)
                    wald.wechslerAufloesen(loeser)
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
                    wald.wechsler, wechslerUnbekannt = true,
                )
            } else {
                Loeser(wald.breite, wald.hoehe, wald.zustaende, wald.quellen, rund = wald.rund)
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
            val wechslerVorher = wald.wechsler.copyOf()
            if (zahlWechsler > 0 && wald.zufall.nextInt(4) == 0) {
                if (!wald.wechslerUmsetzen(zahlWechsler)) continue
            } else if (!wald.verschieben()) {
                continue
            }
            wald.tanksSetzen(tanks, anzahlTanks(felder))
            val offen = offenOhneTanks()
            val behalten = offen >= bestes && wald.kleinererAnteil() >= MINDESTANTEIL &&
                Loeser(wald.breite, wald.hoehe, wald.zustaende, wald.quellen, tanks, wald.rund, wald.wechsler).let {
                    it.loesen() && it.loesung() != null
                }
            if (behalten) {
                bestes = offen
            } else {
                vorher.copyInto(wald.zustaende)
                tanksVorher.copyInto(tanks)
                wechslerVorher.copyInto(wald.wechsler)
            }
        }
    }

    private fun anzahlTanks(felder: Int): Int = (felder * ANTEIL_TANKS).toInt().coerceAtLeast(2)

    private fun verdrehen(
        breite: Int,
        hoehe: Int,
        loesung: IntArray,
        tanks: IntArray,
        quellen: IntArray,
        zufall: Random,
        rund: Boolean,
        wechsler: BooleanArray,
    ): Spiel {
        while (true) {
            val zustaende = IntArray(loesung.size) { i ->
                var z = loesung[i]
                repeat(zufall.nextInt(4)) { z = drehen(z) }
                z
            }
            if (!istGeloest(zustaende, breite, hoehe, quellen, tanks, rund, wechsler)) {
                return Spiel(breite, hoehe, loesung.copyOf(), zustaende, zweiFarben = true, tanks = tanks.copyOf(), rundum = rund, startfelder = quellen, wechsler = wechsler.copyOf())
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
        val wechsler = BooleanArray(anzahl)

        private fun farben() = netz(zustaende, breite, hoehe, quellen, rund, wechsler)

        /** Ein Wechsler oder eine Brücke: wird beim Umbauen nicht angetastet. */
        private fun besonders(i: Int) = istBruecke(zustaende[i]) || wechsler[i]

        /** Setzt Wechsler auf Kacheln mit zwei Anschlüssen, bis es [ziel] sind. */
        fun wechslerSetzen(ziel: Int) {
            var da = wechsler.count { it }
            for (i in (0 until anzahl).shuffled(zufall)) {
                if (da >= ziel) break
                if (wechsler[i] || besonders(i) || i in quellen || Integer.bitCount(zustaende[i]) != 2) continue
                wechsler[i] = true
                da++
            }
        }

        /** Versetzt einen Wechsler an eine andere Stelle. */
        fun wechslerUmsetzen(ziel: Int): Boolean {
            val alt = (0 until anzahl).filter { wechsler[it] }.randomOrNull(zufall) ?: return false
            wechsler[alt] = false
            wechslerSetzen(ziel)
            return true
        }

        /** Notausgang wie bei den Brücken: ein unklarer Wechsler wird zur gewöhnlichen Kachel. */
        fun wechslerAufloesen(loeser: Loeser) {
            val unklar = (0 until anzahl).filter { wechsler[it] && !loeser.istEindeutig(it) }
            unklar.randomOrNull(zufall)?.let { wechsler[it] = false }
        }

        /** Legt Brücken und lässt dann zwei Bäume wachsen. False, wenn dabei etwas übrig bleibt. */
        fun wachsen(): Boolean {
            val eltern = IntArray(anzahl * 2) { it }
            val quelle = BooleanArray(anzahl * 2)
            for (q in quellen) quelle[q * 2] = true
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

            // Brücken liegen im Inneren, nicht auf oder direkt neben einer Quelle oder Brücke.
            val gesperrt = BooleanArray(anzahl)
            for (q in quellen) sperren(gesperrt, q)
            val innen = (0 until anzahl).filter { i -> RICHTUNGEN.all { nachbar(i, it, breite, hoehe, rund) >= 0 } }
            var uebrig = if (breite < 5 || hoehe < 5) 0 else (anzahl * ANTEIL_BRUECKEN).toInt().coerceAtLeast(1)
            for (i in innen.shuffled(zufall)) {
                if (uebrig == 0) break
                if (gesperrt[i]) continue
                val art = if (zufall.nextBoolean()) {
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
                    val a = i * 2 + kanalVon(art, r)
                    val b = nachbar(i, r, breite, hoehe, rund) * 2
                    if (!passt(a, b)) {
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
                zustaende[i] = art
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

            // Was durch Brücken schon zusammenhängt, wird gemeinsam eingesammelt.
            val gruppen = (0 until anzahl * 2)
                .filter { it % 2 == 0 || istBruecke(zustaende[it / 2]) }
                .groupBy { wurzel(it) }
            val baum = IntArray(anzahl * 2) { -1 }
            val rand = List(2) { ArrayList<Pair<Int, Int>>() }
            val groesse = IntArray(2)
            fun aufnehmen(gruppe: Int, farbe: Int) {
                for (knoten in gruppen.getValue(gruppe)) {
                    baum[knoten] = farbe
                    groesse[farbe]++
                    val i = knoten / 2
                    if (istBruecke(zustaende[i])) continue
                    for (r in RICHTUNGEN) {
                        val j = nachbar(i, r, breite, hoehe, rund)
                        if (j >= 0 && !istBruecke(zustaende[j])) rand[farbe].add(i to r)
                    }
                }
            }
            quellen.forEachIndexed { farbe, q -> aufnehmen(wurzel(q * 2), farbe) }

            // Immer das kleinere Netz wächst, damit beide etwa gleich groß werden.
            while (rand[0].isNotEmpty() || rand[1].isNotEmpty()) {
                val farbe = if (rand[1].isEmpty() || (rand[0].isNotEmpty() && groesse[0] <= groesse[1])) 0 else 1
                val liste = rand[farbe]
                val k = zufall.nextInt(liste.size)
                val (i, r) = liste[k]
                liste[k] = liste[liste.lastIndex]
                liste.removeAt(liste.lastIndex)
                val j = nachbar(i, r, breite, hoehe, rund)
                if (baum[j * 2] >= 0) continue
                if (Integer.bitCount(zustaende[i]) == 3 && zufall.nextDouble() < KREUZE_MEIDEN) continue
                zustaende[i] = zustaende[i] or r
                zustaende[j] = zustaende[j] or gegenueber(r)
                aufnehmen(wurzel(j * 2), farbe)
            }
            return quellen.all { zustaende[it] != 0 } && (0 until anzahl).all { i ->
                (0 until kanalzahl(zustaende[i])).all { baum[i * 2 + it] >= 0 }
            }
        }

        /** Anteil der kleineren Farbe an allen Leitungen. */
        fun kleinererAnteil(): Double {
            val farben = farben()
            val eins = farben.count { it == TUERKIS }
            val zwei = farben.count { it == VIOLETT }
            return minOf(eins, zwei).toDouble() / (eins + zwei)
        }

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
                tanks[i] = if (istEnde(i)) farben[i * 2] else 0
                if (tanks[i] != 0) gesetzt++
            }
            val frei = (0 until anzahl).filter { tanks[it] == 0 && istEnde(it) }.shuffled(zufall).toMutableList()
            fun setzen(i: Int) {
                tanks[i] = farben[i * 2]
                frei.remove(i)
                gesetzt++
            }
            // Jede Farbe bekommt mindestens einen Tank, sofern sie ein freies Endstück hat.
            for (farbe in intArrayOf(TUERKIS, VIOLETT)) {
                if (farbe !in tanks) frei.firstOrNull { farben[it * 2] == farbe }?.let(::setzen)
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

                // Kanten an Brücken bleiben, die gehören fest dazu.
                val weg = weg(i * 2, j * 2).filter { (knoten, richtung) ->
                    darfWeg(knoten / 2, richtung)
                }
                if (weg.isEmpty()) continue
                val unklareKanten = weg.filter { (knoten, _) -> !loeser.istEindeutig(knoten / 2) }
                val (knoten, weiter) = unklareKanten.ifEmpty { weg }.random(zufall)
                val a = knoten / 2
                val b = nachbar(a, weiter, breite, hoehe, rund)

                zustaende[i] = zustaende[i] or r
                zustaende[j] = zustaende[j] or gegenueber(r)
                zustaende[a] = zustaende[a] and weiter.inv()
                zustaende[b] = zustaende[b] and gegenueber(weiter).inv()
                for (f in intArrayOf(i, j, a, b)) benutzt[f] = true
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
            val kanten = weg(i * 2, j * 2).filter { (knoten, richtung) -> darfWeg(knoten / 2, richtung) }
            if (kanten.isEmpty()) return false
            val (knoten, weiter) = kanten.random(zufall)
            val a = knoten / 2
            val b = nachbar(a, weiter, breite, hoehe, rund)
            zustaende[i] = zustaende[i] or r
            zustaende[j] = zustaende[j] or gegenueber(r)
            zustaende[a] = zustaende[a] and weiter.inv()
            zustaende[b] = zustaende[b] and gegenueber(weiter).inv()
            return true
        }

        /** Kanten an Brücken gehören fest dazu; eine Quelle behält mindestens einen Anschluss. */
        private fun darfWeg(a: Int, r: Int): Boolean {
            val b = nachbar(a, r, breite, hoehe, rund)
            return intArrayOf(a, b).none { besonders(it) || (it in quellen && Integer.bitCount(zustaende[it]) == 1) }
        }

        /** Die Kanten (Leitung, Richtung) zwischen zwei Leitungen; die Quellen gelten als verbunden. */
        private fun weg(von: Int, nach: Int): List<Pair<Int, Int>> {
            // Breitensuche ab dem Ziel: zurueck[k] ist der nächste Knoten Richtung Ziel.
            val zurueck = IntArray(anzahl * 2) { -1 }
            val richtung = IntArray(anzahl * 2)
            val schlange = IntArray(anzahl * 2)
            var kopf = 0
            var ende = 0
            zurueck[nach] = nach
            schlange[ende++] = nach
            while (kopf < ende && zurueck[von] < 0) {
                val k = schlange[kopf++]
                val i = k / 2
                val arme = kanalArme(zustaende[i], k % 2, wechsler[i])
                if (wechsler[i] && zurueck[k xor 1] < 0) {
                    zurueck[k xor 1] = k
                    schlange[ende++] = k xor 1
                }
                for (r in RICHTUNGEN) {
                    if (arme and r == 0) continue
                    val j = nachbar(i, r, breite, hoehe, rund)
                    val g = j * 2 + kanalVon(zustaende[j], gegenueber(r), wechsler[j])
                    if (zurueck[g] < 0) {
                        zurueck[g] = k
                        richtung[g] = gegenueber(r)
                        schlange[ende++] = g
                    }
                }
                val q = quellen.indexOfFirst { it * 2 == k }
                if (q >= 0) {
                    val andere = quellen[1 - q] * 2
                    if (zurueck[andere] < 0) {
                        zurueck[andere] = k
                        schlange[ende++] = andere
                    }
                }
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
                val weg = weg(i * 2, i * 2 + 1)
                val kanten = weg.filter { (knoten, r) ->
                    knoten / 2 != i && nachbar(knoten / 2, r, breite, hoehe, rund) != i && darfWeg(knoten / 2, r)
                }
                if (kanten.isEmpty()) continue
                val (knoten, r) = kanten.random(zufall)
                val a = knoten / 2
                val b = nachbar(a, r, breite, hoehe, rund)
                zustaende[i] = 15
                zustaende[a] = zustaende[a] and r.inv()
                zustaende[b] = zustaende[b] and gegenueber(r).inv()
            }
        }
    }
}
