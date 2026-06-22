package com.example.lagerverwaltung.api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.data.AppDatabase;
import com.example.lagerverwaltung.data.dao.ArticleVariantDetails;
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
            try {
                final ArticleVariantDetails localDetails = AppDatabase.getDatabase(context).lagerDao().getArticleDetailsByBarcode(barcode);
                
                if (localDetails != null) {
                    mainHandler.post(() -> callback.onSuccess(localDetails.productName, localDetails.variantName, localDetails.category, localDetails.imageUrl, localDetails.totalQuantity, true));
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
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }
}
