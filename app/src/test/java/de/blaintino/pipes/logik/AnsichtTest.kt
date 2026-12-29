package de.blaintino.pipes.logik

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnsichtTest {

    private val rechner = Rechner(breite = 25, hoehe = 25, anzeigeBreite = 1000f, anzeigeHoehe = 1500f, dichte = 3f)

    @Test
    fun startInDerMitte() {
        val a = rechner.start()
        assertEquals(132f, a.zelle, 0.01f)
        assertEquals(12 * 25 + 12, rechner.feld(a, 500f, 750f))
    }

    @Test
    fun verschiebenEndetAmRand() {
        val a = rechner.verschoben(rechner.start(), 100_000f, 100_000f)
        assertEquals(0, rechner.feld(a, 1f, 1f))
    }

    @Test
    fun zoomHaeltDenPunktUnterDemFinger() {
        val a = rechner.start()
        val vorher = rechner.feld(a, 300f, 400f)
        assertEquals(vorher, rechner.feld(rechner.gezoomt(a, 1.3f, 300f, 400f), 300f, 400f))
    }

    @Test
    fun zoomGrenzen() {
        val a = rechner.start()
        assertEquals(216f, rechner.gezoomt(a, 100f, 0f, 0f).zelle, 0.01f)
        // Ganz verkleinert passt das Feld in die Breite; darüber und darunter liegt nichts.
        val klein = rechner.gezoomt(a, 0.001f, 0f, 0f)
        assertEquals(40f, klein.zelle, 0.01f)
        assertEquals(-1, rechner.feld(klein, 500f, 10f))
    }

    @Test
    fun rundumLaeuftUeberDenRandWeiter() {
        val rund = Rechner(25, 25, 1000f, 1500f, 3f, rundum = true)
        val start = rund.start()
        // Eine volle Feldbreite verschoben sieht alles wieder gleich aus.
        val einmalRum = rund.verschoben(start, 25 * start.zelle, 0f)
        assertEquals(start.x, einmalRum.x, 0.001f)
        // Links neben der ersten Spalte liegt die letzte.
        val rand = rund.verschoben(start, start.x * start.zelle, 0f)
        assertEquals(12 * 25 + 24, rund.feld(rand, 499f, 750f))
        assertEquals(12 * 25, rund.feld(rand, 501f, 750f))
    }

    @Test
    fun knopfBleibtInDenGrenzen() {
        assertEquals(-135f, knopfWinkel(MIN_SEITE), 0.01f)
        assertEquals(135f, knopfWinkel(MAX_SEITE), 0.01f)
        assertEquals(MAX_SEITE.toFloat(), gedrehterWert(49f, 0f, 90f), 0.01f)
        // Sprung über ±180° ist eine kleine Drehung, keine volle Runde.
        assertTrue(gedrehterWert(20f, 179f, -179f) in 20f..21f)
    }
}
