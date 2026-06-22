package com.example.lagerverwaltung.api;

import android.content.Context;
import com.example.lagerverwaltung.config.LagerConfig;
import com.example.lagerverwaltung.network.NetworkClient;
import com.example.lagerverwaltung.utils.ImageStorageUtils;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONObject;

public class OpenFoodFactsApi {

    public interface OffCallback {
        void onSuccess(String name, String variant, String category, String imageUrl);
        void onError();
    }

    public static void fetchProduct(Context context, String barcode, OffCallback callback) {
        String url = LagerConfig.OFF_API_URL + barcode + ".json";
        NetworkClient.getInstance().fetchExternal(url, new Callback() {
            @Override
            public void onFailure(Call c, java.io.IOException e) { callback.onError(); }

            @Override
            public void onResponse(Call c, Response r) {
                try (ResponseBody b = r.body()) {
                    if (r.isSuccessful() && b != null) {
                        JSONObject json = new JSONObject(b.string());
                        if (json.getInt("status") == 1) {
                            parseAndProcess(context, barcode, json.getJSONObject("product"), callback);
                            return;
                        }
                    }
                } catch (Exception ignored) {}
                callback.onError();
            }
        });
    }

    private static void parseAndProcess(Context context, String barcode, JSONObject p, OffCallback callback) {
        final String brand = p.optString("brands", "");
        final String prodName = p.optString("product_name", "Unbekannt");
        final String name = brand.isEmpty() || prodName.toLowerCase().contains(brand.toLowerCase().split(",")[0].trim()) 
                     ? prodName : brand.split(",")[0].trim() + " " + prodName;
        
        final String variant = p.optString("quantity", "");
        String catTemp = "Unsortiert";
        
        // Try to get German categories first
        String cats = p.optString("categories_de", p.optString("categories", ""));
        if (!cats.isEmpty()) {
            catTemp = cats.split(",")[0].trim();
            // Remove language prefix if present (e.g., "de:Milch")
            if (catTemp.contains(":")) {
                catTemp = catTemp.substring(catTemp.indexOf(":") + 1).trim();
            }
        }
        final String category = catTemp;

        final String remoteImg = p.optString("image_front_url", p.optString("image_small_url", ""));
        if (!remoteImg.isEmpty()) {
            ImageStorageUtils.downloadAndSaveImage(context, remoteImg, barcode, new ImageStorageUtils.ImageSaveCallback() {
                @Override public void onSaved(String local) { callback.onSuccess(name, variant, category, local); }
                @Override public void onError() { callback.onSuccess(name, variant, category, remoteImg); }
            });
        } else {
            callback.onSuccess(name, variant, category, "");
        }
    }
}
