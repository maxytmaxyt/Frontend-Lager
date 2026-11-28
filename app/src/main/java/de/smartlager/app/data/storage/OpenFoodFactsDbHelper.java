package de.smartlager.app.data.storage;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;
import de.smartlager.app.model.OffProduct;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class OpenFoodFactsDbHelper {
    private static final String TAG = "OFF_DbHelper";
    public static final String DB_NAME = "openfoodfacts.db";

    private static SQLiteDatabase databaseInstance;

    /**
     * Prüft, ob die Datenbank im lokalen Speicher (context.getDatabasePath) existiert.
     * Falls nicht, wird sie per Stream stabil aus den Assets dorthin kopiert.
     */
    public static synchronized void ensureDatabaseExists(Context context) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        File dbFile = appCtx.getDatabasePath(DB_NAME);

        if (dbFile.exists() && dbFile.length() > 0) {
            Log.d(TAG, "Datenbank " + DB_NAME + " existiert bereits (" + dbFile.length() + " Bytes).");
            return;
        }

        File parentDir = dbFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            if (!parentDir.mkdirs()) {
                Log.w(TAG, "Konnte Ordnerstruktur " + parentDir.getAbsolutePath() + " nicht erstellen.");
            }
        }

        File tmpFile = new File(parentDir, DB_NAME + ".tmp");
        Log.i(TAG, "Kopiere " + DB_NAME + " aus Assets nach " + dbFile.getAbsolutePath() + "...");

        try (InputStream is = appCtx.getAssets().open(DB_NAME);
             OutputStream os = new FileOutputStream(tmpFile)) {

            byte[] buffer = new byte[64 * 1024]; // 64 KB Buffer
            int bytesRead;
            long totalRead = 0;
            while ((bytesRead = is.read(buffer)) > 0) {
                os.write(buffer, 0, bytesRead);
                totalRead += bytesRead;
            }
            os.flush();

            Log.i(TAG, totalRead + " Bytes in die temporäre Datei kopiert.");

            if (tmpFile.exists() && tmpFile.length() > 0) {
                if (dbFile.exists()) {
                    if (!dbFile.delete()) {
                        Log.w(TAG, "Bestehende alte DB-Datei konnte nicht gelöscht werden.");
                    }
                }
                boolean success = tmpFile.renameTo(dbFile);
                if (success) {
                    Log.i(TAG, "Datenbank " + DB_NAME + " erfolgreich kopiert und einsatzbereit.");
                } else {
                    Log.e(TAG, "Fehler beim Umbenennen der temporären DB-Datei.");
                }
            }
        } catch (IOException e) {
            Log.e(TAG, "Fehler beim Kopieren von " + DB_NAME + " aus den Assets", e);
            if (tmpFile.exists()) {
                if (!tmpFile.delete()) {
                    Log.w(TAG, "Temporäre DB-Datei konnte nicht entfernt werden.");
                }
            }
        }
    }

    /**
     * Liefert eine thread-sichere Read-Only Verbindung zur SQLiteDatabase.
     */
    public static synchronized SQLiteDatabase getDatabase(Context context) {
        if (databaseInstance != null && databaseInstance.isOpen()) {
            return databaseInstance;
        }
        ensureDatabaseExists(context);
        File dbFile = context.getApplicationContext().getDatabasePath(DB_NAME);
        if (dbFile.exists() && dbFile.length() > 0) {
            try {
                databaseInstance = SQLiteDatabase.openDatabase(
                        dbFile.getAbsolutePath(),
                        null,
                        SQLiteDatabase.OPEN_READONLY
                );
                return databaseInstance;
            } catch (Exception e) {
                Log.e(TAG, "Fehler beim Öffnen der SQLiteDatabase unter " + dbFile.getAbsolutePath(), e);
            }
        }
        return null;
    }

    /**
     * Liest ein Produkt über den Barcode blitzschnell lokal über das native Android SQLiteDatabase aus.
     */
    public static OffProduct findProductByBarcode(Context context, String barcode) {
        if (barcode == null || barcode.trim().isEmpty()) {
            return null;
        }

        SQLiteDatabase db = getDatabase(context);
        if (db == null) {
            Log.w(TAG, "SQLite-Datenbank nicht verfügbar für Barcode-Suche.");
            return null;
        }

        String cleaned = de.smartlager.app.utils.BarcodeUtils.normalize(barcode);
        if (cleaned.isEmpty()) {
            return null;
        }

        // Mögliche Barcode-Formate berücksichtigen (EAN-13 mit führender 0 etc.)
        String[] candidates;
        if (cleaned.length() == 12) {
            candidates = new String[]{cleaned, "0" + cleaned};
        } else if (cleaned.length() == 13 && cleaned.startsWith("0")) {
            candidates = new String[]{cleaned, cleaned.substring(1)};
        } else {
            candidates = new String[]{cleaned};
        }

        for (String code : candidates) {
            OffProduct product = querySingleBarcode(db, code);
            if (product != null) {
                return product;
            }
        }

        return null;
    }

    private static OffProduct querySingleBarcode(SQLiteDatabase db, String code) {
        String query = "SELECT barcode, product_name, brand, category, weight FROM products WHERE barcode = ? LIMIT 1";
        try (Cursor cursor = db.rawQuery(query, new String[]{code})) {
            if (cursor.moveToFirst()) {
                String barcode = cursor.getString(0);
                String productName = cursor.getString(1);
                String brand = cursor.getString(2);
                String category = cursor.getString(3);
                String weight = cursor.getString(4);
                return new OffProduct(barcode, productName, brand, category, weight);
            }
        } catch (Exception e) {
            Log.e(TAG, "Fehler beim Abfragen der Tabelle products für Barcode " + code, e);
        }
        return null;
    }
}
