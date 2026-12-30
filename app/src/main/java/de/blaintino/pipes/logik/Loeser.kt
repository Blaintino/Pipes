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
    /** Art je Feld: [NORMAL], [WECHSLER] oder ein Mischer. */
    art: IntArray? = null,
    /** Nur zum Messen: Die Wechsler verbinden, sagen aber nichts über die Farbe dahinter. */
    wechslerUnbekannt: Boolean = false,
) {
    private val anzahl = breite * hoehe
    private val art = art?.copyOf() ?: IntArray(breite * hoehe)
    private val mischer = (0 until breite * hoehe).filter { istMischer(this.art[it]) }.toIntArray()

    // Bit z gesetzt = Zustand z ist für das Feld noch möglich.
    private val moeglich = IntArray(anzahl)

    // Union-Find über alle Leitungen.
    private val eltern = IntArray(anzahl * KANAELE) { it }
    private val groesse = IntArray(anzahl * KANAELE) { 1 }
    // Zweites Union-Find nur für Farben: je Leitung, ob ihre Farbe die ihrer Wurzel ist oder die
    // getauschte (Türkis ↔ Violett, Gold bleibt). Die Wurzel führt die noch möglichen Farben.
    private val farbEltern = IntArray(anzahl * KANAELE) { it }
    private val farbAnders = IntArray(anzahl * KANAELE)
    private val farbGroesse = IntArray(anzahl * KANAELE) { 1 }
    private val moeglicheFarben = IntArray(anzahl * KANAELE) { if (mischer.isEmpty()) KONTAKT else KONTAKT or GOLD }
    private val hatQuelle = BooleanArray(anzahl * KANAELE)
    private val leitungen = kacheln.indices.sumOf { kanalzahl(kacheln[it], this.art[it]) }

    // Schon als sicher verbucht: Bit 1 = Kante nach Osten, Bit 2 = nach Süden.
    private val verbucht = IntArray(anzahl)
    private val schlange = IntArray(anzahl)
    private val inSchlange = BooleanArray(anzahl)
    private var kopf = 0
    private var laenge = 0
    private var widerspruch = false

    init {
        quellen.forEachIndexed { nummer, q ->
            beschraenke(q * KANAELE, 1 shl nummer)
            hatQuelle[q * KANAELE] = true
        }
        tanks?.forEachIndexed { i, f -> if (f != 0) beschraenke(i * KANAELE, f) }
        for (i in 0 until anzahl) {
            if (this.art[i] == WECHSLER) {
                // Beide Seiten hängen von Anfang an zusammen, in getauschten Farben.
                eltern[i * KANAELE + 1] = i * KANAELE
                groesse[i * KANAELE] = 2
                if (!wechslerUnbekannt) faerbe(i * KANAELE, i * KANAELE + 1, 1)
            }
        }
        for (i in mischer) {
            beschraenke(i * KANAELE, GOLD)
            hatQuelle[i * KANAELE] = true
            // Die Eingänge: einmal Türkis, einmal Violett.
            beschraenke(i * KANAELE + 1, KONTAKT)
            faerbe(i * KANAELE + 1, i * KANAELE + 2, 1)
        }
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

    /** Die Leitung hinter dem Anschluss [r] oder -1, solange sie noch nicht feststeht. */
    private fun knoten(i: Int, r: Int): Int {
        val menge = moeglich[i]
        if (art[i] != NORMAL) {
            // Welche Leitung hinter r liegt, steht erst fest, wenn alle Stellungen mit r darin übereinstimmen.
            var kanaele = 0
            var rest = menge and MIT[r]
            while (rest != 0) {
                kanaele = kanaele or (1 shl kanalVon(Integer.numberOfTrailingZeros(rest), r, art[i]))
                rest = rest and (rest - 1)
            }
            return if (Integer.bitCount(kanaele) == 1) i * KANAELE + Integer.numberOfTrailingZeros(kanaele) else -1
        }
        if (menge and BOEGEN == 0) {
            return i * KANAELE + if (menge and (1 shl BRUECKE_GERADE) != 0) kanalVon(BRUECKE_GERADE, r) else 0
        }
        if (Integer.bitCount(menge) != 1) return -1
        return i * KANAELE + kanalVon(Integer.numberOfTrailingZeros(menge), r)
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
        if (a == b || (hatQuelle[a] && hatQuelle[b]) || farbkonflikt(von, nach)) {
            widerspruch = true
            return
        }
        faerbe(von, nach, 0)
        val (gross, klein) = if (groesse[a] >= groesse[b]) a to b else b to a
        eltern[klein] = gross
        groesse[gross] += groesse[klein]
        hatQuelle[gross] = hatQuelle[gross] || hatQuelle[klein]
    }

    private fun farbWurzel(i: Int): Int {
        var k = i
        while (farbEltern[k] != k) k = farbEltern[k]
        return k
    }

    /** 1, wenn [i] die getauschte Farbe seiner Wurzel hat. */
    private fun anders(i: Int): Int {
        var k = i
        var d = 0
        while (farbEltern[k] != k) {
            d = d xor farbAnders[k]
            k = farbEltern[k]
        }
        return d
    }

    /** Eine Farbmenge, bei [d] = 1 mit Türkis und Violett vertauscht. */
    private fun getauschteMenge(menge: Int, d: Int): Int =
        if (d == 0) menge else (menge and GOLD) or ((menge and TUERKIS) shl 1) or ((menge and VIOLETT) shr 1)

    private fun beschraenke(i: Int, farben: Int) {
        val x = farbWurzel(i)
        moeglicheFarben[x] = moeglicheFarben[x] and getauschteMenge(farben, anders(i))
        if (moeglicheFarben[x] == 0) widerspruch = true
    }

    /** Die beiden Leitungen können nach allem Bekannten nicht dieselbe Farbe haben. */
    private fun farbkonflikt(a: Int, b: Int): Boolean {
        val x = farbWurzel(a)
        val y = farbWurzel(b)
        val d = anders(a) xor anders(b)
        // In derselben Gruppe und getauscht: gleich sind sie dann nur, wenn beide golden sind.
        if (x == y) return d != 0 && moeglicheFarben[x] and GOLD == 0
        return moeglicheFarben[x] and getauschteMenge(moeglicheFarben[y], d) == 0
    }

    /** Merkt, dass [a] und [b] gleich ([unterschied] 0) oder getauscht (1) gefärbt sind. */
    private fun faerbe(a: Int, b: Int, unterschied: Int) {
        var x = farbWurzel(a)
        var y = farbWurzel(b)
        val d = anders(a) xor anders(b) xor unterschied
        if (x == y) {
            if (d != 0) moeglicheFarben[x] = moeglicheFarben[x] and GOLD
        } else {
            if (farbGroesse[x] < farbGroesse[y]) x = y.also { y = x }
            farbEltern[y] = x
            farbAnders[y] = d
            farbGroesse[x] += farbGroesse[y]
            moeglicheFarben[x] = moeglicheFarben[x] and getauschteMenge(moeglicheFarben[y], d)
        }
        if (moeglicheFarben[x] == 0) widerspruch = true
    }

    private fun wurzel(i: Int): Int {
        var k = i
        while (eltern[k] != k) {
            eltern[k] = eltern[eltern[k]]
            k = eltern[k]
        }
        return k
    }

    /** Würde die sichere Kante zwischen diesen Leitungen gegen eine Regel verstoßen? */
    private fun unvereinbar(von: Int, nach: Int): Boolean {
        val a = wurzel(von)
        val b = wurzel(nach)
        return a == b || (hatQuelle[a] && hatQuelle[b]) || farbkonflikt(von, nach)
    }

    /** Streicht Stellungen eines Mischers, bei denen eine sichere Kante am falschen Anschluss läge. */
    private fun pruefeMischer() {
        for (i in mischer) {
            if (istEindeutig(i) || widerspruch) continue
            var rest = moeglich[i]
            while (rest != 0) {
                val z = Integer.numberOfTrailingZeros(rest)
                rest = rest and (rest - 1)
                val passtNicht = RICHTUNGEN.any { r ->
                    // Nur Kanten, die in jeder Stellung da sind, liegen sicher.
                    if (z and r == 0 || moeglich[i] and MIT[r].inv() != 0) return@any false
                    val j = nachbar(i, r, breite, hoehe, rund)
                    if (j < 0 || verbucht[if (r == OST || r == SUED) i else j] and (if (r == OST || r == WEST) 1 else 2) != 0) {
                        return@any false
                    }
                    val nach = knoten(j, gegenueber(r))
                    nach >= 0 && unvereinbar(i * KANAELE + kanalVon(z, r, art[i]), nach)
                }
                if (passtNicht) einschraenken(i, (1 shl z).inv())
            }
        }
    }

    /** Streicht Stellungen eines Doppelbogens, die einen Ring, zwei Quellen oder zwei Farben verbänden. */
    private fun pruefeBoegen() {
        for (i in 0 until anzahl) {
            if (widerspruch) return
            if (moeglich[i] != BOEGEN) continue
            for (z in intArrayOf(BRUECKE_NO, BRUECKE_OS)) {
                if (moeglich[i] and (1 shl z) != 0 && bogenVerboten(i, z)) einschraenken(i, (1 shl z).inv())
            }
        }
    }

    private fun bogenVerboten(i: Int, z: Int): Boolean {
        // Probeweises Zusammenlegen der (höchstens vier) Netze an den Anschlüssen.
        val neu = HashMap<Int, Int>()
        val quelle = HashMap<Int, Boolean>()
        fun finde(w: Int): Int = neu[w]?.let(::finde) ?: w
        fun hat(w: Int) = quelle[w] ?: hatQuelle[w]
        for (kanal in 0..1) {
            val enden = RICHTUNGEN.filter { kanalArme(z, kanal) and it != 0 }.map { r ->
                val j = nachbar(i, r, breite, hoehe, rund)
                knoten(j, gegenueber(r))
            }
            val (x, y) = enden
            if (x < 0 || y < 0) continue
            val a = finde(wurzel(x))
            val b = finde(wurzel(y))
            if (a == b || (hat(a) && hat(b)) || farbkonflikt(x, y)) return true
            quelle[a] = hat(a) || hat(b)
            neu[b] = a
        }
        return false
    }

    /** Verbietet Ringe und Farbkontakt und erzwingt den letzten Ausgang einer Teilgruppe. */
    private fun pruefeZusammenhang() {
        pruefeMischer()
        pruefeBoegen()
        if (laenge > 0 || widerspruch) return
        val ausgaenge = IntArray(anzahl * KANAELE)
        val ausgangFeld = IntArray(anzahl * KANAELE)
        val ausgangRichtung = IntArray(anzahl * KANAELE)
        fun merke(wurzel: Int, feld: Int, r: Int) {
            ausgaenge[wurzel]++
            ausgangFeld[wurzel] = feld
            ausgangRichtung[wurzel] = r
        }
        // Beim Wechsler ist das Netz auch dann bekannt, wenn die Seite noch offen ist.
        fun netzVon(knoten: Int, feld: Int) = when {
            knoten >= 0 -> wurzel(knoten)
            art[feld] == WECHSLER -> wurzel(feld * KANAELE)
            else -> -1
        }
        for (i in 0 until anzahl) {
            for (r in intArrayOf(OST, SUED)) {
                val j = nachbar(i, r, breite, hoehe, rund)
                if (j < 0 || moeglich[i] and MIT[r] == 0) continue
                val sicher = moeglich[i] and MIT[r].inv() == 0
                if (sicher && verbucht[i] and (if (r == OST) 1 else 2) != 0) continue
                val von = knoten(i, r)
                val nach = knoten(j, gegenueber(r))
                val a = netzVon(von, i)
                val b = netzVon(nach, j)
                if (!sicher && a >= 0 && b >= 0 &&
                    (a == b || (hatQuelle[a] && hatQuelle[b]) || (von >= 0 && nach >= 0 && farbkonflikt(von, nach)))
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
        // An einem unentschiedenen Mischer ist offen, welcher Ausgang zu welcher Leitung gehört.
        val unklar = BooleanArray(anzahl * KANAELE)
        for (i in mischer) {
            if (!istEindeutig(i)) for (k in 0 until KANAELE) unklar[wurzel(i * KANAELE + k)] = true
        }
        for (i in 0 until anzahl) {
            val kanaele = when {
                art[i] != NORMAL -> kanalzahl(0, art[i])
                moeglich[i] and BRUECKEN != 0 -> 2
                else -> 1
            }
            for (k in 0 until kanaele) {
                val w = i * KANAELE + k
                if (wurzel(w) != w || !brauchtAusgang(w) || unklar[w]) continue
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
