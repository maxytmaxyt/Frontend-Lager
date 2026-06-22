package com.example.lagerverwaltung.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.data.AppDatabase;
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
        final ArticleCallback callback
    ) {
        executor.execute(() -> {
            try {
                AppDatabase.getDatabase(context).lagerDao()
                    .createComplete(barcode, name, variant, category, imageUrl);
                mainHandler.post(() -> callback.onSuccess("Artikel nativ angelegt"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }
}
