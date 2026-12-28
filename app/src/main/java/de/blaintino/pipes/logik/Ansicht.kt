package de.blaintino.pipes.logik

/**
 * Ausschnitt des Spielfelds: [zelle] ist die Kachelweite in Pixeln, ([x], [y]) der Punkt
 * des Felds (in Kacheln), der in der Mitte der Anzeige liegt.
 */
data class Ansicht(val zelle: Float, val x: Float, val y: Float)

/** Rechnet zwischen Anzeige (Pixel) und Spielfeld (Kacheln) um. */
class Rechner(
    private val breite: Int,
    private val hoehe: Int,
    private val anzeigeBreite: Float,
    private val anzeigeHoehe: Float,
    private val dichte: Float,
) {
    private val passend = minOf(anzeigeBreite / breite, anzeigeHoehe / hoehe)
    private val groesste = 72 * dichte

    /** Weiter als "Feld passt ganz" lässt sich nicht verkleinern. */
    private val kleinste = passend.coerceIn(4 * dichte, groesste)

    /** Kleine Felder ganz zeigen, große mit 44 dp in der Mitte beginnen. */
    fun start(): Ansicht {
        val zelle = if (breite <= 9 && hoehe <= 15) passend else 44 * dichte
        return begrenzt(Ansicht(zelle, breite / 2f, hoehe / 2f))
    }

    fun begrenzt(a: Ansicht): Ansicht {
        val zelle = a.zelle.coerceIn(kleinste, groesste)
        return Ansicht(
            zelle,
            achse(a.x, breite, anzeigeBreite / zelle),
            achse(a.y, hoehe, anzeigeHoehe / zelle),
        )
    }

    private fun achse(mitte: Float, feld: Int, sichtbar: Float): Float =
        if (feld <= sichtbar) feld / 2f else mitte.coerceIn(sichtbar / 2, feld - sichtbar / 2)

    fun verschoben(a: Ansicht, dx: Float, dy: Float): Ansicht =
        begrenzt(Ansicht(a.zelle, a.x - dx / a.zelle, a.y - dy / a.zelle))

    /** Zoomt so, dass der Feldpunkt unter (px, py) dort bleibt. */
    fun gezoomt(a: Ansicht, faktor: Float, px: Float, py: Float): Ansicht {
        val zelle = (a.zelle * faktor).coerceIn(kleinste, groesste)
        val dx = px - anzeigeBreite / 2
        val dy = py - anzeigeHoehe / 2
        return begrenzt(Ansicht(zelle, a.x + dx / a.zelle - dx / zelle, a.y + dy / a.zelle - dy / zelle))
    }

    /** Index der Kachel unter (px, py) oder -1. */
    fun feld(a: Ansicht, px: Float, py: Float): Int {
        val fx = a.x + (px - anzeigeBreite / 2) / a.zelle
        val fy = a.y + (py - anzeigeHoehe / 2) / a.zelle
        if (fx < 0 || fy < 0 || fx >= breite || fy >= hoehe) return -1
        return fy.toInt() * breite + fx.toInt()
    }
}
