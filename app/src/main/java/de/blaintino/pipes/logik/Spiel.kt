package de.blaintino.pipes.logik

/** Ein Spielstand. Unveränderlich: jede Aktion liefert einen neuen. */
class Spiel(
    val breite: Int,
    val hoehe: Int,
    private val loesung: IntArray,
    private val zustaende: IntArray,
    private val fest: BooleanArray = BooleanArray(breite * hoehe),
    val zuege: Int = 0,
    /** Reine Spielzeit in Millisekunden. */
    val zeit: Long = 0,
    /** Die Lösung wurde angezeigt statt erspielt. */
    val aufgedeckt: Boolean = false,
    val zweiFarben: Boolean = false,
    /** Farbtanks: Sollfarbe je Feld oder 0. */
    private val tanks: IntArray = IntArray(breite * hoehe),
    /** Ohne Rand: links schließt an rechts an und oben an unten. */
    val rundum: Boolean = false,
    /** Die Felder der Quellen: türkis, dann violett. */
    private val startfelder: IntArray = quellen(breite, hoehe, zweiFarben),
    /** Felder, die ein Tipp schon als falsch gezeigt hat. */
    private val gezeigt: Set<Int> = emptySet(),
) {
    /** So viele falsch gedrehte Felder haben Tipps verraten. */
    val tipps: Int get() = gezeigt.size

    val anzahl: Int get() = breite * hoehe
    private val farben = netz(zustaende, breite, hoehe, startfelder, rundum)

    /** Felder, deren Leitungen alle an genau einer Quelle hängen. */
    val anzahlVerbunden: Int = (0 until breite * hoehe).count { i ->
        (0 until kanalzahl(zustaende[i])).all { farben[i * 2 + it] == TUERKIS || farben[i * 2 + it] == VIOLETT }
    }

    /** Die beiden Farben sind miteinander verbunden. */
    val farbkontakt: Boolean = farben.any { it == (TUERKIS or VIOLETT) }
    val geloest: Boolean = istGeloest(zustaende, breite, hoehe, startfelder, tanks, rundum)

    /** Hat der Spieler schon etwas getan, das verloren gehen könnte? */
    val angefangen: Boolean get() = !geloest && (zuege > 0 || fest.any { it })

    fun zustand(i: Int): Int = zustaende[i]
    fun istFest(i: Int): Boolean = fest[i]
    fun istVerbunden(i: Int): Boolean = farbe(i, 0) != 0

    /** Farbe der Leitung: 0, [TUERKIS], [VIOLETT] oder beide. */
    fun farbe(i: Int, kanal: Int): Int = farben[i * 2 + kanal]
    fun tank(i: Int): Int = tanks[i]

    /** Die Farbe der Quelle auf diesem Feld oder 0. */
    fun quellfarbe(i: Int): Int = startfelder.indexOf(i).let { if (it < 0) 0 else 1 shl it }

    fun quellfelder(): IntArray = startfelder.copyOf()

    /**
     * Felder, an denen noch etwas fehlt, in Lesereihenfolge: ohne Wasser, mit offenem Rohrende
     * oder ein Farbtank mit falscher Farbe. Leer genau dann, wenn das Rätsel gelöst ist.
     */
    fun offeneStellen(): List<Int> = (0 until anzahl).filter { i ->
        (0 until kanalzahl(zustaende[i])).any { farbe(i, it) == 0 } ||
            (tanks[i] != 0 && farbe(i, 0) != tanks[i]) ||
            RICHTUNGEN.any { r ->
                if (arme(zustaende[i]) and r == 0) return@any false
                val j = nachbar(i, r, breite, hoehe, rundum)
                j < 0 || arme(zustaende[j]) and gegenueber(r) == 0
            }
    }

    /**
     * Versorgte Felder, die anders stehen als in der (einzigen) Lösung, in Fließrichtung: die den
     * Quellen nächsten zuerst, weil ein früher Fehler alles dahinter mitziehen kann.
     */
    fun falscheStellen(): List<Int> {
        val gesehen = BooleanArray(anzahl * 2)
        val schlange = ArrayDeque<Int>()
        for (q in startfelder) {
            gesehen[q * 2] = true
            schlange.add(q * 2)
        }
        val falsch = LinkedHashSet<Int>()
        while (schlange.isNotEmpty()) {
            val knoten = schlange.removeFirst()
            val i = knoten / 2
            if (zustaende[i] != loesung[i]) falsch.add(i)
            for (r in RICHTUNGEN) {
                if (kanalArme(zustaende[i], knoten % 2) and r == 0) continue
                val j = nachbar(i, r, breite, hoehe, rundum)
                if (j < 0 || arme(zustaende[j]) and gegenueber(r) == 0) continue
                val ziel = j * 2 + kanalVon(zustaende[j], gegenueber(r))
                if (!gesehen[ziel]) {
                    gesehen[ziel] = true
                    schlange.add(ziel)
                }
            }
        }
        return falsch.toList()
    }

    /** Merkt, dass ein Tipp [i] gezeigt hat; jedes Feld zählt nur einmal. */
    fun mitTipp(i: Int): Spiel = if (i in gezeigt) this else kopie(gezeigt = gezeigt + i)

    /** Antippen: 90° im Uhrzeigersinn. Fixierte Felder und gelöste Rätsel bleiben. */
    fun gedreht(i: Int): Spiel {
        if (geloest || fest[i] || zustaende[i] == BRUECKE_GERADE) return this
        val neu = zustaende.copyOf()
        neu[i] = drehen(neu[i])
        return kopie(zustaende = neu, zuege = zuege + 1)
    }

    /** Fixieren bzw. wieder lösen. */
    fun fixierungGewechselt(i: Int): Spiel {
        if (geloest) return this
        val neu = fest.copyOf()
        neu[i] = !neu[i]
        return kopie(fest = neu)
    }

    /** Zeigt die Lösung und hebt alle Fixierungen auf. */
    fun aufgeloest(): Spiel =
        if (geloest) this else kopie(zustaende = loesung.copyOf(), fest = BooleanArray(anzahl), aufgedeckt = true)

    /** Schreibt Spielzeit gut; ein gelöstes Rätsel bleibt stehen. */
    fun mitZeit(dazu: Long): Spiel = if (geloest || dazu <= 0) this else kopie(zeit = zeit + dazu)

    private fun kopie(
        zustaende: IntArray = this.zustaende,
        fest: BooleanArray = this.fest,
        zuege: Int = this.zuege,
        zeit: Long = this.zeit,
        aufgedeckt: Boolean = this.aufgedeckt,
        gezeigt: Set<Int> = this.gezeigt,
    ) = Spiel(breite, hoehe, loesung, zustaende, fest, zuege, zeit, aufgedeckt, zweiFarben, tanks, rundum, startfelder, gezeigt)

    fun speichern(): String = listOfNotNull(
        breite,
        hoehe,
        zuege,
        loesung.ziffern(),
        zustaende.ziffern(),
        fest.joinToString("") { if (it) "1" else "0" },
        zeit,
        if (aufgedeckt) "1" else "0",
        // Ein neunter Teil kennzeichnet "Zwei Farben".
        if (zweiFarben) tanks.ziffern() else null,
        // Von Tipps gezeigte Felder.
        if (gezeigt.isNotEmpty()) TIPPS + gezeigt.joinToString(",") else null,
        // Gewürfelte Quellenplätze; ohne diesen Teil gelten die festen.
        if (zweiFarben) QUELLEN + startfelder.joinToString(",") else null,
        // Ein letzter Teil "R" kennzeichnet "Rundum".
        if (rundum) RUNDUM else null,
    ).joinToString(";")

    companion object {
        private const val RUNDUM = "R"
        private const val QUELLEN = "Q"
        private const val TIPPS = "T"

        /** Liest einen gespeicherten Stand; null, wenn er unbrauchbar ist. */
        fun laden(text: String): Spiel? {
            val alle = text.split(";")
            val rundum = alle.last() == RUNDUM
            val ohneRundum = if (rundum) alle.dropLast(1) else alle
            val gewuerfelt = ohneRundum.last().startsWith(QUELLEN)
            val ohneQuellen = if (gewuerfelt) ohneRundum.dropLast(1) else ohneRundum
            val mitTipps = ohneQuellen.last().startsWith(TIPPS)
            val teile = if (mitTipps) ohneQuellen.dropLast(1) else ohneQuellen
            // Version 1.0.2 speicherte ohne Zeit und "aufgedeckt" (6 Teile).
            if (teile.size != 6 && teile.size !in 8..9 || rundum && teile.size == 6 || gewuerfelt && teile.size != 9) return null
            val zweiFarben = teile.size == 9
            val breite = teile[0].toIntOrNull() ?: return null
            val hoehe = teile[1].toIntOrNull() ?: return null
            val zuege = teile[2].toIntOrNull() ?: return null
            if (breite !in MIN_SEITE..MAX_SEITE || hoehe !in MIN_SEITE..MAX_SEITE || zuege < 0) return null
            val anzahl = breite * hoehe
            val erlaubt = 1..if (zweiFarben) BRUECKE_OS else 15
            val loesung = werte(teile[3], anzahl, erlaubt) ?: return null
            val zustaende = werte(teile[4], anzahl, erlaubt) ?: return null
            if (teile[5].length != anzahl) return null
            val fest = BooleanArray(anzahl) { teile[5][it] == '1' }
            if (teile.size == 6) {
                // Ohne bekannte Zeit gibt es zu einem schon gelösten Rätsel keine Gewinnanzeige.
                val geloest = istGeloest(zustaende, breite, hoehe)
                return Spiel(breite, hoehe, loesung, zustaende, fest, zuege, aufgedeckt = geloest)
            }
            val gezeigt = if (mitTipps) {
                ohneQuellen.last().removePrefix(TIPPS).split(",")
                    .map { feld -> feld.toIntOrNull()?.takeIf { it in 0 until anzahl } ?: return null }
                    .toSet()
            } else {
                emptySet()
            }
            val zeit = teile[6].toLongOrNull()?.takeIf { it >= 0 } ?: return null
            val tanks = if (zweiFarben) {
                werte(teile[8], anzahl, 0..VIOLETT) ?: return null
            } else {
                IntArray(anzahl)
            }
            val startfelder = if (gewuerfelt) {
                val felder = ohneRundum.last().removePrefix(QUELLEN).split(",").map { it.toIntOrNull() ?: return null }
                if (felder.size != 2 || felder[0] == felder[1] || felder.any { it !in 0 until anzahl }) return null
                felder.toIntArray()
            } else {
                quellen(breite, hoehe, zweiFarben)
            }
            return Spiel(breite, hoehe, loesung, zustaende, fest, zuege, zeit, teile[7] == "1", zweiFarben, tanks, rundum, startfelder, gezeigt)
        }

        private fun IntArray.ziffern() = joinToString("") { it.toString(36) }

        private fun werte(text: String, anzahl: Int, erlaubt: IntRange): IntArray? {
            if (text.length != anzahl) return null
            val werte = IntArray(anzahl) { text[it].digitToIntOrNull(36) ?: return null }
            return werte.takeIf { w -> w.all { it in erlaubt } }
        }
    }
}
