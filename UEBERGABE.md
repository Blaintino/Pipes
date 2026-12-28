# Übergabe: Pipes (Android-Puzzlespiel)

Stand: 28.12.2026

## Arbeitsregel
Code erst schreiben oder ändern, nachdem der Auftraggeber ausdrücklich die Erlaubnis zum Loslegen gegeben hat. Vorher Plan vorlegen und offene Punkte klären.

## Ziel
Native Android-App (Kotlin, Jetpack Compose), Oberfläche auf Deutsch, in einem eigenen GitHub-Repository `Pipes`. Das Repository war bei Übergabe noch nicht angelegt. Ein GitHub-Actions-Workflow soll eine herunterladbare APK bauen.

## Beigelegt
- `mockup/Main.dc.html`: klickbares Mockup mit der gesamten Spiellogik in JavaScript (Verhaltensreferenz, kein Produktionscode). Läuft nur im Design-Canvas (braucht dessen `support.js`), ist aber als Quelltext lesbar.
- `mockup/spielbildschirm.png`, `mockup/eigene-groesse.png`: Aussehen.
- Online (privat, nur mit Konto des Auftraggebers): https://claude.ai/artifact/39GBcrqEdmYjT99QkWfJTe

## Spielregeln (aus der Handskizze)
- Raster aus Rohrkacheln: Endstück, Gerade, Kurve, T-Stück, Kreuz.
- Lösung: keine offenen Anschlüsse, keine Ringe, kein Überlauf über die Ränder.
- In der Mitte sitzt die Quelle (in der Skizze vermutlich "Tube").
- Mit der Quelle verbundene Rohre nehmen die Farbe an.

Die Lösung ist damit ein Spannbaum über alle Felder, ausgehend von der Quelle.

## Vom Auftraggeber gewünscht
- Felder deutlich größer als 9×9, deshalb Zoom (zwei Finger und Knöpfe) und Verschieben.
- Schnellwahl der Größe, dazu "Eigene Größe": Breite und Höhe getrennt über **Drehknöpfe**.
- Felder fixieren: nicht mehr drehbar, optisch abgesetzt, Ausrichtung weiter gut erkennbar.
- Fixieren mit dem Finger: **Button halten und mit zweitem Finger antippen**. Erneut antippen löst.
- Fixieren mit dem Stift: **Stifttaste drücken und antippen**.
- **Kein** Fixieren per langem Drücken, kein Modus-Umschalter.

## Vorgeschlagen, nicht widersprochen
- Antippen dreht um 90° im Uhrzeigersinn.
- Quelle ist drehbar.
- Jedes Rätsel hat genau eine Lösung (**im Mockup noch nicht umgesetzt**).

## Stand im Mockup
| Punkt | Wert |
|---|---|
| Schnellwahl | 5×5, 9×9, 15×15 (Start), 25×25 |
| Eigene Größe | 3 bis 50 je Richtung; Drehknopf mit 270° Weg, dazu −/+ |
| Quelle | Spalte `w/2`, Zeile `h/2` (abgerundet) |
| Kachelgröße | 44 px bei großen Feldern, Zoom von "Breite passt" (min. 4 px) bis 72 px |
| Tipp-Toleranz | Bewegung bis 10 px zählt als Tippen |
| Anzeige | "Züge", "Verbunden: x von y", "Gelöst!" (danach keine Eingaben) |
| Knöpfe | "Neues Rätsel", "Lösung zeigen" (Vorschaufunktion, hebt Fixierungen auf) |

Farben: Hintergrund `#11151d`, Kachel `#1c2230`, Quellkachel `#2b3448`, fixiert `#6a4a0e`, Rohr verbunden `#38d6c4`, Rohr getrennt `#8490a6`, Quelle `#ffc857`, Fixier-Button-Rand `#c8922a`.

Am PC fixiert im Mockup ersatzweise der Rechtsklick (nur zum Testen).

## Logik
- Kachel als Bitmaske: N=1, O=2, S=4, W=8. Drehen: `((m << 1) | (m >> 3)) & 15`.
- Generator: zufälliger Spannbaum (Prim-artig) ab der Mitte, danach jede Kachel 0 bis 3 Mal drehen.
- Verbunden: Suche ab der Quelle; eine Kante zählt nur, wenn beide Kacheln dorthin zeigen.
- Gelöst: alle Felder verbunden und kein offener Anschluss.

## Hinweise für die App (Vorschläge)
- Spielfeld auf einer Compose-`Canvas` zeichnen, nicht als einzelne Komponenten.
- Eigene `pointerInput`-Behandlung, damit Halten und Tippen gleichzeitig sowie Zoom sauber getrennt sind.
- Stift: `MotionEvent`, Werkzeugtyp und Tastenzustand auswerten. Doku: https://developer.android.com/develop/ui/views/touch-and-input/stylus-input/advanced-stylus-features
- Eindeutigkeit: Solver (Constraint Propagation mit Backtracking), mehrdeutige Bereiche neu erzeugen. Laufzeit bei großen Feldern früh messen, außerhalb des UI-Threads rechnen.
- Spielstand beim Drehen des Geräts und beim Schließen erhalten.

## Nicht am Gerät getestet
- Zwei-Finger-Zoom, Halten und Tippen, Drehknöpfe per Touch.
- S-Pen-Taste (nur mit simulierten Ereignissen geprüft; Samsung-Verhalten offen).
- Flüssigkeit bei sehr großen Feldern.
