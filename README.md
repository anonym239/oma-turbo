# Turbo – Handy aufräumen, einfach und ehrlich

Turbo ist eine Android-App, die ein Handy Schritt für Schritt aufräumt: doppelte Fotos, große Videos,
alte Downloads, Cache, Chrome-Tabs, selten genutzte Apps und ein paar Tipps für mehr Tempo.
Gebaut für Menschen, die mit Technik wenig am Hut haben: sehr große Schrift, große Knöpfe,
hoher Kontrast, ein Schritt pro Bildschirm.

**Grundsätze**

- Komplett offline: keine Internet-Berechtigung, keine Werbung, kein Tracking, keine Konten.
- Nichts wird ohne Bestätigung gelöscht. Fotos und Videos landen im **Papierkorb** von Android
  (30 Tage wiederherstellbar), nie endgültig.
- Kein „RAM-Booster“ und keine erfundenen Zahlen. Turbo zeigt nur, was Android wirklich misst.
- Was Android nicht erlaubt, tut Turbo nicht nur zum Schein, sondern sagt es offen.

## Installation auf dem Handy

Voraussetzung: Android 11 oder neuer.

1. **APK holen.** Die neueste Version liegt unter *Releases* im Repository (Datei `Turbo.apk`).
   Weil das Repository privat ist, braucht der Download eine GitHub-Anmeldung. Am einfachsten:
   - am Computer herunterladen und per USB-Kabel in den Ordner „Download“ des Handys kopieren, oder
   - am Handy im Browser bei GitHub anmelden und `Turbo.apk` direkt herunterladen.
2. **Datei öffnen.** Auf dem Handy die App „Dateien“ öffnen → „Downloads“ → `Turbo.apk` antippen.
3. **Installieren erlauben.** Android fragt beim ersten Mal, ob diese App (Dateien oder Browser)
   Apps installieren darf: „Einstellungen“ → Schalter **„Dieser Quelle vertrauen“** einschalten → zurück.
4. **Installieren** antippen. Falls Google Play Protect warnt („Unbekannte App“): Das liegt nur daran,
   dass Turbo nicht aus dem Play Store kommt. „Weitere Details“ → **„Trotzdem installieren“**.
5. Turbo öffnen und auf **„Handy aufräumen“** tippen.

Danach kann man die Erlaubnis aus Schritt 3 wieder ausschalten.

### Updates

Jede neue Version hat automatisch eine höhere Versionsnummer. Neue `Turbo.apk` einfach wie oben
installieren – sie ersetzt die alte, Einstellungen bleiben erhalten. Das klappt nur, solange alle
Versionen mit **demselben Signierschlüssel** gebaut werden (siehe unten).

## Was Turbo macht – und was nicht

| Schritt | Was passiert | Ehrliche Grenzen |
|---|---|---|
| Doppelte Fotos | Exakte Kopien per SHA-256, sehr ähnliche per Perceptual Hash (pHash). Gruppen mit Vorschau; das beste Foto bleibt (Favorit > höhere Auflösung > schärfer > Kamera-Ordner > größer > älter). Exakte Kopien sind vorausgewählt, ähnliche **nicht**. | Löschen nur in den Papierkorb. Der Platz wird erst frei, wenn der Papierkorb geleert wird (automatisch nach 30 Tagen oder in der Galerie). |
| Große Videos | Videos über 50 MB, größte zuerst, mit „Ansehen“. Nichts vorausgewählt. | Papierkorb wie oben. |
| Bildschirmfotos | Alle Screenshots, älteste zuerst. Nichts vorausgewählt. | Papierkorb wie oben. |
| Alte Downloads & APKs | APK-Dateien überall und Dateien in „Download“, die älter als 3 Monate sind. Bei APKs steht dabei, ob die App schon installiert ist. | Braucht „Zugriff auf alle Dateien“. APK-/PDF-Dateien kennt der Android-Papierkorb nicht – sie werden nach deutlicher Warnung **endgültig** gelöscht. |
| Cache | Öffnet den System-Dialog `ACTION_CLEAR_APP_CACHE`, sonst die Speicher-Einstellungen. Misst, wie viel frei wurde. | Der Dialog ist nur mit „Zugriff auf alle Dateien“ erlaubt. Den inneren Cache fremder Apps darf keine App leeren. |
| Chrome-Tabs | Große Bildanleitung (Tab-Symbol → drei Punkte → „Alle Tabs schließen“) und Knopf „Chrome öffnen“. | Keine App darf Tabs in Chrome selbst schließen. |
| Selten genutzte Apps | Apps, die seit über 30 Tagen nicht benutzt wurden, mit Größe und Knopf „Deinstallieren“. Android fragt immer selbst nach. | Braucht „Nutzungsdatenzugriff“. System-Apps lassen sich nicht deinstallieren und werden nicht gezeigt. |
| Tipps | Direktlinks: Akku/Autostart, Animationen entfernen, System-Updates; Hinweis zum Neustart mit Anzeige, wie lange das Handy schon läuft. | Turbo kann weder Animationen umstellen noch neu starten – das erlaubt Android keiner normalen App. |
| Ergebnis | Zeigt den **gemessenen** Zuwachs an freiem Speicher (vorher/nachher) und getrennt, was im Papierkorb liegt. | Keine Schätzungen. |

