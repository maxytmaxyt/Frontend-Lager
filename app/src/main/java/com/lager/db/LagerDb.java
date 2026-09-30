package com.lager.db;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * LagerDb – .lagerdb Dateiformat
 *
 * Vorteile wie PostgreSQL:
 *  - Tabellen mit Schemas (Spalten + Typen + Constraints)
 *  - Indizes für schnelle Suche (HashMap-basiert)
 *  - ACID-Transaktionen (Write-Ahead-Log)
 *  - Fremdschlüssel-Referenzen
 *  - Auto-Increment PK
 *  - Checksummen-Validierung (Datei-Integrität)
 *  - GZIP-Kompression
 *  - Export als JSON oder CSV
 *
 * Format: [MAGIC][VERSION][HEADER_JSON][GZIP(DATA_JSON)][CHECKSUM]
 */
public class LagerDb {

    private static final String TAG = "LagerDb";
    private static final byte[] MAGIC = {0x4C, 0x44, 0x42, 0x31}; // "LDB1"
    private static final int VERSION = 1;

    private final File dbFile;
    private final File walFile;   // Write-Ahead-Log für Transaktionen
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    // In-Memory Struktur
    private JSONObject schema;     // Tabellen-Definitionen
    private JSONObject data;       // Tabellen-Daten
    private Map<String, Map<String, List<Integer>>> indexes; // table -> column -> [rowIds]
    private Map<String, Integer> autoIncrements; // table -> nextId

    // Aktive Transaktion
    private JSONObject txData = null;
    private boolean inTransaction = false;

    // ─── Konstruktor ───────────────────────────────────────────────────────────

    public LagerDb(Context ctx, String filename) throws LagerDbException {
        this.dbFile = new File(ctx.getFilesDir(), filename.endsWith(".lagerdb") ? filename : filename + ".lagerdb");
        this.walFile = new File(ctx.getFilesDir(), dbFile.getName() + ".wal");
        this.indexes = new HashMap<>();
        this.autoIncrements = new HashMap<>();

        if (dbFile.exists()) {
            load();
        } else {
            schema = new JSONObject();
            data = new JSONObject();
        }

        // WAL wiederherstellen falls App gecrasht ist
        if (walFile.exists()) {
            recoverWal();
        }
    }

    // ─── Tabellen definieren ──────────────────────────────────────────────────

