package com.example.lagerverwaltung.config;

import okhttp3.MediaType;

public class LagerConfig {
    // API & Network
    public static final String BASE_URL = "http://127.0.0.1:5000/";
    public static final String API_KEY = "";
    public static final String OFF_API_URL = "https://world.openfoodfacts.org/api/v2/product/";
    
    // Security & Auth
    public static final String MASTER_PIN = "1234";
    
    // Media Types
    public static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");
    
    // Endpoints
    public static final String ENDPOINT_ADD = "hinzufuegen";
    public static final String ENDPOINT_REMOVE = "entnehmen";
    public static final String ENDPOINT_LOOKUP = "barcodes/%s/artikel";

    // PostgreSQL Configuration
    // Deine lokale PC IP für den Zugriff vom Handy/Emulator
    public static final String DB_URL = "jdbc:postgresql://192.168.179.8:5432/lagerverwaltung";
    public static final String DB_USER = "lager_admin";
    public static final String DB_PASS = "1234";
}
