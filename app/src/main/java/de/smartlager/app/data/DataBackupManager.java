package de.smartlager.app.data;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Sichert die .lager-Datei automatisch auf den externen Speicher.
 *
 * Speicherort:
 *  - API <= 29: /sdcard/Documents/SmartLager/app_data_backup.lager  (braucht WRITE_EXTERNAL_STORAGE)
 *  - API >= 30: /sdcard/Android/data/de.smartlager.app/files/SmartLager/app_data_backup.lager
 *               (kein Permission nötig, überlebt Neuinstallation da außerhalb von filesDir)
 *
 * Die Datei überlebt eine Neuinstallation – "Uninstall + Install" aus Android Studio löscht nur
 * context.getFilesDir() (interner Speicher), NICHT getExternalFilesDir().
 *
 * Ablauf:
 *  1. App-Start → tryRestore(): interner Speicher leer & Backup vorhanden → wiederherstellen.
 *  2. Nach jedem Speichern → backup(): Backup aktualisieren.
 */
public class DataBackupManager {

    private static final String TAG         = "DataBackupManager";
    private static final String BACKUP_DIR  = "SmartLager";
    private static final String BACKUP_FILE = "app_data_backup.lager";

    /**
     * Beim App-Start aufrufen.
     * Stellt Daten wieder her wenn interner Speicher leer aber Backup vorhanden.
     */
    public static void tryRestore(Context context) {
        File internalFile = LagerFileManager.getFile(context);
        File backupFile   = getBackupFile(context);
        if (backupFile == null) return;

        boolean internalLeer    = !internalFile.exists() || internalFile.length() == 0;
        boolean backupVorhanden = backupFile.exists() && backupFile.length() > 0;

        if (internalLeer && backupVorhanden) {
            Log.i(TAG, "Neuinstallation erkannt – stelle Backup wieder her: " + backupFile.getAbsolutePath());
            copyFile(backupFile, internalFile);
        }
    }

    /**
     * Nach jedem Speichern aufrufen.
     * Kopiert die aktuelle .lager-Datei als Backup.
     */
    public static void backup(Context context) {
        File internalFile = LagerFileManager.getFile(context);
        if (!internalFile.exists()) return;

        File backupFile = getBackupFile(context);
        if (backupFile == null) return;

        File dir = backupFile.getParentFile();
        if (dir != null && !dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }

        copyFile(internalFile, backupFile);
        Log.d(TAG, "Backup aktualisiert: " + backupFile.getAbsolutePath());
    }

    /**
     * Gibt den Backup-Pfad zurück.
     * API >= 30: getExternalFilesDir – kein Permission nötig, überlebt aber Neuinstallation.
     * API <  30: öffentliches Documents-Verzeichnis (braucht WRITE_EXTERNAL_STORAGE, ist im Manifest).
     */
    private static File getBackupFile(Context context) {
        if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState())) {
            Log.w(TAG, "Externer Speicher nicht verfügbar");
            return null;
        }

        File baseDir;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // API 30+: App-spezifischer externer Ordner, kein Permission nötig
            // Pfad: /sdcard/Android/data/<package>/files/SmartLager/
            baseDir = context.getExternalFilesDir(null);
        } else {
            // API < 30: Öffentliche Documents-Mappe
            baseDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS);
        }

        if (baseDir == null) return null;
        return new File(new File(baseDir, BACKUP_DIR), BACKUP_FILE);
    }

    private static void copyFile(File src, File dst) {
        try (InputStream in = new FileInputStream(src);
             OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
            out.flush();
        } catch (IOException e) {
            Log.e(TAG, "Fehler beim Kopieren: " + src + " -> " + dst, e);
        }
    }
}
