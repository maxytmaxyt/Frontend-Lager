package com.example.lagerverwaltung.data;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import com.example.lagerverwaltung.data.dao.LagerDao;
import com.example.lagerverwaltung.data.entity.*;
import java.io.File;

@Database(entities = {Artikel.class, Variante.class, Barcode.class, Bestand.class, Lagerort.class, ArtikelLagerort.class}, version = 4, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    public abstract LagerDao lagerDao();

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `lagerorte` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT, `barcode` TEXT)");
        }
    };

    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // 1. Fix: Fehlende Spalte lagerort_id in 'bestand' nachholen (aus Migration 2->3 Fehler)
            // Hinweis: Wir prüfen nicht, ob sie existiert, da der Logcat bestätigt, dass sie fehlt.
            try {
                database.execSQL("ALTER TABLE bestand ADD COLUMN lagerort_id INTEGER REFERENCES lagerorte(id) ON DELETE SET NULL");
            } catch (Exception e) {
                // Falls die Spalte doch da sein sollte, ignorieren wir den Fehler
            }

            // 2. Neue Spalten für Artikel-Gruppierung
            database.execSQL("ALTER TABLE artikel ADD COLUMN parent_id INTEGER REFERENCES artikel(id) ON DELETE SET NULL");
            database.execSQL("ALTER TABLE artikel ADD COLUMN is_group INTEGER NOT NULL DEFAULT 0");

            // 3. Neue Tabelle für die feste Zuordnung Artikel <-> Lagerort
            database.execSQL("CREATE TABLE IF NOT EXISTS `artikel_lagerort` (`artikel_id` INTEGER NOT NULL, `lagerort_id` INTEGER NOT NULL, PRIMARY KEY(`artikel_id`, `lagerort_id`), FOREIGN KEY(`artikel_id`) REFERENCES `artikel`(`id`) ON DELETE CASCADE , FOREIGN KEY(`lagerort_id`) REFERENCES `lagerorte`(`id`) ON DELETE CASCADE )");

            // 4. Indizes für Performance
            database.execSQL("CREATE INDEX IF NOT EXISTS index_bestand_lagerort_id ON bestand(lagerort_id)");
            database.execSQL("CREATE INDEX IF NOT EXISTS index_artikel_parent_id ON artikel(parent_id)");
            database.execSQL("CREATE INDEX IF NOT EXISTS index_artikel_lagerort_artikel_id ON artikel_lagerort(artikel_id)");
            database.execSQL("CREATE INDEX IF NOT EXISTS index_artikel_lagerort_lagerort_id ON artikel_lagerort(lagerort_id)");
            
            // 5. Daten-Migration: Bestehende Bestände nutzen, um initiale Artikel-Lagerort-Zuweisungen zu treffen
            // Zuerst versuchen wir, lagerort_id aus dem Text-Feld 'lagerort' zu befüllen, falls möglich
            database.execSQL("UPDATE bestand SET lagerort_id = (SELECT id FROM lagerorte WHERE name = bestand.lagerort OR barcode = bestand.lagerort LIMIT 1) WHERE lagerort_id IS NULL AND lagerort IS NOT NULL");

            // Dann die feste Zuweisung in die neue Tabelle schreiben
            database.execSQL("INSERT OR IGNORE INTO artikel_lagerort (artikel_id, lagerort_id) " +
                           "SELECT DISTINCT v.artikel_id, b.lagerort_id FROM bestand b " +
                           "JOIN varianten v ON b.variante_id = v.id WHERE b.lagerort_id IS NOT NULL");
        }
    };

    private static volatile AppDatabase INSTANCE;

    public static AppDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    File dbFolder = context.getExternalFilesDir(null);
                    if (dbFolder == null) dbFolder = context.getFilesDir();
                    File lagerFolder = new File(dbFolder, "Lagerverwaltung");
                    if (!lagerFolder.exists()) lagerFolder.mkdirs();
                    File dbFile = new File(lagerFolder, "lager.db");
                    
                    INSTANCE = Room.databaseBuilder(
                        context.getApplicationContext(),
                        AppDatabase.class,
                        dbFile.getAbsolutePath()
                    )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
