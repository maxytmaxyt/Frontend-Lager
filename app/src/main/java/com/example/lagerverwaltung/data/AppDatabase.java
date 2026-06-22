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

@Database(entities = {Artikel.class, Variante.class, Barcode.class, Bestand.class, Lagerort.class}, version = 3, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    public abstract LagerDao lagerDao();

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `lagerorte` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT, `barcode` TEXT)");
        }
    };

    private static volatile AppDatabase INSTANCE;

    public static AppDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    // Persistent location on external storage (Scoped Storage compatible)
                    File dbFolder = context.getExternalFilesDir(null);
                    if (dbFolder == null) {
                        dbFolder = context.getFilesDir();
                    }
                    File lagerFolder = new File(dbFolder, "Lagerverwaltung");
                    if (!lagerFolder.exists()) {
                        boolean created = lagerFolder.mkdirs();
                        if (!created && !lagerFolder.exists()) {
                            // Fallback to internal storage if external fails
                            dbFolder = context.getFilesDir();
                            lagerFolder = new File(dbFolder, "Lagerverwaltung");
                            if (!lagerFolder.exists()) lagerFolder.mkdirs();
                        }
                    }
                    
                    File dbFile = new File(lagerFolder, "lager.db");
                    
                    INSTANCE = Room.databaseBuilder(
                        context.getApplicationContext(),
                        AppDatabase.class,
                        dbFile.getAbsolutePath()
                    )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
