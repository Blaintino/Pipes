package de.blaintino.pipes.logik

import kotlin.math.abs
import kotlin.random.Random

/** Anschlüsse einer Kachel als Bits. */
const val NORD = 1
const val OST = 2
const val SUED = 4
const val WEST = 8

val RICHTUNGEN = intArrayOf(NORD, OST, SUED, WEST)

// Ein Kachelzustand ist entweder die Maske ihrer Anschlüsse (1 bis 15) oder eine Brücke:
// eine Kachel mit allen vier Anschlüssen, aber zwei getrennten Leitungen.
/** Brücke als Kreuzung: Nord–Süd und West–Ost. */
const val BRUECKE_GERADE = 16

/** Brücke als Doppelbogen: Nord–Ost und Süd–West. */
const val BRUECKE_NO = 17

/** Brücke als Doppelbogen: Ost–Süd und West–Nord. */
const val BRUECKE_OS = 18

/** Farben der Netze als Bits; beide zusammen heißt: die Netze berühren sich. */
const val TUERKIS = 1
const val VIOLETT = 2

fun istBruecke(z: Int): Boolean = z >= BRUECKE_GERADE

/** Alle Anschlüsse einer Kachel. */
fun arme(z: Int): Int = if (istBruecke(z)) 15 else z

fun kanalzahl(z: Int): Int = if (istBruecke(z)) 2 else 1

/** Die Anschlüsse der Leitung [kanal] (0 oder 1). */
fun kanalArme(z: Int, kanal: Int): Int = when (z) {
    BRUECKE_GERADE -> if (kanal == 0) NORD or SUED else OST or WEST
    BRUECKE_NO -> if (kanal == 0) NORD or OST else SUED or WEST
    BRUECKE_OS -> if (kanal == 0) OST or SUED else WEST or NORD
    else -> z
}

/** Zu welcher Leitung der Anschluss [richtung] gehört. */
fun kanalVon(z: Int, richtung: Int): Int = if (istBruecke(z) && kanalArme(z, 0) and richtung == 0) 1 else 0

// Ein Farbwechsler ist eine Kachel mit zwei Anschlüssen, die die Farbe tauscht: durchgehend
// verbunden, aber mit je einer Farbe pro Anschluss. Deshalb zählt jeder Anschluss als "Seite".

/** Seite 0 ist der erste Anschluss in der Reihenfolge Nord, Ost, Süd, West, Seite 1 der andere. */
fun kanalzahl(z: Int, wechsler: Boolean): Int = if (wechsler) 2 else kanalzahl(z)

fun kanalArme(z: Int, kanal: Int, wechsler: Boolean): Int = when {
    !wechsler -> kanalArme(z, kanal)
    kanal == 0 -> Integer.lowestOneBit(z)
    else -> z - Integer.lowestOneBit(z)
}

fun kanalVon(z: Int, richtung: Int, wechsler: Boolean): Int = when {
    !wechsler -> kanalVon(z, richtung)
    richtung == Integer.lowestOneBit(z) -> 0
    else -> 1
}

/** Türkis wird Violett und umgekehrt; 0 und "beide" bleiben. */
fun getauscht(farbe: Int): Int = when (farbe) {
    TUERKIS -> VIOLETT
    VIOLETT -> TUERKIS
    else -> farbe
}

/** Dreht eine Kachel um 90° im Uhrzeigersinn. */
fun drehen(z: Int): Int = when (z) {
    BRUECKE_GERADE -> BRUECKE_GERADE
    BRUECKE_NO -> BRUECKE_OS
    BRUECKE_OS -> BRUECKE_NO
    else -> ((z shl 1) or (z shr 3)) and 15
}

/** Die Gegenrichtung (Nord ↔ Süd, Ost ↔ West). */
fun gegenueber(richtung: Int): Int = drehen(drehen(richtung))

/** Die Quelle sitzt in der Mitte (abgerundet). */
fun mitte(breite: Int, hoehe: Int): Int = (hoehe / 2) * breite + breite / 2

/**
 * Die festen Plätze: klassisch in der Mitte, bei zwei Farben oben links und unten rechts.
 * Neue Rätsel mit zwei Farben würfeln ihre Plätze ([zufallsQuellen]); diese festen gelten nur
 * noch für ältere Spielstände.
 */
fun quellen(breite: Int, hoehe: Int, zweiFarben: Boolean): IntArray {
    if (!zweiFarben) return intArrayOf(mitte(breite, hoehe))
    val erste = (hoehe / 4) * breite + breite / 4
    val zweite = (hoehe - 1 - hoehe / 4) * breite + (breite - 1 - breite / 4)
    return intArrayOf(erste, zweite)
}

/** Mindestabstand zweier Quellen in Schritten waagerecht plus senkrecht. */
fun mindestabstand(breite: Int, hoehe: Int): Int = maxOf(2, (breite + hoehe) / 4)

/** Schritte von Feld [a] zu Feld [b]; bei [rund] auch über den Rand. */
fun abstand(a: Int, b: Int, breite: Int, hoehe: Int, rund: Boolean): Int {
    fun weite(d: Int, laenge: Int) = abs(d).let { if (rund) minOf(it, laenge - it) else it }
    return weite(a % breite - b % breite, breite) + weite(a / breite - b / breite, hoehe)
}