Der Arbeitsspeicher (RAM) wird auf der Startseite nur angezeigt. Ihn künstlich zu „leeren“ würde
das Handy langsamer machen, weil Android Apps dann neu laden muss.

## Berechtigungen

Jede Berechtigung wird in der App vorher in einfachen Worten erklärt. Alle sind freiwillig;
ohne sie wird der jeweilige Schritt übersprungen.

| Berechtigung | Wofür |
|---|---|
| Fotos und Videos (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, bis Android 12 `READ_EXTERNAL_STORAGE`) | Doppelte Fotos, große Videos, Bildschirmfotos finden |
| Zugriff auf alle Dateien (`MANAGE_EXTERNAL_STORAGE`) | Alte Downloads und APK-Dateien finden, Cache-Dialog von Android |
| Nutzungsdatenzugriff (`PACKAGE_USAGE_STATS`) | Erkennen, wann eine App zuletzt benutzt wurde (nur der Zeitpunkt) |
| Deinstallation anfragen (`REQUEST_DELETE_PACKAGES`) | Den Deinstallations-Dialog von Android öffnen |

Nicht enthalten: Internet, Netzwerkstatus, Standort, Kontakte, Kamera, Mikrofon.
Der CI-Build bricht ab, falls jemals `INTERNET` in der APK auftaucht.

## Für Entwickler

- Kotlin, Jetpack Compose, Material 3 · minSdk 30 · targetSdk 37 · AGP 9.5 · Gradle 9.9
- `core/` – reines Kotlin ohne Android: SHA-256, pHash, Schärfe, Gruppierung, Auswahlregeln. Komplett per JUnit getestet.
- `app/` – die Android-App (Compose-Oberfläche, MediaStore, UsageStats, Einstellungs-Links).

```bash
./gradlew test                      # alle Tests (Duplikat-Erkennung in core/src/test)
./gradlew :app:assembleDebug        # Debug-APK
./gradlew :app:testDebugUnitTest -Pscreenshots   # Screenshots nach docs/screenshots (Robolectric)
```

### CI (GitHub Actions)

`.github/workflows/build.yml` läuft bei jedem Push: Tests → signierte Release-APK → Prüfung
(Signatur, keine Internet-Berechtigung) → Artifact `Turbo-1.0.N`. Auf `main` zusätzlich ein
GitHub Release `v1.0.N` mit `Turbo.apk`. Screenshots der Bildschirme hängen als Artifact an jedem Lauf.

Die Versionsnummer zählt automatisch: `versionCode` = Nummer des Workflow-Laufs, `versionName` = `1.0.<Nummer>`.

### Signierschlüssel

Der Schlüssel liegt **nicht** im Repository. Der Workflow erwartet diese Repository-Secrets:

| Secret | Inhalt |
|---|---|
| `TURBO_KEYSTORE_BASE64` | Keystore-Datei (`.jks`), base64-kodiert |
| `TURBO_KEYSTORE_PASSWORD` | Keystore-Passwort |
| `TURBO_KEY_ALIAS` | Alias des Schlüssels |
| `TURBO_KEY_PASSWORD` | Schlüssel-Passwort |

Lokal signieren: dieselben Werte als Umgebungsvariablen setzen, dazu `TURBO_KEYSTORE_PATH` statt Base64.

**Sicherungskopie des Schlüssels gut aufbewahren** (z. B. Passwort-Manager + USB-Stick). Geht er
verloren, lassen sich neue Versionen nicht mehr über die installierte App installieren – dann hilft
nur Deinstallieren und Neu-Installieren.
