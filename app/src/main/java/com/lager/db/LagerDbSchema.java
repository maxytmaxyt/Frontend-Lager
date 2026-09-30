package com.lager.db;

/**
 * Datenbankschema für die Lagerverwaltung.
 * Definiert alle Tabellen und initialisiert die DB.
 */
public class LagerDbSchema {

    // Tabellennamen
    public static final String TABLE_ARTIKEL      = "artikel";
    public static final String TABLE_KATEGORIEN   = "kategorien";
    public static final String TABLE_BESTAND      = "bestand";
    public static final String TABLE_BUCHUNGEN    = "buchungen";
    public static final String TABLE_LAGERORTE    = "lagerorte";

    // Spalten – Artikel
    public static final String COL_NAME           = "name";
    public static final String COL_SKU            = "sku";
    public static final String COL_BARCODE        = "barcode";
    public static final String COL_KATEGORIE_ID   = "kategorie_id";
    public static final String COL_EINHEIT        = "einheit";
    public static final String COL_IMAGE_PATH     = "image_path";
    public static final String COL_MIN_BESTAND    = "min_bestand";
    public static final String COL_BESCHREIBUNG   = "beschreibung";

    // Spalten – Bestand
    public static final String COL_ARTIKEL_ID     = "artikel_id";
    public static final String COL_MENGE          = "menge";
    public static final String COL_MHD            = "mhd";
    public static final String COL_LAGERORT_ID    = "lagerort_id";
    public static final String COL_CHARGE          = "charge";

    // Spalten – Buchungen
    public static final String COL_TYP            = "typ";  // EINGANG | AUSGANG | KORREKTUR
    public static final String COL_DELTA          = "delta";
    public static final String COL_BESTAND_ID     = "bestand_id";
    public static final String COL_NOTIZ          = "notiz";
    public static final String COL_USER           = "user";

    // Spalten – Kategorien
    public static final String COL_BEZEICHNUNG    = "bezeichnung";
    public static final String COL_FARBE          = "farbe";  // Hex-Farbe

    // Spalten – Lagerorte
    public static final String COL_REGAL          = "regal";
    public static final String COL_FACH           = "fach";
    public static final String COL_EBENE          = "ebene";

    /**
     * Alle Tabellen anlegen und Fremdschlüssel setzen.
     */
    public static void initSchema(LagerDb db) throws LagerDb.LagerDbException {

        // Kategorien (keine FK-Abhängigkeit)
        db.createTableIfNotExists(TABLE_KATEGORIEN,
                COL_BEZEICHNUNG + " TEXT NOT NULL",
                COL_FARBE       + " TEXT DEFAULT '#1B4F8A'"
        );

        // Lagerorte
        db.createTableIfNotExists(TABLE_LAGERORTE,
                COL_REGAL  + " TEXT NOT NULL",
                COL_FACH   + " TEXT",
                COL_EBENE  + " TEXT"
        );

        // Artikel
        db.createTableIfNotExists(TABLE_ARTIKEL,
                COL_NAME          + " TEXT NOT NULL",
                COL_SKU           + " TEXT",
                COL_BARCODE       + " TEXT",
                COL_KATEGORIE_ID  + " INTEGER",
                COL_EINHEIT       + " TEXT DEFAULT 'Stk'",
                COL_IMAGE_PATH    + " TEXT",
                COL_MIN_BESTAND   + " REAL DEFAULT 0",
                COL_BESCHREIBUNG  + " TEXT"
        );
        db.addForeignKey(TABLE_ARTIKEL, COL_KATEGORIE_ID, TABLE_KATEGORIEN, "id");

        // Bestand (Chargen/MHD-tracking)
        db.createTableIfNotExists(TABLE_BESTAND,
                COL_ARTIKEL_ID   + " INTEGER NOT NULL",
                COL_MENGE        + " REAL DEFAULT 0",
                COL_MHD          + " TEXT",
                COL_LAGERORT_ID  + " INTEGER",
                COL_CHARGE       + " TEXT"
        );
        db.addForeignKey(TABLE_BESTAND, COL_ARTIKEL_ID,  TABLE_ARTIKEL,    "id");
        db.addForeignKey(TABLE_BESTAND, COL_LAGERORT_ID, TABLE_LAGERORTE,  "id");

        // Buchungen (Audit-Log)
        db.createTableIfNotExists(TABLE_BUCHUNGEN,
                COL_ARTIKEL_ID  + " INTEGER NOT NULL",
                COL_BESTAND_ID  + " INTEGER",
                COL_TYP         + " TEXT NOT NULL",
                COL_DELTA       + " REAL NOT NULL",
                COL_MHD         + " TEXT",
                COL_NOTIZ       + " TEXT",
                COL_USER        + " TEXT"
        );

        // Indizes für häufige Suchen
        db.createIndex(TABLE_ARTIKEL, COL_BARCODE);
        db.createIndex(TABLE_ARTIKEL, COL_SKU);
        db.createIndex(TABLE_BESTAND, COL_ARTIKEL_ID);
        db.createIndex(TABLE_BUCHUNGEN, COL_ARTIKEL_ID);
    }
}
