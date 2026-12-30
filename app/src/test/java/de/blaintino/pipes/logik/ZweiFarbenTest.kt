package de.blaintino.pipes.logik

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ZweiFarbenTest {

    private fun Spiel.zustaende() = IntArray(anzahl) { zustand(it) }
    private fun Spiel.tanks() = IntArray(anzahl) { tank(it) }

    private fun Spiel.loeser() =
        Loeser(breite, hoehe, zustaende(), quellfelder(), tanks(), rundum, artfelder())

    /** Unabhängige Gegenprobe: zählt alle Lösungen durch Probieren. */
    private fun anzahlLoesungen(spiel: Spiel): Int {
        val b = spiel.breite
        val h = spiel.hoehe
        val quellen = spiel.quellfelder()
        val tanks = spiel.tanks()
        val wahl = IntArray(b * h)
        fun suche(i: Int): Int {
            if (i == b * h) return if (istGeloest(wahl, b, h, quellen, tanks, spiel.rundum, spiel.artfelder())) 1 else 0
            var summe = 0
            var z = spiel.zustand(i)
            val gesehen = HashSet<Int>()
            repeat(4) {
                if (gesehen.add(z)) {
                    wahl[i] = z
                    val m = arme(z)
                    val oben = i >= b && arme(wahl[i - b]) and SUED != 0
                    val links = i % b > 0 && arme(wahl[i - 1]) and OST != 0
                    if ((m and NORD != 0) == oben && (m and WEST != 0) == links &&
                        !(i % b == b - 1 && m and OST != 0) && !(i >= b * (h - 1) && m and SUED != 0)
                    ) {
                        summe += suche(i + 1)
                    }
                }
                z = drehen(z)
            }
            return summe
        }
        return suche(0)
    }

    @Test
    fun brueckenFuehrenZweiGetrennteLeitungen() {
        for (z in listOf(BRUECKE_GERADE, BRUECKE_NO, BRUECKE_OS)) {
            assertEquals(15, kanalArme(z, 0) or kanalArme(z, 1))
            assertEquals(0, kanalArme(z, 0) and kanalArme(z, 1))
        }
        assertEquals(BRUECKE_GERADE, drehen(BRUECKE_GERADE))
        assertEquals(BRUECKE_OS, drehen(BRUECKE_NO))
        assertEquals(BRUECKE_NO, drehen(BRUECKE_OS))
    }

    @Test
    fun verbundeneQuellenSindKeineLoesung() {
        // Eine Reihe von oben links nach unten rechts verbindet beide Quellen.
        val q = quellen(3, 3, true)
        val felder = intArrayOf(OST, OST or WEST, WEST or SUED, 0, 0, NORD or SUED, 0, 0, NORD)
        assertFalse(istGeloest(felder, 3, 3, q))
        assertEquals(TUERKIS or VIOLETT, netz(felder, 3, 3, q)[q[0] * 2])
    }

    @Test
    fun jedesRaetselHatGenauEineLoesung() {
        val zufall = Random(11)
        for ((b, h) in listOf(3 to 3, 4 to 4, 5 to 5, 6 to 5)) {
            repeat(60) {
                val spiel = GeneratorZwei.erzeuge(b, h, zufall)
                assertFalse(spiel.geloest)
                assertEquals("${b}×$h", 1, anzahlLoesungen(spiel))
                val fertig = spiel.aufgeloest()
                assertTrue(fertig.geloest)
                assertTrue("leere Kachel", fertig.zustaende().none { it == 0 })
                assertFalse(fertig.farbkontakt)
                assertEquals(b * h, fertig.anzahlVerbunden)
            }
        }
    }

    @Test
    fun grosseFelderMitBrueckenUndTanks() {
        val zufall = Random(12)
        for ((b, h) in listOf(9 to 9, 15 to 15, 25 to 25, 50 to 50, 3 to 50, 50 to 5)) {
            val start = System.nanoTime()
            val spiel = GeneratorZwei.erzeuge(b, h, zufall)
            val ms = (System.nanoTime() - start) / 1_000_000
            val bruecken = (0 until b * h).count { istBruecke(spiel.zustand(it)) }
            val tanks = (0 until b * h).count { spiel.tank(it) != 0 }
            println("$b×$h: $ms ms, $bruecken Brücken, $tanks Tanks")
            val loeser = spiel.loeser()
            assertTrue(loeser.loesen())
            assertArrayEquals(spiel.aufgeloest().zustaende(), loeser.loesung())
            assertTrue("leere Kachel", spiel.zustaende().none { it == 0 })
            val loesung = spiel.aufgeloest()
            val violett = (0 until b * h).count { loesung.farbe(it, 0) == VIOLETT }
            assertTrue("Farben ausgewogen: $violett von ${b * h}", violett > b * h / 4 && violett < b * h * 3 / 4)
            val tankfarben = (0 until b * h).map { spiel.tank(it) }.filter { it != 0 }.toSet()
            assertEquals("Tank je Farbe", setOf(TUERKIS, VIOLETT), tankfarben)
            if (b >= 9 && h >= 9) assertTrue("Brücken", bruecken > b * h / 100)
        }
    }

    @Test
    fun ohneDieTanksBleibenStellenOffen() {
        val zufall = Random(15)
        for ((b, anzahl) in listOf(9 to 20, 15 to 10, 25 to 3)) {
            var offen = 0
            var kreuze = 0
            repeat(anzahl) {
                val spiel = GeneratorZwei.erzeuge(b, b, zufall)
                val ohne = Loeser(b, b, spiel.zustaende(), spiel.quellfelder())
                assertTrue(ohne.loesen())
                offen += (0 until b * b).count { !ohne.istEindeutig(it) }
                kreuze += (0 until b * b).count { spiel.zustand(it) == 15 || spiel.zustand(it) == BRUECKE_GERADE }
            }
            val felder = b * b * anzahl
            println("$b×$b: ohne Tanks ${100 * offen / felder} % offen, ${100.0 * kreuze / felder} % Kreuze und gerade Brücken")
            assertTrue("$b: nur $offen von $felder offen", offen > felder / 10)
            assertTrue("$b: $kreuze Kreuze auf $felder Felder", kreuze < felder * 0.06)
        }
    }

    @Test
    fun rundumRaetselSindEindeutigUndBleibenBeimSpeichernRundum() {
        val zufall = Random(21)
        for (zwei in listOf(false, true)) for (b in listOf(3, 4, 5, 9, 15)) repeat(5) {
            val spiel = if (zwei) {
                GeneratorZwei.erzeuge(b, b, zufall, rund = true)
            } else {
                Generator.erzeuge(b, b, zufall, rund = true)
            }
            assertTrue(spiel.rundum)
            assertFalse(spiel.geloest)
            val loeser = Loeser(b, b, spiel.zustaende(), spiel.quellfelder(), spiel.tanks(), rund = true)
            assertTrue(loeser.loesen())
            assertArrayEquals(spiel.aufgeloest().zustaende(), loeser.loesung())
            assertTrue(spiel.aufgeloest().geloest)
            val geladen = Spiel.laden(spiel.speichern())!!
            assertTrue(geladen.rundum)
            assertEquals(spiel.speichern(), geladen.speichern())
        }
    }

    @Test
    fun rundumNachbarnSchliessenUeberDenRand() {
        assertEquals(20, nachbar(0, NORD, 5, 5, rund = true))
        assertEquals(4, nachbar(0, WEST, 5, 5, rund = true))
        assertEquals(0, nachbar(4, OST, 5, 5, rund = true))
        assertEquals(2, nachbar(22, SUED, 5, 5, rund = true))
        assertEquals(-1, nachbar(0, NORD, 5, 5, rund = false))
    }

    @Test
    fun offeneStellenSindLeerGenauBeiGeloestemRaetsel() {
        val zufall = Random(31)
        for (zwei in listOf(false, true)) for (rund in listOf(false, true)) repeat(10) {
            var spiel = if (zwei) {
                GeneratorZwei.erzeuge(7, 7, zufall, rund = rund)
            } else {
                Generator.erzeuge(7, 7, zufall, rund = rund)
            }
            assertTrue(spiel.offeneStellen().isNotEmpty())
            assertTrue(spiel.aufgeloest().offeneStellen().isEmpty())
            // Auch unterwegs: ohne offene Stellen ist gelöst, und jedes unversorgte Feld ist dabei.
            repeat(200) {
                spiel = spiel.gedreht(zufall.nextInt(49))
                val offen = spiel.offeneStellen()
                assertEquals(spiel.geloest, offen.isEmpty())
                for (i in 0 until 49) if (!spiel.istVerbunden(i)) assertTrue(i in offen)
            }
        }
    }

    @Test
    fun quellenWechselnHaltenAbstandUndWerdenGespeichert() {
        val zufall = Random(41)
        for (rund in listOf(false, true)) for (b in listOf(3, 5, 9, 15)) {
            val plaetze = HashSet<List<Int>>()
            repeat(12) {
                val spiel = GeneratorZwei.erzeuge(b, b, zufall, rund = rund)
                val (a, c) = spiel.quellfelder().toList()
                assertTrue(abstand(a, c, b, b, rund) >= mindestabstand(b, b))
                assertEquals(TUERKIS, spiel.quellfarbe(a))
                assertEquals(VIOLETT, spiel.quellfarbe(c))
                plaetze.add(listOf(a, c))
                val geladen = Spiel.laden(spiel.speichern())!!
                assertArrayEquals(spiel.quellfelder(), geladen.quellfelder())
                assertEquals(spiel.speichern(), geladen.speichern())
            }
            assertTrue("$b: nur ${plaetze.size} verschiedene Plätze", plaetze.size > 6)
        }
    }

    @Test
    fun aeltererStandOhneQuellenBehaeltDieFestenPlaetze() {
        val spiel = GeneratorZwei.erzeuge(5, 5, Random(2))
        val alt = spiel.speichern().split(";").filterNot { it.startsWith("Q") }.joinToString(";")
        assertArrayEquals(quellen(5, 5, true), Spiel.laden(alt)!!.quellfelder())
    }

    @Test
    fun falscheStellenSindVersorgtUndWeichenVonDerLoesungAb() {
        val zufall = Random(51)
        for (zwei in listOf(false, true)) for (rund in listOf(false, true)) repeat(5) {
            var spiel = if (zwei) {
                GeneratorZwei.erzeuge(9, 9, zufall, rund = rund)
            } else {
                Generator.erzeuge(9, 9, zufall, rund = rund)
            }
            val ziel = spiel.aufgeloest()
            repeat(200) {
                spiel = spiel.gedreht(zufall.nextInt(81))
                val erwartet = (0 until 81).filter { i ->
                    spiel.zustand(i) != ziel.zustand(i) && (spiel.farbe(i, 0) != 0 || spiel.farbe(i, 1) != 0)
                }
                assertEquals(erwartet, spiel.falscheStellen().sorted())
            }
            val feld = spiel.falscheStellen().firstOrNull() ?: return@repeat
            val mit = spiel.mitTipp(feld)
            assertEquals(1, mit.tipps)
            assertEquals(1, mit.mitTipp(feld).tipps)
            val geladen = Spiel.laden(mit.speichern())!!
            assertEquals(1, geladen.tipps)
            assertEquals(mit.speichern(), geladen.speichern())
        }
    }

    @Test
    fun wechslerTauschtDieFarbeUndVerraetBeruehrungen() {
        // Eine Reihe: Quelle, Wechsler, Endstück. Hinter dem Wechsler ist es violett.
        val felder = intArrayOf(OST, OST or WEST, WEST, OST, OST or WEST, WEST)
        val art = intArrayOf(NORMAL, WECHSLER, NORMAL, NORMAL, NORMAL, NORMAL)
        val farben = netz(felder, 3, 2, intArrayOf(0, 3), art = art)
        assertEquals(TUERKIS, farben[0])
        assertEquals(TUERKIS, farben[1 * KANAELE + 1]) // Westseite des Wechslers (zweiter Anschluss)
        assertEquals(VIOLETT, farben[1 * KANAELE]) // Ostseite
        assertEquals(VIOLETT, farben[2 * KANAELE])
        // Sind beide Quellen über den Wechsler verbunden, gilt das als Berührung.
        val verbunden = netz(felder, 3, 2, intArrayOf(0, 2), art = art)
        assertEquals(TUERKIS or VIOLETT, verbunden[0])
        assertEquals(TUERKIS or VIOLETT, verbunden[2 * KANAELE])
    }

    @Test
    fun raetselMitWechslernSindEindeutigUndBrauchenSie() {
        val zufall = Random(61)
        for (rund in listOf(false, true)) for ((b, anzahl) in listOf(3 to 10, 5 to 20, 9 to 80, 15 to 3)) {
            var offen = 0
            repeat(anzahl) {
                val spiel = GeneratorZwei.erzeuge(b, b, zufall, rund = rund, mitWechslern = true)
                assertTrue(spiel.hatWechsler || b < 5)
                for (i in 0 until b * b) if (spiel.art(i) == WECHSLER) assertEquals(2, Integer.bitCount(spiel.zustand(i)))
                val loeser = spiel.loeser()
                assertTrue(loeser.loesen())
                assertArrayEquals(spiel.aufgeloest().zustaende(), loeser.loesung())
                assertTrue(spiel.aufgeloest().geloest)
                if (b == 3 && !rund) assertEquals(1, anzahlLoesungen(spiel))
                val geladen = Spiel.laden(spiel.speichern())!!
                assertArrayEquals(spiel.artfelder(), geladen.artfelder())
                assertEquals(spiel.speichern(), geladen.speichern())
                val ohne = Loeser(
                    b, b, spiel.zustaende(), spiel.quellfelder(), spiel.tanks(), rund,
                    spiel.artfelder(), wechslerUnbekannt = true,
                )
                assertTrue(ohne.loesen())
                offen += (0 until b * b).count { !ohne.istEindeutig(it) }
            }
            println("Wechsler $b×$b rund=$rund: ${100 * offen / (b * b * anzahl)} % ohne sie offen")
            if (b >= 9) assertTrue("$b: nur $offen offen", offen > b * b * anzahl / 10)
        }
    }

    @Test
    fun keinWechslerStehtInEinemGoldenenNetz() {
        val zufall = Random(23)
        for (rund in listOf(false, true)) for (b in listOf(5, 9, 15)) repeat(40) {
            val spiel = GeneratorZwei.erzeuge(b, b, zufall, rund = rund, mitWechslern = true, mitMischern = true)
            val loesung = spiel.aufgeloest()
            for (i in 0 until b * b) if (spiel.art(i) == WECHSLER) assertTrue(loesung.farbe(i, 0) != GOLD)
        }
    }

    @Test
    fun neustartStelltDenAnfangWiederHer() {
        val zufall = Random(5)
        val anfang = GeneratorZwei.erzeugeGemischt(9, 9, zufall)
        var gespielt = anfang.mitZeit(7000).mitTipp(3)
        repeat(30) { gespielt = gespielt.gedreht(zufall.nextInt(81)) }
        gespielt = gespielt.fixierungGewechselt(4)
        val neu = Spiel.laden(gespielt.speichern())!!.neugestartet()
        assertArrayEquals(anfang.zustaende(), neu.zustaende())
        assertEquals(0, neu.zuege)
        assertEquals(7000, neu.zeit)
        assertEquals(1, neu.tipps)
        assertTrue((0 until 81).none { neu.istFest(it) })
        // Gelöst beginnt alles bei null.
        val nachLoesung = gespielt.aufgeloest().neugestartet()
        assertEquals(0, nachLoesung.zeit)
        assertEquals(0, nachLoesung.tipps)
        assertTrue(!nachLoesung.aufgedeckt && !nachLoesung.geloest)
        // Ein alter Stand ohne Startstellungen wird neu verdreht.
        val alt = gespielt.speichern().split(";").filterNot { it.startsWith("S") }.joinToString(";")
        val ersatz = Spiel.laden(alt)!!.neugestartet(zufall)
        assertTrue(!ersatz.geloest && ersatz.zuege == 0)
        assertArrayEquals(anfang.aufgeloest().zustaende(), ersatz.aufgeloest().zustaende())
    }

    @Test
    fun jedesGemischteRaetselHatZweiBausteine() {
        val zufall = Random(41)
        val gesehen = HashMap<String, Int>()
        var boegen = 0
        for (rund in listOf(false, true)) repeat(60) {
            val spiel = GeneratorZwei.erzeugeGemischt(9, 9, zufall, rund = rund)
            val felder = 0 until spiel.anzahl
            val bruecke = felder.any { istBruecke(spiel.zustand(it)) }
            boegen += felder.count { spiel.zustand(it) == BRUECKE_NO || spiel.zustand(it) == BRUECKE_OS }
            val paar = listOfNotNull("B".takeIf { bruecke }, "W".takeIf { spiel.hatWechsler }, "M".takeIf { spiel.hatMischer })
            gesehen.merge(paar.joinToString(""), 1, Int::plus)
            assertTrue(felder.any { spiel.tank(it) != 0 })
            val loeser = spiel.loeser()
            assertTrue(loeser.loesen())
            assertArrayEquals(spiel.aufgeloest().zustaende(), loeser.loesung())
        }
        println("Paare: $gesehen, Doppelbögen: $boegen")
        assertEquals(setOf("BW", "BM", "WM"), gesehen.keys)
        assertTrue(boegen > 0)
    }

    @Test
    fun wechslerAmRandBringenDieErzeugungNichtZumAbsturz() {
        val zufall = Random(8)
        repeat(300) { GeneratorZwei.erzeuge(4, 4, zufall, mitWechslern = true) }
    }

    @Test
    fun mischerGibtGoldNurAusTuerkisUndViolett() {
        // Oben: türkise Quelle, Mischer, violette Quelle; der Ausgang zeigt nach unten.
        val felder = intArrayOf(OST, WEST or OST or SUED, WEST, OST, NORD or WEST or OST, WEST)
        val art = IntArray(6).also { it[1] = MISCHER }
        assertEquals(SUED, ausgang(felder[1]))
        val farben = netz(felder, 3, 2, intArrayOf(0, 2), art = art)
        assertEquals(GOLD, farben[1 * KANAELE])
        assertEquals(GOLD, farben[3 * KANAELE])
        assertEquals(GOLD, farben[5 * KANAELE])
        // Nur ein Eingang versorgt (die violette Quelle zeigt weg): es fließt nichts.
        val weggedreht = felder.copyOf().also { it[2] = OST }
        val nurEine = netz(weggedreht, 3, 2, intArrayOf(0, 2), art = art)
        assertEquals(0, nurEine[1 * KANAELE])
    }

    @Test
    fun raetselMitMischernSindEindeutigUndHabenGold() {
        val zufall = Random(71)
        for (rund in listOf(false, true)) for (wechsler in listOf(false, true)) {
            for ((b, anzahl) in listOf(5 to 30, 9 to 10, 15 to 3)) {
                var gold = 0
                var leitungen = 0
                repeat(anzahl) {
                    val spiel = GeneratorZwei.erzeuge(b, b, zufall, rund = rund, mitWechslern = wechsler, mitMischern = true)
                    assertTrue(spiel.hatMischer)
                    val loeser = spiel.loeser()
                    assertTrue(loeser.loesen())
                    val fertig = spiel.aufgeloest()
                    assertArrayEquals(fertig.zustaende(), loeser.loesung())
                    assertTrue(fertig.geloest)
                    for (i in 0 until b * b) for (k in 0 until kanalzahl(fertig.zustand(i), fertig.art(i))) {
                        leitungen++
                        if (fertig.farbe(i, k) == GOLD) gold++
                    }
                    val geladen = Spiel.laden(spiel.speichern())!!
                    assertArrayEquals(spiel.artfelder(), geladen.artfelder())
                    assertEquals(spiel.speichern(), geladen.speichern())
                }
                println("Mischer $b×$b rund=$rund wechsler=$wechsler: ${100 * gold / leitungen} % Gold")
                assertTrue("$b: zu wenig Gold", gold >= leitungen * 15 / 100)
            }
        }
    }

    @Test
    fun mischerKommenAufKleinenUndSchmalenFeldernNichtInEineEndlosschleife() {
        val zufall = Random(5)
        for ((b, h) in listOf(3 to 3, 4 to 9, 5 to 5, 5 to 30, 30 to 5)) repeat(5) {
            GeneratorZwei.erzeuge(b, h, zufall, mitMischern = true)
        }
    }

    @Test
    fun falschFixierteFelderWerdenGefunden() {
        val spiel = GeneratorZwei.erzeuge(5, 5, Random(3))
        val ziel = spiel.aufgeloest()
        val falsch = (0 until 25).first { spiel.zustand(it) != ziel.zustand(it) }
        val richtig = (0 until 25).first { spiel.zustand(it) == ziel.zustand(it) }
        assertTrue(spiel.falschFixierte().isEmpty())
        val fixiert = spiel.fixierungGewechselt(falsch).fixierungGewechselt(richtig)
        assertEquals(listOf(falsch), fixiert.falschFixierte())
    }

    @Test
    fun geradeBrueckeZaehltNichtAlsZug() {
        val zufall = Random(13)
        var spiel: Spiel
        var feld: Int
        do {
            spiel = GeneratorZwei.erzeuge(9, 9, zufall)
            feld = (0 until 81).indexOfFirst { spiel.zustand(it) == BRUECKE_GERADE }
        } while (feld < 0)
        assertSame(spiel, spiel.gedreht(feld))
    }

    @Test
    fun speichernUndLaden() {
        val spiel = GeneratorZwei.erzeuge(9, 7, Random(14)).gedreht(0).fixierungGewechselt(1).mitZeit(500)
        val kopie = Spiel.laden(spiel.speichern())!!
        assertTrue(kopie.zweiFarben)
        assertEquals(spiel.speichern(), kopie.speichern())
    }
}
