package de.blaintino.pipes.logik

/**
 * Löst ein Rätsel allein durch Schlussfolgern (ohne Raten).
 *
 * Je Feld wird die Menge der noch möglichen Ausrichtungen geführt. Regeln:
 * Nachbarn müssen an ihrer Kante übereinstimmen, nichts zeigt über den Rand,
 * es entsteht kein Ring, und keine Teilgruppe darf sich vom Rest abschotten.
 * Sind am Ende alle Felder eindeutig, hat das Rätsel genau eine Lösung.
 */
class Loeser(private val breite: Int, private val hoehe: Int, kacheln: IntArray) {
    private val anzahl = breite * hoehe

    // Bit m gesetzt = Maske m ist für das Feld noch möglich.
    private val moeglich = IntArray(anzahl)
    private val eltern = IntArray(anzahl) { it }
    private val groesse = IntArray(anzahl) { 1 }

    // Schon als sicher verbucht: Bit 1 = Kante nach Osten, Bit 2 = nach Süden.
    private val verbucht = IntArray(anzahl)
    private val schlange = IntArray(anzahl)
    private val inSchlange = BooleanArray(anzahl)
    private var kopf = 0
    private var laenge = 0
    private var widerspruch = false

    init {
        for (i in 0 until anzahl) {
            var m = kacheln[i]
            var menge = 0
            repeat(4) {
                menge = menge or (1 shl m)
                m = drehen(m)
            }
            for (r in RICHTUNGEN) {
                if (nachbar(i, r, breite, hoehe) < 0) menge = menge and MIT[r].inv()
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
            val j = nachbar(i, r, breite, hoehe)
            if (j < 0 || widerspruch) continue
            if (moeglich[i] and MIT[r] == 0) {
                einschraenken(j, MIT[gegenueber(r)].inv())
            } else if (moeglich[i] and MIT[r].inv() == 0) {
                einschraenken(j, MIT[gegenueber(r)])
                if (!widerspruch) verbinde(i, j, r)
            }
        }
    }

    private fun verbinde(i: Int, j: Int, r: Int) {
        val feld = if (r == OST || r == SUED) i else j
        val bit = if (r == OST || r == WEST) 1 else 2
        if (verbucht[feld] and bit != 0) return
        verbucht[feld] = verbucht[feld] or bit
        val a = wurzel(i)
        val b = wurzel(j)
        if (a == b) {
            widerspruch = true // Ring
            return
        }
        val (gross, klein) = if (groesse[a] >= groesse[b]) a to b else b to a
        eltern[klein] = gross
        groesse[gross] += groesse[klein]
    }

    private fun wurzel(i: Int): Int {
        var k = i
        while (eltern[k] != k) {
            eltern[k] = eltern[eltern[k]]
            k = eltern[k]
        }
        return k
    }

    /** Verbietet Ringe und erzwingt den letzten Ausgang einer Teilgruppe. */
    private fun pruefeZusammenhang() {
        val ausgaenge = IntArray(anzahl)
        val ausgangFeld = IntArray(anzahl)
        val ausgangRichtung = IntArray(anzahl)
        for (i in 0 until anzahl) {
            for (r in intArrayOf(OST, SUED)) {
                val j = nachbar(i, r, breite, hoehe)
                if (j < 0) continue
                val offen = moeglich[i] and MIT[r] != 0 && moeglich[i] and MIT[r].inv() != 0
                if (!offen) continue
                val a = wurzel(i)
                val b = wurzel(j)
                if (a == b) {
                    einschraenken(i, MIT[r].inv())
                } else {
                    for (w in intArrayOf(a, b)) {
                        ausgaenge[w]++
                        ausgangFeld[w] = i
                        ausgangRichtung[w] = r
                    }
                }
            }
        }
        // Haben sich eben Kanten erledigt, sind die Zählungen erst im nächsten Durchgang gültig.
        if (laenge > 0 || widerspruch) return
        for (i in 0 until anzahl) {
            // Feststehende, aber noch nicht verbuchte Kanten sind nach bearbeiten() ausgeschlossen.
            if (wurzel(i) != i || groesse[i] == anzahl) continue
            when (ausgaenge[i]) {
                0 -> widerspruch = true
                1 -> einschraenken(ausgangFeld[i], MIT[ausgangRichtung[i]])
            }
        }
    }

    private companion object {
        /** MIT[r]: alle Masken (als Bitmenge), die den Anschluss r haben. */
        val MIT = IntArray(9).also { mit ->
            for (r in RICHTUNGEN) {
                for (m in 0..15) if (m and r != 0) mit[r] = mit[r] or (1 shl m)
            }
        }
    }
}
