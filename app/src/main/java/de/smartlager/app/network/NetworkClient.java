package de.smartlager.app.network;

import de.smartlager.app.config.LagerConfig;
import okhttp3.*;
import org.json.JSONObject;
import java.util.concurrent.TimeUnit;

public class NetworkClient {
    private static NetworkClient instance;
    private final OkHttpClient client;

    private NetworkClient() {
        client = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
                .build();
    }

    public static synchronized NetworkClient getInstance() {
        if (instance == null) instance = new NetworkClient();
        return instance;
    }

    public void get(String rel, Callback cb) {
        Request r = new Request.Builder().url(LagerConfig.BASE_URL + rel).header("X-API-KEY", LagerConfig.API_KEY).build();
        client.newCall(r).enqueue(cb);
    }

    public void post(String rel, JSONObject json, Callback cb) {
        sendRequest(rel, "POST", json, cb);
    }

    public void patch(String rel, JSONObject json, Callback cb) {
        sendRequest(rel, "PATCH", json, cb);
    }

    public void delete(String rel, Callback cb) {
        Request r = new Request.Builder().url(LagerConfig.BASE_URL + rel).header("X-API-KEY", LagerConfig.API_KEY).delete().build();
        client.newCall(r).enqueue(cb);
    }

    private void sendRequest(String rel, String method, JSONObject json, Callback cb) {
        RequestBody b = RequestBody.create(json.toString(), LagerConfig.JSON_MEDIA_TYPE);
        Request r = new Request.Builder().url(LagerConfig.BASE_URL + rel).header("X-API-KEY", LagerConfig.API_KEY).method(method, b).build();
        client.newCall(r).enqueue(cb);
    }

    public void fetchExternal(String url, Callback cb) {
        Request r = new Request.Builder().url(url).header("User-Agent", "Lager-Terminal/1.0 (Android)").build();
        client.newCall(r).enqueue(cb);
    }
}
