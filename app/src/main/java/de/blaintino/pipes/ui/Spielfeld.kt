package de.blaintino.pipes.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.blaintino.pipes.Sprung
import de.blaintino.pipes.logik.Ansicht
import de.blaintino.pipes.logik.NORD
import de.blaintino.pipes.logik.OST
import de.blaintino.pipes.logik.Rechner
import de.blaintino.pipes.logik.SUED
import de.blaintino.pipes.logik.Spiel
import de.blaintino.pipes.logik.WEST
import de.blaintino.pipes.logik.BRUECKE_GERADE
import de.blaintino.pipes.logik.TUERKIS
import de.blaintino.pipes.logik.VIOLETT
import de.blaintino.pipes.logik.istBruecke
import de.blaintino.pipes.logik.GOLD
import de.blaintino.pipes.logik.WECHSLER
import de.blaintino.pipes.logik.ausgang
import de.blaintino.pipes.logik.istMischer
import de.blaintino.pipes.logik.drehen
import de.blaintino.pipes.logik.gegenueber
import de.blaintino.pipes.logik.MISCHER
import de.blaintino.pipes.logik.RICHTUNGEN
import de.blaintino.pipes.logik.kanalArme
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Das Spielfeld auf einer Canvas. Antippen meldet [antippen], Ziehen verschiebt, zwei Finger zoomen.
 * Fixiert wird, wenn [fixierenAn] zutrifft (Fixieren-Knopf), mit der rechten Maustaste oder durch
 * Antippen mit einem zweiten Finger, während der erste ruhig liegt.
 */
