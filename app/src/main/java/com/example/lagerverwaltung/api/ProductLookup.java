package com.example.lagerverwaltung.api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.data.PostgresManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProductLookup {

    public interface LookupCallback {
        void onSuccess(String productName, String variantName, String category, String imageUrl, int currentStock, boolean isInternal);
        void onNotFound();
        void onError(String message);
    }

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static void lookup(final Context context, final String barcode, final LookupCallback callback) {
        executor.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT a.name as productName, v.bezeichnung as variantName, a.kategorie as category, " +
                         "v.image_url as imageUrl, a.gesamt_menge as totalQuantity " +
                         "FROM barcodes b " +
                         "JOIN varianten v ON b.variante_id = v.id " +
                         "JOIN artikel a ON v.artikel_id = a.id " +
                         "WHERE b.barcode = ?")) {
                
                ps.setString(1, barcode);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String name = rs.getString("productName");
                        String var = rs.getString("variantName");
                        String cat = rs.getString("category");
                        String img = rs.getString("imageUrl");
                        int qty = rs.getInt("totalQuantity");
                        mainHandler.post(() -> callback.onSuccess(name, var, cat, img, qty, true));
                    } else {
                        // Fallback to OpenFoodFacts
                        mainHandler.post(() -> OpenFoodFactsApi.fetchProduct(context, barcode, new OpenFoodFactsApi.OffCallback() {
                            @Override
                            public void onSuccess(String name, String variant, String category, String imageUrl) {
                                callback.onSuccess(name, variant, category, imageUrl, 0, false);
                            }
                            @Override
                            public void onError() {
                                callback.onNotFound();
                            }
                        }));
                    }
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Postgres Fehler: " + e.getMessage()));
            }
        });
    }
}
