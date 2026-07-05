package com.example.lagerverwaltung.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.data.PostgresManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArticleManager {
    public interface ArticleCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static void createComplete(
        final Context context,
        final String barcode,
        final String name,
        final String variant,
        final String category,
        final String imageUrl,
        final String lagerort,
        final ArticleCallback callback
    ) {
        executor.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT upsert_article_complete(?, ?, ?, ?, ?, ?, ?)")) {
                
                ps.setString(1, barcode);
                ps.setString(2, name);
                ps.setString(3, variant);
                ps.setString(4, category);
                ps.setString(5, imageUrl);
                ps.setString(6, lagerort);
                // For metadata, we could pass a JSON string. For now, empty JSON.
                ps.setObject(7, "{}", java.sql.Types.OTHER); 

                ps.executeQuery();
                mainHandler.post(() -> callback.onSuccess("Artikel in Postgres angelegt (via Function)"));
            } catch (SQLException e) {
                mainHandler.post(() -> callback.onError("Postgres Fehler: " + e.getMessage()));
            }
        });
    }
}
