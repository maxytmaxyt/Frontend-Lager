package com.example.lagerverwaltung.data;

import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.ui.models.MhdEntry;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ersetzt Room/LagerDao vollständig.
 * Alle Reads kommen direkt aus PostgreSQL – kein lokaler SQLite-Cache mehr.
 *
 * Jede Methode läuft im Hintergrund-Thread und liefert das Ergebnis per Callback
 * auf dem Main-Thread zurück (analog zu Room + LiveData, aber ohne Room).
 */
public class PostgresRepository {

    public interface Callback<T> {
        void onResult(T result);
        void onError(String message);
    }

    private static final ExecutorService exec = Executors.newCachedThreadPool();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    // ── Artikel + Bestand (vollständig, für Admin- und Artikelliste) ─────────

    public static void fetchAllArticles(Callback<List<Article>> cb) {
        exec.execute(() -> {
            List<Article> result = new ArrayList<>();
            try (Connection conn = PostgresManager.getInstance().getConnection()) {

                // 1. Alle Artikel
                Map<Long, Article> articleMap = new LinkedHashMap<>();
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id, name, kategorie, image_url, gesamt_menge, parent_id, ist_gruppe " +
                        "FROM artikel ORDER BY name")) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            long id = rs.getLong("id");
                            Article a = new Article(
                                id,
                                rs.getString("name"),
                                rs.getString("kategorie") != null ? rs.getString("kategorie") : "Unsortiert",
                                rs.getString("image_url"),
                                rs.getInt("gesamt_menge"),
                                rs.getObject("parent_id") != null ? rs.getLong("parent_id") : null,
                                rs.getBoolean("ist_gruppe"),
                                new ArrayList<>()
                            );
                            a.mhdEntries = new ArrayList<>();
                            articleMap.put(id, a);
                            result.add(a);
                        }
                    }
                }

                // 2. Bestand (variante + mhd + lagerort) per JOIN
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT b.id, b.variante_id, v.artikel_id, v.bezeichnung, " +
                        "       b.menge, b.mhd::text, l.name AS lagerort_name " +
                        "FROM bestand b " +
                        "JOIN varianten v ON b.variante_id=v.id " +
                        "LEFT JOIN lagerorte l ON b.lagerort_id=l.id " +
                        "ORDER BY v.artikel_id, b.mhd ASC NULLS LAST")) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            long artikelId = rs.getLong("artikel_id");
                            Article a = articleMap.get(artikelId);
                            if (a == null) continue;
                            a.mhdEntries.add(new MhdEntry(
                                (int) rs.getLong("id"),
                                rs.getString("bezeichnung"),
                                rs.getString("mhd"),
                                rs.getInt("menge"),
                                rs.getString("lagerort_name")
                            ));
                        }
                    }
                }

                // 3. Lagerort-Zuweisungen
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT al.artikel_id, l.name " +
                        "FROM artikel_lagerort al JOIN lagerorte l ON al.lagerort_id=l.id")) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            long artikelId = rs.getLong("artikel_id");
                            Article a = articleMap.get(artikelId);
                            if (a != null && a.assignedLagerorte != null)
                                a.assignedLagerorte.add(rs.getString("name"));
                        }
                    }
                }

                mainHandler.post(() -> cb.onResult(result));

            } catch (SQLException e) {
                mainHandler.post(() -> cb.onError("Postgres Fehler: " + e.getMessage()));
            }
        });
    }

    // ── Lagerorte ─────────────────────────────────────────────────────────────

    public static void fetchAllLagerorte(Callback<List<String[]>> cb) {
        exec.execute(() -> {
            List<String[]> list = new ArrayList<>();
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT id, name, barcode FROM lagerorte ORDER BY name");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next())
                    list.add(new String[]{
                        String.valueOf(rs.getLong("id")),
                        rs.getString("name"),
                        rs.getString("barcode")
                    });
                mainHandler.post(() -> cb.onResult(list));
            } catch (SQLException e) {
                mainHandler.post(() -> cb.onError(e.getMessage()));
            }
        });
    }

    public static void upsertLagerort(String name, String barcode, long existingId, Callback<Void> cb) {
        exec.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection()) {
                if (existingId > 0) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "UPDATE lagerorte SET name=?, barcode=? WHERE id=?")) {
                        ps.setString(1, name); ps.setString(2, barcode); ps.setLong(3, existingId);
                        ps.executeUpdate();
                    }
                } else {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO lagerorte(name,barcode) VALUES(?,?) ON CONFLICT(name) DO UPDATE SET barcode=EXCLUDED.barcode")) {
                        ps.setString(1, name); ps.setString(2, barcode);
                        ps.executeUpdate();
                    }
                }
                mainHandler.post(() -> cb.onResult(null));
            } catch (SQLException e) {
                mainHandler.post(() -> cb.onError(e.getMessage()));
            }
        });
    }

    // ── Kategorien (für Autocomplete) ─────────────────────────────────────────

    public static void fetchCategories(Callback<List<String>> cb) {
        exec.execute(() -> {
            List<String> cats = new ArrayList<>();
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT DISTINCT kategorie FROM artikel WHERE kategorie IS NOT NULL ORDER BY kategorie");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) cats.add(rs.getString(1));
                mainHandler.post(() -> cb.onResult(cats));
            } catch (SQLException e) {
                mainHandler.post(() -> cb.onError(e.getMessage()));
            }
        });
    }

    public static void fetchLagerortNames(Callback<List<String>> cb) {
        exec.execute(() -> {
            List<String> names = new ArrayList<>();
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT name FROM lagerorte ORDER BY name");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) names.add(rs.getString(1));
                mainHandler.post(() -> cb.onResult(names));
            } catch (SQLException e) {
                mainHandler.post(() -> cb.onError(e.getMessage()));
            }
        });
    }

    // ── Lagerort per Barcode suchen (für Scanner) ─────────────────────────────

    public static void findLagerortByBarcode(String barcode, Callback<String> cb) {
        exec.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement("SELECT name FROM lagerorte WHERE barcode=?")) {
                ps.setString(1, barcode);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) { final String name = rs.getString(1); mainHandler.post(() -> cb.onResult(name)); }
                    else mainHandler.post(() -> cb.onResult(null));
                }
            } catch (SQLException e) {
                mainHandler.post(() -> cb.onError(e.getMessage()));
            }
        });
    }
}
