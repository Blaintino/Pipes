package de.blaintino.pipes.logik

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LogikTest {

    private fun Spiel.masken() = IntArray(anzahl) { zustand(it) }

    /** Unabhängige Gegenprobe: zählt alle Lösungen durch Probieren. */
    private fun anzahlLoesungen(b: Int, h: Int, kacheln: IntArray): Int {
        val wahl = IntArray(b * h)
        fun suche(i: Int): Int {
            if (i == b * h) return if (istGeloest(wahl, b, h)) 1 else 0
            var summe = 0
            var m = kacheln[i]
            val gesehen = HashSet<Int>()
            repeat(4) {
                if (gesehen.add(m)) {
                    wahl[i] = m
                    // Rand und bereits belegte Nachbarn (oben, links) müssen passen.
                    val oben = if (i >= b) wahl[i - b] and SUED != 0 else false
                    val links = if (i % b > 0) wahl[i - 1] and OST != 0 else false
                    val passt = (m and NORD != 0) == oben && (m and WEST != 0) == links &&
                        !(i % b == b - 1 && m and OST != 0) && !(i >= b * (h - 1) && m and SUED != 0)
                    if (passt) summe += suche(i + 1)
                }
                m = drehen(m)
            }
            return summe
        }
        return suche(0)
    }

    @Test
    fun drehenImUhrzeigersinn() {
        assertEquals(OST, drehen(NORD))
        assertEquals(NORD, drehen(WEST))
        assertEquals(SUED, gegenueber(NORD))
        assertEquals(WEST, gegenueber(OST))
    }

    @Test
    fun spannbaumIstGeloest() {
        val zufall = Random(1)
        for ((b, h) in listOf(3 to 3, 5 to 9, 15 to 15, 50 to 3)) {
            val baum = Generator.spannbaum(b, h, zufall)
            assertTrue(istGeloest(baum, b, h))
            // Ein Baum hat genau n - 1 Kanten.
            assertEquals(2 * (b * h - 1), baum.sumOf { Integer.bitCount(it) })
        }
    }

    @Test
    fun jedesRaetselHatGenauEineLoesung() {
        val zufall = Random(2)
        for ((b, h) in listOf(3 to 3, 4 to 4, 5 to 5, 3 to 7)) {
            repeat(100) {
                val spiel = Generator.erzeuge(b, h, zufall)
                assertFalse(spiel.geloest)
                assertEquals("${b}×$h", 1, anzahlLoesungen(b, h, spiel.masken()))
                assertTrue(spiel.aufgeloest().geloest)
            }
        }
    }

    @Test
    fun loeserFindetDieLoesungBisZurHoechstgroesse() {
        val zufall = Random(3)
        for ((b, h) in listOf(15 to 15, 25 to 25, 50 to 50, 3 to 50, 50 to 3)) {
            val start = System.nanoTime()
            val spiel = Generator.erzeuge(b, h, zufall)
            println("$b×$h erzeugt in ${(System.nanoTime() - start) / 1_000_000} ms")
            val loeser = Loeser(b, h, spiel.masken())
            assertTrue(loeser.loesen())
            assertArrayEquals(spiel.aufgeloest().masken(), loeser.loesung())
        }
    }

    @Test
    fun loeserErkenntMehrdeutigkeit() {
        // Zufällige Bäume sind oft mehrdeutig; der Löser darf dann nie "eindeutig" melden.
        val zufall = Random(4)
        var mehrdeutig = 0
        repeat(300) {
            val baum = Generator.spannbaum(4, 4, zufall)
            val anzahl = anzahlLoesungen(4, 4, baum)
            val loeser = Loeser(4, 4, baum)
            assertTrue(loeser.loesen())
            if (loeser.loesung() != null) assertEquals(1, anzahl)
            if (anzahl > 1) mehrdeutig++
        }
        assertTrue(mehrdeutig > 0)
    }

    @Test
    fun fixierteFelderDrehenNicht() {
        val spiel = Generator.erzeuge(5, 5, Random(5))
        val fest = spiel.fixierungGewechselt(0)
        assertTrue(fest.istFest(0))
        assertSame(fest, fest.gedreht(0))
        val frei = fest.fixierungGewechselt(0).gedreht(0)
        assertEquals(drehen(spiel.zustand(0)), frei.zustand(0))
        assertEquals(1, frei.zuege)
    }

    @Test
    fun geloestesRaetselNimmtKeineEingabenAn() {
        val spiel = Generator.erzeuge(5, 5, Random(6)).aufgeloest()
        assertSame(spiel, spiel.gedreht(0))
        assertSame(spiel, spiel.fixierungGewechselt(0))
        assertEquals(spiel.anzahl, spiel.anzahlVerbunden)
    }

    @Test
    fun zeitZaehltNurBisZurLoesung() {
        val spiel = Generator.erzeuge(5, 5, Random(8)).mitZeit(1500).gedreht(0).fixierungGewechselt(1)
        assertEquals(1500, spiel.zeit)
        val aufgedeckt = spiel.aufgeloest()
        assertTrue(aufgedeckt.aufgedeckt)
        assertSame(aufgedeckt, aufgedeckt.mitZeit(1000))
        assertEquals(1500, Spiel.laden(aufgedeckt.speichern())!!.zeit)
        assertTrue(Spiel.laden(aufgedeckt.speichern())!!.aufgedeckt)
    }

    @Test
    fun alterSpielstandBleibtLesbar() {
        val spiel = Generator.erzeuge(5, 5, Random(9)).gedreht(0)
        fun alt(s: Spiel) = s.speichern().split(";").take(6).joinToString(";")
        val geladen = Spiel.laden(alt(spiel))!!
        assertEquals(1, geladen.zuege)
        assertEquals(0, geladen.zeit)
        assertFalse(geladen.aufgedeckt)
        assertTrue(Spiel.laden(alt(spiel.aufgeloest()))!!.aufgedeckt)
    }

    @Test
    fun zeitAlsText() {
        assertEquals("0:00", zeitText(999))
        assertEquals("3:05", zeitText(185_000))
        assertEquals("1:02:09", zeitText(3_729_000))
    }

    @Test
    fun speichernUndLaden() {
        val spiel = Generator.erzeuge(7, 4, Random(7)).gedreht(3).fixierungGewechselt(9)
        val kopie = Spiel.laden(spiel.speichern())!!
        assertEquals(spiel.speichern(), kopie.speichern())
        assertNull(Spiel.laden(""))
        assertNull(Spiel.laden("7;4;0;123;123;000"))
        assertNull(Spiel.laden(spiel.speichern().replaceFirst("7;", "99;")))
    }
}
