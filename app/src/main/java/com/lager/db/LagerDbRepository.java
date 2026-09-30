package com.lager.db;

import org.json.JSONObject;
import java.util.*;

/**
 * Repository-Schicht über LagerDb.
 * Kapselt alle Datenbankoperationen für die App.
 */
public class LagerDbRepository {

    private final LagerDb db;

    public LagerDbRepository(LagerDb db) {
        this.db = db;
    }

    // ─── Artikel ──────────────────────────────────────────────────────────────

    public int artikelAnlegen(String name, String sku, String barcode,
                               int kategorieId, String einheit,
                               double minBestand) throws LagerDb.LagerDbException {
        Map<String, Object> vals = new LinkedHashMap<>();
        vals.put(LagerDbSchema.COL_NAME,         name);
        vals.put(LagerDbSchema.COL_SKU,          sku);
        vals.put(LagerDbSchema.COL_BARCODE,      barcode);
        vals.put(LagerDbSchema.COL_KATEGORIE_ID, kategorieId);
        vals.put(LagerDbSchema.COL_EINHEIT,      einheit);
        vals.put(LagerDbSchema.COL_MIN_BESTAND,  minBestand);
        return db.insert(LagerDbSchema.TABLE_ARTIKEL, vals);
    }

    public List<JSONObject> alleArtikel() throws LagerDb.LagerDbException {
        return db.selectAll(LagerDbSchema.TABLE_ARTIKEL);
    }

    public List<JSONObject> artikelSuchen(String query) throws LagerDb.LagerDbException {
        return db.search(LagerDbSchema.TABLE_ARTIKEL, query,
                LagerDbSchema.COL_NAME,
                LagerDbSchema.COL_SKU,
                LagerDbSchema.COL_BARCODE);
    }

    public List<JSONObject> artikelNachKategorie(int kategorieId) throws LagerDb.LagerDbException {
        return db.selectWhere(LagerDbSchema.TABLE_ARTIKEL,
                LagerDbSchema.COL_KATEGORIE_ID, kategorieId);
    }

    public int artikelAktualisieren(int id, Map<String, Object> felder) throws LagerDb.LagerDbException {
        return db.update(LagerDbSchema.TABLE_ARTIKEL, id, felder);
    }

    // ─── Bestand ─────────────────────────────────────────────────────────────

    /** Eingang buchen – erstellt Bestandszeile + Buchungseintrag */
    public void eingang(int artikelId, double menge, String mhd, String charge) throws LagerDb.LagerDbException {
        db.beginTransaction();
        try {
            // Bestand
            Map<String, Object> bestand = new LinkedHashMap<>();
            bestand.put(LagerDbSchema.COL_ARTIKEL_ID, artikelId);
            bestand.put(LagerDbSchema.COL_MENGE,      menge);
            bestand.put(LagerDbSchema.COL_MHD,        mhd);
            bestand.put(LagerDbSchema.COL_CHARGE,     charge);
            int bestandId = db.insert(LagerDbSchema.TABLE_BESTAND, bestand);

            // Buchung
            Map<String, Object> buchung = new LinkedHashMap<>();
            buchung.put(LagerDbSchema.COL_ARTIKEL_ID, artikelId);
            buchung.put(LagerDbSchema.COL_BESTAND_ID, bestandId);
            buchung.put(LagerDbSchema.COL_TYP,        "EINGANG");
            buchung.put(LagerDbSchema.COL_DELTA,      menge);
            buchung.put(LagerDbSchema.COL_MHD,        mhd);
            db.insert(LagerDbSchema.TABLE_BUCHUNGEN, buchung);

            db.commit();
        } catch (Exception e) {
            db.rollback();
            throw new LagerDb.LagerDbException("Eingang fehlgeschlagen: " + e.getMessage());
        }
    }

    /** Ausgang buchen */
    public void ausgang(int artikelId, double menge, String notiz) throws LagerDb.LagerDbException {
        db.beginTransaction();
        try {
            Map<String, Object> buchung = new LinkedHashMap<>();
            buchung.put(LagerDbSchema.COL_ARTIKEL_ID, artikelId);
            buchung.put(LagerDbSchema.COL_TYP,        "AUSGANG");
            buchung.put(LagerDbSchema.COL_DELTA,      -menge);
            buchung.put(LagerDbSchema.COL_NOTIZ,      notiz);
            db.insert(LagerDbSchema.TABLE_BUCHUNGEN, buchung);
            db.commit();
        } catch (Exception e) {
            db.rollback();
            throw new LagerDb.LagerDbException("Ausgang fehlgeschlagen: " + e.getMessage());
        }
    }

    /** Gesamtbestand eines Artikels berechnen */
    public double gesamtBestand(int artikelId) throws LagerDb.LagerDbException {
        List<JSONObject> rows = db.selectWhere(
                LagerDbSchema.TABLE_BESTAND, LagerDbSchema.COL_ARTIKEL_ID, artikelId);
        double sum = 0;
        for (JSONObject r : rows) sum += r.optDouble(LagerDbSchema.COL_MENGE, 0);
        return sum;
    }

    /** Buchungshistorie eines Artikels */
    public List<JSONObject> buchungen(int artikelId) throws LagerDb.LagerDbException {
        return db.selectWhere(LagerDbSchema.TABLE_BUCHUNGEN,
                LagerDbSchema.COL_ARTIKEL_ID, artikelId);
    }

    // ─── Kategorien ──────────────────────────────────────────────────────────

    public int kategorieAnlegen(String bezeichnung, String farbe) throws LagerDb.LagerDbException {
        Map<String, Object> vals = new LinkedHashMap<>();
        vals.put(LagerDbSchema.COL_BEZEICHNUNG, bezeichnung);
        vals.put(LagerDbSchema.COL_FARBE,       farbe);
        return db.insert(LagerDbSchema.TABLE_KATEGORIEN, vals);
    }

    public List<JSONObject> alleKategorien() throws LagerDb.LagerDbException {
        return db.selectAll(LagerDbSchema.TABLE_KATEGORIEN);
    }

    // ─── Statistiken ─────────────────────────────────────────────────────────

    public int anzahlArtikel() throws LagerDb.LagerDbException {
        return db.count(LagerDbSchema.TABLE_ARTIKEL);
    }

    public int anzahlKategorien() throws LagerDb.LagerDbException {
        return db.count(LagerDbSchema.TABLE_KATEGORIEN);
    }

    public double gesamtEinheiten() throws LagerDb.LagerDbException {
        List<JSONObject> rows = db.selectAll(LagerDbSchema.TABLE_BESTAND);
        double sum = 0;
        for (JSONObject r : rows) sum += r.optDouble(LagerDbSchema.COL_MENGE, 0);
        return sum;
    }

    // ─── Export ──────────────────────────────────────────────────────────────

    public String exportiereJson() throws LagerDb.LagerDbException {
        return db.exportJson();
    }

    public String exportiereArtikelCsv() throws LagerDb.LagerDbException {
        return db.exportCsv(LagerDbSchema.TABLE_ARTIKEL);
    }
}
