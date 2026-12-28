package de.blaintino.pipes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.blaintino.pipes.logik.MAX_SEITE
import de.blaintino.pipes.logik.MIN_SEITE
import de.blaintino.pipes.logik.fingerWinkel
import de.blaintino.pipes.logik.gedrehterWert
import de.blaintino.pipes.logik.knopfWinkel
import kotlin.math.roundToInt

/** Blatt von unten: Breite und Höhe getrennt über Drehknöpfe. */
@Composable
fun EigeneGroesse(
    startBreite: Int,
    startHoehe: Int,
    erstellen: (Int, Int) -> Unit,
    schliessen: () -> Unit,
) {
    var breite by rememberSaveable { mutableIntStateOf(startBreite) }
    var hoehe by rememberSaveable { mutableIntStateOf(startHoehe) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xBF05080C))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = schliessen)
            .statusBarsPadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .background(Farben.kachel, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                // Tippen auf das Blatt schließt es nicht.
                .pointerInput(Unit) {}
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Eigene Größe", color = Farben.schrift, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Knopf("Breite", breite) { breite = it }
                Knopf("Höhe", hoehe) { hoehe = it }
            }
            Button(
                onClick = { erstellen(breite, hoehe) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Rätsel erstellen", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = schliessen, modifier = Modifier.fillMaxWidth()) {
                Text("Abbrechen", color = Farben.schriftLeise, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun Knopf(name: String, wert: Int, setzen: (Int) -> Unit) {
    val aktWert by rememberUpdatedState(wert)
    val aktSetzen by rememberUpdatedState(setzen)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(name, color = Farben.schriftLeise, fontSize = 15.sp)
        Box(
            Modifier
                .size(144.dp)
                .testTag("knopf $name")
                .semantics { contentDescription = "$name: $wert" }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val mitte = Offset(size.width / 2f, size.height / 2f)
                        val erster = awaitFirstDown()
                        erster.consume()
                        var winkel = fingerWinkel(erster.position.x - mitte.x, erster.position.y - mitte.y)
                        var genau = aktWert.toFloat()
                        while (true) {
                            val finger = awaitPointerEvent().changes.firstOrNull { it.id == erster.id } ?: break
                            if (!finger.pressed) break
                            finger.consume()
                            val jetzt = fingerWinkel(finger.position.x - mitte.x, finger.position.y - mitte.y)
                            genau = gedrehterWert(genau, winkel, jetzt)
                            winkel = jetzt
                            aktSetzen(genau.roundToInt())
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.46f
                drawCircle(Farben.quellkachel, r)
                drawCircle(Color(0xFF55627E), r, style = Stroke(size.minDimension * 0.03f))
                rotate(knopfWinkel(wert)) {
                    drawLine(
                        Farben.rohrVerbunden,
                        Offset(center.x, size.height * 0.07f),
                        Offset(center.x, size.height * 0.22f),
                        size.minDimension * 0.07f,
                        StrokeCap.Round,
                    )
                }
            }
            Text("$wert", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Schritt("−", "$name verringern") { setzen((wert - 1).coerceAtLeast(MIN_SEITE)) }
            Schritt("+", "$name erhöhen") { setzen((wert + 1).coerceAtMost(MAX_SEITE)) }
        }
    }
}

@Composable
private fun Schritt(zeichen: String, beschreibung: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).semantics { contentDescription = beschreibung },
        shape = CircleShape,
        border = BorderStroke(1.dp, Color(0xFF55627E)),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(zeichen, color = Farben.schrift, fontSize = 22.sp)
    }
}
