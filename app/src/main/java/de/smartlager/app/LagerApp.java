package de.smartlager.app;

import android.app.Application;
import android.content.Context;
import de.smartlager.app.data.DataBackupManager;

public class LagerApp extends Application {
    private static Context instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = getApplicationContext();
        // Daten nach Neuinstallation aus externem Backup wiederherstellen
        DataBackupManager.tryRestore(instance);
    }

    public static Context getContext() {
        return instance;
    }
}
