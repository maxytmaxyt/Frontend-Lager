package de.smartlager.app.api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.data.storage.OpenFoodFactsDbHelper;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.model.MhdEntry;
import de.smartlager.app.model.OffProduct;
import de.smartlager.app.utils.ProductCategory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProductLookup {
    private static final String TAG = "ProductLookup";

    public interface LookupCallback {
        void onSuccess(String productName, String variantName, String category, String imageUrl, int currentStock, boolean isInternal);
        void onNotFound();
        void onError(String message);
    }

    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    public static void lookup(final Context context, final String barcode, final LookupCallback callback) {
        Log.d(TAG, "Starting lookup for barcode: " + barcode);
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                // Search local .lager data for matching article or barcode
                Article matchedArticle = null;
                String matchedVariant = "";
                int matchedStock = 0;

                for (Article a : data.articles) {
                    if (a.mhdEntries != null) {
                        for (MhdEntry m : a.mhdEntries) {
                            if (barcodeMatches(m.barcode, barcode)) {
                                matchedArticle = a;
                                matchedVariant = m.variant;
                                matchedStock = a.menge;
                                break;
                            }
                        }
                        if (matchedArticle != null) break;
                    }

                    // Check if barcode matches article barcode, name, ID, or variant
                    if (barcodeMatches(a.barcode, barcode) ||
                        (a.name != null && (a.name.equalsIgnoreCase(barcode) || String.valueOf(a.id).equals(barcode)))) {
                        matchedArticle = a;
                        matchedStock = a.menge;
                        if (a.mhdEntries != null) {
                            for (MhdEntry entry : a.mhdEntries) {
                                String variant = entry.variant;
                                if (variant != null && !variant.trim().isEmpty() && !variant.equalsIgnoreCase("Standard")) {
                                    matchedVariant = variant;
                                    break;
                                }
                            }
                        }
                        break;
                    }
                    if (a.mhdEntries != null) {
                        for (MhdEntry m : a.mhdEntries) {
                            if (m.variant != null && m.variant.equalsIgnoreCase(barcode)) {
                                matchedArticle = a;
                                matchedVariant = m.variant;
                                matchedStock = a.menge;
                                break;
                            }
                        }
                    }
                    if (matchedArticle != null) break;
                }

                if (matchedArticle != null) {
                    Log.d(TAG, "Internal match found for barcode " + barcode + ": " + matchedArticle.name);
                    final String name = matchedArticle.name;
                    final String cat = matchedArticle.category;
                    final String img = matchedArticle.imageUrl;
                    final int stock = matchedStock;
                    final String var = matchedVariant;

                    if (var == null || var.trim().isEmpty() || var.equalsIgnoreCase("Standard")) {
                        OffProduct offProduct = OpenFoodFactsDbHelper.findProductByBarcode(ctx, barcode);
                        String resolvedVariant = (offProduct != null && !offProduct.weight.isEmpty()) ? offProduct.weight : var;
                        mainHandler.post(() -> callback.onSuccess(name, resolvedVariant, cat, img, stock, true));
                        return;
                    }
                    mainHandler.post(() -> callback.onSuccess(name, var, cat, img, stock, true));
                } else {
                    Log.d(TAG, "No internal match for barcode " + barcode + ". Searching local SQLite database openfoodfacts.db.");
                    OffProduct offProduct = OpenFoodFactsDbHelper.findProductByBarcode(ctx, barcode);
                    if (offProduct != null) {
                        String name = offProduct.getDisplayName();
                        String variant = offProduct.weight;
                        String category = ProductCategory.suggest(
                                offProduct.category,
                                name,
                                null,
                                data.articles,
                                data.categories
                        );
                        Log.d(TAG, "SQLite OFF match found for barcode " + barcode + ": " + name);
                        mainHandler.post(() -> callback.onSuccess(name, variant, category, "", 0, false));
                    } else {
                        Log.w(TAG, "Barcode " + barcode + " not found in local SQLite database.");
                        mainHandler.post(callback::onNotFound);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error during local lookup for barcode " + barcode, e);
                mainHandler.post(() -> callback.onError("Lokaler Suchfehler: " + e.getMessage()));
            }
        });
    }

    private static boolean barcodeMatches(String storedBarcode, String scannedBarcode) {
        if (storedBarcode == null || scannedBarcode == null) return false;
        String stored = storedBarcode.trim().replaceAll("[\\s-]", "");
        String scanned = scannedBarcode.trim().replaceAll("[\\s-]", "");
        if (stored.equalsIgnoreCase(scanned)) return true;
        return stored.length() == 13 && stored.charAt(0) == '0' && stored.substring(1).equals(scanned) ||
            scanned.length() == 13 && scanned.charAt(0) == '0' && scanned.substring(1).equals(stored);
    }
}
