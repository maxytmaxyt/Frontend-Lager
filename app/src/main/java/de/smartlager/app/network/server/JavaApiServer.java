package de.smartlager.app.network.server;

import android.content.Context;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class JavaApiServer {
    private static final int PORT = 5000;
    private static ServerSocket serverSocket;
    private static ExecutorService executor;
    private static volatile boolean running = false;

    public static void start(final Context context) {
        if (running) return;
        running = true;
        executor = Executors.newCachedThreadPool();
        final Context appContext = context.getApplicationContext();
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                while (running) {
                    final Socket client = serverSocket.accept();
                    executor.execute(() -> handleClient(appContext, client));
                }
            } catch (Exception ignored) {}
        }, "JavaApiServer-Accept").start();
    }

    public static void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        if (executor != null) executor.shutdownNow();
    }

    private static void handleClient(Context context, Socket client) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = client.getOutputStream()) {

            String line = in.readLine();
            if (line == null) return;

            String[] parts = line.split(" ");
            String rawPath = parts.length > 1 ? parts[1] : "/";
            int queryIdx = rawPath.indexOf('?');
            String path = queryIdx >= 0 ? rawPath.substring(0, queryIdx) : rawPath;

            String statusLine = "HTTP/1.1 200 OK\r\n";
            String responseBody;

            if (path.equals("/health")) {
                JSONObject json = new JSONObject();
                json.put("status", "ok");
                json.put("engine", "Java-Simple-Socket");
                json.put("port", PORT);
                responseBody = json.toString();
            } else if (path.equals("/artikel")) {
                JSONArray array = new JSONArray();
                try {
                    LagerData data = LagerFileStore.loadData(context);
                    for (Article a : data.articles) {
                        JSONObject obj = new JSONObject();
                        obj.put("id", a.id);
                        obj.put("name", a.name != null ? a.name : "");
                        obj.put("category", a.category != null ? a.category : "Unsortiert");
                        obj.put("barcode", a.barcode != null ? a.barcode : "");
                        obj.put("menge", a.menge);
                        obj.put("minStock", a.minStock);
                        array.put(obj);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
                JSONObject json = new JSONObject();
                json.put("artikel", array);
                responseBody = json.toString();
            } else {
                statusLine = "HTTP/1.1 404 Not Found\r\n";
                JSONObject json = new JSONObject();
                json.put("error", "Not Found");
                json.put("path", path);
                responseBody = json.toString();
            }

            byte[] bodyBytes = responseBody.getBytes(StandardCharsets.UTF_8);
            String headers = statusLine +
                    "Content-Type: application/json; charset=utf-8\r\n" +
                    "Content-Length: " + bodyBytes.length + "\r\n" +
                    "Connection: close\r\n" +
                    "\r\n";
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            out.write(bodyBytes);
            out.flush();
        } catch (Exception ignored) {
        } finally {
            try { client.close(); } catch (Exception ignored) {}
        }
    }
}
