package com.example.lagerverwaltung.utils;

import androidx.annotation.NonNull;
import com.example.lagerverwaltung.network.NetworkClient;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import org.json.JSONObject;
import java.io.IOException;

public class ArticleManager {

    public interface ArticleCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    public static void createComplete(String barcode, String name, String variant, String category, String imageUrl, ArticleCallback callback) {
        try {
            JSONObject json = new JSONObject();
            json.put("barcode", barcode);
            json.put("name", name);
            json.put("kategorie", category);
            json.put("image_url", imageUrl);
            json.put("variante", variant);

            NetworkClient.getInstance().post("artikel/komplett", json, new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    callback.onError("Netzwerkfehler");
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (response.isSuccessful()) {
                        callback.onSuccess("Artikel angelegt");
                    } else {
                        callback.onError("Fehler: " + response.code());
                    }
                    response.close();
                }
            });
        } catch (Exception e) {
            callback.onError("Systemfehler");
        }
    }
}
