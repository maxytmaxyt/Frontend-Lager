package de.smartlager.app.data.repository;

import android.content.Context;
import de.smartlager.app.core.ActionMode;

public class InventoryRepository {

    public interface ApiCallback {
        void onSuccess(String response);
        void onError(String message);
    }

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final ApiCallback callback) {
        StockRepository.executeMovement(context, mode, barcode, qty, adaptStockCallback(callback));
    }

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final ApiCallback callback) {
        StockRepository.executeMovement(context, mode, barcode, qty, mhd, lagerort, adaptStockCallback(callback));
    }

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final String variant, final ApiCallback callback) {
        StockRepository.executeMovement(context, mode, barcode, qty, mhd, lagerort, variant, adaptStockCallback(callback));
    }

    public static void updateLatestMhd(final Context context, final String barcode, final String mhd, final ApiCallback callback) {
        StockRepository.updateLatestMhd(context, barcode, mhd, adaptStockCallback(callback));
    }

    public static void updateStock(final Context context, long entryId, int menge, String mhd, String lagerort, final ApiCallback callback) {
        StockRepository.updateStock(context, entryId, menge, mhd, lagerort, adaptStockCallback(callback));
    }

    public static void updateStock(final Context context, long articleId, long entryId, int menge, String variant, String barcode, String mhd, String lagerort, final ApiCallback callback) {
        StockRepository.updateStock(context, articleId, entryId, menge, variant, barcode, mhd, lagerort, adaptStockCallback(callback));
    }

    public static void updateArticle(final Context context, long id, String name, String category, String imageUrl, final ApiCallback callback) {
        ArticleRepository.updateArticle(context, id, name, category, imageUrl, adaptArticleCallback(callback));
    }

    public static void updateArticle(final Context context, long id, String name, String category, String imageUrl, int minStock, final ApiCallback callback) {
        ArticleRepository.updateArticle(context, id, name, category, imageUrl, minStock, adaptArticleCallback(callback));
    }

    public static void deleteArticle(final Context context, long id, boolean force, final ApiCallback callback) {
        ArticleRepository.deleteArticle(context, id, force, adaptArticleCallback(callback));
    }

    private static StockRepository.Callback adaptStockCallback(final ApiCallback callback) {
        return new StockRepository.Callback() {
            @Override
            public void onSuccess(String response) {
                if (callback != null) callback.onSuccess(response);
            }

            @Override
            public void onError(String message) {
                if (callback != null) callback.onError(message);
            }
        };
    }

    private static ArticleRepository.Callback adaptArticleCallback(final ApiCallback callback) {
        return new ArticleRepository.Callback() {
            @Override
            public void onSuccess(String response) {
                if (callback != null) callback.onSuccess(response);
            }

            @Override
            public void onError(String message) {
                if (callback != null) callback.onError(message);
            }
        };
    }
}
