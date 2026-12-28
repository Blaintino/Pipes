package de.blaintino.pipes.logik

/** Ein Spielstand. Unveränderlich: jede Aktion liefert einen neuen. */
class Spiel(
    val breite: Int,
    val hoehe: Int,
    private val loesung: IntArray,
    private val masken: IntArray,
    private val fest: BooleanArray = BooleanArray(breite * hoehe),
    val zuege: Int = 0,
) {
    val anzahl: Int get() = breite * hoehe
    val quelle: Int get() = mitte(breite, hoehe)

    private val an = verbunden(masken, breite, hoehe)
    val anzahlVerbunden: Int = an.count { it }
    val geloest: Boolean = istGeloest(masken, breite, hoehe)

    /** Hat der Spieler schon etwas getan, das verloren gehen könnte? */
    val angefangen: Boolean get() = !geloest && (zuege > 0 || fest.any { it })

    fun maske(i: Int): Int = masken[i]
    fun istFest(i: Int): Boolean = fest[i]
    fun istVerbunden(i: Int): Boolean = an[i]

    /** Antippen: 90° im Uhrzeigersinn. Fixierte Felder und gelöste Rätsel bleiben. */
    fun gedreht(i: Int): Spiel {
        if (geloest || fest[i]) return this
        val neu = masken.copyOf()
        neu[i] = drehen(neu[i])
        return Spiel(breite, hoehe, loesung, neu, fest, zuege + 1)
    }

    /** Fixieren bzw. wieder lösen. */
    fun fixierungGewechselt(i: Int): Spiel {
        if (geloest) return this
        val neu = fest.copyOf()
        neu[i] = !neu[i]
        return Spiel(breite, hoehe, loesung, masken, neu, zuege)
    }

    /** Zeigt die Lösung und hebt alle Fixierungen auf. */
    fun aufgeloest(): Spiel = Spiel(breite, hoehe, loesung, loesung.copyOf(), zuege = zuege)

    fun speichern(): String = listOf(
        breite,
        hoehe,
        zuege,
        loesung.hex(),
        masken.hex(),
        fest.joinToString("") { if (it) "1" else "0" },
    ).joinToString(";")

    companion object {
        /** Liest einen gespeicherten Stand; null, wenn er unbrauchbar ist. */
        fun laden(text: String): Spiel? {
            val teile = text.split(";")
            if (teile.size != 6) return null
            val breite = teile[0].toIntOrNull() ?: return null
            val hoehe = teile[1].toIntOrNull() ?: return null
            val zuege = teile[2].toIntOrNull() ?: return null
            if (breite !in MIN_SEITE..MAX_SEITE || hoehe !in MIN_SEITE..MAX_SEITE || zuege < 0) return null
            val anzahl = breite * hoehe
            val loesung = masken(teile[3], anzahl) ?: return null
            val masken = masken(teile[4], anzahl) ?: return null
            if (teile[5].length != anzahl) return null
            val fest = BooleanArray(anzahl) { teile[5][it] == '1' }
            return Spiel(breite, hoehe, loesung, masken, fest, zuege)
        }

        private fun IntArray.hex() = joinToString("") { it.toString(16) }

        private fun masken(text: String, anzahl: Int): IntArray? {
            if (text.length != anzahl) return null
            val werte = IntArray(anzahl) { text[it].digitToIntOrNull(16) ?: return null }
            return werte.takeIf { w -> w.all { it in 1..15 } }
        }
    }
}
