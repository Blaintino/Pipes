package de.blaintino.pipes.logik

/** Anschlüsse einer Kachel als Bits. */
const val NORD = 1
const val OST = 2
const val SUED = 4
const val WEST = 8

val RICHTUNGEN = intArrayOf(NORD, OST, SUED, WEST)

/** Dreht eine Kachel um 90° im Uhrzeigersinn. */
fun drehen(m: Int): Int = ((m shl 1) or (m shr 3)) and 15

/** Die Gegenrichtung (Nord ↔ Süd, Ost ↔ West). */
fun gegenueber(richtung: Int): Int = drehen(drehen(richtung))

/** Die Quelle sitzt in der Mitte (abgerundet). */
fun mitte(breite: Int, hoehe: Int): Int = (hoehe / 2) * breite + breite / 2

/** Index des Nachbarfelds in [richtung] oder -1 jenseits des Rands. */
fun nachbar(i: Int, richtung: Int, breite: Int, hoehe: Int): Int = when (richtung) {
    NORD -> if (i >= breite) i - breite else -1
    OST -> if (i % breite < breite - 1) i + 1 else -1
    SUED -> if (i < breite * (hoehe - 1)) i + breite else -1
    else -> if (i % breite > 0) i - 1 else -1
}

/** Felder, die mit der Quelle verbunden sind. Eine Kante zählt nur, wenn beide Kacheln dorthin zeigen. */
fun verbunden(masken: IntArray, breite: Int, hoehe: Int): BooleanArray {
    val an = BooleanArray(masken.size)
    val offen = IntArray(masken.size)
    var n = 0
    val start = mitte(breite, hoehe)
    an[start] = true
    offen[n++] = start
    while (n > 0) {
        val i = offen[--n]
        for (r in RICHTUNGEN) {
            if (masken[i] and r == 0) continue
            val j = nachbar(i, r, breite, hoehe)
            if (j >= 0 && !an[j] && masken[j] and gegenueber(r) != 0) {
                an[j] = true
                offen[n++] = j
            }
        }
    }
    return an
}

/** Gelöst: alle Felder verbunden und kein offener Anschluss (auch nicht über den Rand). */
fun istGeloest(masken: IntArray, breite: Int, hoehe: Int): Boolean {
    for (i in masken.indices) {
        for (r in RICHTUNGEN) {
            if (masken[i] and r == 0) continue
            val j = nachbar(i, r, breite, hoehe)
            if (j < 0 || masken[j] and gegenueber(r) == 0) return false
        }
    }
    return verbunden(masken, breite, hoehe).all { it }
}
