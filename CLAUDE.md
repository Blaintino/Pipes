# Pipes – Hinweise für Claude Code

Android-Puzzlespiel (Kotlin, Jetpack Compose), privater Gebrauch auf dem Samsung Galaxy S26 Ultra.
Oberfläche, Texte, Commits und Doku auf Deutsch. Aufgabe und Spielregeln: `UEBERGABE.md`.

## Arbeitsregel

Code erst schreiben oder ändern, nachdem der Nutzer ausdrücklich die Erlaubnis zum Loslegen gegeben hat.
Vorher Plan vorlegen und offene Punkte klären.

## Toolchain (wie in den anderen Apps des Nutzers)

- Gradle 9.8 (Wrapper), AGP 9.4.1 mit eingebautem Kotlin: `org.jetbrains.kotlin.android` **nicht** anwenden,
  nur `org.jetbrains.kotlin.plugin.compose` (Version = Kotlin 2.4.20).
- Versionen in `gradle/libs.versions.toml`; Compose BOM 2026.09.00, JDK 21.
- `compileSdk`/`targetSdk` 37. App-ID `de.blaintino.pipes`; Debug-Builds mit `applicationIdSuffix = ".debug"`
  und eigenem Namen (`manifestPlaceholders["appLabel"]`).
- Befehle: `./gradlew testDebugUnitTest lintDebug assembleDebug`.
- Spiellogik ohne UI in reinen Kotlin-Dateien, damit sie ohne Emulator testbar ist (Cloud-Sitzungen haben keinen).
- Funktionierendes Beispielprojekt (öffentlich): https://github.com/Blaintino/wlan-pause

## CI und Signatur

- `vorlage/build-apk.yml` nach `.github/workflows/` legen, sobald es App-Code gibt.
- `versionCode` aus der Umgebungsvariable `VERSION_CODE` (= `github.run_number`).
- Signatur nur aus `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`,
  `ANDROID_KEY_PASSWORD`; in der CI aus den Repo-Secrets (`ANDROID_KEYSTORE_BASE64` usw.), gemeinsamer
  Keystore aller Apps des Nutzers. Nie auf Debug-Signatur umstellen, nie einen Keystore erzeugen oder einchecken.
- Releases `v<run_number>`, nur auf `main` mit Secrets. Vor jedem Release und vor dem ersten Code-Push nachfragen.
- Das Repo ist privat: Obtainium braucht so ein Token, oder der Nutzer stellt das Repo öffentlich.
