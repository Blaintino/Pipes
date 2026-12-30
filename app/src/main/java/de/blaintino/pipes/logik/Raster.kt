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
const val GOLD = 4
const val KONTAKT = TUERKIS or VIOLETT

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

// Besondere Kacheln stehen je Feld in einer "Art". Sie dreht sich nicht mit, sondern beschreibt
// die Kachel unabhängig von ihrer Stellung.
const val NORMAL = 0
/** Zwei Anschlüsse, durchgehend verbunden; dahinter fließt die andere Farbe. */
const val WECHSLER = 1
/**
 * Drei Anschlüsse: zwei Eingänge und ein Ausgang, an dem ein goldenes Netz beginnt. Die Arten
 * MISCHER bis MISCHER + 2 sagen, wie viele Vierteldrehungen hinter der Lücke der Ausgang liegt.
 */
const val MISCHER = 2

/** So viele Leitungen hat eine Kachel höchstens; Leitungen zählen als Feld * KANAELE + Kanal. */
const val KANAELE = 3

fun istMischer(art: Int): Boolean = art >= MISCHER

/** Der Ausgang eines Mischers in der Stellung [z]. */
fun ausgang(z: Int, art: Int): Int {
    var r = 15 and z.inv()
    repeat(art - MISCHER + 1) { r = drehen(r) }
    return r
}

fun kanalzahl(z: Int, art: Int): Int = when {
    art == NORMAL -> kanalzahl(z)
    art == WECHSLER -> 2
    else -> 3
}

/**
 * Die Anschlüsse der Leitung [kanal]. Beim Wechsler ist es je Kanal ein Anschluss in der
 * Reihenfolge Nord, Ost, Süd, West; beim Mischer ist Kanal 0 der Ausgang, 1 und 2 sind die
 * Eingänge im Uhrzeigersinn danach.
 */
fun kanalArme(z: Int, kanal: Int, art: Int): Int = when {
    art == NORMAL -> kanalArme(z, kanal)
    art == WECHSLER -> if (kanal == 0) Integer.lowestOneBit(z) else z - Integer.lowestOneBit(z)
    else -> {
        var r = ausgang(z, art)
        repeat(kanal) {
            do r = drehen(r) while (z and r == 0)
        }
        r
    }
}

fun kanalVon(z: Int, richtung: Int, art: Int): Int = when (art) {
    NORMAL -> kanalVon(z, richtung)
    WECHSLER -> if (richtung == Integer.lowestOneBit(z)) 0 else 1
    else -> (0..2).first { kanalArme(z, it, art) == richtung }
}

/** Türkis wird Violett und umgekehrt; alles andere (auch Gold) bleibt. */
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
 * Farben aller Leitungen (Index: Feld * [KANAELE] + Kanal). Von den Quellen fließen Türkis und
 * Violett; bekommt ein Mischer an seinen Eingängen beides, beginnt an seinem Ausgang Gold. Eine
 * Kante zählt nur, wenn beide Kacheln dorthin zeigen. 0 = nicht versorgt, [KONTAKT] = zwei
 * Netze berühren sich.
 */
fun netz(
    zustaende: IntArray,
    breite: Int,
    hoehe: Int,
    quellen: IntArray,
    rund: Boolean = false,
    art: IntArray? = null,
): IntArray {
    val groesse = zustaende.size * KANAELE
    val farben = IntArray(groesse)
    val offen = IntArray(groesse)
    val inhalt = IntArray(groesse)
    val gefuellt = IntArray(groesse)
    val mischer = if (art == null) emptyList() else zustaende.indices.filter { istMischer(art[it]) }
    // Alle Anfänge eines Netzes: die Quellen und die Ausgänge der Mischer.
    val anfaenge = IntArray(quellen.size + mischer.size) {
        if (it < quellen.size) quellen[it] * KANAELE else mischer[it - quellen.size] * KANAELE
    }
    fun fluten(start: Int, farbe: Int) {
        // Schon aus einem anderen Netz erreicht: dann ist alles bereits als Berührung markiert.
        if (farben[start] != 0) return
        var n = 0
        var gefunden = 0
        fun fuelle(knoten: Int, wert: Int) {
            if (inhalt[knoten] != 0) return
            inhalt[knoten] = wert
            gefuellt[gefunden++] = knoten
            offen[n++] = knoten
        }
        fuelle(start, farbe)
        while (n > 0) {
            val knoten = offen[--n]
            val i = knoten / KANAELE
            val a = art?.get(i) ?: NORMAL
            if (a == WECHSLER) fuelle(i * KANAELE + 1 - knoten % KANAELE, getauscht(inhalt[knoten]))
            val arme = kanalArme(zustaende[i], knoten % KANAELE, a)
            for (r in RICHTUNGEN) {
                if (arme and r == 0) continue
                val j = nachbar(i, r, breite, hoehe, rund)
                if (j < 0 || arme(zustaende[j]) and gegenueber(r) == 0) continue
                fuelle(j * KANAELE + kanalVon(zustaende[j], gegenueber(r), art?.get(j) ?: NORMAL), inhalt[knoten])
            }
        }
        // Liegt ein anderer Anfang im selben Netz, berühren sich zwei Netze.
        val kontakt = anfaenge.any { it != start && inhalt[it] != 0 }
        for (k in 0 until gefunden) {
            val knoten = gefuellt[k]
            farben[knoten] = farben[knoten] or if (kontakt) KONTAKT else inhalt[knoten]
            inhalt[knoten] = 0
        }
    }
    quellen.forEachIndexed { nummer, quelle -> fluten(quelle * KANAELE, 1 shl nummer) }
    for (i in mischer) {
        val eins = farben[i * KANAELE + 1]
        val zwei = farben[i * KANAELE + 2]
        if (eins == TUERKIS && zwei == VIOLETT || eins == VIOLETT && zwei == TUERKIS) fluten(i * KANAELE, GOLD)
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
    art: IntArray? = null,
): Boolean {
    var anschluesse = 0
    var leitungen = 0
    var anfaenge = quellen.size
    for (i in zustaende.indices) {
        val a = art?.get(i) ?: NORMAL
        // Die beiden Seiten eines Wechslers hängen in sich zusammen, ohne Kante zum Nachbarn.
        leitungen += if (a == WECHSLER) 1 else kanalzahl(zustaende[i], a)
        if (istMischer(a)) anfaenge++
        val arme = arme(zustaende[i])
        for (r in RICHTUNGEN) {
            if (arme and r == 0) continue
            val j = nachbar(i, r, breite, hoehe, rund)
            if (j < 0 || arme(zustaende[j]) and gegenueber(r) == 0) return false
            anschluesse++
        }
    }
    // Ein Wald mit einem Baum je Anfang hat genau (Leitungen − Anfänge) Kanten.
    if (anschluesse != 2 * (leitungen - anfaenge)) return false
    val farben = netz(zustaende, breite, hoehe, quellen, rund, art)
    for (i in zustaende.indices) {
        for (k in 0 until kanalzahl(zustaende[i], art?.get(i) ?: NORMAL)) {
            val farbe = farben[i * KANAELE + k]
            if (farbe == 0 || farbe == KONTAKT) return false
        }
        if (tanks != null && tanks[i] != 0 && farben[i * KANAELE] != tanks[i]) return false
    }
    return true
}
