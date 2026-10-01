package de.smartlager.app.data;

/**
 * Room wurde entfernt. Alle Datenbankzugriffe laufen jetzt direkt über
 * PostgresManager (Writes) und PostgresRepository (Reads).
 *
 * @deprecated Verwende PostgresRepository für Reads und PostgresManager für Writes.
 */
@Deprecated
public final class AppDatabase {
    private AppDatabase() {}
}
