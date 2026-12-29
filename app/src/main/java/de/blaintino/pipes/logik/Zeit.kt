package de.blaintino.pipes.logik

/** "3:05" bzw. ab einer Stunde "1:02:09". */
fun zeitText(millis: Long): String {
    val s = millis / 1000
    val minuten = s / 60 % 60
    val sekunden = (s % 60).toString().padStart(2, '0')
    return if (s < 3600) "$minuten:$sekunden" else "${s / 3600}:${minuten.toString().padStart(2, '0')}:$sekunden"
}
