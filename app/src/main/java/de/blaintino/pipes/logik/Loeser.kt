package de.blaintino.pipes.logik

/**
 * Löst ein Rätsel allein durch Schlussfolgern (ohne Raten).
 *
 * Je Feld wird die Menge der noch möglichen Zustände geführt. Regeln: Nachbarn müssen an ihrer
 * Kante übereinstimmen, nichts zeigt über den Rand (rundum gibt es keinen), es entsteht kein Ring, zwei Farben berühren
 * sich nicht, und keine Teilgruppe ohne Quelle darf sich abschotten.
 * Sind am Ende alle Felder eindeutig, hat das Rätsel genau eine Lösung.
 */
class Loeser(
    private val breite: Int,
    private val hoehe: Int,
    kacheln: IntArray,
    private val quellen: IntArray = intArrayOf(mitte(breite, hoehe)),
    tanks: IntArray? = null,
    private val rund: Boolean = false,
) {
    private val anzahl = breite * hoehe

    // Bit z gesetzt = Zustand z ist für das Feld noch möglich.
    private val moeglich = IntArray(anzahl)

    // Union-Find über alle Leitungen (Feld * 2 + Kanal).
    private val eltern = IntArray(anzahl * 2) { it }
    private val groesse = IntArray(anzahl * 2) { 1 }
    private val farbe = IntArray(anzahl * 2)
    private val hatQuelle = BooleanArray(anzahl * 2)
    private val leitungen = kacheln.sumOf { kanalzahl(it) }

    // Schon als sicher verbucht: Bit 1 = Kante nach Osten, Bit 2 = nach Süden.
    private val verbucht = IntArray(anzahl)
    private val schlange = IntArray(anzahl)
    private val inSchlange = BooleanArray(anzahl)
    private var kopf = 0
    private var laenge = 0
    private var widerspruch = false

    init {
        quellen.forEachIndexed { nummer, q ->
            farbe[q * 2] = 1 shl nummer
            hatQuelle[q * 2] = true
        }
        tanks?.forEachIndexed { i, f -> if (f != 0) farbe[i * 2] = farbe[i * 2] or f }
        for (i in 0 until anzahl) {
            var z = kacheln[i]
            var menge = 0
            repeat(4) {
                menge = menge or (1 shl z)
                z = drehen(z)
            }
            for (r in RICHTUNGEN) {
                if (nachbar(i, r, breite, hoehe, rund) < 0) menge = menge and MIT[r].inv()
            }
            moeglich[i] = menge
            if (menge == 0) widerspruch = true
            einreihen(i)
        }
    }

    /** Wendet alle Regeln an, bis sich nichts mehr ändert. Liefert false bei einem Widerspruch. */
    fun loesen(): Boolean {
        while (!widerspruch) {
            while (laenge > 0 && !widerspruch) bearbeiten(entnehmen())
            if (widerspruch) break
            pruefeZusammenhang()
            if (laenge == 0) break
        }
        return !widerspruch
    }

    fun istEindeutig(i: Int): Boolean = Integer.bitCount(moeglich[i]) == 1

    /** Die Lösung, falls alle Felder feststehen, sonst null. */
    fun loesung(): IntArray? {
        if (widerspruch || (0 until anzahl).any { !istEindeutig(it) }) return null
        return IntArray(anzahl) { Integer.numberOfTrailingZeros(moeglich[it]) }
    }

    private fun einreihen(i: Int) {
        if (inSchlange[i]) return
        inSchlange[i] = true
        schlange[(kopf + laenge) % anzahl] = i
        laenge++
    }

    private fun entnehmen(): Int {
        val i = schlange[kopf]
        kopf = (kopf + 1) % anzahl
        laenge--
        inSchlange[i] = false
        return i
    }

    private fun einschraenken(i: Int, erlaubt: Int) {
        val neu = moeglich[i] and erlaubt
        if (neu == moeglich[i]) return
        moeglich[i] = neu
        if (neu == 0) widerspruch = true else einreihen(i)
    }

    private fun bearbeiten(i: Int) {
        for (r in RICHTUNGEN) {
            val j = nachbar(i, r, breite, hoehe, rund)
            if (j < 0 || widerspruch) continue
            if (moeglich[i] and MIT[r] == 0) {
                einschraenken(j, MIT[gegenueber(r)].inv())
            } else if (moeglich[i] and MIT[r].inv() == 0) {
                einschraenken(j, MIT[gegenueber(r)])
                if (!widerspruch) verbinde(i, j, r)
            }
        }
    }

    /** Die Leitung hinter dem Anschluss [r] oder -1, solange eine Brücke noch unentschieden ist. */
    private fun knoten(i: Int, r: Int): Int {
        val menge = moeglich[i]
        if (menge and BOEGEN == 0) {
            return if (menge and (1 shl BRUECKE_GERADE) != 0) i * 2 + kanalVon(BRUECKE_GERADE, r) else i * 2
        }
        if (Integer.bitCount(menge) != 1) return -1
        return i * 2 + kanalVon(Integer.numberOfTrailingZeros(menge), r)
    }

    private fun verbinde(i: Int, j: Int, r: Int) {
        val feld = if (r == OST || r == SUED) i else j
        val bit = if (r == OST || r == WEST) 1 else 2
        if (verbucht[feld] and bit != 0) return
        val von = knoten(i, r)
        val nach = knoten(j, gegenueber(r))
        if (von < 0 || nach < 0) return // wird nachgeholt, sobald die Brücke feststeht
        verbucht[feld] = verbucht[feld] or bit
        val a = wurzel(von)
        val b = wurzel(nach)
        // Ring, oder zwei Farben bzw. zwei Quellen würden sich verbinden.
        if (a == b || (farbe[a] or farbe[b]) == (TUERKIS or VIOLETT) || (hatQuelle[a] && hatQuelle[b])) {
            widerspruch = true
            return
        }
        val (gross, klein) = if (groesse[a] >= groesse[b]) a to b else b to a
        eltern[klein] = gross
        groesse[gross] += groesse[klein]
        farbe[gross] = farbe[gross] or farbe[klein]
        hatQuelle[gross] = hatQuelle[gross] || hatQuelle[klein]
    }

    private fun wurzel(i: Int): Int {
        var k = i
        while (eltern[k] != k) {
            eltern[k] = eltern[eltern[k]]
            k = eltern[k]
        }
        return k
    }

    /** Verbietet Ringe und Farbkontakt und erzwingt den letzten Ausgang einer Teilgruppe. */
    private fun pruefeZusammenhang() {
        val ausgaenge = IntArray(anzahl * 2)
        val ausgangFeld = IntArray(anzahl * 2)
        val ausgangRichtung = IntArray(anzahl * 2)
        fun merke(wurzel: Int, feld: Int, r: Int) {
            ausgaenge[wurzel]++
            ausgangFeld[wurzel] = feld
            ausgangRichtung[wurzel] = r
        }
        for (i in 0 until anzahl) {
            for (r in intArrayOf(OST, SUED)) {
                val j = nachbar(i, r, breite, hoehe, rund)
                if (j < 0 || moeglich[i] and MIT[r] == 0) continue
                val sicher = moeglich[i] and MIT[r].inv() == 0
                if (sicher && verbucht[i] and (if (r == OST) 1 else 2) != 0) continue
                val von = knoten(i, r)
                val nach = knoten(j, gegenueber(r))
                val a = if (von < 0) -1 else wurzel(von)
                val b = if (nach < 0) -1 else wurzel(nach)
                if (!sicher && a >= 0 && b >= 0 &&
                    (a == b || (farbe[a] or farbe[b]) == (TUERKIS or VIOLETT) || (hatQuelle[a] && hatQuelle[b]))
                ) {
                    einschraenken(i, MIT[r].inv())
                    continue
                }
                // Eine sichere Kante an einer offenen Brücke zählt als Ausgang, ist aber nichts zum Erzwingen.
                if (a >= 0) merke(a, i, r)
                if (b >= 0) merke(b, i, r)
            }
        }
        // Haben sich eben Kanten erledigt, sind die Zählungen erst im nächsten Durchgang gültig.
        if (laenge > 0 || widerspruch) return
        for (i in 0 until anzahl) {
            for (k in 0..1) {
                val w = i * 2 + k
                if (k == 1 && moeglich[i] and BRUECKEN == 0) continue
                if (wurzel(w) != w || !brauchtAusgang(w)) continue
                // Die zweite Leitung einer noch offenen Brücke ist bloß ein Platzhalter.
                if (groesse[w] == 1 && moeglich[i] and BOEGEN != 0 && !istEindeutig(i)) continue
                when (ausgaenge[w]) {
                    0 -> widerspruch = true
                    1 -> einschraenken(ausgangFeld[w], MIT[ausgangRichtung[w]])
                }
            }
        }
    }

    private fun brauchtAusgang(wurzel: Int): Boolean =
        if (quellen.size == 1) groesse[wurzel] < leitungen else !hatQuelle[wurzel]

    private companion object {
        const val BOEGEN = (1 shl BRUECKE_NO) or (1 shl BRUECKE_OS)
        const val BRUECKEN = BOEGEN or (1 shl BRUECKE_GERADE)

        /** MIT[r]: alle Zustände (als Bitmenge), die den Anschluss r haben. */
        val MIT = IntArray(9).also { mit ->
            for (r in RICHTUNGEN) {
                for (z in 1..BRUECKE_OS) if (arme(z) and r != 0) mit[r] = mit[r] or (1 shl z)
            }
        }
    }
}
