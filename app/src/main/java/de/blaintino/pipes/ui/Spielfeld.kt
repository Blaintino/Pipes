package de.blaintino.pipes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.blaintino.pipes.logik.Ansicht
import de.blaintino.pipes.logik.NORD
import de.blaintino.pipes.logik.OST
import de.blaintino.pipes.logik.Rechner
import de.blaintino.pipes.logik.SUED
import de.blaintino.pipes.logik.Spiel
import de.blaintino.pipes.logik.WEST
import kotlin.math.ceil
import kotlin.math.floor

/** Zustand des Spielfelds, den auch die Zoomknöpfe brauchen. */
class FeldZustand {
    var groesse by mutableStateOf(IntSize.Zero)

    fun rechner(spiel: Spiel, dichte: Float): Rechner? =
        if (groesse == IntSize.Zero) {
            null
        } else {
            Rechner(spiel.breite, spiel.hoehe, groesse.width.toFloat(), groesse.height.toFloat(), dichte)
        }
}

/**
 * Das Spielfeld auf einer Canvas. Antippen meldet [antippen], Ziehen verschiebt, zwei Finger zoomen.
 * Fixiert wird, wenn [wirdGehalten] zutrifft (Fixieren-Knopf) oder die Stifttaste gedrückt ist.
 */
@Composable
fun Spielfeld(
    spiel: Spiel,
    zustand: FeldZustand,
    ansicht: Ansicht?,
    ansichtSetzen: (Ansicht) -> Unit,
    wirdGehalten: () -> Boolean,
    antippen: (feld: Int, fixieren: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dichte = LocalDensity.current.density
    val rechner = remember(spiel.breite, spiel.hoehe, zustand.groesse, dichte) { zustand.rechner(spiel, dichte) }
    val sicht = rechner?.let { r -> ansicht?.let(r::begrenzt) ?: r.start() }

    // Die Gestenbehandlung läuft durch und liest immer die neuesten Werte.
    val aktRechner by rememberUpdatedState(rechner)
    val aktSicht by rememberUpdatedState(sicht)
    val aktSetzen by rememberUpdatedState(ansichtSetzen)
    val aktGehalten by rememberUpdatedState(wirdGehalten)
    val aktAntippen by rememberUpdatedState(antippen)

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged { zustand.groesse = it }
            .testTag("spielfeld")
            .semantics { contentDescription = "Spielfeld ${spiel.breite} mal ${spiel.hoehe}" }
            .pointerInput(Unit) {
                val toleranz = 10.dp.toPx()
                awaitEachGesture {
                    val erster = awaitFirstDown(requireUnconsumed = false)
                    var stifttaste = currentEvent.mitStifttaste()
                    val gehaltenBeimAufsetzen = aktGehalten()
                    var gezogen = false
                    var mehrereFinger = false
                    var abgebrochen = false
                    // Zwischen zwei Ereignissen ist die Ansicht noch nicht neu gezeichnet.
                    var lokal = aktSicht
                    while (true) {
                        val ereignis = awaitPointerEvent()
                        stifttaste = stifttaste || ereignis.mitStifttaste()
                        // Schon verbraucht heißt: Das System hat die Geste abgebrochen.
                        abgebrochen = abgebrochen || ereignis.changes.any { it.isConsumed }
                        val unten = ereignis.changes.filter { it.pressed }
                        val r = aktRechner
                        val alt = lokal
                        var neu = alt
                        if (unten.size >= 2) {
                            mehrereFinger = true
                            if (r != null && alt != null) {
                                val mitte = ereignis.calculateCentroid()
                                val schub = ereignis.calculatePan()
                                val gezoomt = r.gezoomt(alt, ereignis.calculateZoom(), mitte.x, mitte.y)
                                neu = r.verschoben(gezoomt, schub.x, schub.y)
                            }
                        } else if (unten.size == 1) {
                            val finger = unten.first()
                            if (finger.id == erster.id &&
                                (finger.position - erster.position).getDistance() > toleranz
                            ) {
                                gezogen = true
                            }
                            if ((gezogen || mehrereFinger) && r != null && alt != null) {
                                val schub = finger.positionChange()
                                neu = r.verschoben(alt, schub.x, schub.y)
                            }
                        }
                        if (neu != null && neu != alt) {
                            lokal = neu
                            aktSetzen(neu)
                        }
                        ereignis.changes.forEach { it.consume() }
                        if (unten.isEmpty()) break
                    }
                    if (!gezogen && !mehrereFinger && !abgebrochen) {
                        val r = aktRechner
                        val s = lokal
                        if (r != null && s != null) {
                            val feld = r.feld(s, erster.position.x, erster.position.y)
                            if (feld >= 0) {
                                aktAntippen(feld, stifttaste || gehaltenBeimAufsetzen || aktGehalten())
                            }
                        }
                    }
                }
            },
    ) {
        if (sicht != null) zeichne(spiel, sicht)
    }
}

