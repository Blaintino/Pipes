package de.blaintino.pipes.logik

import kotlin.random.Random

/** Kleinste und größte Kantenlänge. */
const val MIN_SEITE = 3
const val MAX_SEITE = 50

/**
 * Erzeugt Rätsel mit genau einer Lösung: zufälliger Spannbaum ab der Mitte, dann
 * werden alle Stellen, die der [Loeser] nicht eindeutig bekommt, umgebaut.
 */
object Generator {

    /** Obergrenze für Umbaurunden, danach wird ein neuer Baum begonnen. */
    private const val MAX_RUNDEN = 300

    fun erzeuge(
        breite: Int,
        hoehe: Int,
        zufall: Random = Random.Default,
        abbrechen: () -> Unit = {},
        rund: Boolean = false,
    ): Spiel {
        require(breite in MIN_SEITE..MAX_SEITE && hoehe in MIN_SEITE..MAX_SEITE)
        while (true) {
            val baum = spannbaum(breite, hoehe, zufall, rund)
            for (runde in 0 until MAX_RUNDEN) {
                abbrechen()
                val loeser = Loeser(breite, hoehe, baum, rund = rund)
                check(loeser.loesen()) { "Ein erzeugtes Rätsel muss lösbar sein" }
                if (loeser.loesung() != null) return verdrehen(breite, hoehe, baum, zufall, rund)
                umbauen(baum, breite, hoehe, loeser, zufall, rund)
            }
        }
    }

    /** Zufälliger Spannbaum (Prim-artig) ab der Mitte. */
    fun spannbaum(breite: Int, hoehe: Int, zufall: Random, rund: Boolean = false): IntArray {
        val masken = IntArray(breite * hoehe)
        val gesehen = BooleanArray(breite * hoehe)
        // Kante als Feld * 16 + Richtung.
        val kanten = ArrayList<Int>()
        fun aufnehmen(i: Int) {
            gesehen[i] = true
            for (r in RICHTUNGEN) {
                val j = nachbar(i, r, breite, hoehe, rund)
                if (j >= 0 && !gesehen[j]) kanten.add(i * 16 + r)
            }
        }
        aufnehmen(mitte(breite, hoehe))
        while (kanten.isNotEmpty()) {
            val k = zufall.nextInt(kanten.size)
            val kante = kanten[k]
            kanten[k] = kanten[kanten.lastIndex]
            kanten.removeAt(kanten.lastIndex)
            val a = kante / 16
            val r = kante % 16
            val b = nachbar(a, r, breite, hoehe, rund)
            if (gesehen[b]) continue
            masken[a] = masken[a] or r
            masken[b] = masken[b] or gegenueber(r)
            aufnehmen(b)
        }
        return masken
    }

    /**
     * Verändert den Baum an mehrdeutigen Stellen: eine neue Kante einfügen und
     * aus dem dadurch entstehenden Ring eine andere entfernen.
     */
    private fun umbauen(baum: IntArray, breite: Int, hoehe: Int, loeser: Loeser, zufall: Random, rund: Boolean) {
        val unklar = baum.indices.filter { !loeser.istEindeutig(it) }.shuffled(zufall)
        val benutzt = BooleanArray(baum.size)
        for (i in unklar) {
            if (benutzt[i]) continue
            val richtungen = RICHTUNGEN.filter { r ->
                nachbar(i, r, breite, hoehe, rund) >= 0 && baum[i] and r == 0
            }
            if (richtungen.isEmpty()) continue
            val bevorzugt = richtungen.filter { !loeser.istEindeutig(nachbar(i, it, breite, hoehe, rund)) }
            val r = bevorzugt.ifEmpty { richtungen }.random(zufall)
            val j = nachbar(i, r, breite, hoehe, rund)

            val weg = weg(baum, breite, hoehe, i, j, rund)
            val unklareKanten = weg.filter { (a, _) -> !loeser.istEindeutig(a) }
            val (a, weiter) = unklareKanten.ifEmpty { weg }.random(zufall)
            val b = nachbar(a, weiter, breite, hoehe, rund)

            baum[i] = baum[i] or r
            baum[j] = baum[j] or gegenueber(r)
            baum[a] = baum[a] and weiter.inv()
            baum[b] = baum[b] and gegenueber(weiter).inv()
            for (f in intArrayOf(i, j, a, b)) benutzt[f] = true
        }
    }

    /** Die Kanten (Feld, Richtung) des Baumwegs von [von] nach [nach]. */
    private fun weg(baum: IntArray, breite: Int, hoehe: Int, von: Int, nach: Int, rund: Boolean): List<Pair<Int, Int>> {
        // Breitensuche rückwärts ab dem Ziel: zurueck[f] ist die Richtung von f zum Ziel hin.
        val zurueck = IntArray(baum.size)
        val schlange = IntArray(baum.size)
        var kopf = 0
        var ende = 0
        schlange[ende++] = nach
        while (kopf < ende && zurueck[von] == 0) {
            val f = schlange[kopf++]
            for (r in RICHTUNGEN) {
                if (baum[f] and r == 0) continue
                val g = nachbar(f, r, breite, hoehe, rund)
                if (g != nach && zurueck[g] == 0) {
                    zurueck[g] = gegenueber(r)
                    schlange[ende++] = g
                }
            }
        }
        val kanten = ArrayList<Pair<Int, Int>>()
        var f = von
        while (f != nach) {
            kanten.add(f to zurueck[f])
            f = nachbar(f, zurueck[f], breite, hoehe, rund)
        }
        return kanten
    }

    private fun verdrehen(breite: Int, hoehe: Int, loesung: IntArray, zufall: Random, rund: Boolean): Spiel {
        while (true) {
            val masken = IntArray(loesung.size) { i ->
                var m = loesung[i]
                repeat(zufall.nextInt(4)) { m = drehen(m) }
                m
            }
            if (!istGeloest(masken, breite, hoehe, rund = rund)) {
                return Spiel(breite, hoehe, loesung.copyOf(), masken, rundum = rund)
            }
        }
    }
}
