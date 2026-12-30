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
import androidx.compose.ui.platform.testTag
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

@Composable
fun Spielbildschirm(modell: SpielViewModel) {
    val spiel = modell.spiel
    var menueOffen by rememberSaveable { mutableStateOf(false) }
    var eigeneOffen by rememberSaveable { mutableStateOf(false) }
    var anleitungOffen by rememberSaveable { mutableStateOf(false) }
    var wahl by remember { mutableStateOf(Wahl(false, false, 15, 15)) }
    var nachfrage by remember { mutableStateOf<(() -> Unit)?>(null) }
    var neustartFragen by remember { mutableStateOf(false) }
    var gehalten by remember { mutableStateOf(false) }
    // Wurde während des Haltens ein Feld angetippt, war der Druck kein Umschalten.
    var beimHaltenBenutzt by remember { mutableStateOf(false) }

    // Solange etwas über dem Spielfeld liegt, spielt niemand.
    val verdeckt = menueOffen || eigeneOffen || anleitungOffen || nachfrage != null || neustartFragen
    LaunchedEffect(verdeckt) { modell.spielfeldVerdeckt(verdeckt) }

    // Vor dem Verwerfen eines begonnenen Rätsels nachfragen.
    fun verwerfen(stand: Spiel?, aktion: () -> Unit) {
        if (stand?.angefangen == true) nachfrage = aktion else aktion()
    }

    fun menueOeffnen() {
        // Vorausgewählt ist, was gerade gespielt wird.
        wahl = Wahl(modell.zweiFarben, modell.rundum, spiel?.breite ?: 15, spiel?.hoehe ?: 15)
        menueOffen = true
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
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Züge: ${spiel?.zuege ?: 0}", color = Farben.schriftLeise, fontSize = 15.sp)
            OutlinedButton(
                onClick = ::menueOeffnen,
                modifier = Modifier.height(40.dp).testTag("neues-spiel"),
                border = BorderStroke(1.dp, Farben.rand),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Text("Neues Spiel", color = Farben.schrift, fontSize = 14.sp)
            }
        }
    }

    val bedienung: @Composable () -> Unit = {
        // Nach "Ansehen" holt ein Tipp auf "Gelöst!" die Anzeige zurück.
        Status(spiel, Modifier.fillMaxWidth()) { modell.gewinnAusgeblendet = false }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FixierKnopf(
                an = modell.fixierenAn,
                gehalten = gehalten,
                setzen = {
                    if (it) beimHaltenBenutzt = false
                    gehalten = it
                },
                kurzGetippt = { if (!beimHaltenBenutzt) modell.fixierenAn = !modell.fixierenAn },
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = modell::tipp,
                enabled = spiel?.geloest == false,
                modifier = Modifier.height(56.dp).semantics { contentDescription = "Tipp geben" },
                border = BorderStroke(1.dp, Farben.rand),
                contentPadding = PaddingValues(horizontal = 24.dp),
            ) {
                Text("Tipp", color = if (spiel?.geloest == false) Farben.schrift else Farben.rand, fontSize = 16.sp)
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
                        bedienung()
                    }
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    kopf()
                    brett(Modifier.weight(1f).fillMaxWidth())
                    bedienung()
                }
            }
        }

        if (eigeneOffen) {
            BackHandler { eigeneOffen = false }
            EigeneGroesse(
                startBreite = wahl.breite,
                startHoehe = wahl.hoehe,
                erstellen = { b, h ->
                    wahl = wahl.copy(breite = b, hoehe = h)
                    eigeneOffen = false
                },
                schliessen = { eigeneOffen = false },
            )
        } else if (menueOffen) {
            BackHandler { menueOffen = false }
            val laufend = if (wahl.zweiFarben != modell.zweiFarben) modell.stand(wahl.zweiFarben) else null
            NeuesSpiel(
                wahl = wahl,
                waehlen = { wahl = it },
                eigeneGroesse = { eigeneOffen = true },
                starten = {
                    val w = wahl
                    verwerfen(modell.stand(w.zweiFarben)) {
                        menueOffen = false
                        modell.starten(w.zweiFarben, w.rundum, w.breite, w.hoehe)
                    }
                },
                weiterspielen = if (laufend != null && !laufend.geloest) {
                    {
                        menueOffen = false
                        modell.modus(wahl.zweiFarben)
                    }
                } else {
                    null
                },
                loesungZeigen = if (spiel != null && !spiel.geloest) {
                    {
                        verwerfen(spiel) {
                            menueOffen = false
                            modell.loesungZeigen()
                        }
                    }
                } else {
                    null
                },
                anleitung = { anleitungOffen = true },
                neustart = if (spiel != null && !modell.erzeugtGerade) {
                    {
                        if (spiel.angefangen) {
                            neustartFragen = true
                        } else {
                            menueOffen = false
                            modell.neustart()
                        }
                    }
                } else {
                    null
                },
                schliessen = { menueOffen = false },
            )
        }
        if (anleitungOffen) {
            BackHandler { anleitungOffen = false }
            Anleitung { anleitungOffen = false }
        }
    }

    if (neustartFragen) {
        AlertDialog(
            onDismissRequest = { neustartFragen = false },
            title = { Text("Rätsel neu starten?") },
            text = { Text("Alle Drehungen und Fixierungen gehen verloren. Zeit und Tipps zählen weiter.") },
            confirmButton = {
                TextButton(onClick = {
                    neustartFragen = false
                    menueOffen = false
                    modell.neustart()
                }) { Text("Neu starten") }
            },
            dismissButton = {
                TextButton(onClick = { neustartFragen = false }) { Text("Weiterspielen") }
            },
        )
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
internal fun Chip(name: String, gewaehlt: Boolean, modifier: Modifier, onClick: () -> Unit) {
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
