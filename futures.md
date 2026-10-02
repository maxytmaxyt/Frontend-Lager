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

Von Nutzern populärer Haushalts-Apps (Grocy, Pantry Check, Sortly, HomeZada u.a.) als besonders nützlich bewertete Features, die noch fehlen:

### 🔔 MHD-Benachrichtigungen
- **Push-Benachrichtigung bei ablaufenden Artikeln** – tägliche Hintergrundprüfung via WorkManager, konfigurierbare Vorwarnzeit (z.B. 3 / 7 Tage vor Ablauf)
- Eines der meistgewünschten Features in Pantry-Apps; reduziert Lebensmittelverschwendung spürbar

### 📋 Einkaufsliste – Erweiterungen
- **Konfigurierbarer Mindestbestand pro Artikel** – automatisch auf die Einkaufsliste, sobald Bestand unter x fällt (statt fest ≤ 1)
- **Manuelle Einträge** direkt in der Einkaufsliste ergänzen (Wunschliste / spontane Einkäufe)
- **Preiserfassung** – Kaufpreis pro Einheit speichern; Gesamtwert des Lagerbestands und Listenkosten berechnen (von Grocy und Pantry Check als sehr beliebt bewertet)
- **Verbrauchsbasierte Vorschläge** – Artikel, die regelmäßig zur Neige gehen, werden automatisch vorgeschlagen

### 🍳 Rezept-Matching ("Was koche ich heute?")
- Rezepte mit Zutatenliste anlegen; App zeigt, welche Rezepte mit aktuellem Bestand kochbar sind
- Beim Kochen direkt Zutaten aus dem Bestand abziehen
- Grocy-Nutzer zählen das zu den nützlichsten Features überhaupt

### 📦 Lagerort-Hierarchie
- Verschachtelte Lagerorte (*Haus → Keller → Regal A → Fach 2*)
- QR-Code-Generierung und -Druck für Lagerorte

### 📊 Statistiken & Analysen
- **Verbrauchshistorie als Chart** – welche Artikel wann und wie oft entnommen wurden
- **Verbrauchsprognose** – wie lange reicht der aktuelle Vorrat bei durchschnittlichem Verbrauch
- **Gesamtwert des Lagerbestands** (setzt Preiserfassung voraus)

### 📷 Erweiterte Bildverwaltung
- **Eigene Fotos per Kamera** direkt beim Anlegen aufnehmen (statt nur OpenFoodFacts-Bilder)
- Nutzer von Sortly und Encircle nennen eigene Fotos als einen der größten Mehrwerte

### 🔄 Multi-Device & Sync
- **P2P-Sync im Heimnetzwerk** – `.lager`-Datei zwischen Tablet (Speisekammer) und Smartphone synchronisieren, ohne Cloud
- **Familien-Sharing** – mehrere Personen greifen auf denselben Bestand zu; von Pantry Check-Nutzern als Top-Feature bewertet

### ☁️ Backup & Export
- **Automatisches Backup** auf Nextcloud / WebDAV / Google Drive (bisher nur manueller Datei-Export)
- **CSV/Excel-Export** des gesamten Bestands – für Auswertungen außerhalb der App

### 🌙 Dark Mode
- Compose-Theme unterstützt aktuell nur Hell-Modus; Dark-Mode-Unterstützung fehlt noch

### 🔊 Barrierefreiheit & Komfort
- **Spracheingabe** für Artikelname und Menge (nützlich bei vollen Händen in der Küche)
- **Widgets** für den Homescreen – z.B. "5 Artikel laufen bald ab" oder Schnellzugriff auf Scan
- **NFC-Tags** an Lagerorten anbringen und per Antippen direkt den Scan-Dialog für diesen Ort öffnen

### 🏠 Home Automation Integration
- **REST API ausbauen** – vollständige Lese- und Schreibzugriffe, damit Home Assistant oder andere Tools den Bestand abfragen und aktualisieren können (Grocy-Nutzer nutzen das intensiv)