/**
 * Stifttaste gedrückt (oder rechte Maustaste, etwa an DeX). Beim Stift führt Compose die erste
 * Taste als "primär" und die zweite als "sekundär"; die Spitze allein setzt keine von beiden.
 */
private fun PointerEvent.mitStifttaste(): Boolean = when (changes.firstOrNull()?.type) {
    PointerType.Stylus, PointerType.Eraser -> buttons.isPrimaryPressed || buttons.isSecondaryPressed
    PointerType.Mouse -> buttons.isSecondaryPressed
    else -> false
}

private fun DrawScope.zeichne(spiel: Spiel, sicht: Ansicht) {
    val zelle = sicht.zelle
    val links = size.width / 2 - sicht.x * zelle
    val oben = size.height / 2 - sicht.y * zelle
    val spalten = floor(-links / zelle).toInt().coerceAtLeast(0) until
        ceil((size.width - links) / zelle).toInt().coerceAtMost(spiel.breite)
    val zeilen = floor(-oben / zelle).toInt().coerceAtLeast(0) until
        ceil((size.height - oben) / zelle).toInt().coerceAtMost(spiel.hoehe)

    val fuge = minOf(2.dp.toPx(), zelle * 0.08f)
    val seite = zelle - fuge
    val halb = seite / 2
    val dicke = seite * 0.18f
    val ecke = CornerRadius(minOf(4.dp.toPx(), seite * 0.1f))

    for (zeile in zeilen) {
        for (spalte in spalten) {
            val i = zeile * spiel.breite + spalte
            val ursprung = Offset(links + spalte * zelle + fuge / 2, oben + zeile * zelle + fuge / 2)
            val mitte = ursprung + Offset(halb, halb)
            val grund = when {
                spiel.istFest(i) -> Farben.fixiert
                i == spiel.quelle -> Farben.quellkachel
                else -> Farben.kachel
            }
            drawRoundRect(grund, ursprung, Size(seite, seite), ecke)

            val farbe = if (spiel.istVerbunden(i)) Farben.rohrVerbunden else Farben.rohrGetrennt
            val maske = spiel.maske(i)
            if (maske and NORD != 0) drawLine(farbe, mitte, mitte + Offset(0f, -halb), dicke)
            if (maske and OST != 0) drawLine(farbe, mitte, mitte + Offset(halb, 0f), dicke)
            if (maske and SUED != 0) drawLine(farbe, mitte, mitte + Offset(0f, halb), dicke)
            if (maske and WEST != 0) drawLine(farbe, mitte, mitte + Offset(-halb, 0f), dicke)
            drawCircle(farbe, dicke / 2, mitte)

            if (i == spiel.quelle) {
                drawRoundRect(
                    Farben.quelle,
                    ursprung + Offset(seite * 0.24f, seite * 0.24f),
                    Size(seite * 0.52f, seite * 0.52f),
                    CornerRadius(seite * 0.12f),
                )
            } else if (Integer.bitCount(maske) == 1) {
                drawCircle(farbe, seite * 0.21f, mitte)
            }
        }
    }
}