@Composable
fun Spielfeld(
    spiel: Spiel,
    ansicht: Ansicht?,
    ansichtSetzen: (Ansicht) -> Unit,
    fixierenAn: () -> Boolean,
    antippen: (feld: Int, fixieren: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Sprung zu einem Feld (rot, wenn es falsch steht); danach meldet sich [sprungBeendet]. */
    sprung: Sprung? = null,
    sprungBeendet: () -> Unit = {},
) {
    val dichte = LocalDensity.current.density
    var groesse by remember { mutableStateOf(IntSize.Zero) }
    val rechner = remember(spiel.breite, spiel.hoehe, spiel.rundum, groesse, dichte) {
        if (groesse == IntSize.Zero) {
            null
        } else {
            Rechner(spiel.breite, spiel.hoehe, groesse.width.toFloat(), groesse.height.toFloat(), dichte, spiel.rundum)
        }
    }
    val sicht = rechner?.let { r -> ansicht?.let(r::begrenzt) ?: r.start() }

    // Die Gestenbehandlung läuft durch und liest immer die neuesten Werte.
    val aktRechner by rememberUpdatedState(rechner)
    val aktSicht by rememberUpdatedState(sicht)
    val aktSetzen by rememberUpdatedState(ansichtSetzen)
    val aktFixieren by rememberUpdatedState(fixierenAn)
    val aktAntippen by rememberUpdatedState(antippen)

    // Zum gesuchten Feld springen und es kurz aufleuchten lassen.
    val leuchten = remember { Animatable(0f) }
    LaunchedEffect(sprung) {
        val r = aktRechner
        val s = aktSicht
        if (sprung == null || r == null || s == null) return@LaunchedEffect
        aktSetzen(r.zentriert(s, sprung.feld))
        leuchten.snapTo(1f)
        leuchten.animateTo(0f, tween(durationMillis = 1_800, easing = FastOutLinearInEasing))
        sprungBeendet()
    }

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged { groesse = it }
            .testTag("spielfeld")
            .semantics { contentDescription = "Spielfeld ${spiel.breite} mal ${spiel.hoehe}" }
            .pointerInput(Unit) {
                val toleranz = 10.dp.toPx()
                // Zwei Finger liegen beim Antippen weniger ruhig als einer.
                val zoomToleranz = 16.dp.toPx()
                awaitEachGesture {
                    val erster = awaitFirstDown(requireUnconsumed = false)
                    var rechteTaste = currentEvent.mitRechterMaustaste()
                    var gezogen = false
                    var mehrereFinger = false
                    var gezoomt = false
                    var abgebrochen = false
                    // Wo und wann jeder weitere Finger aufgesetzt hat.
                    val weitere = HashMap<PointerId, PointerInputChange>()
                    // Zwischen zwei Ereignissen ist die Ansicht noch nicht neu gezeichnet.
                    var lokal = aktSicht
                    while (true) {
                        val ereignis = awaitPointerEvent()
                        rechteTaste = rechteTaste || ereignis.mitRechterMaustaste()
                        // Schon verbraucht heißt: Das System hat die Geste abgebrochen.
                        abgebrochen = abgebrochen || ereignis.changes.any { it.isConsumed }
                        val unten = ereignis.changes.filter { it.pressed }
                        for (finger in unten) {
                            if (finger.id != erster.id) weitere.getOrPut(finger.id) { finger }
                        }
                        val r = aktRechner
                        val alt = lokal
                        var neu = alt
                        if (unten.size >= 2) {
                            mehrereFinger = true
                            // Erst wenn sich ein Finger bewegt, ist es Zoomen und kein Antippen.
                            gezoomt = gezoomt || unten.any {
                                val start = if (it.id == erster.id) erster else weitere.getValue(it.id)
                                (it.position - start.position).getDistance() > zoomToleranz
                            }
                            if (gezoomt && r != null && alt != null) {
                                val mitte = ereignis.calculateCentroid()
                                val schub = ereignis.calculatePan()
                                val naeher = r.gezoomt(alt, ereignis.calculateZoom(), mitte.x, mitte.y)
                                neu = r.verschoben(naeher, schub.x, schub.y)
                            }
                        } else if (unten.size == 1) {
                            val finger = unten.first()
                            if (finger.id == erster.id &&
                                (finger.position - erster.position).getDistance() >
                                if (mehrereFinger) zoomToleranz else toleranz
                            ) {
                                gezogen = true
                            }
                            if ((gezogen || gezoomt) && r != null && alt != null) {
                                val schub = finger.positionChange()
                                neu = r.verschoben(alt, schub.x, schub.y)
                            }
                        }
                        if (neu != null && neu != alt) {
                            lokal = neu
                            aktSetzen(neu)
                        }

                        // Ein Finger liegt ruhig, ein zweiter tippt: das Feld unter ihm fixieren.
                        val haelt = unten.size == 1 && unten.first().id == erster.id
                        if (haelt && !gezogen && !gezoomt && !abgebrochen && weitere.size >= 1) {
                            for (finger in ereignis.changes) {
                                val start = weitere[finger.id] ?: continue
                                if (finger.pressed || !finger.previousPressed) continue
                                if (start.uptimeMillis - erster.uptimeMillis < ERST_HALTEN_MS) continue
                                if (finger.uptimeMillis - start.uptimeMillis >= TIPPEN_BIS_MS) continue
                                val rechner = aktRechner ?: continue
                                val s = lokal ?: continue
                                val feld = rechner.feld(s, start.position.x, start.position.y)
                                if (feld >= 0) aktAntippen(feld, true)
                            }
                        }
                        ereignis.changes.forEach { it.consume() }
                        if (unten.isEmpty()) break
                    }
                    if (!gezogen && !mehrereFinger && !abgebrochen) {
                        val r = aktRechner
                        val s = lokal
                        if (r != null && s != null) {
                            val feld = r.feld(s, erster.position.x, erster.position.y)
                            if (feld >= 0) aktAntippen(feld, rechteTaste || aktFixieren())
                        }
                    }
                }
            },
    ) {
        if (sicht != null) zeichne(spiel, sicht, sprung, leuchten.value)
    }
}

/** So lange liegt der erste Finger mindestens, bevor der zweite zum Fixieren tippt. */
private const val ERST_HALTEN_MS = 100L

/** Länger aufliegen ist kein Antippen mehr. */
private const val TIPPEN_BIS_MS = 500L

/** Rechte Maustaste, etwa an DeX. Der Stift verhält sich wie ein Finger, seine Taste zählt nicht. */
private fun PointerEvent.mitRechterMaustaste(): Boolean =
    changes.firstOrNull()?.type == PointerType.Mouse && buttons.isSecondaryPressed

