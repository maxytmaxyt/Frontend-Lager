package com.example.lagerverwaltung.data;

import com.example.lagerverwaltung.config.LagerConfig;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PostgresManager {
    private static PostgresManager instance;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    private PostgresManager() {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
    }

    public static synchronized PostgresManager getInstance() {
        if (instance == null) {
            instance = new PostgresManager();
        }
        return instance;
    }

    public Connection getConnection() throws SQLException {
        java.util.Properties props = new java.util.Properties();
        props.setProperty("user", LagerConfig.DB_USER);
        props.setProperty("password", LagerConfig.DB_PASS);
        props.setProperty("ssl", "false");
        return DriverManager.getConnection(LagerConfig.DB_URL, props);
    }

    private Connection getMaintenanceConnection() throws SQLException {
        String maintenanceUrl = LagerConfig.DB_URL.substring(0, LagerConfig.DB_URL.lastIndexOf("/") + 1) + "postgres";
        java.util.Properties props = new java.util.Properties();
        props.setProperty("user", LagerConfig.DB_USER);
        props.setProperty("password", LagerConfig.DB_PASS);
        props.setProperty("ssl", "false");
        return DriverManager.getConnection(maintenanceUrl, props);
    }

    public interface DbCallback<T> {
        void onResult(T result);
        void onError(Exception e);
    }

    public void initDatabase() {
        executor.execute(() -> {
            // 1. Ensure database exists
            try (Connection conn = getMaintenanceConnection(); Statement stmt = conn.createStatement()) {
                ResultSet rs = stmt.executeQuery("SELECT 1 FROM pg_database WHERE datname = 'lagerverwaltung'");
                if (!rs.next()) {
                    stmt.execute("CREATE DATABASE lagerverwaltung");
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }

            // 2. Create schema
            try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE EXTENSION IF NOT EXISTS \"uuid-ossp\"");
                stmt.execute("CREATE EXTENSION IF NOT EXISTS citext");

                stmt.execute("CREATE TABLE IF NOT EXISTS artikel (" +
                        "id SERIAL PRIMARY KEY, " +
                        "name CITEXT UNIQUE NOT NULL, " +
                        "kategorie TEXT DEFAULT 'Unsortiert', " +
                        "image_url TEXT, " +
                        "metadaten JSONB, " +
                        "gesamt_menge INTEGER DEFAULT 0, " +
                        "ist_gruppe BOOLEAN DEFAULT FALSE, " +
                        "parent_id INTEGER REFERENCES artikel(id) ON DELETE SET NULL)");

                stmt.execute("CREATE TABLE IF NOT EXISTS varianten (" +
                        "id SERIAL PRIMARY KEY, " +
                        "artikel_id INTEGER REFERENCES artikel(id) ON DELETE CASCADE, " +
                        "bezeichnung TEXT NOT NULL, " +
                        "image_url TEXT, " +
                        "UNIQUE (artikel_id, bezeichnung))");

                stmt.execute("CREATE TABLE IF NOT EXISTS barcodes (" +
                        "barcode TEXT PRIMARY KEY, " +
                        "variante_id INTEGER REFERENCES varianten(id) ON DELETE CASCADE)");

                stmt.execute("CREATE TABLE IF NOT EXISTS lagerorte (" +
                        "id SERIAL PRIMARY KEY, " +
                        "name CITEXT UNIQUE NOT NULL, " +
                        "barcode TEXT UNIQUE)");

                stmt.execute("CREATE TABLE IF NOT EXISTS bestand (" +
                        "id SERIAL PRIMARY KEY, " +
                        "variante_id INTEGER REFERENCES varianten(id) ON DELETE CASCADE, " +
                        "menge INTEGER NOT NULL CHECK (menge >= 0), " +
                        "mhd DATE, " +
                        "lagerort_id INTEGER REFERENCES lagerorte(id) ON DELETE SET NULL, " +
                        "UNIQUE (variante_id, mhd, lagerort_id))");

                // Trigger function for automatic quantity update
                stmt.execute("CREATE OR REPLACE FUNCTION update_artikel_menge() RETURNS TRIGGER AS $$\n" +
                        "BEGIN\n" +
                        "    UPDATE artikel SET gesamt_menge = (\n" +
                        "        SELECT COALESCE(SUM(b.menge), 0) \n" +
                        "        FROM bestand b \n" +
                        "        JOIN varianten v ON b.variante_id = v.id \n" +
                        "        WHERE v.artikel_id = artikel.id\n" +
                        "    ) WHERE id = (SELECT artikel_id FROM varianten WHERE id = COALESCE(NEW.variante_id, OLD.variante_id));\n" +
                        "    RETURN NULL;\n" +
                        "END;\n" +
                        "$$ LANGUAGE plpgsql;");

                stmt.execute("DROP TRIGGER IF EXISTS trg_update_menge ON bestand;");
                stmt.execute("CREATE TRIGGER trg_update_menge " +
                        "AFTER INSERT OR UPDATE OR DELETE ON bestand " +
                        "FOR EACH ROW EXECUTE FUNCTION update_artikel_menge();");

                stmt.execute("CREATE OR REPLACE FUNCTION upsert_article_complete(" +
                        "p_barcode TEXT, p_name TEXT, p_variant TEXT, p_category TEXT, p_image_url TEXT, p_lagerort TEXT, p_metadata JSONB" +
                        ") RETURNS VOID AS $$\n" +
                        "DECLARE\n" +
                        "    v_article_id INTEGER;\n" +
                        "    v_variant_id INTEGER;\n" +
                        "    v_lagerort_id INTEGER;\n" +
                        "BEGIN\n" +
                        "    INSERT INTO artikel (name, kategorie, image_url, metadaten) \n" +
                        "    VALUES (p_name, p_category, p_image_url, p_metadata)\n" +
                        "    ON CONFLICT (name) DO UPDATE SET \n" +
                        "        kategorie = CASE WHEN artikel.kategorie = 'Unsortiert' THEN EXCLUDED.kategorie ELSE artikel.kategorie END,\n" +
                        "        image_url = COALESCE(artikel.image_url, EXCLUDED.image_url),\n" +
                        "        metadaten = artikel.metadaten || EXCLUDED.metadaten\n" +
                        "    RETURNING id INTO v_article_id;\n" +
                        "\n" +
                        "    INSERT INTO varianten (artikel_id, bezeichnung, image_url) \n" +
                        "    VALUES (v_article_id, p_variant, p_image_url)\n" +
                        "    ON CONFLICT (artikel_id, bezeichnung) DO NOTHING;\n" +
                        "    \n" +
                        "    SELECT id INTO v_variant_id FROM varianten WHERE artikel_id = v_article_id AND bezeichnung = p_variant;\n" +
                        "\n" +
                        "    INSERT INTO barcodes (barcode, variante_id) VALUES (p_barcode, v_variant_id)\n" +
                        "    ON CONFLICT (barcode) DO NOTHING;\n" +
                        "\n" +
                        "    IF p_lagerort IS NOT NULL AND p_lagerort <> '' THEN\n" +
                        "        SELECT id INTO v_lagerort_id FROM lagerorte WHERE name = p_lagerort OR barcode = p_lagerort;\n" +
                        "    END IF;\n" +
                        "END;\n" +
                        "$$ LANGUAGE plpgsql;");

                stmt.execute("CREATE OR REPLACE FUNCTION remove_stock_fifo(p_barcode TEXT, p_menge INTEGER) RETURNS VOID AS $$\n" +
                        "DECLARE\n" +
                        "    v_variant_id INTEGER;\n" +
                        "    v_rec RECORD;\n" +
                        "    v_remaining INTEGER := p_menge;\n" +
                        "BEGIN\n" +
                        "    SELECT variante_id INTO v_variant_id FROM barcodes WHERE barcode = p_barcode;\n" +
                        "    FOR v_rec IN SELECT id, menge FROM bestand WHERE variante_id = v_variant_id ORDER BY mhd ASC NULLS LAST FOR UPDATE LOOP\n" +
                        "        IF v_remaining <= 0 THEN EXIT; END IF;\n" +
                        "        IF v_rec.menge <= v_remaining THEN\n" +
                        "            DELETE FROM bestand WHERE id = v_rec.id;\n" +
                        "            v_remaining := v_remaining - v_rec.menge;\n" +
                        "        ELSE\n" +
                        "            UPDATE bestand SET menge = menge - v_remaining WHERE id = v_rec.id;\n" +
                        "            v_remaining := 0;\n" +
                        "        END IF;\n" +
                        "    END LOOP;\n" +
                        "    IF v_remaining > 0 THEN RAISE EXCEPTION 'Nicht genügend Bestand: % fehlen', v_remaining; END IF;\n" +
                        "END;\n" +
                        "$$ LANGUAGE plpgsql;");

            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    public void addStock(String barcode, int menge, String mhd, String lagerort, DbCallback<Void> callback) {
        executor.execute(() -> {
            try (Connection conn = getConnection()) {
                conn.setAutoCommit(false);
                try {
                    // Find variant ID
                    int variantId = -1;
                    try (PreparedStatement ps = conn.prepareStatement("SELECT variante_id FROM barcodes WHERE barcode = ?")) {
                        ps.setString(1, barcode);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) variantId = rs.getInt(1);
                        }
                    }

                    if (variantId == -1) {
                        if (callback != null) callback.onError(new Exception("Barcode nicht gefunden"));
                        return;
                    }

                    // Find lagerort ID
                    Integer lagerortId = null;
                    if (lagerort != null && !lagerort.isEmpty()) {
                        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM lagerorte WHERE name = ? OR barcode = ?")) {
                            ps.setString(1, lagerort);
                            ps.setString(2, lagerort);
                            try (ResultSet rs = ps.executeQuery()) {
                                if (rs.next()) lagerortId = rs.getInt(1);
                            }
                        }
                    }

                    // UPSERT: add to existing stock row or insert new one
                    String sql = "INSERT INTO bestand (variante_id, menge, mhd, lagerort_id) VALUES (?, ?, ?, ?) " +
                                 "ON CONFLICT (variante_id, mhd, lagerort_id) DO UPDATE SET menge = bestand.menge + EXCLUDED.menge";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setInt(1, variantId);
                        ps.setInt(2, menge);
                        if (mhd != null && !mhd.isEmpty()) ps.setDate(3, java.sql.Date.valueOf(mhd)); else ps.setNull(3, java.sql.Types.DATE);
                        if (lagerortId != null) ps.setInt(4, lagerortId); else ps.setNull(4, java.sql.Types.INTEGER);
                        ps.executeUpdate();
                    }

                    conn.commit();
                    if (callback != null) callback.onResult(null);
                } catch (SQLException e) {
                    conn.rollback();
                    if (callback != null) callback.onError(e);
                }
            } catch (SQLException e) {
                if (callback != null) callback.onError(e);
            }
        });
    }
}
