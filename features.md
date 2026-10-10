# SmartLager – Funktionen und Roadmap

SmartLager ist eine lokale Android-App zur Verwaltung von Artikeln und Beständen. Die Daten liegen primär in einer lokalen `.lager`-Datei; ein Benutzerkonto oder eine Cloud-Synchronisierung gibt es derzeit nicht.

## ✅ Bereits implementiert

### Bestand und Daten
- **Lokale `.lager`-Datei** – eigenes Binärformat mit Magic Header `LGRE` (Formatversion 5); speichert Artikel, Bestand, Varianten, Mindestbestand, Kategorien, Lagerorte und Änderungsverlauf.
- **Einträge je Bestandseinheit** – Bestandseinträge können Variante, Menge, Mindesthaltbarkeitsdatum, Lagerort und Barcode enthalten.
- **Produktdaten beim Scannen** – zuerst Abgleich mit dem vorhandenen Bestand, danach Suche in der mitgelieferten Open-Food-Facts-Datenbank. Nicht gefundene Produkte können manuell angelegt werden.
- **Kategorien und Lagerorte** – Standardwerte werden bei Bedarf ergänzt; Kategorien und Lagerorte lassen sich in der App auswählen und verwalten.

### Scannen und Buchen
- **Barcode-Erfassung** – Scans über die Kamera oder einen angeschlossenen Scanner mit Tastatureingabe.
- **Wareneingang und Warenausgang** – Bestand per Scan buchen; beim Zugang können Menge, Lagerort und MHD angegeben werden.
- **Artikel anlegen** – gescannte Produkte mit Produktname, Variante und Kategorie erfassen; zusätzlich lassen sich Artikel ohne Barcode manuell anlegen.
- **Massen-Erfassung** – mehrere Barcodes nacheinander aufnehmen und anschließend gemeinsam verarbeiten.
- **MHD per OCR erfassen** – MHD mit der Kamera ablesen; wenn keine Erkennung gelingt, kann das Datum manuell eingegeben werden.

### Übersicht und Verwaltung
- **Dashboard** – Schnellzugriff auf Zugang, Entnahme, Artikelanlage, Bestand, Einkaufsliste, Verlauf und Einstellungen; zeigt Artikel-, Einheiten- und Kategorienanzahl.
- **Artikelliste** – Suche nach Artikel oder Kategorie, gruppierbare Kategorien, aufklappbare Bestandsdetails, MHD- und Lagerortanzeige sowie manuelle Artikelerfassung.
- **MHD-Anzeige** – abgelaufene Einträge und MHDs bis einschließlich 3 Tage werden rot, MHDs bis einschließlich 7 Tage orange markiert.
- **Einkaufsliste** – zeigt Artikel, deren Bestand den jeweils gespeicherten Mindestbestand erreicht oder unterschritten hat.
- **Historie** – protokolliert Bestandszugänge, Entnahmen, Korrekturen sowie Artikelanlage, -änderung und -löschung; gespeichert werden die letzten 100 Einträge.
- **Admin-Bereich** – Artikel- und Bestandsverwaltung, Löschen von Artikeln, Lagerortverwaltung, Massenanlage, Beenden des Kiosk-Modus und manueller Export der `.lager`-Datei.

### Betrieb und Datensicherung
- **Automatische lokale Sicherung** – aktualisiert eine Sicherung der `.lager`-Datei beim Speichern und zusätzlich regelmäßig im Hintergrund (WorkManager, alle 12 Stunden); beim App-Start wird sie bei fehlender interner Datei wiederhergestellt.
- **Manueller Backup-Export** – exportiert die `.lager`-Datei über die Android-Dateiauswahl.
- **Kiosk-Modus** – aktiviert LockTask, wenn die App als Geräteinhaber eingerichtet ist.
- **Hintergrunddienst** – stellt einen HTTP-Server auf Port 5000 bereit. `/health` liefert einen Status, `/artikel` die Artikelliste als JSON; Schreibzugriffe sind nicht implementiert.
- **Autostart nach Neustart** – ein Boot-Receiver startet den Lagerdienst nach dem Systemstart.

## 🔲 Geplant / noch ausstehend

### MHD und Verbrauch
- **MHD-Benachrichtigungen** – regelmäßige Hinweise auf bald ablaufende oder abgelaufene Einträge mit konfigurierbarem Vorlauf.
- **Verbrauchsauswertung** – Verlauf und Diagramme zu Entnahmen sowie Schätzungen, wie lange der aktuelle Bestand voraussichtlich reicht.

### Einkaufsliste
- **Einträge manuell ergänzen und abhaken** – die Liste um freie Einkaufswünsche erweitern und erledigte Einkäufe markieren.
- **Bestellmenge vorschlagen** – aus Mindestbestand und aktuellem Bestand die zum Auffüllen benötigte Menge ableiten.
- **Verbrauchsbasierte Vorschläge** – regelmäßig benötigte oder häufig knapp werdende Artikel erkennen.

### Lagerorganisation
- **Verschachtelte Lagerorte** – etwa Haus, Keller, Regal und Fach strukturiert abbilden.
- **Lagerort-Etiketten** – QR-Codes für Lagerorte erzeugen und beim Erfassen zur schnellen Zuordnung verwenden.
- **Weitere Bestandskennzahlen** – optional Einkaufspreise erfassen und daraus Bestandswert sowie Kosten der Einkaufsliste berechnen.

### Daten und Integrationen
- **Import und Tabellenexport** – `.lager`-Backups wiederherstellen sowie Bestände als CSV oder Excel exportieren.
- **Geräteübergreifende Synchronisierung** – Bestände zwischen Geräten im Heimnetz teilen, zunächst ohne zwingende Cloud-Abhängigkeit.
- **REST-API erweitern** – neben Status und Artikelliste auch kontrollierte Schreibzugriffe und eine geeignete Zugriffssicherung ergänzen.
- **Home-Assistant-Integration** – Bestandsdaten und Änderungen für Automatisierungen verfügbar machen.

### Komfort und Bedienung
- **Rezeptverwaltung** – Rezepte mit dem vorhandenen Bestand abgleichen und beim Kochen Zutaten abbuchen.
- **Eigene Produktfotos** – Bilder direkt mit der Kamera aufnehmen und Artikeln zuordnen.
- **Dark Mode** – zusätzlich zum aktuell fest vorgegebenen hellen Compose-Farbschema ein dunkles Farbschema anbieten.
- **Bedienungshilfen** – Spracheingabe, Homescreen-Widgets und NFC-Verknüpfungen zu Lagerorten prüfen.