private fun DrawScope.zeichne(spiel: Spiel, sicht: Ansicht, markiert: Sprung?, staerke: Float) {
    val zelle = sicht.zelle
    val links = size.width / 2 - sicht.x * zelle
    val oben = size.height / 2 - sicht.y * zelle
    // Sichtbare Spalten und Zeilen; mit Rand enden sie am Feld, rundum geht es endlos weiter.
    var spalten = floor(-links / zelle).toInt() until ceil((size.width - links) / zelle).toInt()
    var zeilen = floor(-oben / zelle).toInt() until ceil((size.height - oben) / zelle).toInt()
    if (!spiel.rundum) {
        spalten = spalten.first.coerceAtLeast(0) until (spalten.last + 1).coerceAtMost(spiel.breite)
        zeilen = zeilen.first.coerceAtLeast(0) until (zeilen.last + 1).coerceAtMost(spiel.hoehe)
    }
    // Rundum ist ein volles Feld um die Bildmitte hell, die Wiederholungen sind abgedunkelt.
    val hellSpalte = (sicht.x - spiel.breite / 2f).roundToInt()
    val hellZeile = (sicht.y - spiel.hoehe / 2f).roundToInt()

    val fuge = minOf(2.dp.toPx(), zelle * 0.08f)
    val seite = zelle - fuge
    val halb = seite / 2
    val ecke = CornerRadius(minOf(4.dp.toPx(), seite * 0.1f))

    for (zeile in zeilen) {
        for (spalte in spalten) {
            val i = zeile.mod(spiel.hoehe) * spiel.breite + spalte.mod(spiel.breite)
            val ursprung = Offset(links + spalte * zelle + fuge / 2, oben + zeile * zelle + fuge / 2)
            val mitte = ursprung + Offset(halb, halb)
            val grund = when {
                spiel.istFest(i) -> Farben.fixiert
                spiel.quellfarbe(i) != 0 -> Farben.quellkachel
                else -> Farben.kachel
            }
            drawRoundRect(grund, ursprung, Size(seite, seite), ecke)

            zeichneKachel(spiel, i, mitte, seite, grund)

            if (spiel.rundum &&
                (spalte - hellSpalte !in 0 until spiel.breite || zeile - hellZeile !in 0 until spiel.hoehe)
            ) {
                drawRect(Farben.wiederholung, ursprung, Size(seite, seite))
            }
            if (markiert != null && i == markiert.feld && staerke > 0f) {
                val licht = if (markiert.falsch) Farben.rohrKonflikt else Color.White
                drawRoundRect(licht, ursprung, Size(seite, seite), ecke, alpha = staerke * 0.35f)
                drawRoundRect(licht, ursprung, Size(seite, seite), ecke, alpha = staerke, style = Stroke(seite * 0.09f))
            }
        }
    }
}

/** Die ersten [spalten] × [zeilen] Felder eines Spiels, fest und unbedienbar: für die Anleitung. */
@Composable
internal fun Ausschnitt(spiel: Spiel, spalten: Int, zeilen: Int, zelle: Dp) {
    Canvas(Modifier.size(zelle * spalten, zelle * zeilen)) {
        val weite = zelle.toPx()
        val seite = weite - 2.dp.toPx()
        for (zeile in 0 until zeilen) {
            for (spalte in 0 until spalten) {
                val i = zeile * spiel.breite + spalte
                val ursprung = Offset(spalte * weite + 1.dp.toPx(), zeile * weite + 1.dp.toPx())
                val grund = if (spiel.quellfarbe(i) != 0) Farben.quellkachel else Farben.kachel
                drawRoundRect(grund, ursprung, Size(seite, seite), CornerRadius(4.dp.toPx()))
                zeichneKachel(spiel, i, ursprung + Offset(seite / 2, seite / 2), seite, grund)
            }
        }
    }
}

private fun rohrfarbe(farbe: Int): Color = when (farbe) {
    0 -> Farben.rohrGetrennt
    TUERKIS -> Farben.rohrVerbunden
    VIOLETT -> Farben.rohrViolett
    GOLD -> Farben.rohrGold
    else -> Farben.rohrKonflikt
}

