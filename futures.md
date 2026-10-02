# SmartLager – Feature-Status & Roadmap

Package: `de.smartlager.app` · Dateiformat: `.lager` (binär, eigenes Format)

---

## ✅ Bereits implementiert

### Kern-Datenhaltung
- **`.lager`-Dateiformat** – eigenes binäres Format (Magic Header `LGRE`, Version 2) mit Artikeln, Lagerorten, Kategorien und History-Log; kein externer Server nötig
- **Barcode-Lookup** – zuerst lokale `.lager`-Datei, Fallback auf OpenFoodFacts API (Name, Variante, Kategorie, Produktbild automatisch befüllt)
- **Produktbilder** – werden von OpenFoodFacts heruntergeladen und lokal auf dem Gerät gecacht

### Scanner & Erfassung
- **Barcode-Scanner** (CameraX + ML Kit) – Echtzeit-Scan über Kamera oder angeschlossener Handscanner (HID-Keyboard-Emulation)
- **OCR-MHD-Erkennung** (ML Kit Text Recognition) – Foto des Mindesthaltbarkeitsdatums, automatische Erkennung; bei Misserfolg manueller Eingabe-Dialog
- **Massen-Scan-Modus** – mehrere Barcodes hintereinander scannen, dann gesammelt anlegen

### Bestandsverwaltung
- **Wareneingang** (Aufnahme) – Bestand per Barcode buchen, MHD und Lagerort zuweisen
- **Warenausgang** (Entnahme) – Bestand per Barcode entnehmen
- **Artikel neu anlegen** – mit Name, Variante, Kategorie, Lagerort; Autocomplete aus vorhandenen Daten
- **Lagerorte** – Lagerorte per Barcode-Scan identifizierbar; im Admin-Bereich anlegen und bearbeiten

### MHD-Anzeige & Warnung
- **Farbliche MHD-Indikatoren** in der Artikelliste: Rot bei < 3 Tagen / abgelaufen, Orange bei < 7 Tagen, Grau sonst
- **MHD je Bestandseinheit** – jede eingelagerte Einheit hat ein eigenes MHD und einen eigenen Lagerort

### Screens & UI
- **Dashboard** (MainActivity) – Schnellzugriff auf alle Funktionen, Live-Statistik (Artikel, Einheiten, Kategorien)
- **Artikelliste** (Compose) – gruppiert nach Kategorie, aufklappbar, Suchfunktion, Shimmer-Ladeanimation
- **Intelligente Einkaufsliste** (Compose) – zeigt Artikel mit Bestand ≤ 1 automatisch an
- **Historie / Audit-Log** (Compose) – lückenlose Protokollierung jeder Buchung mit Zeitstempel
- **Admin-Bereich** – Artikelbearbeitung, Bestandskorrektur, Lagerort-Verwaltung, `.lager`-Backup-Export

### System
- **Kiosk-Modus** (Device Owner / LockTask) – App lässt sich als Kiosk-Terminal sperren
- **Foreground-Service** mit lokalem API-Server (JavaApiServer) – bleibt im Hintergrund aktiv
- **Boot-Receiver** – startet den Service automatisch nach Geräteneustart
- **PIN-geschützter Admin-Zugang** – Langdruck auf Speicher-Karte öffnet PIN-Dialog

---

## 🔲 Noch ausstehend / geplant

### MHD-Benachrichtigungen
- Tägliche Hintergrundprüfung (WorkManager) und Push-Benachrichtigung bei bald ablaufenden Artikeln

### Einkaufsliste – Erweiterungen
- Konfigurierbarer Mindestbestand pro Artikel (statt fest ≤ 1)
- Manuelle Einträge direkt in der Einkaufsliste ergänzen

### Lagerort-Hierarchie
- Verschachtelte Lagerorte (*Haus → Keller → Regal A → Fach 2*)
- QR-Code-Generierung und -Druck für Lagerorte

### Statistiken & Analysen
- Verbrauchs-Charts (z. B. MPAndroidChart) – welche Artikel am häufigsten entnommen werden
- Gesamtwert des Lagerbestands (Preiserfassung)
- Verbrauchsprognose – wie lange reicht der aktuelle Vorrat

### Rezept-Matching
- Rezeptvorschläge basierend auf verfügbaren Vorräten
- Automatischer Bestandsabzug beim Kochen

### Multi-Device-Sync
- P2P-Synchronisation der `.lager`-Datei im lokalen Heimnetzwerk

### Cloud-Backup
- Optionales Backup auf Nextcloud / WebDAV / Google Drive (bisher nur manueller Export als Datei)

### Dark Mode
- Compose-Theme unterstützt aktuell nur Hell-Modus; Dark-Mode-Unterstützung fehlt noch
