package com.example.lagerverwaltung.network.server;

import android.content.Context;
import com.example.lagerverwaltung.data.LagerFileManager;
import com.example.lagerverwaltung.ui.models.Article;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class JavaApiServer {
    private static ServerSocket serverSocket;
    private static ExecutorService executor;
    private static volatile boolean running = false;

    public static void start(final Context context) {
        if (running) return;
        running = true;
        executor = Executors.newCachedThreadPool();
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(5000);
                while (running) {
                    Socket client = serverSocket.accept();
                    executor.execute(() -> handleClient(context, client));
                }
            } catch (Exception e) {
                if (running) e.printStackTrace();
            }
        }).start();
    }

    private static void handleClient(Context context, Socket client) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream()));
             OutputStream out = client.getOutputStream()) {
            
            String line = in.readLine();
            if (line == null) return;
            
            String[] parts = line.split(" ");
            if (parts.length < 2) return;
            
            String path = parts[1];
            String responseBody = "{}";
            
            if (path.equals("/health")) {
                JSONObject json = new JSONObject();
                json.put("status", "ok");
                json.put("engine", "Java-Simple-Socket");
                responseBody = json.toString();
            } else if (path.equals("/artikel")) {
                JSONArray array = new JSONArray();
                try {
                    LagerFileManager.LagerData data = LagerFileManager.loadData(context);
                    for (Article a : data.articles) {
                        JSONObject obj = new JSONObject();
                        obj.put("id", a.id);
                        obj.put("name", a.name);
                        obj.put("menge", a.menge);
                        array.put(obj);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
                JSONObject json = new JSONObject();
                json.put("data", array);
                responseBody = json.toString();
            }
            
            String response = "HTTP/1.1 200 OK\r\n" +
                              "Content-Type: application/json\r\n" +
                              "Content-Length: " + responseBody.length() + "\r\n" +
                              "\r\n" +
                              responseBody;
            out.write(response.getBytes());
            out.flush();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    public static void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
            if (executor != null) executor.shutdownNow();
        } catch (Exception e) {
            e.printStackTrace();
        }
        serverSocket = null;
        executor = null;
    }
}