/** Rohre, Tank und Quelle einer Kachel. */
private fun DrawScope.zeichneKachel(spiel: Spiel, i: Int, mitte: Offset, seite: Float, grund: Color) {
    val zustand = spiel.zustand(i)
    val halb = seite / 2
    val dicke = seite * 0.18f
    if (istBruecke(zustand)) {
        zeichneBruecke(spiel, i, zustand, mitte, halb, dicke)
        return
    }
    if (spiel.art(i) == WECHSLER) {
        zeichneWechsler(spiel, i, zustand, mitte, halb, dicke)
        return
    }
    if (istMischer(spiel.art(i))) {
        zeichneMischer(spiel, i, zustand, mitte, halb, dicke)
        return
    }
    val farbe = rohrfarbe(spiel.farbe(i, 0))
    arme(mitte, zustand, halb, farbe, dicke)
    drawCircle(farbe, dicke / 2, mitte)

    val quellfarbe = spiel.quellfarbe(i)
    val tank = spiel.tank(i)
    when {
        quellfarbe != 0 -> {
            val ecke = mitte - Offset(seite * 0.26f, seite * 0.26f)
            val flaeche = Size(seite * 0.52f, seite * 0.52f)
            val rund = CornerRadius(seite * 0.12f)
            if (spiel.zweiFarben) {
                drawRoundRect(rohrfarbe(quellfarbe), ecke, flaeche, rund)
                drawRoundRect(Color.White, ecke, flaeche, rund, style = Stroke(seite * 0.06f))
            } else {
                drawRoundRect(Farben.quelle, ecke, flaeche, rund)
            }
        }
        // Farbtank: Ring in der Sollfarbe, gefüllt erst, wenn die richtige Farbe ankommt.
        tank != 0 -> {
            val soll = rohrfarbe(tank)
            drawCircle(grund, seite * 0.28f, mitte)
            drawCircle(soll, seite * 0.28f, mitte, style = Stroke(seite * 0.11f))
            if (spiel.farbe(i, 0) == tank) drawCircle(soll, seite * 0.15f, mitte)
        }
        Integer.bitCount(zustand) == 1 -> drawCircle(farbe, seite * 0.21f, mitte)
    }
}

private fun DrawScope.arme(mitte: Offset, maske: Int, halb: Float, farbe: Color, dicke: Float) {
    if (maske and NORD != 0) drawLine(farbe, mitte, mitte + Offset(0f, -halb), dicke)
    if (maske and OST != 0) drawLine(farbe, mitte, mitte + Offset(halb, 0f), dicke)
    if (maske and SUED != 0) drawLine(farbe, mitte, mitte + Offset(0f, halb), dicke)
    if (maske and WEST != 0) drawLine(farbe, mitte, mitte + Offset(-halb, 0f), dicke)
}

/**
 * Farbwechsler: jeder Anschluss in seiner Farbe, in der Mitte eine Raute, deren Hälften zu den
 * beiden Anschlüssen zeigen und deren Farbe tragen. Beim Bogen läuft die Trennlinie diagonal.
 * Ohne Wasser und bei Gold, das er nicht ändert, stehen dort Türkis und Violett, damit man den
 * Wechsler erkennt.
 */
private fun DrawScope.zeichneWechsler(spiel: Spiel, i: Int, zustand: Int, mitte: Offset, halb: Float, dicke: Float) {
    val anschluesse = IntArray(2) { kanalArme(zustand, it, WECHSLER) }
    for (seite in 0..1) arme(mitte, anschluesse[seite], halb, rohrfarbe(spiel.farbe(i, seite)), dicke)

    val raute = Raute(mitte, halb)
    // Die Seite, die ohne Wasser türkis ist: beim Bogen dreht sie sich mit dem Feld mit.
    val erste = if (drehen(anschluesse[1]) == anschluesse[0]) 1 else 0
    for (seite in 0..1) {
        val hier = anschluesse[seite]
        val dort = anschluesse[1 - seite]
        val haelfte = if (dort == gegenueber(hier)) {
            vieleck(listOf(raute.ecke(drehen(hier)), raute.ecke(hier), raute.ecke(gegenueber(drehen(hier)))))
        } else {
            vieleck(listOf(
                raute.zwischen(hier, dort),
                raute.ecke(hier),
                raute.ecke(gegenueber(dort)),
                raute.zwischen(gegenueber(hier), gegenueber(dort))))
        }
        val farbe = spiel.farbe(i, seite)
        val eigene = if (seite == erste) TUERKIS else VIOLETT
        drawPath(haelfte, rohrfarbe(if (farbe == 0 || farbe == GOLD) eigene else farbe))
    }
    rautenrand(raute, halb)
}

/**
 * Mischer: eine Raute wie beim Wechsler. An der Spitze zum Ausgang sitzt ein kleines goldenes
 * Viereck; den Rest teilen sich die beiden gegenüberliegenden Eingänge in der Mitte. Ohne Wasser
 * bleiben sie hell, denn welcher Türkis und welcher Violett bekommt, ist gleich.
 */
