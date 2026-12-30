package de.blaintino.pipes.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Farben {
    val hintergrund = Color(0xFF11151D)
    val kachel = Color(0xFF1C2230)
    val quellkachel = Color(0xFF2B3448)
    val fixiert = Color(0xFF6A4A0E)
    val rohrVerbunden = Color(0xFF38D6C4)
    val rohrGetrennt = Color(0xFF8490A6)
    val quelle = Color(0xFFFFC857)
    val rohrViolett = Color(0xFFA779FF)
    val rohrGold = Color(0xFFFFC857)
    val rohrKonflikt = Color(0xFFFF5D6C)
    val fixierRand = Color(0xFFC8922A)
    val fixierGehalten = Color(0xFF8A6010)
    val rand = Color(0xFF44506A)
    val gewaehlt = Color(0xFF2B3A55)
    val schrift = Color(0xFFEEF2F8)
    val schriftLeise = Color(0xFFA9B4C6)
    val aufAkzent = Color(0xFF06201D)
    /** Schleier über den Wiederholungen im Rundum-Feld. */
    val wiederholung = Color(0x8011151D)
}

@Composable
fun PipesThema(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Farben.rohrVerbunden,
            onPrimary = Farben.aufAkzent,
            background = Farben.hintergrund,
            onBackground = Farben.schrift,
            surface = Farben.kachel,
            surfaceContainerHigh = Farben.kachel,
            onSurface = Farben.schrift,
            onSurfaceVariant = Farben.schriftLeise,
            outline = Farben.rand,
        ),
        content = content,
    )
}
