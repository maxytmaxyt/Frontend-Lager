package com.example.lagerverwaltung.config;

import okhttp3.MediaType;

/**
 * Zentrale Konfiguration der App.
 */
public class LagerConfig {
    // Netzwerk
    public static final String BASE_URL      = "http://127.0.0.1:5000/";
    public static final String OFF_API_URL   = "https://world.openfoodfacts.org/api/v2/product/";
    public static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");

    // Admin
    public static final String MASTER_PIN    = "1234";
    public static final String API_KEY       = "";

    // API-Endpunkte (Legacy)
    public static final String ENDPOINT_ADD    = "hinzufuegen";
    public static final String ENDPOINT_REMOVE = "entnehmen";
    public static final String ENDPOINT_LOOKUP = "barcodes/%s/artikel";
}