private fun DrawScope.zeichneMischer(spiel: Spiel, i: Int, zustand: Int, mitte: Offset, halb: Float, dicke: Float) {
    for (kanal in 0..2) arme(mitte, kanalArme(zustand, kanal, MISCHER), halb, rohrfarbe(spiel.farbe(i, kanal)), dicke)

    val raute = Raute(mitte, halb)
    val aus = ausgang(zustand)
    val trennung = Stroke(halb * 0.08f)
    fun feld(flaeche: Path, farbe: Color) {
        drawPath(flaeche, farbe)
        drawPath(flaeche, Farben.hintergrund, style = trennung)
    }
    for (kanal in 1..2) {
        val hier = kanalArme(zustand, kanal, MISCHER)
        val farbe = spiel.farbe(i, kanal)
        feld(
            vieleck(listOf(mitte, raute.zwischen(aus, hier), raute.ecke(hier), raute.ecke(gegenueber(aus)))),
            if (farbe != 0) rohrfarbe(farbe) else Farben.schriftLeise,
        )
    }
    val links = drehen(aus)
    feld(
        vieleck(listOf(mitte, raute.zwischen(aus, links), raute.ecke(aus), raute.zwischen(aus, gegenueber(links)))),
        Farben.rohrGold,
    )
    rautenrand(raute, halb)
}

/** Die Ecken der Raute in der Kachelmitte, nach Himmelsrichtungen benannt. */
private class Raute(val mitte: Offset, halb: Float) {
    private val weite = halb * 0.6f

    fun ecke(richtung: Int): Offset = mitte + when (richtung) {
        NORD -> Offset(0f, -weite)
        OST -> Offset(weite, 0f)
        SUED -> Offset(0f, weite)
        else -> Offset(-weite, 0f)
    }

    /** Die Mitte der Kante zwischen zwei benachbarten Ecken. */
    fun zwischen(a: Int, b: Int): Offset = (ecke(a) + ecke(b)) / 2f
}

private fun vieleck(punkte: List<Offset>): Path = Path().apply {
    punkte.forEachIndexed { k, punkt -> if (k == 0) moveTo(punkt.x, punkt.y) else lineTo(punkt.x, punkt.y) }
    close()
}

private fun DrawScope.rautenrand(raute: Raute, halb: Float) {
    val rand = vieleck(listOf(raute.ecke(NORD), raute.ecke(OST), raute.ecke(SUED), raute.ecke(WEST)))
    drawPath(rand, Color.White, style = Stroke(halb * 0.1f, join = StrokeJoin.Round))
}

private fun DrawScope.zeichneBruecke(
    spiel: Spiel,
    i: Int,
    zustand: Int,
    mitte: Offset,
    halb: Float,
    dicke: Float,
) {
    if (zustand == BRUECKE_GERADE) {
        zeichneKreuzung(spiel, i, mitte, halb, dicke)
        return
    }
    // Doppelbogen: je ein Viertelkreis um eine Kachelecke.
    for (kanal in 0..1) {
        val maske = kanalArme(zustand, kanal)
        val ecke = mitte + Offset(
            if (maske and OST != 0) halb else -halb,
            if (maske and SUED != 0) halb else -halb,
        )
        val start = when (maske) {
            NORD or OST -> 90f
            OST or SUED -> 180f
            SUED or WEST -> 270f
            else -> 0f
        }
        drawArc(
            rohrfarbe(spiel.farbe(i, kanal)),
            startAngle = start,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = ecke - Offset(halb, halb),
            size = Size(halb * 2, halb * 2),
            style = Stroke(dicke),
        )
    }
}

/**
 * Die gerade Brücke: Nord–Süd springt in einem Bogen über West–Ost, damit sie auch herausgezoomt
 * nicht wie ein Kreuz aussieht. Die untere Leitung ist rund um den Bogen unterbrochen.
 */
private fun DrawScope.zeichneKreuzung(spiel: Spiel, i: Int, mitte: Offset, halb: Float, dicke: Float) {
    val seite = halb * 2
    // Angaben in Hundertsteln der Kachelbreite, vom Mittelpunkt aus.
    fun x(wert: Float) = mitte.x + seite * wert / 100
    fun y(wert: Float) = mitte.y + seite * wert / 100

    val unten = rohrfarbe(spiel.farbe(i, 1))
    drawLine(unten, Offset(x(-50f), mitte.y), Offset(x(7f), mitte.y), dicke)
    drawLine(unten, Offset(x(39f), mitte.y), Offset(x(50f), mitte.y), dicke)

    val oben = Path().apply {
        moveTo(mitte.x, y(-50f))
        lineTo(mitte.x, y(-23f))
        cubicTo(x(30.7f), y(-23f), x(30.7f), y(23f), mitte.x, y(23f))
        lineTo(mitte.x, y(50f))
    }
    drawPath(oben, rohrfarbe(spiel.farbe(i, 0)), style = Stroke(dicke, join = StrokeJoin.Round))
}
