package de.smartlager.app.api;

import android.content.Context;
import android.util.Log;
import de.smartlager.app.config.LagerConfig;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.network.NetworkClient;
import de.smartlager.app.utils.ImageStorageUtils;
import de.smartlager.app.utils.ProductCategory;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONObject;

public class OpenFoodFactsApi {
    private static final String TAG = "OFF_API";

    public interface OffCallback {
        void onSuccess(String name, String variant, String category, String imageUrl);
        void onError();
    }

    public static void fetchProduct(Context context, String barcode, OffCallback callback) {
        String fields = "code,product_name,product_name_de,brands,quantity,product_quantity,product_quantity_unit," +
            "categories,categories_hierarchy,categories_tags,categories_lc,image_front_url,image_small_url";
        String url = LagerConfig.OFF_API_URL + barcode + ".json?fields=" + fields;
        Log.d(TAG, "Fetching product for barcode: " + barcode + " from " + url);
        NetworkClient.getInstance().fetchExternal(url, new Callback() {
            @Override
            public void onFailure(Call c, java.io.IOException e) { 
                Log.e(TAG, "Network failure for barcode " + barcode, e);
                callback.onError(); 
            }

            @Override
            public void onResponse(Call c, Response r) {
                try (ResponseBody b = r.body()) {
                    if (r.isSuccessful() && b != null) {
                        String bodyString = b.string();
                        JSONObject json = new JSONObject(bodyString);
                        JSONObject product = json.optJSONObject("product");
                        if ("success".equalsIgnoreCase(json.optString("status")) && product != null) {
                            Log.d(TAG, "Product found for barcode " + barcode);
                            parseAndProcess(context, barcode, product, callback);
                            return;
                        } else {
                            Log.w(TAG, "Product not found in OFF database for barcode " + barcode + ". Status: " + json.optString("status"));
                        }
                    } else {
                        Log.e(TAG, "Response unsuccessful for barcode " + barcode + ". Code: " + r.code());
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error parsing OFF response for barcode " + barcode, e);
                }
                callback.onError();
            }
        });
    }

    private static void parseAndProcess(Context context, String barcode, JSONObject p, OffCallback callback) {
        final String brand = p.optString("brands", "");
        String prodName = p.optString("product_name_de", "").trim();
        if (prodName.isEmpty()) prodName = p.optString("product_name", "Unbekannt").trim();
        Log.d(TAG, "Parsing product: Brand=" + brand + ", Name=" + prodName);
        
        final String name = brand.isEmpty() || prodName.toLowerCase().contains(brand.toLowerCase().split(",")[0].trim()) 
                     ? prodName : brand.split(",")[0].trim() + " " + prodName;
        
        String variant = p.optString("quantity", "").trim();
        if (variant.isEmpty()) {
            String productQuantity = p.optString("product_quantity", "").trim();
            String quantityUnit = p.optString("product_quantity_unit", "").trim();
            if (!productQuantity.isEmpty() && !quantityUnit.isEmpty()) {
                variant = productQuantity + " " + quantityUnit;
            }
        }
        final String productVariant = variant;
        String catTemp = "Unsortiert";
        
        // Try to get German categories first
        String cats = p.optString("categories_de", p.optString("categories", ""));
        Log.d(TAG, "Categories from OFF: " + cats);
        if (!cats.isEmpty()) {
            catTemp = cats.split(",")[0].trim();
            // Remove language prefix if present (e.g., "de:Milch")
            if (catTemp.contains(":")) {
                catTemp = catTemp.substring(catTemp.indexOf(":") + 1).trim();
            }
        }
        org.json.JSONArray hierarchy = p.optJSONArray("categories_hierarchy");
        String[] categoryTags = new String[hierarchy == null ? 0 : hierarchy.length()];
        if (hierarchy != null) {
            for (int index = 0; index < hierarchy.length(); index++) {
                categoryTags[index] = hierarchy.optString(index, "");
            }
        }
        LagerData localData = LagerFileStore.loadData(context.getApplicationContext());
        final String category = ProductCategory.suggest(catTemp, name, java.util.Arrays.asList(categoryTags),
            localData.articles, localData.categories);
        Log.d(TAG, "Final parsed Category: " + category);

        final String remoteImg = p.optString("image_front_url", p.optString("image_small_url", ""));
        Log.d(TAG, "Image URL from OFF: " + remoteImg);
        if (!remoteImg.isEmpty()) {
            ImageStorageUtils.downloadAndSaveImage(context, remoteImg, barcode, new ImageStorageUtils.ImageSaveCallback() {
                @Override public void onSaved(String local) { 
                    Log.d(TAG, "Image saved locally: " + local);
                    callback.onSuccess(name, productVariant, category, local);
                }
                @Override public void onError() { 
                    Log.w(TAG, "Failed to save image locally, using remote URL");
                    callback.onSuccess(name, productVariant, category, remoteImg);
                }
            });
        } else {
            callback.onSuccess(name, productVariant, category, "");
        }
    }
}
