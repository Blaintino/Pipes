package de.blaintino.pipes.logik

import kotlin.math.PI
import kotlin.math.atan2

/** Drehweg eines Knopfs von der kleinsten bis zur größten Seite. */
const val KNOPF_WEG = 270f

/** Winkel des Zeigers, 0° zeigt nach oben. */
fun knopfWinkel(wert: Int): Float =
    -KNOPF_WEG / 2 + (wert - MIN_SEITE) * KNOPF_WEG / (MAX_SEITE - MIN_SEITE)

/** Richtung des Fingers von der Knopfmitte aus, in Grad. */
fun fingerWinkel(dx: Float, dy: Float): Float = (atan2(dy, dx) * 180 / PI).toFloat()

/** Neuer (gebrochener) Wert nach einer Fingerdrehung von [vorher] nach [jetzt]. */
fun gedrehterWert(wert: Float, vorher: Float, jetzt: Float): Float {
    var d = jetzt - vorher
    if (d > 180) d -= 360
    if (d < -180) d += 360
    return (wert + d / KNOPF_WEG * (MAX_SEITE - MIN_SEITE))
        .coerceIn(MIN_SEITE.toFloat(), MAX_SEITE.toFloat())
}
