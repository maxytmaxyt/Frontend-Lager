package com.example.lagerverwaltung.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.data.PostgresManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BackendApi {

    public interface ApiCallback {
        void onSuccess(String response);
        void onError(String message);
    }

    private static final ExecutorService executor = Executors.newCachedThreadPool();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final ApiCallback callback) {
        if (mode == ActionMode.REMOVE) {
            removeStock(barcode, qty, callback);
        } else {
            addStock(barcode, qty, mhd, lagerort, callback);
        }
    }

    private static void addStock(String barcode, int qty, String mhd, String lagerort, ApiCallback callback) {
        PostgresManager.getInstance().addStock(barcode, qty, mhd, lagerort, new PostgresManager.DbCallback<Void>() {
            @Override
            public void onResult(Void result) {
                mainHandler.post(() -> callback.onSuccess("Bestand hinzugefügt (Postgres)"));
            }

            @Override
            public void onError(Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    private static void removeStock(String barcode, int qty, ApiCallback callback) {
        executor.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection()) {
                // Advanced Postgres logic for FIFO removal
                String sql = "WITH to_delete AS (" +
                             "  SELECT id, menge FROM bestand " +
                             "  WHERE variante_id = (SELECT variante_id FROM barcodes WHERE barcode = ?) " +
                             "  ORDER BY mhd ASC NULLS LAST FOR UPDATE" +
                             ") UPDATE bestand b SET menge = b.menge - sub.used FROM (" +
                             "  SELECT id, LEAST(menge, ? - COALESCE(SUM(menge) OVER (ORDER BY mhd ASC NULLS LAST ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING), 0)) as used " +
                             "  FROM to_delete" +
                             ") sub WHERE b.id = sub.id AND sub.used > 0";
                
                // Note: The above is a simplified version of FIFO removal in SQL.
                // For a robust implementation, a loop or a more complex CTE is better.
                // Let's use a simpler approach for now that works via PostgresManager or direct JDBC.
                
                try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM remove_stock_fifo(?, ?)")) {
                    ps.setString(1, barcode);
                    ps.setInt(2, qty);
                    ps.executeQuery();
                }
                
                mainHandler.post(() -> callback.onSuccess("Bestand entnommen (Postgres)"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    public static void updateArticle(final Context context, long id, String name, String category, String imageUrl, final ApiCallback callback) {
        updateArticleFull(context, id, name, category, imageUrl, -1, null, false, callback);
    }

    public static void updateArticleFull(final Context context, long id, String name, String category, String imageUrl, int menge, Long parentId, boolean isGroup, final ApiCallback callback) {
        executor.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement("UPDATE artikel SET name=?, kategorie=?, image_url=?, gesamt_menge=CASE WHEN ? >= 0 THEN ? ELSE gesamt_menge END, parent_id=?, ist_gruppe=? WHERE id=?")) {
                ps.setString(1, name);
                ps.setString(2, category);
                ps.setString(3, imageUrl);
                ps.setInt(4, menge);
                ps.setInt(5, menge);
                if (parentId != null) ps.setLong(6, parentId); else ps.setNull(6, java.sql.Types.BIGINT);
                ps.setBoolean(7, isGroup);
                ps.setLong(8, id);
                ps.executeUpdate();
                mainHandler.post(() -> callback.onSuccess("Artikel aktualisiert (Postgres)"));
            } catch (SQLException e) {
                mainHandler.post(() -> callback.onError("Postgres Fehler: " + e.getMessage()));
            }
        });
    }

    public static void updateStock(final Context context, int id, int menge, String mhd, String lagerort, final ApiCallback callback) {
        executor.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement("UPDATE bestand SET menge=?, mhd=?, lagerort_id=(SELECT id FROM lagerorte WHERE name=?) WHERE id=?")) {
                ps.setInt(1, menge);
                if (mhd != null) ps.setDate(2, java.sql.Date.valueOf(mhd)); else ps.setNull(2, java.sql.Types.DATE);
                ps.setString(3, lagerort);
                ps.setInt(4, id);
                ps.executeUpdate();
                mainHandler.post(() -> callback.onSuccess("Bestand aktualisiert (Postgres)"));
            } catch (SQLException e) {
                mainHandler.post(() -> callback.onError("Postgres Fehler: " + e.getMessage()));
            }
        });
    }

    public static void deleteArticle(final Context context, long id, boolean force, final ApiCallback callback) {
        executor.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM artikel WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
                mainHandler.post(() -> callback.onSuccess("Artikel gelöscht (Postgres)"));
            } catch (SQLException e) {
                mainHandler.post(() -> callback.onError("Postgres Fehler: " + e.getMessage()));
            }
        });
    }

    public static void assignLagerort(final Context context, long artikelId, long lagerortId, boolean assign, final ApiCallback callback) {
        executor.execute(() -> {
            try (Connection conn = PostgresManager.getInstance().getConnection()) {
                if (assign) {
                    try (PreparedStatement ps = conn.prepareStatement("INSERT INTO artikel_lagerort (artikel_id, lagerort_id) VALUES (?, ?) ON CONFLICT DO NOTHING")) {
                        ps.setLong(1, artikelId);
                        ps.setLong(2, lagerortId);
                        ps.executeUpdate();
                    }
                } else {
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM artikel_lagerort WHERE artikel_id = ? AND lagerort_id = ?")) {
                        ps.setLong(1, artikelId);
                        ps.setLong(2, lagerortId);
                        ps.executeUpdate();
                    }
                }
                mainHandler.post(() -> callback.onSuccess("Lagerort-Zuweisung aktualisiert"));
            } catch (SQLException e) {
                mainHandler.post(() -> callback.onError("Postgres Fehler: " + e.getMessage()));
            }
        });
    }
}