/** Zwei zufällige Quellenplätze (türkis, violett) mit [mindestabstand]. */
fun zufallsQuellen(breite: Int, hoehe: Int, rund: Boolean, zufall: Random): IntArray {
    while (true) {
        val a = zufall.nextInt(breite * hoehe)
        val b = zufall.nextInt(breite * hoehe)
        if (abstand(a, b, breite, hoehe, rund) >= mindestabstand(breite, hoehe)) return intArrayOf(a, b)
    }
}

/**
 * Index des Nachbarfelds in [richtung] oder -1 jenseits des Rands. Bei [rund] gibt es keinen
 * Rand: links schließt an rechts an und oben an unten.
 */
fun nachbar(i: Int, richtung: Int, breite: Int, hoehe: Int, rund: Boolean): Int = when (richtung) {
    NORD -> if (i >= breite) i - breite else if (rund) i + breite * (hoehe - 1) else -1
    OST -> if (i % breite < breite - 1) i + 1 else if (rund) i - (breite - 1) else -1
    SUED -> if (i < breite * (hoehe - 1)) i + breite else if (rund) i % breite else -1
    else -> if (i % breite > 0) i - 1 else if (rund) i + breite - 1 else -1
}

/**
 * Farben aller Leitungen (Index: Feld * 2 + Kanal), ausgehend von den Quellen. Eine Kante zählt
 * nur, wenn beide Kacheln dorthin zeigen. 0 = nicht versorgt, beide Farben = die Netze berühren
 * sich. Bei einem Farbwechsler ([wechsler]) hat jeder Anschluss seine eigene Farbe.
 */
fun netz(
    zustaende: IntArray,
    breite: Int,
    hoehe: Int,
    quellen: IntArray,
    rund: Boolean = false,
    wechsler: BooleanArray? = null,
): IntArray {
    val farben = IntArray(zustaende.size * 2)
    val offen = IntArray(zustaende.size * 2)
    val inhalt = IntArray(zustaende.size * 2)
    quellen.forEachIndexed { nummer, quelle ->
        var n = 0
        var gefunden = 0
        val gefuellt = IntArray(zustaende.size * 2)
        fun fuelle(knoten: Int, farbe: Int) {
            if (inhalt[knoten] != 0) return
            inhalt[knoten] = farbe
            gefuellt[gefunden++] = knoten
            offen[n++] = knoten
        }
        // Schon von der anderen Quelle erreicht: dann ist alles bereits als Berührung markiert.
        if (farben[quelle * 2] == 0) fuelle(quelle * 2, 1 shl nummer)
        while (n > 0) {
            val knoten = offen[--n]
            val i = knoten / 2
            val wechselt = wechsler != null && wechsler[i]
            if (wechselt) fuelle(knoten xor 1, getauscht(inhalt[knoten]))
            val arme = kanalArme(zustaende[i], knoten % 2, wechselt)
            for (r in RICHTUNGEN) {
                if (arme and r == 0) continue
                val j = nachbar(i, r, breite, hoehe, rund)
                if (j < 0 || arme(zustaende[j]) and gegenueber(r) == 0) continue
                fuelle(j * 2 + kanalVon(zustaende[j], gegenueber(r), wechsler != null && wechsler[j]), inhalt[knoten])
            }
        }
        // Liegt eine andere Quelle im selben Netz, berühren sich die Farben.
        val kontakt = quellen.indices.any { it != nummer && inhalt[quellen[it] * 2] != 0 }
        for (k in 0 until gefunden) {
            val knoten = gefuellt[k]
            farben[knoten] = farben[knoten] or if (kontakt) TUERKIS or VIOLETT else inhalt[knoten]
            inhalt[knoten] = 0
        }
    }
    return farben
}

/**
 * Gelöst: kein offener Anschluss, jede Leitung hängt an genau einer Quelle, es gibt keinen Ring,
 * und jeder Farbtank ([tanks]: Farbe je Feld oder 0) hat seine Farbe.
 */
fun istGeloest(
    zustaende: IntArray,
    breite: Int,
    hoehe: Int,
    quellen: IntArray = intArrayOf(mitte(breite, hoehe)),
    tanks: IntArray? = null,
    rund: Boolean = false,
    wechsler: BooleanArray? = null,
): Boolean {
    var anschluesse = 0
    var leitungen = 0
    for (i in zustaende.indices) {
        leitungen += kanalzahl(zustaende[i])
        val arme = arme(zustaende[i])
        for (r in RICHTUNGEN) {
            if (arme and r == 0) continue
            val j = nachbar(i, r, breite, hoehe, rund)
            if (j < 0 || arme(zustaende[j]) and gegenueber(r) == 0) return false
            anschluesse++
        }
    }
    // Ein Wald mit einem Baum je Quelle hat genau (Leitungen − Quellen) Kanten.
    if (anschluesse != 2 * (leitungen - quellen.size)) return false
    val farben = netz(zustaende, breite, hoehe, quellen, rund, wechsler)
    for (i in zustaende.indices) {
        for (k in 0 until kanalzahl(zustaende[i], wechsler != null && wechsler[i])) {
            val farbe = farben[i * 2 + k]
            if (farbe == 0 || farbe == (TUERKIS or VIOLETT)) return false
        }
        if (tanks != null && tanks[i] != 0 && farben[i * 2] != tanks[i]) return false
    }
    return true
}
