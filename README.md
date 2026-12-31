# Pipes

Android-Puzzlespiel für den privaten Gebrauch (Samsung Galaxy S26 Ultra, kein Play Store): Rohrkacheln
drehen, bis alle mit der Quelle in der Mitte verbunden sind. Keine offenen Anschlüsse, keine Ringe.

## Bedienung

| Aktion | So geht's |
|---|---|
| Drehen (90° im Uhrzeigersinn) | Kachel antippen |
| Fixieren / lösen, dauerhaft | „Fixieren: aus“ antippen (an), Kacheln antippen, wieder antippen (aus) |
| Fixieren / lösen, nur kurz | Einen Finger ruhig auf dem Spielfeld halten, mit einem zweiten Kacheln antippen |
| Verschieben | ziehen |
| Zoomen | mit zwei Fingern |
| Tipp | springt zuerst zu falsch fixierten Feldern, dann zu versorgten, aber falsch gedrehten (beides rot, die Gewinnanzeige zählt mit), sonst zu offenen Stellen (weiß) |

Oben rechts öffnet „Neues Spiel“ die Auswahl: Modus, Größe, der Schalter „Rundum“ (gilt für beide Modi), „Starten“; dort stehen auch
„Lösung zeigen“, „Neustart“ (dasselbe Rätsel von vorn; Zeit und Tipps zählen weiter) und, falls im anderen Modus noch ein Rätsel läuft, „Weiterspielen“.

Größen: 5×5, 9×9, 15×15, 25×25 oder „Eigene“ (3 bis 50 je Richtung). Jedes Rätsel hat genau eine Lösung
und ist ohne Raten lösbar. Der Spielstand bleibt beim Drehen des Geräts und beim Schließen erhalten.
Bevor ein begonnenes Rätsel verworfen wird, fragt die App nach.

Wer ein Rätsel selbst löst, sieht eine Gewinnanzeige mit Spielzeit und Zügen (nach „Ansehen“ holt ein Tipp
auf „Gelöst!“ sie zurück). Die Uhr läuft nur, solange die App im Vordergrund ist und das Spielfeld frei liegt.

Eine Anleitung steht in der App unter „Neues Spiel“ → „Anleitung“.

## Modus „Zwei Farben“

Gewählt wird der Modus unter „Neues Spiel“; jeder Modus behält sein eigenes Rätsel samt Zeit. Es gibt zwei
Quellen, Türkis und Violett, die bei jedem neuen Rätsel an anderen Stellen sitzen. Jede Leitung gehört zu genau einer, beide dürfen sich nicht berühren (sonst
wird das Netz rot), Ringe und offene Anschlüsse bleiben verboten.

Jedes Rätsel hat Farbtanks und dazu zufällig zwei der drei Bausteine Brücke, Farbwechsler und Mischer
(unter 5×5 ohne Mischer).

- **Farbtank:** Endstück mit Farbring, das genau mit dieser Farbe gefüllt werden muss.
- **Brücke:** zwei getrennte Leitungen in einer Kachel, als Kreuzung (Drehen ändert nichts) oder als
  Doppelbogen (zwei Stellungen).
- **Farbwechsler:** Rohrstück mit zweifarbiger Raute, deren Hälften zu den beiden Anschlüssen zeigen.
  Hinter ihm fließt die andere Farbe, in beide Richtungen; zwei hintereinander heben sich auf.
- **Mischer:** Raute mit kleinem goldenem Viereck am Ausgang, die Eingänge liegen sich gegenüber. Kommt an
  den beiden Eingängen einmal Türkis und einmal Violett an, fließt dort Gold in ein eigenes Netz.
  Ein Farbwechsler lässt Gold unverändert; in neuen Rätseln steht deshalb keiner in einem goldenen Netz.

Die Tanks sind zum Lösen nötig: Ohne ihre Farben bliebe auf quadratischen Feldern ab 9×9 ein großer Teil
(rund 20 bis 40 %) offen. Auf sehr schmalen Feldern spielt die Farbe kaum eine Rolle. Sehr große Felder
brauchen zum Erzeugen einige Sekunden.

## Option „Rundum“

Gilt in beiden Modi ab dem nächsten neuen Rätsel. Das Feld hat keinen Rand: Links schließt an rechts an
und oben an unten. Man verschiebt endlos in alle Richtungen; ein volles Feld um die Bildmitte ist hell,
die Wiederholungen sind abgedunkelt. Jede Kachel dreht und fixiert sich in allen Wiederholungen zugleich.
Auch diese Rätsel haben genau eine Lösung, die sich ohne Raten erreichen lässt.

## Installieren mit Obtainium

Repo-URL `https://github.com/Blaintino/pipes`, kein Filter nötig (Releases `v<Nummer>` mit einer APK).

Das Repo ist öffentlich, ein GitHub-Token ist nicht nötig.

## Release

`.github/workflows/build-apk.yml` läuft bei jedem Push auf `main` und `claude/**`: Unit-Tests und Lint,
dann eine signierte Release-APK aus den Repo-Secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` (gleicher Schlüssel wie bei den anderen eigenen Apps).
**Nur auf `main`** entsteht zusätzlich das GitHub-Release `v<run_number>`. Ohne Secrets wird nur eine
Debug-APK gebaut (mit Warnung) und kein Release angelegt.

## Bauen

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

## Technik

- `logik/`: reines Kotlin ohne Android. `Generator` baut einen zufälligen Spannbaum und ändert ihn so lange,
  bis der `Loeser` ihn allein durch Schlussfolgern eindeutig lösen kann. `GeneratorZwei` tut dasselbe mit zwei
  Bäumen, Brücken und Farbtanks.
- `ui/`: Jetpack Compose, das Spielfeld auf einer `Canvas` mit eigener Gestenbehandlung.
- Tests: Logik mit JUnit (Eindeutigkeit zusätzlich durch Ausprobieren geprüft), Gesten mit Robolectric.

**Noch nicht am Gerät getestet:** Flüssigkeit bei sehr großen Feldern.

[`UEBERGABE.md`](UEBERGABE.md) und [`mockup/`](mockup/) sind die ursprüngliche Vorgabe.
