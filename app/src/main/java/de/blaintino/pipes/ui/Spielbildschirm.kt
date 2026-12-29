package de.blaintino.pipes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.blaintino.pipes.SpielViewModel
import de.blaintino.pipes.logik.Spiel

private val SCHNELLWAHL = listOf(5, 9, 15, 25)

@Composable
fun Spielbildschirm(modell: SpielViewModel) {
    val spiel = modell.spiel
    var eigeneOffen by rememberSaveable { mutableStateOf(false) }
    var nachfrage by remember { mutableStateOf<(() -> Unit)?>(null) }
    var gehalten by remember { mutableStateOf(false) }
    // Wurde während des Haltens ein Feld angetippt, war der Druck kein Umschalten.
    var beimHaltenBenutzt by remember { mutableStateOf(false) }

    // Solange etwas über dem Spielfeld liegt, spielt niemand.
    val verdeckt = eigeneOffen || nachfrage != null
    LaunchedEffect(verdeckt) { modell.spielfeldVerdeckt(verdeckt) }

    // Vor dem Verwerfen eines begonnenen Rätsels nachfragen.
    fun verwerfen(aktion: () -> Unit) {
        if (spiel?.angefangen == true) nachfrage = aktion else aktion()
    }

    val brett: @Composable (Modifier) -> Unit = { modifier ->
        Box(
            modifier
                .border(1.dp, Farben.quellkachel, RoundedCornerShape(8.dp))
                .padding(1.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (spiel != null) {
                Spielfeld(
                    spiel = spiel,
                    ansicht = modell.ansicht,
                    ansichtSetzen = { modell.ansicht = it },
                    wirdGehalten = { gehalten || modell.fixierenAn },
                    antippen = { feldNr, fixieren ->
                        if (gehalten) beimHaltenBenutzt = true
                        modell.antippen(feldNr, fixieren)
                    },
                    modifier = Modifier.fillMaxSize(),
                    sprung = modell.sprung,
                    sprungBeendet = modell::sprungBeendet,
                )
            }
            if (spiel != null && spiel.geloest && !spiel.aufgedeckt &&
                !modell.gewinnAusgeblendet && !modell.erzeugtGerade
            ) {
                Gewinnanzeige(
                    spiel = spiel,
                    neu = { modell.neu(spiel.breite, spiel.hoehe) },
                    ansehen = { modell.gewinnAusgeblendet = true },
                )
            }
            if (modell.erzeugtGerade) {
                Text(
                    "Rätsel wird erzeugt …",
                    Modifier
                        .background(Farben.quellkachel, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    color = Farben.schrift,
                )
            }
        }
    }

    val kopf: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Pipes",
                Modifier.alignByBaseline(),
                color = Farben.schrift,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Züge: ${spiel?.zuege ?: 0}",
                Modifier.alignByBaseline(),
                color = Farben.schriftLeise,
                fontSize = 15.sp,
            )
        }
    }

    val groessen: @Composable () -> Unit = {
        // Jeder Modus behält sein Rätsel, Umschalten verwirft nichts.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Klassisch", !modell.zweiFarben, Modifier.weight(1f)) { modell.modus(false) }
            Chip("Zwei Farben", modell.zweiFarben, Modifier.weight(1f)) { modell.modus(true) }
            // Gilt für neue Rätsel in beiden Modi; das laufende bleibt, wie es ist.
            Chip("Rundum", modell.rundum, Modifier.weight(0.8f)) { modell.rundumWechseln() }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val schnell = spiel != null && spiel.breite == spiel.hoehe && spiel.breite in SCHNELLWAHL
            for (k in SCHNELLWAHL) {
                Chip("$k×$k", spiel?.breite == k && spiel.hoehe == k, Modifier.weight(1f)) {
                    verwerfen { modell.neu(k, k) }
                }
            }
            val name = if (spiel == null || schnell) "Eigene" else "${spiel.breite}×${spiel.hoehe}"
            Chip(name, spiel != null && !schnell, Modifier.weight(1f)) { eigeneOffen = true }
        }
    }

    val bedienung: @Composable () -> Unit = {
        // Nach "Ansehen" holt ein Tipp auf "Gelöst!" die Anzeige zurück.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Status(spiel, Modifier.weight(1f)) { modell.gewinnAusgeblendet = false }
            if (spiel != null && !spiel.geloest) {
                OutlinedButton(
                    onClick = modell::tipp,
                    modifier = Modifier.height(36.dp).semantics { contentDescription = "Tipp geben" },
                    border = BorderStroke(1.dp, Farben.rand),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Text("Tipp", color = Farben.schrift, fontSize = 14.sp)
                }
            }
        }
        FixierKnopf(
            an = modell.fixierenAn,
            gehalten = gehalten,
            setzen = {
                if (it) beimHaltenBenutzt = false
                gehalten = it
            },
            kurzGetippt = { if (!beimHaltenBenutzt) modell.fixierenAn = !modell.fixierenAn },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { spiel?.let { verwerfen { modell.neu(it.breite, it.hoehe) } } },
                modifier = Modifier.weight(1f).height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text("Neues Rätsel", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { verwerfen(modell::loesungZeigen) },
                modifier = Modifier.weight(1f).height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text("Lösung zeigen", color = Farben.schrift, fontSize = 15.sp)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Farben.hintergrund)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    brett(Modifier.weight(1f).fillMaxHeight())
                    Seitenspalte {
                        kopf()
                        groessen()
                        bedienung()
                    }
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    kopf()
                    groessen()
                    brett(Modifier.weight(1f).fillMaxWidth())
                    bedienung()
                }
            }
        }

        if (eigeneOffen) {
            BackHandler { eigeneOffen = false }
            EigeneGroesse(
                startBreite = spiel?.breite ?: 15,
                startHoehe = spiel?.hoehe ?: 15,
                erstellen = { b, h ->
                    eigeneOffen = false
                    verwerfen { modell.neu(b, h) }
                },
                schliessen = { eigeneOffen = false },
            )
        }
    }

    nachfrage?.let { aktion ->
        AlertDialog(
            onDismissRequest = { nachfrage = null },
            title = { Text("Rätsel verwerfen?") },
            text = { Text("Der bisherige Fortschritt geht verloren.") },
            confirmButton = {
                TextButton(onClick = {
                    nachfrage = null
                    aktion()
                }) { Text("Verwerfen") }
            },
            dismissButton = {
                TextButton(onClick = { nachfrage = null }) { Text("Weiterspielen") }
            },
        )
    }
}

