# Zukünftige Features & Professionelle Erweiterungen für Haushalts-Lager-Apps (`futures.md`)

Basierend auf Best Practices und Features professioneller Haushalts- und Inventar-Management-Anwendungen sind hier die wichtigsten Erweiterungen und Features, die für die `.lager`-App implementiert werden können:

## 1. MHD- & Verfallsdatum-Management (Expiration Tracking)
- **Farbliche Warnindikatoren**: Automatische Hervorhebung von Artikeln, deren Mindesthaltbarkeitsdatum (MHD) bald erreicht ist (z. B. Rot bei < 3 Tagen, Gelb bei < 7 Tagen).
- **Ablauf-Benachrichtigungen**: Tägliche Hintergrundprüfung (über WorkManager) und Benachrichtigung bei bald ablaufenden Lebensmitteln oder Vorräten zur Vermeidung von Lebensmittelverschwendung.

## 2. Intelligente Einkaufsliste (Smart Shopping List)
- **Mindestbestand-Überwachung**: Automatisches Hinzufügen von Artikeln zur Einkaufsliste, sobald der Bestand unter einen definierten Schwellenwert (Minimum-Menge) fällt.
- **Wunschzettel / Manuelle Einträge**: Direkte Ergänzung von Artikeln, die beim nächsten Einkauf benötigt werden, per Spracheingabe oder Barcode.

## 3. Lagerort-Hierarchie (Multi-Level Storage Locations)
- **Hierarchische Struktur**: Unterstützung verschachtelter Lagerorte (z. B. *Haus -> Keller -> Regal A -> Fach 2*).
- **QR-Code / Barcode pro Lagerort**: Generierung und Druck von Barcodes für Lagerorte, um beim Buchen direkt den Ort per Scanner auszuwählen.

## 4. Verbrauchs- & Statistik-Analysen (Analytics & Insights)
- **Verbrauchs-Charts**: Grafische Auswertung (z. B. mit MPAndroidChart), welche Artikel am häufigsten verbraucht werden.
- **Bestands-Gesamtwert**: Schätzung oder Erfassung des Gesamtwerts der eingelagerten Artikel.
- **Verbrauchs-Prognose**: Berechnung, wie lange der aktuelle Vorrat bei durchschnittlichem Verbrauch noch reicht.

## 5. Rezept- & Vorrats-Matching ("Was koche ich heute?")
- **Rezept-Vorschläge**: Durchsuchen von Rezepten basierend auf den aktuell im `.lager` vorhandenen Lebensmitteln.
- **Automatischer Abzug**: Direktes Entnehmen der Rezept-Zutaten aus dem Bestand beim Kochen.

## 6. Lokale Netzwerk-Synchronisation (P2P / Multi-Device Sync)
- **Haushalts-Sync**: Synchronisation der `.lager`-Datei zwischen mehreren Geräten im Heimnetzwerk (z. B. Tablet in der Speisekammer und Smartphones der Familienmitglieder) ohne externen Cloud-Hoster.

## 7. Historie & Audit-Log (Activity Log)
- **Lückenlose Historie**: Protokollierung jeder Einlagerung, Entnahme und Korrektur mit Zeitstempel, Benutzer und Mengendifferenz.

## 8. Automatisierte Cloud- & WebDAV-Backups
- **Cloud-Anbindung**: Optionales Sichern der `.lager`-Datei auf einen eigenen Nextcloud-/WebDAV-Server oder Google Drive, um Datenverlust bei Defekt des Endgeräts zu verhindern.
