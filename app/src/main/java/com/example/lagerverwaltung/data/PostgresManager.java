package com.example.lagerverwaltung.data;

import android.content.Context;

import com.example.lagerverwaltung.LagerApp;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.ui.models.MhdEntry;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Verwaltet nun das lokale .lager Dateiformat statt einer externen Postgres-Datenbank.
 */
public class PostgresManager {

    public interface DbCallback<T> {
        void onResult(T result);
        void onError(Exception e);
    }

    private static volatile PostgresManager instance;
    private Context appContext;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    private PostgresManager() {}

    public static PostgresManager getInstance() {
        if (instance == null) {
            synchronized (PostgresManager.class) {
                if (instance == null) instance = new PostgresManager();
            }
        }
        return instance;
    }

    public synchronized void initDatabase(Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
    }

    public synchronized void initDatabase() {
        // No-op unless context is provided
    }

    public Context getContext() {
        if (appContext != null) return appContext;
        return LagerApp.getContext();
    }

    public Connection getConnection() throws SQLException {
        throw new UnsupportedOperationException("PostgreSQL JDBC is disabled; using local .lager file format.");
    }

    public void addStock(String barcode, int qty, String mhd, String lagerort, DbCallback<Void> cb) {
        executor.execute(() -> {
            try {
                if (appContext == null) throw new IllegalStateException("Context not initialized");
                LagerFileManager.LagerData data = LagerFileManager.loadData(appContext);
                
                if (data.articles.isEmpty()) {
                    List<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, "Standard", mhd != null ? mhd : "2025-12-31", qty, lagerort));
                    Article newArt = new Article(System.currentTimeMillis(), "Artikel " + barcode, "Unsortiert", "", qty, null, false, new ArrayList<>());
                    newArt.mhdEntries = mhdList;
                    data.articles.add(newArt);
                } else {
                    Article a = data.articles.get(0);
                    a.menge += qty;
                    if (a.mhdEntries == null) a.mhdEntries = new ArrayList<>();
                    a.mhdEntries.add(new MhdEntry(a.mhdEntries.size() + 1, "Variante", mhd != null ? mhd : "2025-12-31", qty, lagerort));
                }

                LagerFileManager.saveData(appContext, data.articles, data.lagerorte, data.categories);
                if (cb != null) cb.onResult(null);
            } catch (Exception e) {
                if (cb != null) cb.onError(e);
            }
        });
    }
}
