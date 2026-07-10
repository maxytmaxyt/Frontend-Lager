package com.example.lagerverwaltung.config;

import okhttp3.MediaType;

/**
 * Zentrale Konfiguration der App.
 *
 * SICHERHEITSHINWEIS: DB_URL, DB_USER, DB_PASS und MASTER_PIN sollten
 * in einer Produktionsumgebung NICHT hardcodiert sein. Verwende stattdessen:
 * - Android EncryptedSharedPreferences für Laufzeit-Konfiguration
 * - BuildConfig-Felder aus local.properties (nicht in Git) für Build-Zeit
 *
 * Für den Entwicklungsbetrieb im lokalen Netz sind Klartext-Credentials akzeptabel,
 * aber niemals öffentliche Repos ohne Secrets-Management nutzen.
 */
public class LagerConfig {
    // Netzwerk
    public static final String BASE_URL      = "http://127.0.0.1:5000/";
    public static final String OFF_API_URL   = "https://world.openfoodfacts.org/api/v2/product/";
    public static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");

    // Admin
    public static final String MASTER_PIN    = "1234"; // TODO: EncryptedSharedPreferences

    // API-Endpunkte (Legacy – werden von BackendApi nicht mehr genutzt)
    public static final String ENDPOINT_ADD    = "hinzufuegen";
    public static final String ENDPOINT_REMOVE = "entnehmen";
    public static final String ENDPOINT_LOOKUP = "barcodes/%s/artikel";

    // PostgreSQL – TODO: in local.properties auslagern (nicht in Git einchecken)
    public static final String DB_URL  = "jdbc:postgresql://192.168.179.8:5432/lagerverwaltung";
    public static final String DB_USER = "lager_admin";
    public static final String DB_PASS = "1234";
}
