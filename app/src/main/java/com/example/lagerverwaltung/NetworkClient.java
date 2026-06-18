package com.example.lagerverwaltung;

import androidx.annotation.NonNull;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import org.json.JSONObject;

public class NetworkClient {
    private final OkHttpClient httpClient;
    private static NetworkClient instance;

    private NetworkClient() {
        this.httpClient = new OkHttpClient();
    }

    public static synchronized NetworkClient getInstance() {
        if (instance == null) instance = new NetworkClient();
        return instance;
    }

    public void get(String endpoint, Callback callback) {
        Request request = new Request.Builder()
                .url(LagerConfig.BASE_URL + endpoint)
                .get()
                .build();
        httpClient.newCall(request).enqueue(callback);
    }

    public void post(String endpoint, JSONObject json, Callback callback) {
        RequestBody body = RequestBody.create(json.toString(), LagerConfig.JSON_MEDIA_TYPE);
        Request request = new Request.Builder()
                .url(LagerConfig.BASE_URL + endpoint)
                .post(body)
                .build();
        httpClient.newCall(request).enqueue(callback);
    }

    public void fetchExternal(String url, Callback callback) {
        Request request = new Request.Builder().url(url).build();
        httpClient.newCall(request).enqueue(callback);
    }
}
