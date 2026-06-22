package com.example.lagerverwaltung.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.data.AppDatabase;
import com.example.lagerverwaltung.data.dao.LagerDao;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BackendApi {

    public interface ApiCallback {
        void onSuccess(String response);
        void onError(String message);
    }

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final ApiCallback callback) {
        executor.execute(() -> {
            try {
                final LagerDao dao = AppDatabase.getDatabase(context).lagerDao();
                if (mode == ActionMode.REMOVE) {
                    dao.removeStock(barcode, qty);
                } else {
                    dao.addStock(barcode, qty, mhd, lagerort);
                }
                
                mainHandler.post(() -> callback.onSuccess("Erfolg"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    public static void updateArticle(final Context context, long id, String name, String category, String imageUrl, final ApiCallback callback) {
        updateArticleFull(context, id, name, category, imageUrl, -1, callback);
    }

    public static void updateArticleFull(final Context context, long id, String name, String category, String imageUrl, int menge, final ApiCallback callback) {
        // Erst lokal updaten
        executor.execute(() -> {
            try {
                if (menge >= 0) {
                    AppDatabase.getDatabase(context).lagerDao().updateArticleFull(id, name, category, imageUrl, menge);
                } else {
                    AppDatabase.getDatabase(context).lagerDao().updateArticle(id, name, category, imageUrl);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        try {
            JSONObject json = new JSONObject();
            if (name != null) json.put("name", name);
            if (category != null) json.put("kategorie", category);
            if (imageUrl != null) json.put("image_url", imageUrl);
            if (menge >= 0) json.put("menge", menge);

            NetworkClient.getInstance().patch("artikel/" + id, json, new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    callback.onError(e.getMessage() != null ? e.getMessage() : "Network error");
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    String body = response.body() != null ? response.body().string() : "";
                    if (response.isSuccessful()) {
                        callback.onSuccess(body);
                    } else {
                        callback.onError("Fehler " + id + ": " + response.code());
                    }
                }
            });
        } catch (JSONException e) {
            callback.onError("JSON Fehler: " + e.getMessage());
        }
    }

    public static void updateStock(final Context context, int id, int menge, String mhd, String lagerort, final ApiCallback callback) {
        // Erst lokal updaten
        executor.execute(() -> {
            try {
                AppDatabase.getDatabase(context).lagerDao().updateStock(id, menge, mhd);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        try {
            JSONObject json = new JSONObject();
            json.put("menge", menge);
            if (mhd != null) json.put("mhd", mhd);
            if (lagerort != null) json.put("lagerort", lagerort);
            
            NetworkClient.getInstance().patch("bestand/" + id, json, new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    callback.onError(e.getMessage() != null ? e.getMessage() : "Network error");
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    String body = response.body() != null ? response.body().string() : "";
                    if (response.isSuccessful()) {
                        callback.onSuccess(body);
                    } else {
                        callback.onError("Fehler " + id + ": " + response.code());
                    }
                }
            });
        } catch (JSONException e) {
            callback.onError("JSON Fehler: " + e.getMessage());
        }
    }

    public static void deleteArticle(final Context context, long id, boolean force, final ApiCallback callback) {
        // Erst lokal löschen
        executor.execute(() -> {
            try {
                AppDatabase.getDatabase(context).lagerDao().deleteArticle(id);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });

        // Dann API (optional/hintergrund)
        String rel = "artikel/" + id + (force ? "?force=true" : "");
        NetworkClient.getInstance().delete(rel, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onError(e.getMessage() != null ? e.getMessage() : "Network error");
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    callback.onSuccess("Gelöscht");
                } else {
                    callback.onError("API Fehler: " + response.code());
                }
            }
        });
    }
}