@Composable
private fun Seitenspalte(inhalt: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = inhalt,
    )
}

@Composable
private fun Status(spiel: Spiel?, modifier: Modifier, antippen: () -> Unit) {
    val geloest = spiel?.geloest == true
    Text(
        when {
            spiel == null -> ""
            geloest -> "Gelöst!"
            spiel.farbkontakt -> "Die Farben berühren sich"
            // Bei zwei Farben kann alles versorgt sein und trotzdem ein Tank falsch.
            spiel.anzahlVerbunden == spiel.anzahl -> "Ein Farbtank hat die falsche Farbe"
            else -> "Verbunden: ${spiel.anzahlVerbunden} von ${spiel.anzahl}"
        },
        modifier.clickable(enabled = geloest, onClick = antippen),
        color = when {
            geloest -> Farben.rohrVerbunden
            spiel?.farbkontakt == true -> Farben.rohrKonflikt
            else -> Farben.schriftLeise
        },
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Chip(name: String, gewaehlt: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp).semantics { selected = gewaehlt },
        border = BorderStroke(1.dp, Farben.rand),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (gewaehlt) Farben.gewaehlt else Color.Transparent,
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(name, color = if (gewaehlt) Color.White else Farben.schriftLeise, fontSize = 14.sp, maxLines = 1)
    }
}

/** Länger gedrückt gilt als "gehalten" und schaltet nicht um. */
private const val KURZ_BIS_MS = 500

/**
 * Kurz antippen schaltet das Fixieren ein und aus. Gehalten gilt es, solange der Finger darauf
 * liegt; der zweite Finger tippt dann auf dem Spielfeld.
 */
@Composable
private fun FixierKnopf(
    an: Boolean,
    gehalten: Boolean,
    setzen: (Boolean) -> Unit,
    kurzGetippt: () -> Unit,
    modifier: Modifier,
) {
    val aktSetzen by rememberUpdatedState(setzen)
    val aktGetippt by rememberUpdatedState(kurzGetippt)
    Box(
        modifier
            .height(56.dp)
            .background(if (gehalten || an) Farben.fixierGehalten else Color.Transparent, CircleShape)
            .border(2.dp, Farben.fixierRand, CircleShape)
            .semantics {
                contentDescription = "Fixieren"
                stateDescription = if (gehalten) "gehalten" else if (an) "an" else "aus"
                role = Role.Button
                // Für Bedienungshilfen, die keine Gesten auslösen.
                onClick {
                    aktGetippt()
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val unten = awaitFirstDown()
                    unten.consume()
                    aktSetzen(true)
                    var kurz = false
                    try {
                        do {
                            val ereignis = awaitPointerEvent()
                            val finger = ereignis.changes.firstOrNull { it.id == unten.id }
                            // Schon verbraucht heißt: Das System hat die Geste abgebrochen.
                            if (finger != null && !finger.pressed && !finger.isConsumed) {
                                kurz = finger.uptimeMillis - unten.uptimeMillis < KURZ_BIS_MS
                            }
                            ereignis.changes.forEach { it.consume() }
                        } while (ereignis.changes.any { it.pressed })
                    } finally {
                        aktSetzen(false)
                    }
                    if (kurz) aktGetippt()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (gehalten) "Felder antippen" else if (an) "Fixieren: an" else "Fixieren: aus",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
