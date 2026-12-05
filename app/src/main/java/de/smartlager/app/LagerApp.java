package de.smartlager.app;

import android.app.Application;
import android.content.Context;
import de.smartlager.app.data.storage.LagerBackupManager;
import de.smartlager.app.data.storage.OpenFoodFactsDbHelper;
import de.smartlager.app.service.WorkManagerScheduler;

import java.util.concurrent.Executors;

public class LagerApp extends Application {
    private static Context instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = getApplicationContext();
        onInitializeBackgroundServices();
    }

    protected void onInitializeBackgroundServices() {
        // Daten nach Neuinstallation aus externem Backup wiederherstellen
        LagerBackupManager.tryRestore(instance);

        // Open Food Facts SQLite-Datenbank beim App-Start im Hintergrund prüfen
        Executors.newSingleThreadExecutor().execute(() ->
            OpenFoodFactsDbHelper.ensureDatabaseExists(instance)
        );

        // WorkManager periodischen Hintergrund-Backup-Dienst planen
        WorkManagerScheduler.INSTANCE.schedulePeriodicBackup(instance);
    }

    public static Context getContext() {
        return instance;
    }
}
