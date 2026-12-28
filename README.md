# Pipes

Android-Puzzlespiel für den privaten Gebrauch (Samsung Galaxy S26 Ultra, kein Play Store): Rohrkacheln
drehen, bis alle mit der Quelle in der Mitte verbunden sind. Keine offenen Anschlüsse, keine Ringe.

## Bedienung

| Aktion | So geht's |
|---|---|
| Drehen (90° im Uhrzeigersinn) | Kachel antippen |
| Fixieren / lösen mit dem Finger | „Fixieren: halten“ gedrückt halten, mit dem zweiten Finger antippen |
| Fixieren / lösen mit dem Stift | Stifttaste drücken und antippen |
| Verschieben | ziehen |
| Zoomen | zwei Finger oder − / + |

Größen: 5×5, 9×9, 15×15, 25×25 oder „Eigene“ (3 bis 50 je Richtung). Jedes Rätsel hat genau eine Lösung
und ist ohne Raten lösbar. Der Spielstand bleibt beim Drehen des Geräts und beim Schließen erhalten.
Bevor ein begonnenes Rätsel verworfen wird, fragt die App nach.

## Installieren mit Obtainium

Repo-URL `https://github.com/Blaintino/pipes`, kein Filter nötig (Releases `v<Nummer>` mit einer APK).

Solange das Repo **privat** ist, braucht Obtainium ein GitHub-Token: auf GitHub unter *Settings →
Developer settings → Fine-grained tokens* eines nur für dieses Repo mit *Contents: Read-only* anlegen und in
Obtainium unter *Einstellungen → GitHub Personal Access Token* eintragen. Bei öffentlichem Repo entfällt das.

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
  bis der `Loeser` ihn allein durch Schlussfolgern eindeutig lösen kann.
- `ui/`: Jetpack Compose, das Spielfeld auf einer `Canvas` mit eigener Gestenbehandlung.
- Tests: Logik mit JUnit (Eindeutigkeit zusätzlich durch Ausprobieren geprüft), Gesten mit Robolectric.

**Noch nicht am Gerät getestet:** S-Pen-Taste (Samsung-Verhalten), Gefühl von Halten und Tippen, Zoom und
Drehknöpfen, Flüssigkeit bei sehr großen Feldern.

[`UEBERGABE.md`](UEBERGABE.md) und [`mockup/`](mockup/) sind die ursprüngliche Vorgabe.
