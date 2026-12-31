package de.blaintino.pipes.ui

import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import de.blaintino.pipes.logik.Loeser
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import de.blaintino.pipes.MainActivity
import de.blaintino.pipes.SpielViewModel
import de.blaintino.pipes.logik.Rechner
import de.blaintino.pipes.logik.drehen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Die Gesten auf dem Spielfeld, ohne Gerät nachgestellt. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class BedienungTest {

    @get:Rule
    val regel = createAndroidComposeRule<MainActivity>()

    private val modell get() = ViewModelProvider(regel.activity)[SpielViewModel::class.java]
    private val spiel get() = modell.spiel!!

    @Before
    fun neuesRaetsel() {
        // Jeder Test beginnt mit einem frischen 5×5-Feld, egal was gespeichert war.
        regel.runOnUiThread {
            modell.modus(false)
            modell.rundumSetzen(false)
            modell.neu(5, 5)
        }
        warten(5)
    }

    private fun warten(seite: Int) {
        bisFertig { modell.spiel?.breite == seite && !modell.erzeugtGerade }
        regel.waitForIdle()
    }

    /** Erzeugt wird im Hintergrund; das Ergebnis kommt über die Hauptschleife zurück. */
    private fun bisFertig(fertig: () -> Boolean) {
        regel.waitUntil(20_000) {
            shadowOf(Looper.getMainLooper()).idle()
            fertig()
        }
    }

    /** Mitte der Kachel [feld] in Koordinaten der Wurzel. */
    private fun ort(feld: Int): Offset {
        val knoten = regel.onNodeWithTag("spielfeld").fetchSemanticsNode()
        val rechner = Rechner(
            spiel.breite, spiel.hoehe,
            knoten.size.width.toFloat(), knoten.size.height.toFloat(),
            regel.activity.resources.displayMetrics.density,
            spiel.rundum,
        )
        val sicht = modell.ansicht ?: rechner.start()
        return knoten.positionInRoot + Offset(
            knoten.size.width / 2f + (feld % spiel.breite + 0.5f - sicht.x) * sicht.zelle,
            knoten.size.height / 2f + (feld / spiel.breite + 0.5f - sicht.y) * sicht.zelle,
        )
    }

    private fun mitte(name: String) =
        regel.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot.center

    private fun schaltKnopf() = mitte("Fixieren umschalten")

    private fun warteSekunden(s: Long) = ShadowSystemClock.advanceBy(Duration.ofSeconds(s))

    private fun vorne(ja: Boolean) = regel.runOnUiThread { regel.activity.onWindowFocusChanged(ja) }

    /** Die Zeit bis jetzt gutschreiben, ohne etwas am Feld zu ändern. */
    private fun zeit(): Long {
        vorne(false)
        vorne(true)
        return spiel.zeit
    }

    /** Löst das Rätsel durch Antippen, wie ein Spieler. */
    private fun selbstLoesen() {
        val loeser = Loeser(
            spiel.breite,
            spiel.hoehe,
            IntArray(spiel.anzahl) { spiel.zustand(it) },
            spiel.quellfelder(),
            IntArray(spiel.anzahl) { spiel.tank(it) },
            spiel.rundum,
            spiel.artfelder(),
        )
        assertTrue(loeser.loesen())
        val ziel = loeser.loesung()!!
        regel.runOnUiThread {
            for (i in ziel.indices) while (!spiel.geloest && spiel.zustand(i) != ziel[i]) modell.antippen(i, false)
        }
        regel.waitForIdle()
    }

    @Test
    fun uhrStehtOhneFokusImHintergrundUndHinterDemBlatt() {
        vorne(true)
        val start = zeit()
        warteSekunden(10)
        assertEquals(10_000.0, (zeit() - start).toDouble(), 500.0)

        vorne(false)
        warteSekunden(100)
        vorne(true)

        menue()
        regel.waitForIdle()
        warteSekunden(100)
        regel.onNodeWithText("Abbrechen").performClick()
        regel.waitForIdle()

        regel.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        warteSekunden(100)
        regel.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        vorne(true)
        assertEquals(10_000.0, (zeit() - start).toDouble(), 1_000.0)
    }

    @Test
    fun gewinnanzeigeZeigtDieZeit() {
        vorne(true)
        regel.onNodeWithTag("gewinn").assertDoesNotExist()
        warteSekunden(65)
        selbstLoesen()
        regel.onNodeWithTag("gewinn").assertIsDisplayed()
        regel.onNodeWithText("Zeit: 1:05").assertIsDisplayed()

        warteSekunden(100)
        assertEquals(1, zeit() / 60_000)
        assertTrue(zeit() < 67_000)

        regel.onNodeWithText("Ansehen").performClick()
        regel.onNodeWithTag("gewinn").assertDoesNotExist()
        regel.onNodeWithText("Gelöst!").performClick()
        regel.onNode(hasText("Neues Rätsel") and hasAnyAncestor(hasTestTag("gewinn"))).performClick()
        bisFertig { !modell.erzeugtGerade && !spiel.geloest }
        regel.waitForIdle()
        regel.onNodeWithTag("gewinn").assertDoesNotExist()
        assertTrue(spiel.zeit < 1_000)
    }

    @Test
    fun loesungZeigenOhneGewinnanzeige() {
        menue()
        regel.onNodeWithText("Lösung zeigen").performClick()
        regel.waitForIdle()
        assertTrue(spiel.geloest)
        regel.onNodeWithTag("gewinn").assertDoesNotExist()
    }

    private fun menue() = regel.onNodeWithTag("neues-spiel").performClick()

    private fun klick(text: String) = regel.onNodeWithText(text).performClick()

    private fun zweiFarben() {
        menue()
        klick("Zwei Farben")
        klick("Starten")
        bisFertig { !modell.erzeugtGerade && modell.spiel?.zweiFarben == true }
        regel.runOnUiThread { modell.neu(7, 7) }
        warten(7)
    }

    @Test
    fun jederModusBehaeltSeinRaetsel() {
        vorne(true)
        regel.onRoot().performTouchInput { down(ort(7)); up() }
        regel.waitForIdle()
        val klassisch = spiel.speichern()

        zweiFarben()
        warteSekunden(50)
        menue()
        klick("Klassisch")
        klick("Weiterspielen")
        regel.waitForIdle()
        // Die Zeit im anderen Modus zählt nicht für das klassische Rätsel.
        assertFalse(spiel.zweiFarben)
        assertEquals(1, spiel.zuege)
        assertEquals(klassisch.split(";").take(6), spiel.speichern().split(";").take(6))
        assertTrue(spiel.zeit < 5_000)

        menue()
        klick("Zwei Farben")
        klick("Weiterspielen")
        regel.waitForIdle()
        assertEquals(7, spiel.breite)
        assertEquals(50_000.0, spiel.zeit.toDouble(), 1_000.0)
    }

    @Test
    fun zweiFarbenSelbstLoesen() {
        vorne(true)
        zweiFarben()
        selbstLoesen()
        assertTrue(spiel.geloest)
        regel.onNodeWithTag("gewinn").assertIsDisplayed()
    }

    @Test
    fun rundumGiltErstFuersNaechsteRaetsel() {
        val vorher = spiel.speichern().split(";").take(6)
        menue()
        klick("Rundum")
        klick("Abbrechen")
        regel.waitForIdle()
        assertFalse(spiel.rundum)
        assertFalse(modell.rundum)
        assertEquals(vorher, spiel.speichern().split(";").take(6))

        menue()
        klick("Rundum")
        klick("Starten")
        bisFertig { !modell.erzeugtGerade && spiel.rundum }
        regel.waitForIdle()

        // Die Wiederholung rechts neben dem Feld ist dieselbe Kachel.
        val feld = (0 until 5).map { it * 5 }.first { spiel.zustand(it) != 15 }
        val alt = spiel.zustand(feld)
        val zelle = ort(1).x - ort(0).x
        regel.onRoot().performTouchInput { down(ort(feld) + Offset(5 * zelle, 0f)); up() }
        regel.waitForIdle()
        assertEquals(drehen(alt), spiel.zustand(feld))

        selbstLoesen()
        assertTrue(spiel.geloest)
    }

    private fun tippen() {
        regel.onNodeWithContentDescription("Tipp geben").performClick()
        regel.waitForIdle()
    }

    /** Die Mitte der Kachel liegt auf dem sichtbaren Spielfeld. */
    private fun sichtbar(feld: Int) =
        regel.onNodeWithTag("spielfeld").fetchSemanticsNode().boundsInRoot.contains(ort(feld))

    /** Stellt alle versorgten Felder richtig, bis kein Versorgtes mehr falsch steht. */
    private fun falscheRichtigDrehen() {
        regel.runOnUiThread {
            val ziel = spiel.aufgeloest()
            while (spiel.falscheStellen().isNotEmpty()) {
                val feld = spiel.falscheStellen().first()
                while (spiel.zustand(feld) != ziel.zustand(feld)) modell.antippen(feld, false)
            }
        }
        regel.waitForIdle()
    }

    @Test
    fun tippZeigtFalschVersorgtesUndZaehltEsEinmal() {
        // Die Quelle so drehen, dass etwas Versorgtes falsch steht.
        val ziel = spiel.aufgeloest()
        regel.runOnUiThread {
            var versuche = 0
            while (spiel.falscheStellen().isEmpty() && versuche++ < 100) modell.antippen(versuche % 25, false)
        }
        val falsch = spiel.falscheStellen()
        assertTrue(falsch.isNotEmpty())
        val zuege = spiel.zuege
        repeat(falsch.size + 1) { tippen() }
        assertEquals(falsch.size, spiel.tipps)
        assertEquals(zuege, spiel.zuege)
        assertTrue(falsch.all { spiel.zustand(it) != ziel.zustand(it) })

        selbstLoesen()
        regel.onNodeWithText("Tipps: ${falsch.size}").assertIsDisplayed()
    }

    @Test
    fun tippSpringtReihumZuOffenenStellen() {
        regel.runOnUiThread { modell.neu(25, 25) }
        warten(25)
        falscheRichtigDrehen()
        val stellen = spiel.offeneStellen()
        val zuege = spiel.zuege
        for (feld in stellen.take(3)) {
            tippen()
            assertTrue("Feld $feld", sichtbar(feld))
        }
        // Die letzte offene Stelle liegt weit weg vom Anfang.
        regel.runOnUiThread { repeat(stellen.size - 4) { modell.tipp() } }
        tippen()
        assertTrue(sichtbar(stellen.last()))
        tippen()
        assertTrue(sichtbar(stellen.first()))
        assertEquals(zuege, spiel.zuege)
        assertEquals(0, spiel.tipps)
    }

    @Test
    fun tippEntfaelltBeimGeloestenRaetsel() {
        selbstLoesen()
        regel.onNodeWithContentDescription("Tipp geben").assertIsNotEnabled()
    }

    @Test
    fun zweiFarbenWuerfeltDieBausteine() {
        menue()
        klick("Zwei Farben")
        regel.onNodeWithText("Farbwechsler").assertDoesNotExist()
        regel.onNodeWithText("Mischer").assertDoesNotExist()
        klick("Starten")
        bisFertig { !modell.erzeugtGerade && modell.spiel?.zweiFarben == true }
        regel.waitForIdle()
        assertTrue(spiel.hatWechsler || spiel.hatMischer)
        selbstLoesen()
        assertTrue(spiel.geloest)
    }

    @Test
    fun anleitungOeffnenUndZurueckInsMenue() {
        menue()
        klick("Anleitung")
        regel.onNodeWithTag("anleitung").assertExists()
        regel.onNodeWithText("Mischer").assertExists()
        klick("Zurück")
        regel.onNodeWithTag("anleitung").assertDoesNotExist()
        regel.onNodeWithText("Starten").assertExists()
    }

    @Test
    fun neustartNachRueckfrage() {
        val vorher = spiel.speichern().split(";")[4]
        regel.runOnUiThread { repeat(4) { modell.antippen(it, false) } }
        regel.runOnUiThread { modell.antippen(0, false) }
        regel.waitForIdle()
        menue()
        klick("Neustart")
        klick("Neu starten")
        assertEquals(0, spiel.zuege)
        assertEquals(vorher, spiel.speichern().split(";")[4])
        regel.onNodeWithText("Starten").assertDoesNotExist()
    }

    @Test
    fun antippenDreht() {
        val vorher = spiel.zustand(7)
        val punkt = ort(7)
        regel.onRoot().performTouchInput { down(punkt); up() }
        regel.waitForIdle()
        assertEquals(drehen(vorher), spiel.zustand(7))
        assertEquals(1, spiel.zuege)
    }

    /** Erster Finger auf [halt], nach [warten] ms tippt der zweite auf [ziel]. */
    private fun haltenUndTippen(halt: Offset, ziel: Offset, warten: Long = 200, dauer: Long = 80) {
        regel.onRoot().performTouchInput {
            down(0, halt)
            advanceEventTime(warten)
            down(1, ziel)
            advanceEventTime(dauer)
            up(1)
            up(0)
        }
        regel.waitForIdle()
    }

    @Test
    fun haltenUndMitZweitemFingerAntippenFixiert() {
        val vorher = spiel.zustand(3)
        val ansicht = modell.ansicht
        haltenUndTippen(ort(20), ort(3))
        assertTrue(spiel.istFest(3))
        assertFalse(spiel.istFest(20))
        assertEquals(vorher, spiel.zustand(3))
        assertEquals(0, spiel.zuege)
        assertEquals(ansicht, modell.ansicht)

        // Ohne Halten dreht ein fixiertes Feld nicht.
        tippeFeld(3)
        assertEquals(vorher, spiel.zustand(3))

        haltenUndTippen(ort(20), ort(3))
        assertFalse(spiel.istFest(3))
    }

    @Test
    fun mehrereFelderBeiEinemHalten() {
        val halt = ort(20)
        val a = ort(3)
        val b = ort(4)
        regel.onRoot().performTouchInput {
            down(0, halt)
            advanceEventTime(200)
            down(1, a)
            up(1)
            advanceEventTime(100)
            down(1, b)
            up(1)
            // Leichtes Zittern des ruhenden Fingers verschiebt nichts.
            moveBy(0, Offset(12f, 0f))
            up(0)
        }
        regel.waitForIdle()
        assertTrue(spiel.istFest(3) && spiel.istFest(4))
        assertEquals(0, spiel.zuege)
    }

    @Test
    fun zweiFingerZugleichOderLangeFixierenNicht() {
        haltenUndTippen(ort(20), ort(3), warten = 0)
        haltenUndTippen(ort(20), ort(3), dauer = 900)
        assertFalse(spiel.istFest(3))
        assertEquals(0, spiel.zuege)
    }

    @Test
    fun zoomenFixiertNicht() {
        val halt = ort(20)
        val ziel = ort(3)
        regel.onRoot().performTouchInput {
            down(0, halt)
            advanceEventTime(200)
            down(1, ziel)
            repeat(4) {
                updatePointerBy(1, Offset(40f, 0f))
                move()
            }
            up(1)
            up(0)
        }
        regel.waitForIdle()
        assertFalse(spiel.istFest(3))
        assertEquals(0, spiel.zuege)
    }

    @Test
    fun langesDrueckenFixiertNicht() {
        val punkt = ort(3)
        regel.onRoot().performTouchInput { down(punkt); advanceEventTime(2_000); up() }
        regel.waitForIdle()
        assertFalse(spiel.istFest(3))
        assertEquals(1, spiel.zuege)
    }

    @Test
    fun ziehenDrehtNicht() {
        val punkt = ort(12)
        regel.onRoot().performTouchInput { down(punkt); moveBy(Offset(120f, 0f)); up() }
        regel.waitForIdle()
        assertEquals(0, spiel.zuege)
    }

    @Test
    fun abgebrocheneGesteDrehtNicht() {
        val punkt = ort(12)
        regel.onRoot().performTouchInput { down(punkt); cancel() }
        regel.waitForIdle()
        assertEquals(0, spiel.zuege)
    }

    @Test
    fun zweiFingerZoomen() {
        regel.runOnUiThread { modell.neu(15, 15) }
        warten(15)
        val mitte = ort(7 * 15 + 7)
        regel.onRoot().performTouchInput {
            down(0, mitte - Offset(200f, 0f))
            down(1, mitte + Offset(200f, 0f))
            repeat(5) {
                updatePointerBy(0, Offset(20f, 0f))
                updatePointerBy(1, Offset(-20f, 0f))
                move()
            }
            up(0)
            up(1)
        }
        regel.waitForIdle()
        // 15×15 beginnt bei 44 dp = 132 px; zusammengeführte Finger verkleinern.
        assertTrue(modell.ansicht!!.zelle < 130f)
        assertEquals(0, spiel.zuege)
    }

    private fun stiftTippen(punkt: Offset, taste: Int) {
        fun ereignis(aktion: Int, zustand: Int, zeit: Long) {
            val art = MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_STYLUS
            }
            val lage = MotionEvent.PointerCoords().apply {
                x = punkt.x
                y = punkt.y
                pressure = 1f
                size = 1f
            }
            val e = MotionEvent.obtain(
                1_000, 1_000 + zeit, aktion, 1, arrayOf(art), arrayOf(lage),
                0, zustand, 1f, 1f, 0, 0, InputDevice.SOURCE_STYLUS, 0,
            )
            regel.activity.window.decorView.dispatchTouchEvent(e)
            e.recycle()
        }
        regel.runOnUiThread {
            ereignis(MotionEvent.ACTION_DOWN, taste, 0)
            ereignis(MotionEvent.ACTION_UP, 0, 50)
        }
        regel.waitForIdle()
    }

    @Test
    fun stiftOhneTasteDreht() {
        stiftTippen(ort(3), 0)
        assertEquals(1, spiel.zuege)
        assertFalse(spiel.istFest(3))
    }

    @Test
    fun stifttasteBewirktNichtsMehr() {
        for (taste in listOf(
            MotionEvent.BUTTON_STYLUS_PRIMARY,
            MotionEvent.BUTTON_STYLUS_SECONDARY,
            MotionEvent.BUTTON_SECONDARY,
        )) {
            stiftTippen(ort(3), taste)
        }
        assertFalse(spiel.istFest(3))
        assertEquals(3, spiel.zuege)
    }

    private fun tippeFeld(feld: Int) {
        val punkt = ort(feld)
        regel.onRoot().performTouchInput { down(punkt); up() }
        regel.waitForIdle()
    }

    private fun tippeKnopf(knopf: Offset = schaltKnopf(), dauer: Long = 100) {
        regel.onRoot().performTouchInput { down(knopf); advanceEventTime(dauer); up() }
        regel.waitForIdle()
    }

    @Test
    fun schalterSchaltetUmAuchBeiLangemDruck() {
        tippeKnopf()
        regel.onNodeWithText("Fixieren: an").assertIsDisplayed()
        tippeFeld(3)
        tippeFeld(4)
        assertTrue(spiel.istFest(3) && spiel.istFest(4))
        assertEquals(0, spiel.zuege)

        tippeKnopf(dauer = 900)
        regel.onNodeWithText("Fixieren: aus").assertIsDisplayed()
        tippeFeld(7)
        assertFalse(spiel.istFest(7))
        assertEquals(1, spiel.zuege)
    }

    @Test
    fun neuesRaetselSchaltetFixierenAus() {
        tippeKnopf()
        assertTrue(modell.fixierenAn)
        menue()
        klick("Starten")
        regel.onNodeWithText("Verwerfen").assertDoesNotExist()
        bisFertig { !modell.erzeugtGerade && !modell.fixierenAn }
    }

    @Test
    fun verwerfenFragtNach() {
        val punkt = ort(7)
        regel.onRoot().performTouchInput { down(punkt); up() }
        menue()
        klick("9×9")
        klick("Starten")
        klick("Weiterspielen")
        regel.waitForIdle()
        assertEquals(5, spiel.breite)
        klick("Starten")
        klick("Verwerfen")
        warten(9)
    }

    @Test
    fun eigeneGroesseErstellen() {
        menue()
        klick("Eigene")
        regel.onNodeWithContentDescription("Breite erhöhen").performClick()
        regel.onNodeWithContentDescription("Höhe verringern").performClick()
        klick("Übernehmen")
        klick("Starten")
        bisFertig { spiel.breite == 6 && spiel.hoehe == 4 }
    }
}