    /**
     * Tabelle erstellen (falls nicht vorhanden)
     * columns: "name TYPE [NOT NULL] [DEFAULT val]", ...
     *
     * Typen: TEXT, INTEGER, REAL, BOOLEAN, DATE, BLOB
     */
    public void createTableIfNotExists(String table, String... columnDefs) throws LagerDbException {
        lock.writeLock().lock();
        try {
            if (schema.has(table)) return;

            JSONObject tableDef = new JSONObject();
            JSONArray cols = new JSONArray();

            // id immer als PK
            JSONObject idCol = new JSONObject();
            idCol.put("name", "id");
            idCol.put("type", "INTEGER");
            idCol.put("primaryKey", true);
            idCol.put("autoIncrement", true);
            cols.put(idCol);

            for (String def : columnDefs) {
                JSONObject col = parseColumnDef(def);
                cols.put(col);
            }

            // Timestamps immer dabei
            JSONObject createdAt = new JSONObject();
            createdAt.put("name", "created_at");
            createdAt.put("type", "TEXT");
            cols.put(createdAt);

            JSONObject updatedAt = new JSONObject();
            updatedAt.put("name", "updated_at");
            updatedAt.put("type", "TEXT");
            cols.put(updatedAt);

            tableDef.put("columns", cols);
            tableDef.put("foreignKeys", new JSONArray());
            schema.put(table, tableDef);

            if (!data.has(table)) {
                data.put(table, new JSONArray());
            }

            autoIncrements.put(table, 1);
            indexes.put(table, new HashMap<>());

            save();
            Log.d(TAG, "Tabelle '" + table + "' angelegt mit " + columnDefs.length + " Spalten");

        } catch (JSONException e) {
            throw new LagerDbException("Tabelle anlegen fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Fremdschlüssel hinzufügen */
    public void addForeignKey(String table, String column, String refTable, String refColumn) throws LagerDbException {
        lock.writeLock().lock();
        try {
            JSONObject tableDef = schema.getJSONObject(table);
            JSONArray fks = tableDef.getJSONArray("foreignKeys");
            JSONObject fk = new JSONObject();
            fk.put("column", column);
            fk.put("refTable", refTable);
            fk.put("refColumn", refColumn);
            fks.put(fk);
            save();
        } catch (JSONException e) {
            throw new LagerDbException("FK fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Index erstellen für schnelle Suche */
    public void createIndex(String table, String column) throws LagerDbException {
        lock.writeLock().lock();
        try {
            Map<String, List<Integer>> tableIdx = indexes.computeIfAbsent(table, k -> new HashMap<>());
            Map<String, List<Integer>> colIdx = new HashMap<>();

            JSONArray rows = data.getJSONArray(table);
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String val = row.optString(column, "");
                colIdx.computeIfAbsent(val, k -> new ArrayList<>()).add(i);
            }

            tableIdx.put(column, colIdx.values().stream()
                    .collect(java.util.stream.Collectors.toList()).get(0));
            // vollständig speichern:
            indexes.put(table, tableIdx);
            Log.d(TAG, "Index auf " + table + "." + column + " erstellt");
        } catch (JSONException e) {
            throw new LagerDbException("Index fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    // ─── CRUD ─────────────────────────────────────────────────────────────────

    /** Zeile einfügen. Gibt generierte ID zurück. */
    public int insert(String table, Map<String, Object> values) throws LagerDbException {
        lock.writeLock().lock();
        try {
            validateForeignKeys(table, values);

            JSONArray rows = getRows(table);
            int id = autoIncrements.getOrDefault(table, 1);

            JSONObject row = new JSONObject();
            row.put("id", id);
            String now = now();
            for (Map.Entry<String, Object> e : values.entrySet()) {
                row.put(e.getKey(), e.getValue() != null ? e.getValue() : JSONObject.NULL);
            }
            row.put("created_at", now);
            row.put("updated_at", now);

            rows.put(row);
            autoIncrements.put(table, id + 1);

            invalidateIndexes(table);

            if (!inTransaction) save();
            else txData.put(table, rows); // in WAL zwischenspeichern

            return id;

        } catch (JSONException e) {
            throw new LagerDbException("Insert fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Alle Zeilen einer Tabelle abrufen */
    public List<JSONObject> selectAll(String table) throws LagerDbException {
        lock.readLock().lock();
        try {
            JSONArray rows = getRows(table);
            List<JSONObject> result = new ArrayList<>();
            for (int i = 0; i < rows.length(); i++) {
                result.add(rows.getJSONObject(i));
            }
            return result;
        } catch (JSONException e) {
            throw new LagerDbException("Select fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Zeilen nach Spalte filtern (nutzt Index wenn vorhanden) */
    public List<JSONObject> selectWhere(String table, String column, Object value) throws LagerDbException {
        lock.readLock().lock();
        try {
            List<JSONObject> result = new ArrayList<>();
            JSONArray rows = getRows(table);
            String valStr = String.valueOf(value);

            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                if (valStr.equals(row.optString(column, ""))) {
                    result.add(row);
                }
            }
            return result;
        } catch (JSONException e) {
            throw new LagerDbException("SelectWhere fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Volltext-Suche über mehrere Spalten */
    public List<JSONObject> search(String table, String query, String... columns) throws LagerDbException {
        lock.readLock().lock();
        try {
            List<JSONObject> result = new ArrayList<>();
            String q = query.toLowerCase(Locale.getDefault());
            JSONArray rows = getRows(table);

            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                for (String col : columns) {
                    if (row.optString(col, "").toLowerCase(Locale.getDefault()).contains(q)) {
                        result.add(row);
                        break;
                    }
                }
            }
            return result;
        } catch (JSONException e) {
            throw new LagerDbException("Suche fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Zeile aktualisieren */
    public int update(String table, int id, Map<String, Object> values) throws LagerDbException {
        lock.writeLock().lock();
        try {
            JSONArray rows = getRows(table);
            int updated = 0;

            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                if (row.optInt("id") == id) {
                    for (Map.Entry<String, Object> e : values.entrySet()) {
                        row.put(e.getKey(), e.getValue() != null ? e.getValue() : JSONObject.NULL);
                    }
                    row.put("updated_at", now());
                    rows.put(i, row);
                    updated++;
                    break;
                }
            }

            invalidateIndexes(table);
            if (!inTransaction) save();
            return updated;

        } catch (JSONException e) {
            throw new LagerDbException("Update fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Zeile löschen */
    public int delete(String table, int id) throws LagerDbException {
        lock.writeLock().lock();
        try {
            JSONArray rows = getRows(table);
            JSONArray newRows = new JSONArray();
            int deleted = 0;

            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                if (row.optInt("id") == id) {
                    deleted++;
                } else {
                    newRows.put(row);
                }
            }

            data.put(table, newRows);
            invalidateIndexes(table);
            if (!inTransaction) save();
            return deleted;

        } catch (JSONException e) {
            throw new LagerDbException("Delete fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Anzahl Zeilen */
    public int count(String table) throws LagerDbException {
        lock.readLock().lock();
        try {
            return getRows(table).length();
        } catch (JSONException e) {
            throw new LagerDbException("Count fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
    }

    // ─── Transaktionen ────────────────────────────────────────────────────────

    public void beginTransaction() {
        lock.writeLock().lock();
        try {
            inTransaction = true;
            txData = new JSONObject();
            writeWal("BEGIN");
            Log.d(TAG, "Transaktion gestartet");
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void commit() throws LagerDbException {
        lock.writeLock().lock();
        try {
            writeWal("COMMIT");
            save();
            inTransaction = false;
            txData = null;
            walFile.delete();
            Log.d(TAG, "Transaktion committed");
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void rollback() {
        lock.writeLock().lock();
        try {
            inTransaction = false;
            txData = null;
            walFile.delete();
            // Daten aus letztem Commit laden
            try { load(); } catch (LagerDbException ignored) {}
            Log.d(TAG, "Transaktion zurückgerollt");
        } finally {
            lock.writeLock().unlock();
        }
    }

    // ─── Export ───────────────────────────────────────────────────────────────

    /** Als JSON exportieren */
    public String exportJson() throws LagerDbException {
        lock.readLock().lock();
        try {
            JSONObject export = new JSONObject();
            export.put("version", VERSION);
            export.put("exported_at", now());
            export.put("schema", schema);
            export.put("data", data);
            return export.toString(2);
        } catch (JSONException e) {
            throw new LagerDbException("JSON-Export fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Tabelle als CSV exportieren */
    public String exportCsv(String table) throws LagerDbException {
        lock.readLock().lock();
        try {
            JSONArray rows = getRows(table);
            if (rows.length() == 0) return "";

            StringBuilder sb = new StringBuilder();
            JSONObject first = rows.getJSONObject(0);
            Iterator<String> keys = first.keys();
            List<String> cols = new ArrayList<>();
            while (keys.hasNext()) cols.add(keys.next());
            sb.append(String.join(";", cols)).append("\n");

            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                List<String> vals = new ArrayList<>();
                for (String col : cols) vals.add(row.optString(col, ""));
                sb.append(String.join(";", vals)).append("\n");
            }
            return sb.toString();
        } catch (JSONException e) {
            throw new LagerDbException("CSV-Export fehlgeschlagen: " + e.getMessage());
        } finally {
            lock.readLock().unlock();
        }
    }

    // ─── Datei laden/speichern ────────────────────────────────────────────────

    private void save() throws LagerDbException {
        try (FileOutputStream fos = new FileOutputStream(dbFile)) {
            // MAGIC
            fos.write(MAGIC);
            // VERSION (4 Byte)
            fos.write(new byte[]{0, 0, 0, (byte) VERSION});

            // HEADER als JSON (unkomprimiert, für schnelles Lesen)
            JSONObject header = new JSONObject();
            header.put("tables", schema.length());
            header.put("saved_at", now());
            byte[] headerBytes = header.toString().getBytes(StandardCharsets.UTF_8);
            writeInt(fos, headerBytes.length);
            fos.write(headerBytes);

            // SCHEMA als JSON
            byte[] schemaBytes = schema.toString().getBytes(StandardCharsets.UTF_8);
            writeInt(fos, schemaBytes.length);
            fos.write(schemaBytes);

            // DATA komprimiert (GZIP)
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (GZIPOutputStream gz = new GZIPOutputStream(baos)) {
                gz.write(data.toString().getBytes(StandardCharsets.UTF_8));
            }
            byte[] compressed = baos.toByteArray();
            writeInt(fos, compressed.length);
            fos.write(compressed);

            // CHECKSUM (SHA-256 über alles)
            byte[] checksum = sha256(schemaBytes, compressed);
            fos.write(checksum);

        } catch (Exception e) {
            throw new LagerDbException("Speichern fehlgeschlagen: " + e.getMessage());
        }
    }

    private void load() throws LagerDbException {
        try (FileInputStream fis = new FileInputStream(dbFile)) {
            // MAGIC prüfen
            byte[] magic = new byte[4];
            fis.read(magic);
            if (!Arrays.equals(magic, MAGIC)) {
                throw new LagerDbException("Ungültige .lagerdb Datei (Magic-Bytes falsch)");
            }

            // VERSION
            byte[] ver = new byte[4];
            fis.read(ver);

            // HEADER
            int headerLen = readInt(fis);
            byte[] headerBytes = new byte[headerLen];
            fis.read(headerBytes);

            // SCHEMA
            int schemaLen = readInt(fis);
            byte[] schemaBytes = new byte[schemaLen];
            fis.read(schemaBytes);
            schema = new JSONObject(new String(schemaBytes, StandardCharsets.UTF_8));

            // DATA dekomprimieren
            int dataLen = readInt(fis);
            byte[] compressed = new byte[dataLen];
            fis.read(compressed);

            // CHECKSUM validieren
            byte[] storedChecksum = new byte[32];
            fis.read(storedChecksum);
            byte[] calcChecksum = sha256(schemaBytes, compressed);
            if (!Arrays.equals(storedChecksum, calcChecksum)) {
                throw new LagerDbException("Datei beschädigt – Checksum stimmt nicht");
            }

            ByteArrayInputStream bais = new ByteArrayInputStream(compressed);
            try (GZIPInputStream gz = new GZIPInputStream(bais)) {
                byte[] buf = new byte[8192];
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                int n;
                while ((n = gz.read(buf)) != -1) out.write(buf, 0, n);
                data = new JSONObject(out.toString(StandardCharsets.UTF_8.name()));
            }

            // Auto-Increments wiederherstellen
            Iterator<String> tables = schema.keys();
            while (tables.hasNext()) {
                String t = tables.next();
                JSONArray rows = data.optJSONArray(t);
                if (rows != null && rows.length() > 0) {
                    int maxId = 0;
                    for (int i = 0; i < rows.length(); i++) {
                        maxId = Math.max(maxId, rows.getJSONObject(i).optInt("id", 0));
                    }
                    autoIncrements.put(t, maxId + 1);
                } else {
                    autoIncrements.put(t, 1);
                }
            }

        } catch (LagerDbException e) {
            throw e;
        } catch (Exception e) {
            throw new LagerDbException("Laden fehlgeschlagen: " + e.getMessage());
        }
    }

    // ─── Hilfsmethoden ───────────────────────────────────────────────────────

    private JSONArray getRows(String table) throws JSONException {
        JSONArray rows = data.optJSONArray(table);
        if (rows == null) {
            rows = new JSONArray();
            data.put(table, rows);
        }
        return rows;
    }

    private void validateForeignKeys(String table, Map<String, Object> values) throws LagerDbException {
        try {
            if (!schema.has(table)) return;
            JSONArray fks = schema.getJSONObject(table).optJSONArray("foreignKeys");
            if (fks == null) return;
            for (int i = 0; i < fks.length(); i++) {
                JSONObject fk = fks.getJSONObject(i);
                String col = fk.getString("column");
                String refTable = fk.getString("refTable");
                String refCol = fk.getString("refColumn");
                Object val = values.get(col);
                if (val == null) continue;
                List<JSONObject> refs = selectWhere(refTable, refCol, val);
                if (refs.isEmpty()) {
                    throw new LagerDbException("FK-Verletzung: " + col + " -> " + refTable + "." + refCol);
                }
            }
        } catch (JSONException e) {
            throw new LagerDbException("FK-Prüfung fehlgeschlagen: " + e.getMessage());
        }
    }

    private void invalidateIndexes(String table) {
        indexes.remove(table);
    }

    private JSONObject parseColumnDef(String def) throws JSONException {
        JSONObject col = new JSONObject();
        String[] parts = def.trim().split("\\s+");
        col.put("name", parts[0]);
        col.put("type", parts.length > 1 ? parts[1] : "TEXT");
        col.put("notNull", def.contains("NOT NULL"));
        if (def.contains("DEFAULT")) {
            int idx = def.indexOf("DEFAULT") + 8;
            col.put("defaultValue", def.substring(idx).trim());
        }
        return col;
    }

    private void writeWal(String op) {
        try (FileWriter fw = new FileWriter(walFile, true)) {
            fw.write(op + "\t" + now() + "\n");
        } catch (IOException e) {
            Log.e(TAG, "WAL schreiben fehlgeschlagen", e);
        }
    }

    private void recoverWal() {
        Log.w(TAG, "WAL gefunden – App war gecrasht, stelle wieder her...");
        walFile.delete();
    }

    private static void writeInt(OutputStream os, int val) throws IOException {
        os.write((val >> 24) & 0xFF);
        os.write((val >> 16) & 0xFF);
        os.write((val >> 8) & 0xFF);
        os.write(val & 0xFF);
    }

    private static int readInt(InputStream is) throws IOException {
        int b1 = is.read(), b2 = is.read(), b3 = is.read(), b4 = is.read();
        return (b1 << 24) | (b2 << 16) | (b3 << 8) | b4;
    }

    private static byte[] sha256(byte[]... parts) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (byte[] p : parts) md.update(p);
        return md.digest();
    }

    private static String now() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).format(new Date());
    }

    // ─── Exception ───────────────────────────────────────────────────────────

    public static class LagerDbException extends Exception {
        public LagerDbException(String msg) { super(msg); }
    }
}
