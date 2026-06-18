package com.example.lagerverwaltung;

import okhttp3.MediaType;

public class LagerConfig {
    public static final String BASE_URL = "http://127.0.0.1:5000/";
    public static final String API_KEY = "";
    public static final String MASTER_PIN = "1234";
    public static final String TARGET_SSID = "SecureWLAN";
    
    public static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");
}
