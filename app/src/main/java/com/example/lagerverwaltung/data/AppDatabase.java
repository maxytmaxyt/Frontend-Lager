package com.example.lagerverwaltung.data;

/**
 * Room wurde entfernt. Alle Datenbankzugriffe laufen jetzt direkt über
 * PostgresManager (Writes) und PostgresRepository (Reads).
 *
 * Diese Klasse existiert nur noch als leerer Stub falls alter Code sie
 * noch referenziert – sie tut nichts mehr.
 *
 * @deprecated Verwende PostgresRepository für Reads und PostgresManager für Writes.
 */
@Deprecated
public final class AppDatabase {
    private AppDatabase() {}
}
