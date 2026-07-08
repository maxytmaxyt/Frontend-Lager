package com.example.lagerverwaltung.data;

import com.example.lagerverwaltung.config.LagerConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Einzige Postgres-Zugriffsschicht der App.
 * Nutzt HikariCP als Connection-Pool: max 5 Verbindungen, idle min 2.
 * Alle Writes laufen transaktional, alle Reads bekommen eine eigene Conn aus dem Pool.
 */
public class PostgresManager {

    public interface DbCallback<T> {
        void onResult(T result);
        void onError(Exception e);
    }

    private static volatile PostgresManager instance;
    private HikariDataSource dataSource;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    private PostgresManager() {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("PostgreSQL-Treiber nicht gefunden", e);
        }
    }

    public static PostgresManager getInstance() {
        if (instance == null) {
            synchronized (PostgresManager.class) {
                if (instance == null) instance = new PostgresManager();
            }
        }
        return instance;
    }

    /** Initialisiert den Connection-Pool. Muss einmalig beim App-Start aufgerufen werden. */
    public synchronized void initPool() {
        if (dataSource != null && !dataSource.isClosed()) return;

        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(LagerConfig.DB_URL);
        cfg.setUsername(LagerConfig.DB_USER);
        cfg.setPassword(LagerConfig.DB_PASS);
        cfg.setMaximumPoolSize(5);
        cfg.setMinimumIdle(2);
        cfg.setConnectionTimeout(10_000);
        cfg.setIdleTimeout(300_000);
        cfg.setMaxLifetime(600_000);
        cfg.setConnectionTestQuery("SELECT 1");
        cfg.addDataSourceProperty("ssl", "false");

        dataSource = new HikariDataSource(cfg);
    }

    /** Gibt eine Verbindung aus dem Pool zurück. Immer in try-with-resources verwenden! */
    public Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) initPool();
        return dataSource.getConnection();
    }

    // ─── Schema-Init ─────────────────────────────────────────────────────────

    public void initDatabase() {
        executor.execute(() -> {
            // Datenbank anlegen falls nicht vorhanden
            try {
                String maintenanceUrl = LagerConfig.DB_URL.substring(0, LagerConfig.DB_URL.lastIndexOf("/") + 1) + "postgres";
                java.util.Properties p = new java.util.Properties();
                p.setProperty("user", LagerConfig.DB_USER);
                p.setProperty("password", LagerConfig.DB_PASS);
                p.setProperty("ssl", "false");
                try (java.sql.Connection c = java.sql.DriverManager.getConnection(maintenanceUrl, p);
                     Statement s = c.createStatement()) {
                    ResultSet rs = s.executeQuery("SELECT 1 FROM pg_database WHERE datname='lagerverwaltung'");
                    if (!rs.next()) s.execute("CREATE DATABASE lagerverwaltung");
                }
            } catch (SQLException e) { e.printStackTrace(); }

            // Pool starten (erst jetzt, nachdem DB existiert)
            initPool();

            // Schema
            try (Connection conn = getConnection(); Statement s = conn.createStatement()) {
                s.execute("CREATE EXTENSION IF NOT EXISTS \"uuid-ossp\"");
                s.execute("CREATE EXTENSION IF NOT EXISTS citext");

                s.execute("CREATE TABLE IF NOT EXISTS artikel (" +
                          "id SERIAL PRIMARY KEY, " +
                          "name CITEXT UNIQUE NOT NULL, " +
                          "kategorie TEXT DEFAULT 'Unsortiert', " +
                          "image_url TEXT, " +
                          "gesamt_menge INTEGER DEFAULT 0, " +
                          "ist_gruppe BOOLEAN DEFAULT FALSE, " +
                          "parent_id INTEGER REFERENCES artikel(id) ON DELETE SET NULL)");

                s.execute("CREATE TABLE IF NOT EXISTS varianten (" +
                          "id SERIAL PRIMARY KEY, " +
                          "artikel_id INTEGER REFERENCES artikel(id) ON DELETE CASCADE, " +
                          "bezeichnung TEXT NOT NULL, " +
                          "image_url TEXT, " +
                          "UNIQUE(artikel_id, bezeichnung))");

                s.execute("CREATE TABLE IF NOT EXISTS barcodes (" +
                          "barcode TEXT PRIMARY KEY, " +
                          "variante_id INTEGER REFERENCES varianten(id) ON DELETE CASCADE)");

                s.execute("CREATE TABLE IF NOT EXISTS lagerorte (" +
                          "id SERIAL PRIMARY KEY, " +
                          "name CITEXT UNIQUE NOT NULL, " +
                          "barcode TEXT UNIQUE)");

                s.execute("CREATE TABLE IF NOT EXISTS bestand (" +
                          "id SERIAL PRIMARY KEY, " +
                          "variante_id INTEGER REFERENCES varianten(id) ON DELETE CASCADE, " +
                          "menge INTEGER NOT NULL CHECK(menge >= 0), " +
                          "mhd DATE, " +
                          "lagerort_id INTEGER REFERENCES lagerorte(id) ON DELETE SET NULL, " +
                          "UNIQUE(variante_id, mhd, lagerort_id))");

                s.execute("CREATE TABLE IF NOT EXISTS artikel_lagerort (" +
                          "artikel_id INTEGER REFERENCES artikel(id) ON DELETE CASCADE, " +
                          "lagerort_id INTEGER REFERENCES lagerorte(id) ON DELETE CASCADE, " +
                          "PRIMARY KEY(artikel_id, lagerort_id))");

                // Trigger: gesamt_menge automatisch aktualisieren
                s.execute("CREATE OR REPLACE FUNCTION update_artikel_menge() RETURNS TRIGGER AS $$ " +
                          "BEGIN " +
                          "  UPDATE artikel SET gesamt_menge = (" +
                          "    SELECT COALESCE(SUM(b.menge),0) FROM bestand b " +
                          "    JOIN varianten v ON b.variante_id=v.id " +
                          "    WHERE v.artikel_id=artikel.id" +
                          "  ) WHERE id=(SELECT artikel_id FROM varianten WHERE id=COALESCE(NEW.variante_id,OLD.variante_id));" +
                          "  RETURN NULL; END; $$ LANGUAGE plpgsql");

                s.execute("DROP TRIGGER IF EXISTS trg_update_menge ON bestand");
                s.execute("CREATE TRIGGER trg_update_menge AFTER INSERT OR UPDATE OR DELETE ON bestand " +
                          "FOR EACH ROW EXECUTE FUNCTION update_artikel_menge()");

                // Artikel anlegen / aktualisieren (UPSERT-Funktion)
                s.execute("CREATE OR REPLACE FUNCTION upsert_article_complete(" +
                          "p_barcode TEXT, p_name TEXT, p_variant TEXT, p_category TEXT, " +
                          "p_image_url TEXT, p_lagerort TEXT, p_metadata JSONB) RETURNS VOID AS $$ " +
                          "DECLARE v_article_id INT; v_variant_id INT; v_lagerort_id INT; BEGIN " +
                          "  INSERT INTO artikel(name,kategorie,image_url) VALUES(p_name,p_category,p_image_url) " +
                          "  ON CONFLICT(name) DO UPDATE SET " +
                          "    kategorie=CASE WHEN artikel.kategorie='Unsortiert' THEN EXCLUDED.kategorie ELSE artikel.kategorie END," +
                          "    image_url=COALESCE(artikel.image_url,EXCLUDED.image_url) " +
                          "  RETURNING id INTO v_article_id; " +
                          "  INSERT INTO varianten(artikel_id,bezeichnung,image_url) VALUES(v_article_id,p_variant,p_image_url) " +
                          "  ON CONFLICT(artikel_id,bezeichnung) DO NOTHING; " +
                          "  SELECT id INTO v_variant_id FROM varianten WHERE artikel_id=v_article_id AND bezeichnung=p_variant; " +
                          "  INSERT INTO barcodes(barcode,variante_id) VALUES(p_barcode,v_variant_id) ON CONFLICT DO NOTHING; " +
                          "  IF p_lagerort IS NOT NULL AND p_lagerort<>'' THEN " +
                          "    SELECT id INTO v_lagerort_id FROM lagerorte WHERE name=p_lagerort OR barcode=p_lagerort; " +
                          "    IF v_lagerort_id IS NOT NULL THEN " +
                          "      INSERT INTO artikel_lagerort(artikel_id,lagerort_id) VALUES(v_article_id,v_lagerort_id) ON CONFLICT DO NOTHING; " +
                          "    END IF; " +
                          "  END IF; " +
                          "END; $$ LANGUAGE plpgsql");

                // FIFO-Entnahme
                s.execute("CREATE OR REPLACE FUNCTION remove_stock_fifo(p_barcode TEXT, p_menge INT) RETURNS VOID AS $$ " +
                          "DECLARE v_variant_id INT; v_rec RECORD; v_remaining INT:=p_menge; BEGIN " +
                          "  SELECT variante_id INTO v_variant_id FROM barcodes WHERE barcode=p_barcode; " +
                          "  FOR v_rec IN SELECT id,menge FROM bestand WHERE variante_id=v_variant_id " +
                          "    ORDER BY mhd ASC NULLS LAST FOR UPDATE LOOP " +
                          "    IF v_remaining<=0 THEN EXIT; END IF; " +
                          "    IF v_rec.menge<=v_remaining THEN DELETE FROM bestand WHERE id=v_rec.id; v_remaining:=v_remaining-v_rec.menge; " +
                          "    ELSE UPDATE bestand SET menge=menge-v_remaining WHERE id=v_rec.id; v_remaining:=0; END IF; " +
                          "  END LOOP; " +
                          "  IF v_remaining>0 THEN RAISE EXCEPTION 'Nicht genug Bestand: % fehlen',v_remaining; END IF; " +
                          "END; $$ LANGUAGE plpgsql");

            } catch (SQLException e) { e.printStackTrace(); }
        });
    }

    // ─── Writes ──────────────────────────────────────────────────────────────

    public void addStock(String barcode, int menge, String mhd, String lagerort, DbCallback<Void> cb) {
        executor.execute(() -> {
            try (Connection conn = getConnection()) {
                conn.setAutoCommit(false);
                try {
                    int variantId = -1;
                    try (PreparedStatement ps = conn.prepareStatement("SELECT variante_id FROM barcodes WHERE barcode=?")) {
                        ps.setString(1, barcode);
                        try (ResultSet rs = ps.executeQuery()) { if (rs.next()) variantId = rs.getInt(1); }
                    }
                    if (variantId == -1) { if (cb != null) cb.onError(new Exception("Barcode nicht gefunden")); return; }

                    Integer lagerortId = null;
                    if (lagerort != null && !lagerort.isEmpty()) {
                        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM lagerorte WHERE name=? OR barcode=?")) {
                            ps.setString(1, lagerort); ps.setString(2, lagerort);
                            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) lagerortId = rs.getInt(1); }
                        }
                    }

                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO bestand(variante_id,menge,mhd,lagerort_id) VALUES(?,?,?,?) " +
                            "ON CONFLICT(variante_id,mhd,lagerort_id) DO UPDATE SET menge=bestand.menge+EXCLUDED.menge")) {
                        ps.setInt(1, variantId); ps.setInt(2, menge);
                        if (mhd != null && !mhd.isEmpty()) ps.setDate(3, java.sql.Date.valueOf(mhd)); else ps.setNull(3, java.sql.Types.DATE);
                        if (lagerortId != null) ps.setInt(4, lagerortId); else ps.setNull(4, java.sql.Types.INTEGER);
                        ps.executeUpdate();
                    }

                    // Lagerort-Zuweisung
                    if (lagerortId != null) {
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO artikel_lagerort(artikel_id,lagerort_id) " +
                                "SELECT v.artikel_id,? FROM varianten v WHERE v.id=? ON CONFLICT DO NOTHING")) {
                            ps.setInt(1, lagerortId); ps.setInt(2, variantId);
                            ps.executeUpdate();
                        }
                    }

                    conn.commit();
                    if (cb != null) cb.onResult(null);
                } catch (SQLException e) { conn.rollback(); if (cb != null) cb.onError(e); }
            } catch (SQLException e) { if (cb != null) cb.onError(e); }
        });
    }
}
